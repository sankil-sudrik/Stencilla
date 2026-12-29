"""Daily limits, kept in the database because the server's memory is lost whenever it restarts."""
from datetime import date, datetime, timedelta, timezone

from fastapi import HTTPException, status
from sqlalchemy import func, text
from sqlalchemy.orm import Session

from app.core.config import settings
from app.core.plans import month_of, plan_of
from app.models.usage import Usage
from app.models.user import User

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


def used_today(db: Session, user_id: int, kind: str) -> int:
    row = db.get(Usage, (user_id, _day(), kind))
    return row.count if row else 0


def used_since(db: Session, user_id: int, kind: str, start: date) -> int:
    return db.query(func.coalesce(func.sum(Usage.count), 0)).filter(
        Usage.user_id == user_id, Usage.kind == kind, Usage.day >= start.isoformat()).scalar()


def clean_up(db: Session) -> None:
    db.query(Usage).filter(Usage.day < _day(30)).delete()  # a person's month is 30 days
    db.commit()


def _refuse(message: str) -> HTTPException:
    return HTTPException(status_code=status.HTTP_429_TOO_MANY_REQUESTS, detail=message)


def _take_today(db: Session, user_id: int, kind: str, limit: int, total: int, what: str) -> None:
    if take(db, user_id, kind, limit, total):
        return
    own = used_today(db, user_id, kind) >= limit
    db.close()
    raise _refuse(f"You have used today's {limit} {what}. Try again tomorrow." if own else
                  f"Today's {what} are used up for everybody. Try again tomorrow.")


def _check_month(db: Session, user: User, kind: str, limit: int, what: str) -> None:
    start, end = month_of(user)
    if used_since(db, user.id, kind, start) >= limit:
        db.close()
        raise _refuse(f"You have used this month's {limit} {what}. New ones start on {end.day} {end:%B}.")


# These four close the session: read what you still need of `user` before.

def take_picture(db: Session, user: User) -> None:
    """Call it for one picture of a person at a time: the month is not counted in the same statement."""
    user_id, plan = user.id, plan_of(user)
    _check_month(db, user, "picture", plan.pictures_month, "pictures")
    _take_today(db, user_id, "picture", plan.pictures_day or plan.pictures_month, settings.PICTURES_PER_DAY_TOTAL, "pictures")


def take_scan(db: Session, user: User) -> None:
    # shortcut: scans sent at the same moment can pass the month's limit by a few; the day's limit always holds.
    user_id, plan = user.id, plan_of(user)
    _check_month(db, user, "scan", plan.scans_month, "photo scans")
    _take_today(db, user_id, "scan", settings.SCANS_PER_DAY, settings.SCANS_PER_DAY_TOTAL, "photo scans")


def take_suggestion(db: Session, user: User) -> None:
    _take_today(db, user.id, "outfit", plan_of(user).suggestions_day, settings.SUGGESTIONS_PER_DAY_TOTAL, "outfit suggestions")


def take_tip(db: Session, user: User) -> bool:
    return take(db, user.id, "tip", plan_of(user).tips_day, settings.TIPS_PER_DAY_TOTAL)


def take_sign_up(db: Session) -> None:
    if not take(db, EVERYBODY, "sign_up", settings.SIGN_UPS_PER_DAY):
        raise _refuse("No more new accounts can be made today. Please try again tomorrow.")
