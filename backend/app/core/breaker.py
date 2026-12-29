import threading
import time
from collections.abc import Callable
from typing import TypeVar

from app.core import telemetry

T = TypeVar("T")


class ServiceDown(Exception):
    """Not asked at all: the service failed too often just now."""


class Breaker:
    """Stops asking an outside service that is down: after `limit` failures in a row nobody asks it for `pause` seconds,
    then one request tries again and the others follow once that worked.
    shortcut: counts in this process, share it through Redis when there is a second server."""

    def __init__(self, name: str, was_down: Callable[[Exception], bool], limit: int = 4, pause: float = 30):
        self.name, self.was_down, self.limit, self.pause = name, was_down, limit, pause
        self._lock = threading.Lock()
        self.reset()

    def reset(self) -> None:
        self._failures, self._closed_until = 0, 0.0

    def _may_ask(self) -> bool:
        with self._lock:
            if self._failures >= self.limit:
                if time.monotonic() < self._closed_until:
                    return False
                self._closed_until = time.monotonic() + self.pause  # the others wait for this try
            return True

    def _note(self, down: bool) -> None:
        with self._lock:
            self._failures = self._failures + 1 if down else 0
            if self._failures >= self.limit:
                self._closed_until = time.monotonic() + self.pause

    def call(self, ask: Callable[[], T]) -> T:
        with telemetry.outside_call(self.name) as outcome:
            if not self._may_ask():
                outcome["result"] = "skipped"
                raise ServiceDown(f"{self.name} is paused after repeated failures")
            try:
                answer = ask()
            except Exception as exc:
                down = self.was_down(exc)
                outcome["result"] = "down" if down else "failed"
                self._note(down)
                raise
            self._note(False)
            return answer
