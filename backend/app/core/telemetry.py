"""Request times, traces and logs. They go to Grafana Cloud when OTEL_EXPORTER_OTLP_ENDPOINT is set; without it every
call here does nothing. Never add who asked, ids or anything a person typed."""
import json
import logging
import time
from contextlib import contextmanager
from datetime import datetime, timezone

from opentelemetry import metrics, trace
from sqlalchemy import event
from sqlalchemy.engine import Engine

from app.core.config import settings

_SECONDS = [0.05, 0.1, 0.25, 0.5, 1, 2, 3, 5, 10, 20, 40, 90]  # a picture may take a minute
tracer = trace.get_tracer("stencilla")
_meter = metrics.get_meter("stencilla")
_requests = _meter.create_histogram("http.server.request.duration", unit="s", explicit_bucket_boundaries_advisory=_SECONDS)
_outside = _meter.create_histogram("outside.call.duration", unit="s", explicit_bucket_boundaries_advisory=_SECONDS)


def _span(name: str, kind: trace.SpanKind):
    # The text of an exception can hold what a person sent.
    return tracer.start_as_current_span(name, kind=kind, record_exception=False, set_status_on_exception=False)


def request_span():
    return _span("request", trace.SpanKind.SERVER)


def note_request(method: str, route: str, status: int, seconds: float) -> None:
    about = {"http.request.method": method, "http.route": route, "http.response.status_code": status}
    _requests.record(seconds, about)
    span = trace.get_current_span()
    span.update_name(f"{method} {route}")
    span.set_attributes(about)
    if status >= 500:
        span.set_status(trace.StatusCode.ERROR)


@contextmanager
def outside_call(service: str):
    """Times a call to another service; the caller puts what happened in ["result"]."""
    outcome, start = {"service": service, "result": "ok"}, time.perf_counter()
    with _span(f"ask {service}", trace.SpanKind.CLIENT) as span:
        try:
            yield outcome
        finally:
            _outside.record(time.perf_counter() - start, outcome)
            span.set_attributes(outcome)
            if outcome["result"] != "ok":
                span.set_status(trace.StatusCode.ERROR)


class JsonLines(logging.Formatter):
    def format(self, record: logging.LogRecord) -> str:
        line = {"time": datetime.fromtimestamp(record.created, timezone.utc).isoformat(timespec="milliseconds"),
                "level": record.levelname, "message": record.getMessage(), **getattr(record, "request", {})}
        span = trace.get_current_span().get_span_context()
        if span.is_valid:
            line["trace_id"] = trace.format_trace_id(span.trace_id)
        if record.exc_info:
            line["exception"] = self.formatException(record.exc_info)
        return json.dumps(line, ensure_ascii=False)


def _time_the_database() -> None:
    def start(_conn, _cursor, statement, _parameters, context, _many):
        context.stencilla_span = tracer.start_span(f"database {statement.split(None, 1)[0]}", kind=trace.SpanKind.CLIENT)

    def end(context):
        span = getattr(context, "stencilla_span", None)
        if span:
            span.end()

    event.listen(Engine, "before_cursor_execute", start)
    event.listen(Engine, "after_cursor_execute", lambda *args: end(args[4]))
    event.listen(Engine, "handle_error", lambda error: end(error.execution_context))


def _send_to_grafana() -> None:
    from opentelemetry.exporter.otlp.proto.http.log_exporter import OTLPLogExporter
    from opentelemetry.exporter.otlp.proto.http.metric_exporter import OTLPMetricExporter
    from opentelemetry.exporter.otlp.proto.http.trace_exporter import OTLPSpanExporter
    from opentelemetry.logs import SeverityNumber
    from opentelemetry.sdk.logs import LoggerProvider
    from opentelemetry.sdk.logs.export import BatchLogRecordProcessor
    from opentelemetry.sdk.metrics import MeterProvider
    from opentelemetry.sdk.metrics.export import PeriodicExportingMetricReader
    from opentelemetry.sdk.resources import Resource
    from opentelemetry.sdk.trace import TracerProvider
    from opentelemetry.sdk.trace.export import BatchSpanProcessor

    about = Resource.create({"service.name": "stencilla", "service.version": settings.RENDER_GIT_COMMIT[:7] or "local"})
    traces = TracerProvider(resource=about)
    traces.add_span_processor(BatchSpanProcessor(OTLPSpanExporter()))
    trace.set_tracer_provider(traces)
    metrics.set_meter_provider(MeterProvider([PeriodicExportingMetricReader(OTLPMetricExporter())], resource=about))
    logs = LoggerProvider(resource=about)
    logs.add_log_record_processor(BatchLogRecordProcessor(OTLPLogExporter()))
    out = logs.get_logger("stencilla")
    levels = {"INFO": SeverityNumber.INFO, "WARNING": SeverityNumber.WARN, "ERROR": SeverityNumber.ERROR,
              "CRITICAL": SeverityNumber.FATAL}

    class ToGrafana(logging.Handler):
        def emit(self, record: logging.LogRecord) -> None:
            try:
                about_it = dict(getattr(record, "request", {}))
                if record.exc_info and record.exc_info[0]:
                    about_it["exception"] = record.exc_info[0].__name__  # the full text stays in the server's own log
                out.emit(timestamp=int(record.created * 1e9), severity_text=record.levelname, 
                         body=getattr(record, "dashboard_text", None) or record.getMessage(),
                         severity_number=levels.get(record.levelname, SeverityNumber.UNSPECIFIED), attributes=about_it)
            except Exception:
                self.handleError(record)

    # Only our own lines: the exporter logs its own failures, which must not go round in circles.
    for name in ("uvicorn.error", "app"):
        logging.getLogger(name).addHandler(ToGrafana(logging.INFO))
    _time_the_database()


def start() -> None:
    if settings.RENDER:
        lines = logging.StreamHandler()
        lines.setFormatter(JsonLines())
        logging.getLogger().addHandler(lines)
        logging.getLogger("uvicorn").handlers.clear()  # its plain lines
        logging.getLogger("uvicorn").propagate = True
    if settings.OTEL_EXPORTER_OTLP_ENDPOINT:
        _send_to_grafana()
