from fastapi import APIRouter, Depends
from sqlalchemy.orm import Session
from app.api.deps import get_current_user
from app.api.routes.closet import pieces_saved
from app.core.config import settings
from app.core.plans import FREE, PLUS, month_of, plan_of
from app.db.session import get_db
from app.models.user import User
from app.schemas.user import PlanResponse, ProfileResponse, ProfileUpdate
from app.services.usage import used_since, used_today

router = APIRouter(prefix="/users", tags=["users"])


def _profile(user: User) -> ProfileResponse:
    profile = ProfileResponse.model_validate(user)
    if not settings.EMAIL_API_KEY:
        profile.email_verified = None
    return profile


@router.get("/me", response_model=ProfileResponse)
def get_my_profile(current_user: User = Depends(get_current_user)):
    return _profile(current_user)


@router.get("/me/plan", response_model=PlanResponse)
def get_my_plan(current_user: User = Depends(get_current_user), db: Session = Depends(get_db)):
    plan, (month_start, month_end) = plan_of(current_user), month_of(current_user)
    return PlanResponse(
        plan=plan, plus_until=current_user.plus_until if plan.name == PLUS.name else None, plans=[FREE, PLUS],
        month_ends=month_end,
        pieces=pieces_saved(db, current_user.id),
        pictures_month=used_since(db, current_user.id, "picture", month_start),
        pictures_today=used_today(db, current_user.id, "picture"),
        scans_month=used_since(db, current_user.id, "scan", month_start),
        suggestions_today=used_today(db, current_user.id, "outfit"),
    )


@router.put("/me", response_model=ProfileResponse)
def update_my_profile(
    payload: ProfileUpdate,
    current_user: User = Depends(get_current_user),
    db: Session = Depends(get_db),
):
    for field, value in payload.model_dump(exclude_unset=True).items():
        setattr(current_user, field, value)
    db.add(current_user)
    db.commit()
    db.refresh(current_user)
    return _profile(current_user)
