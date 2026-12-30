from datetime import date, datetime

from pydantic import BaseModel, Field


class DayUsage(BaseModel):
    day: date
    used: dict[str, int]  # by kind: picture, scan, outfit, tip, sign_up


class AdminUsage(BaseModel):
    accounts: int
    plus_accounts: int
    limits: dict[str, int]  # a day, for everybody together
    days: list[DayUsage]


class AdminUser(BaseModel):
    id: int
    email: str
    role: str  # user, admin or stopped
    plan: str
    plus_until: datetime | None
    joined: datetime
    pictures: int  # in the last 30 days
    scans: int


class StopAccount(BaseModel):
    stopped: bool


class GivePlus(BaseModel):
    days: int = Field(ge=0, le=366)
