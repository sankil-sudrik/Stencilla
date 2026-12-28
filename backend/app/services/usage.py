"""Daily limits, kept in the database because the server's memory is lost whenever it restarts."""
from datetime import datetime, timedelta, timezone

from fastapi import HTTPException, status
from sqlalchemy import text
from sqlalchemy.orm import Session

from app.core.config import settings
from app.models.usage import Usage

EVERYBODY = 0
# One statement, so two requests at the same moment cannot both take the last one.
_TAKE = text("""
    INSERT INTO daily_usage (user_id, day, kind, count) VALUES (:user_id, :day, :kind, 1)
    ON CONFLICT (user_id, day, kind) DO UPDATE SET count = daily_usage.count + 1 WHERE daily_usage.count < :limit
    RETURNING count
""")


def _day(days_ago: int = 0) -> str:
    return (datetime.now(timezone.utc) - timedelta(days=days_ago)).date().isoformat()


def take(db: Session, user_id: int, kind: str, limit: int, total: int | None = None) -> bool:
    """Count one use and give the database connection back. False, and nothing counted, when a limit is reached."""
    counters = [(user_id, limit)] + ([(EVERYBODY, total)] if total is not None else [])
    try:
        for who, most in counters:
            if most < 1 or db.execute(_TAKE, {"user_id": who, "day": _day(), "kind": kind, "limit": most}).first() is None:
                db.rollback()
                return False
        db.commit()
        return True
    finally:
        db.close()


def give_back(db: Session, user_id: int, kind: str) -> None:
    """The use failed, so it does not count."""
    db.query(Usage).filter(Usage.user_id.in_((user_id, EVERYBODY)), Usage.day == _day(), Usage.kind == kind, Usage.count > 0).update(
        {Usage.count: Usage.count - 1}, synchronize_session=False)
    db.commit()
    db.close()


def clean_up(db: Session) -> None:
    db.query(Usage).filter(Usage.day < _day(30)).delete()
    db.commit()


def _refuse(message: str) -> HTTPException:
    return HTTPException(status_code=status.HTTP_429_TOO_MANY_REQUESTS, detail=message)


def take_picture(db: Session, user_id: int) -> None:
    if not take(db, user_id, "picture", settings.PICTURES_PER_DAY, settings.PICTURES_PER_DAY_TOTAL):
        raise _refuse("Today's pictures are used up. New ones are made tomorrow.")


def take_suggestion(db: Session, user_id: int) -> None:
    if not take(db, user_id, "outfit", settings.SUGGESTIONS_PER_DAY):
        raise _refuse(f"You have used today's {settings.SUGGESTIONS_PER_DAY} outfit suggestions. Try again tomorrow.")


def take_scan(db: Session, user_id: int) -> None:
    if not take(db, user_id, "scan", settings.SCANS_PER_DAY):
        raise _refuse(f"You have used today's {settings.SCANS_PER_DAY} photo scans. Try again tomorrow.")


def take_sign_up(db: Session) -> None:
    if not take(db, EVERYBODY, "sign_up", settings.SIGN_UPS_PER_DAY):
        raise _refuse("No more new accounts can be made today. Please try again tomorrow.")
