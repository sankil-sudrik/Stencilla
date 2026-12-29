from fastapi import APIRouter, Depends
from sqlalchemy.orm import Session
from app.api.deps import get_current_user
from app.core.config import settings
from app.db.session import get_db
from app.models.user import User
from app.schemas.user import ProfileResponse, ProfileUpdate

router = APIRouter(prefix="/users", tags=["users"])


def _profile(user: User) -> ProfileResponse:
    profile = ProfileResponse.model_validate(user)
    if not settings.EMAIL_API_KEY:
        profile.email_verified = None
    return profile


@router.get("/me", response_model=ProfileResponse)
def get_my_profile(current_user: User = Depends(get_current_user)):
    return _profile(current_user)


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
