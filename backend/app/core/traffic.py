"""Keeps double requests and floods away from the routes.

shortcut: both live in this process's memory; move them to Redis when running more than one instance.
"""
import asyncio
import hashlib
import ipaddress
import time
from collections import Counter

from starlette.datastructures import Headers
from starlette.requests import Request

from app.core.config import settings

KEPT_SECONDS = 600
KEPT_ANSWERS = 100  # pictures are about 100 KB

_minute = 0
_visits: Counter[str] = Counter()


def too_many(request: Request) -> bool:
    """Count one request of an internet address. True when this minute's are used up."""
    global _minute
    # Cloudflare stands before Render and always sets this one itself; X-Forwarded-For can be made up by the sender.
    address = request.headers.get("cf-connecting-ip") if settings.RENDER else request.client and request.client.host
    if not address:
        return False
    try:
        ip = ipaddress.ip_address(address)
        if ip.version == 6:  # one customer has a whole /64
            address = str(ipaddress.ip_network((ip, 64), strict=False))
    except ValueError:
        pass
    now = int(time.time() // 60)
    if now != _minute:
        _minute = now
        _visits.clear()
    _visits[address] += 1
    return _visits[address] > settings.REQUESTS_PER_MINUTE


class SameRequestOnce:
    """A POST sent again with the same Idempotency-Key waits for the first one and gets its answer, so nothing is saved,
    made or counted twice. Only good answers are kept; after a failure the next one runs."""

    def __init__(self, app, max_body: int):
        self.app, self.max_body = app, max_body
        self._runs: dict[str, tuple[float, asyncio.Future]] = {}

    async def __call__(self, scope, receive, send):
        name = self._name(scope)
        if not name:
            return await self.app(scope, receive, send)

        body = None
        while run := self._runs.get(name):
            started, answer = run
            if answer.done() and time.monotonic() - started > KEPT_SECONDS:
                del self._runs[name]
                break
            if body is None:  # read it now, or the phone's upload would stop halfway and time out
                body = await self._read(receive)
                if body is None:
                    return
            if kept := await asyncio.shield(answer):
                scope["route"], messages = kept
                for message in messages:
                    await send(message)
                return

        answer = asyncio.get_running_loop().create_future()
        self._runs[name] = (time.monotonic(), answer)
        messages = []

        async def keep_and_send(message):
            messages.append(message)
            await send(message)

        async def receive_again():
            nonlocal body
            if body is None:
                return await receive()
            sent, body = body, None
            return {"type": "http.request", "body": sent, "more_body": False}

        try:
            await self.app(scope, receive_again, keep_and_send)
        finally:
            whole = messages and messages[-1]["type"] == "http.response.body" and not messages[-1].get("more_body")
            if whole and 200 <= messages[0]["status"] < 300:
                self._runs[name] = (time.monotonic(), answer)
                answer.set_result((scope.get("route"), messages))
                self._forget_oldest()
            else:
                del self._runs[name]
                answer.set_result(None)

    def _name(self, scope) -> str | None:
        if scope["type"] != "http" or scope["method"] != "POST":
            return None
        headers = Headers(scope=scope)
        key, token, length = headers.get("idempotency-key"), headers.get("authorization"), headers.get("content-length", "")
        if not key or not token or not length.isdigit() or int(length) > self.max_body:
            return None
        return hashlib.sha256("\n".join((token, scope["path"], key)).encode()).hexdigest()

    @staticmethod
    async def _read(receive) -> bytes | None:
        parts = []
        while True:
            message = await receive()
            if message["type"] == "http.disconnect":
                return None
            parts.append(message.get("body", b""))
            if not message.get("more_body"):
                return b"".join(parts)

    def _forget_oldest(self) -> None:
        done = sorted((started, name) for name, (started, answer) in self._runs.items() if answer.done())
        for started, name in done:
            if len(done) > KEPT_ANSWERS or time.monotonic() - started > KEPT_SECONDS:
                del self._runs[name]
                done = done[1:]
