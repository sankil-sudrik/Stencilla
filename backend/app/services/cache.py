"""What every copy of the server must know at once, kept for a while in Redis (Upstash).
Answers of the AI, so the same photo or closet is not sent twice: only the answer is kept, under a fingerprint of the
question, no photo and no person. Counters and turns: names hold a fingerprint or an account's number, never an email.
Without the keys, or when Redis is down, the AI is asked as usual and this process counts by itself."""
import hashlib
import json
import logging
import threading
import time

import httpx

from app.core.breaker import Breaker, ServiceDown
from app.core.config import settings

logger = logging.getLogger(__name__)
DAY = 24 * 60 * 60
_redis = Breaker("redis", was_down=lambda _: True, limit=1, pause=60)  # a slow cache is worse than none


def key(kind: str, *question: bytes | str) -> str:
    """The version of the server is part of it, so an update never answers with what older instructions produced."""
    digest = hashlib.sha256()
    for part in (settings.RENDER_GIT_COMMIT, *question):
        part = part.encode() if isinstance(part, str) else part
        digest.update(len(part).to_bytes(8, "big") + part)
    return f"{kind}:{digest.hexdigest()}"


def _ask(*command: str | int):
    if not (settings.UPSTASH_REDIS_REST_URL and settings.UPSTASH_REDIS_REST_TOKEN):
        return None

    def ask():
        reply = httpx.post(settings.UPSTASH_REDIS_REST_URL, json=command, timeout=2,
                           headers={"Authorization": f"Bearer {settings.UPSTASH_REDIS_REST_TOKEN}"})
        reply.raise_for_status()
        return reply.json()["result"]

    try:
        return _redis.call(ask)
    except ServiceDown:
        return None
    except Exception as exc:
        logger.warning("The cache cannot be used: %s", type(exc).__name__)
        return None


def find(name: str):
    kept = _ask("GET", name)
    try:
        return json.loads(kept) if kept else None
    except (TypeError, ValueError):
        return None


def keep(name: str, answer, seconds: int) -> None:
    _ask("SET", name, json.dumps(answer), "EX", seconds)


# Each script is one step for Redis, so two copies of the server cannot get in between.
_COUNT = "local n=redis.call('INCR',KEYS[1]) if n==1 then redis.call('EXPIRE',KEYS[1],ARGV[1]) end return n"
_CLAIM = "return redis.call('SET',KEYS[1],ARGV[1],'NX','EX',ARGV[2]) and 1 or 0"
_RELEASE = "if redis.call('GET',KEYS[1])==ARGV[1] then return redis.call('DEL',KEYS[1]) end return 0"
_counts: dict[str, tuple[int, float]] = {}  # name: how many, until when
_lock = threading.Lock()


def count(name: str, seconds: int) -> int:
    """How many times this was counted, this time included, within `seconds` of the first."""
    counted = _ask("EVAL", _COUNT, 1, name, seconds)
    if counted is not None:
        return counted
    now = time.monotonic()
    with _lock:
        if len(_counts) > 5000:
            for old in [k for k, (_, until) in _counts.items() if until <= now]:
                del _counts[old]
        n, until = _counts.get(name, (0, 0))
        n, until = (n + 1, until) if until > now else (1, now + seconds)
        _counts[name] = (n, until)
        return n


def forget(name: str) -> None:
    _ask("DEL", name)
    with _lock:
        _counts.pop(name, None)


def claim(name: str, mark: str, seconds: int) -> bool:
    """Take a turn nobody else has. It ends by itself after `seconds`, in case the server stops before giving it back.
    Without Redis it is always given, so the caller also keeps its own list."""
    return _ask("EVAL", _CLAIM, 1, name, mark, seconds) != 0


def release(name: str, mark: str) -> None:
    """Give back a turn, unless it ended by itself and somebody else has it now."""
    _ask("EVAL", _RELEASE, 1, name, mark)
