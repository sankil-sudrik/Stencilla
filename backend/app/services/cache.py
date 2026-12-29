"""Answers of the AI kept for a while in Redis (Upstash), so the same photo or closet is not sent twice.
Only what the AI answered is kept, under a fingerprint of the question: no photo and no person. Without the keys, or when
Redis is down, nothing is found and the AI is asked as usual."""
import hashlib
import json
import logging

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
