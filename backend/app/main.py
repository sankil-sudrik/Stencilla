import logging
import time
from contextlib import asynccontextmanager
from fastapi import Depends, FastAPI, HTTPException, Request
from fastapi.middleware.cors import CORSMiddleware
from fastapi.responses import JSONResponse
from sqlalchemy import inspect, text
from sqlalchemy.exc import DataError, IntegrityError, SQLAlchemyError
from sqlalchemy.orm import Session
from app.api.routes import (
    admin, auth, closet, outfits, users, verifier, wardrobe, stylenotes, planner,
)
from app.core import telemetry
from app.core.config import settings
from app.core.traffic import SameRequestOnce, too_many
from app.db.migrations import create_and_update
from app.db.session import Base, SessionLocal, engine, get_db
from app.models import user  # noqa: F401
from app.services import usage

MAX_BODY = 11 * 1024 * 1024  # a 10 MB photo and its form
logger = logging.getLogger("uvicorn.error")
telemetry.start()


def _ensure_columns() -> None:
    """For databases from before db/migrations.py; every later change goes there."""
    inspector = inspect(engine)

    if "users" in inspector.get_table_names():
        existing_u = {c["name"] for c in inspector.get_columns("users")}
        bool_t = "BOOLEAN DEFAULT TRUE" if engine.dialect.name == "postgresql" else "INTEGER DEFAULT 1"
        user_cols = {
            "preferred_colors": "VARCHAR(300)", "preferred_fits": "VARCHAR(120)",
            "preferred_silhouettes": "VARCHAR(120)", "comfort_priority": "VARCHAR(40)",
            "formality_preference": "VARCHAR(40)", "modesty_preference": "VARCHAR(40)",
            "style_inspirations": "VARCHAR(500)", "confidence_signals": "VARCHAR(500)",
            "weight_kg": "INTEGER", "chest_cm": "INTEGER", "waist_cm": "INTEGER",
            "hips_cm": "INTEGER", "shoulder_cm": "INTEGER", "inseam_cm": "INTEGER",
            "body_shape": "VARCHAR(40)", "top_size": "VARCHAR(20)", "bottom_size": "VARCHAR(20)",
            "preferred_bottom_fit": "VARCHAR(40)",
            "work_dress_code": "VARCHAR(40)",
            "work_days": "VARCHAR(40)",
            "shoe_size": "VARCHAR(20)", "undertone": "VARCHAR(40)", "hair_color": "VARCHAR(40)",
            "hair_length": "VARCHAR(40)", "metal_preference": "VARCHAR(40)", "accessory_preferences": "VARCHAR(300)",
            "preferred_patterns": "VARCHAR(300)", "avoid_colors": "VARCHAR(300)", "avoid_materials": "VARCHAR(300)",
            "usual_occasions": "VARCHAR(300)", "climate": "VARCHAR(40)", "budget_range": "VARCHAR(40)",
            "favorite_brands": "VARCHAR(300)",
            "notification_outfit": bool_t, "notification_planner": bool_t,
            "notification_tips": bool_t, "privacy_analytics": bool_t,
        }
        with engine.begin() as conn:
            for name, type_ in user_cols.items():
                if name not in existing_u:
                    conn.execute(text(f"ALTER TABLE users ADD COLUMN {name} {type_}"))


def _lock_tables() -> None:
    """Supabase publishes tables through its own API; row level security without policies closes that door."""
    if engine.dialect.name == "postgresql":
        with engine.begin() as conn:
            for table in Base.metadata.sorted_tables:
                conn.execute(text(f"ALTER TABLE {table.name} ENABLE ROW LEVEL SECURITY"))


@asynccontextmanager
async def lifespan(app: FastAPI):
    _ensure_columns()
    create_and_update(engine)
    _lock_tables()
    with SessionLocal() as db:
        usage.clean_up(db)
    yield


# The list of all addresses is only for developers.
_docs = {"openapi_url": None} if settings.RENDER else {}
# Its own telemetry would send full addresses with ids and error texts, and count every request twice.
_quiet = {"tracing": False, "metrics": False, "logs": False, "operation_spans": False, "auto_configure": False}
app = FastAPI(title=settings.APP_NAME, lifespan=lifespan, max_body_size=MAX_BODY, telemetry=_quiet, **_docs)

app.add_middleware(
    CORSMiddleware,
    allow_origins=[],
    allow_methods=[],
    allow_headers=[],
)
app.add_middleware(SameRequestOnce, max_body=MAX_BODY)


@app.middleware("http")
async def log_request(request: Request, call_next):
    """The address pattern, result and time; never who asked, ids or what was sent."""
    if request.url.path.startswith("/health"):
        return await call_next(request)
    start, status = time.perf_counter(), 500
    with telemetry.request_span():
        try:
            if too_many(request):
                response = JSONResponse(status_code=429, content={"detail": "Too many requests at once. Please wait a minute."})
            else:
                response = await call_next(request)
            status = response.status_code
            return response
        finally:
            path = getattr(request.scope.get("route"), "path", "(unknown address)")
            seconds = time.perf_counter() - start
            telemetry.note_request(request.method, path, status, seconds)
            logger.info("%s %s %s %d ms", request.method, path, status, seconds * 1000, extra={
                "request": {"method": request.method, "route": path, "status": status, "ms": round(seconds * 1000)}})


# Postgres enforces column lengths and NOT NULL; report those as bad input, not a crash.
@app.exception_handler(DataError)
@app.exception_handler(IntegrityError)
def invalid_data(_: Request, __: Exception):
    return JSONResponse(status_code=422, content={"detail": "Invalid or conflicting data"})


@app.get("/health")
@app.head("/health", include_in_schema=False)  # uptime monitors ask with HEAD
def health_check():
    return {"status": "ok", "app": settings.APP_NAME}


@app.get("/health/db")
@app.head("/health/db", include_in_schema=False)
def database_check(db: Session = Depends(get_db)):
    try:
        db.execute(text("SELECT 1"))
    except SQLAlchemyError as exc:
        logger.error("Database check failed: %s", type(exc).__name__)
        raise HTTPException(status_code=503, detail="The database cannot be reached") from exc
    return {"status": "ok"}


app.include_router(auth.router)
app.include_router(users.router)
app.include_router(wardrobe.router)
app.include_router(closet.router)
app.include_router(outfits.router)
app.include_router(verifier.router)
app.include_router(stylenotes.router)
app.include_router(planner.router)
app.include_router(admin.router)
