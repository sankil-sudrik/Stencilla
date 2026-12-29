"""What each plan gives and costs. The app shows these numbers, so a change here needs no new app version.

The limits keep Plus in profit on paid AI services (prices of December 2026): somebody who uses all of it costs about 80
rupees a month, usual use about 22, and 1,499 a year leaves about 90 a month after the store's 15% and 18% tax. Work that
out again before raising a limit; a photo scan is by far the dearest, 0.4 to 1.2 rupees.
"""
from dataclasses import dataclass, replace
from datetime import date, datetime, timedelta, timezone

from app.models.user import User

MONTH = timedelta(days=30)


@dataclass(frozen=True)
class Plan:
    name: str
    price_month: int  # rupees
    price_year: int
    pieces: int | None  # None: no limit
    pictures_month: int
    pictures_day: int | None
    scans_month: int
    suggestions_day: int
    tips_day: int
    # A new closet has to be filled first. None: the first month is like every other.
    pictures_first_month: int | None = None
    scans_first_month: int | None = None


FREE = Plan("Free", 0, 0, pieces=40, pictures_month=10, pictures_day=10, scans_month=15, suggestions_day=2, tips_day=1,
            pictures_first_month=30, scans_first_month=30)
PLUS = Plan("Plus", 199, 1499, pieces=None, pictures_month=200, pictures_day=None, scans_month=60, suggestions_day=5, tips_day=5)


def month_of(user: User) -> tuple[date, date]:
    """The first day of this person's current month and of the next: 30 days each, counted from the day they joined."""
    joined = user.created_at.date()
    start = joined + (datetime.now(timezone.utc).date() - joined) // MONTH * MONTH
    return start, start + MONTH


def plan_of(user: User) -> Plan:
    """The limits that count for this person now."""
    # shortcut: an admin gives Plus in the app (api/routes/admin.py) until there is a payment service.
    now = datetime.now(timezone.utc).replace(tzinfo=None)
    plan = PLUS if user.plus_until and user.plus_until > now else FREE
    if month_of(user)[0] > user.created_at.date():
        return plan
    return replace(plan, pictures_month=plan.pictures_first_month or plan.pictures_month,
                   scans_month=plan.scans_first_month or plan.scans_month)
