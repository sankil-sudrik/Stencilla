"""For the Stencilla team: how much is used, giving Plus and stopping accounts. Closed to everybody whose `users.role` is not "admin";
that is set by hand in the database, so nobody can make themselves one through the app."""
import logging
from datetime import datetime, timedelta, timezone

from fastapi import APIRouter, Depends, HTTPException, Query
from sqlalchemy.orm import Session

from app.api.deps import get_admin
from app.core.config import settings
from app.core.plans import plan_of
from app.db.session import get_db
from app.models.usage import Usage
from app.models.user import User
from app.schemas.admin import AdminUsage, AdminUser, DayUsage, GivePlus, StopAccount
from app.services.usage import EVERYBODY, used_since

logger = logging.getLogger(__name__)
router = APIRouter(prefix="/admin", tags=["admin"])

LIMITS = {"picture": "PICTURES_PER_DAY_TOTAL", "scan": "SCANS_PER_DAY_TOTAL", "outfit": "SUGGESTIONS_PER_DAY_TOTAL",
          "tip": "TIPS_PER_DAY_TOTAL", "sign_up": "SIGN_UPS_PER_DAY"}


def _now() -> datetime:
    return datetime.now(timezone.utc).replace(tzinfo=None)


def _to_response(db: Session, user: User) -> AdminUser:
    month = _now().date() - timedelta(days=30)
    return AdminUser(id=user.id, email=user.email, role=user.role, plan=plan_of(user).name, plus_until=user.plus_until, joined=user.created_at,
                     pictures=used_since(db, user.id, "picture", month), scans=used_since(db, user.id, "scan", month))


@router.get("/usage", response_model=AdminUsage)
def usage(days: int = Query(7, ge=1, le=30), _: User = Depends(get_admin), db: Session = Depends(get_db)):
    """What everybody together used on each of the last `days` days (UTC), today first."""
    today = _now().date()
    counts = {day.isoformat(): dict.fromkeys(LIMITS, 0) for day in (today - timedelta(days=n) for n in range(days))}
    for row in db.query(Usage).filter(Usage.user_id == EVERYBODY, Usage.day.in_(counts), Usage.kind.in_(LIMITS)):
        counts[row.day][row.kind] = row.count
    return AdminUsage(
        accounts=db.query(User).count(), plus_accounts=db.query(User).filter(User.plus_until > _now()).count(),
        limits={kind: getattr(settings, name) for kind, name in LIMITS.items()},
        days=[DayUsage(day=day, used=used) for day, used in counts.items()])


@router.get("/users", response_model=list[AdminUser])
def users(q: str = Query("", max_length=255), _: User = Depends(get_admin), db: Session = Depends(get_db)):
    """The 20 newest accounts whose email contains `q`."""
    found = db.query(User).filter(User.email.icontains(q.strip(), autoescape=True)).order_by(User.id.desc()).limit(20)
    return [_to_response(db, user) for user in found]


def _account(db: Session, user_id: int) -> User:
    user = db.query(User).filter(User.id == user_id).with_for_update().first()
    if not user:
        raise HTTPException(status_code=404, detail="Account not found")
    return user


@router.post("/users/{user_id}/plus", response_model=AdminUser)
def give_plus(user_id: int, payload: GivePlus, admin: User = Depends(get_admin), db: Session = Depends(get_db)):
    """Give so many more days of Plus, on top of what is left. 0 ends it now."""
    user = _account(db, user_id)
    now = _now()
    user.plus_until = max(now, user.plus_until or now) + timedelta(days=payload.days) if payload.days else None
    db.commit()
    logger.info("Account %s gave account %s %s days of Plus", admin.id, user_id, payload.days)
    return _to_response(db, user)


@router.post("/users/{user_id}/stopped", response_model=AdminUser)
def stop_account(user_id: int, payload: StopAccount, admin: User = Depends(get_admin), db: Session = Depends(get_db)):
    """Shut somebody out, or let them in again. Nothing of theirs is deleted."""
    user = _account(db, user_id)
    if user.role == "admin":
        raise HTTPException(status_code=409, detail="The account of a team member cannot be stopped")
    user.role = "stopped" if payload.stopped else "user"
    db.commit()
    logger.info("Account %s set account %s to %s", admin.id, user_id, user.role)
    return _to_response(db, user)
