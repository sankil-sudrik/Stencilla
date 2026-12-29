"""scripts/update_server.py against a Render of our own."""
import importlib.util
import json
import threading
from http.server import BaseHTTPRequestHandler, ThreadingHTTPServer
from pathlib import Path

import pytest

spec = importlib.util.spec_from_file_location("update_server", Path(__file__).resolve().parents[2] / "scripts/update_server.py")
update_server = importlib.util.module_from_spec(spec)
spec.loader.exec_module(update_server)


class FakeRender:
    """Every version that is started goes live at once, unless `start_as` says otherwise; `good` are those that work."""

    def __init__(self, good=("old",), start_as="live", by_itself=False):
        self.good, self.start_as, self.posts = good, start_as, []
        self.deploys = [{"id": "d1", "status": "live", "commit": {"id": "old"}}]
        if by_itself:
            self.start("new")

    def start(self, commit):
        if self.start_as == "live":
            for deploy in self.deploys:
                deploy["status"] = "deactivated" if deploy["status"] == "live" else deploy["status"]
        self.deploys.insert(0, {"id": f"d{len(self.deploys) + 1}", "status": self.start_as, "commit": {"id": commit}})
        return self.deploys[0]

    def live(self):
        return next(d["commit"]["id"] for d in self.deploys if d["status"] == "live")

    def answer(self, path, body):
        path = path.split("?")[0]
        if path == "/services":
            return 200, [{"service": {"id": "other", "serviceDetails": {}}},
                         {"service": {"id": "s", "serviceDetails": {"url": update_server.SITE}}}]
        if path == "/services/s/deploys" and body:
            self.posts.append(body)
            self.start(body["commitId"])
            return 202, None  # queued: Render gives no number
        if path == "/services/s/rollback":
            self.posts.append(body)
            return 201, self.start(next(d for d in self.deploys if d["id"] == body["deployId"])["commit"]["id"])
        if path == "/services/s/deploys":
            return 200, [{"deploy": d} for d in self.deploys]
        if path.startswith("/services/s/deploys/"):
            return 200, next(d for d in self.deploys if path.endswith("/" + d["id"]))
        if self.live() not in self.good:
            return 500, None
        return {"/health": 200, "/health/db": 200, "/users/me/plan": 401}[path], None


@pytest.fixture
def run(monkeypatch):
    servers = []

    def start(fake):
        class Handler(BaseHTTPRequestHandler):
            def do_GET(self):
                body = self.rfile.read(int(self.headers.get("content-length", 0)))
                code, reply = fake.answer(self.path, json.loads(body) if body else None)
                data = b"" if reply is None else json.dumps(reply).encode()
                self.send_response(code)
                self.send_header("content-length", str(len(data)))
                self.end_headers()
                self.wfile.write(data)

            do_POST = do_GET

            def log_message(self, *_):
                pass

        server = ThreadingHTTPServer(("127.0.0.1", 0), Handler)
        servers.append(server)
        threading.Thread(target=server.serve_forever, daemon=True).start()
        address = f"http://127.0.0.1:{server.server_port}"
        for name, value in {"API": address, "SITE": address, "PAUSE": 0, "WATCH_LOOKS": 6}.items():
            monkeypatch.setattr(update_server, name, value)
        monkeypatch.setenv("RENDER_API_KEY", "key")
        return update_server.main("new")

    yield start
    for server in servers:
        server.shutdown()


@pytest.mark.parametrize("by_itself", [False, True])
def test_a_working_update_stays(run, by_itself):
    fake = FakeRender(good=("old", "new"), by_itself=by_itself)
    assert run(fake) is None and fake.live() == "new"
    assert fake.posts == ([] if by_itself else [{"commitId": "new"}])


@pytest.mark.parametrize("by_itself", [False, True])
def test_a_broken_update_is_taken_back(run, by_itself):
    fake = FakeRender(by_itself=by_itself)
    assert "(old) is back and works" in run(fake)
    assert fake.live() == "old" and fake.posts[-1] == {"deployId": "d1"}


def test_an_update_that_cannot_be_built_changes_nothing(run):
    fake = FakeRender(start_as="build_failed")
    assert "still runs" in run(fake) and fake.live() == "old"


def test_nothing_is_taken_back_when_it_was_broken_before(run):
    fake = FakeRender(good=())
    assert "did not work before" in run(fake) and fake.live() == "new"


def test_a_newer_update_is_left_alone(run):
    assert run(FakeRender(start_as="canceled")) is None
