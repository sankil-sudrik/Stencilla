from datetime import date, datetime

from pydantic import BaseModel, EmailStr, Field, field_validator

from app.core.plans import Plan


class UserRegister(BaseModel):
    email: EmailStr
    password: str = Field(min_length=8, max_length=200)
    full_name: str | None = Field(default=None, max_length=120)


class UserLogin(BaseModel):
    email: EmailStr
    password: str = Field(max_length=200)


class PasswordChange(BaseModel):
    current_password: str = Field(max_length=200)
    new_password: str = Field(min_length=8, max_length=200)


class PasswordConfirm(BaseModel):
    password: str = Field(max_length=200)


class EmailOnly(BaseModel):
    email: EmailStr


class CodeOnly(BaseModel):
    code: str = Field(pattern=r"^[0-9]{6}$")


class PasswordReset(EmailOnly, CodeOnly):
    new_password: str = Field(min_length=8, max_length=200)


class TokenResponse(BaseModel):
    access_token: str
    token_type: str = "bearer"


class ProfileUpdate(BaseModel):
    full_name: str | None = Field(default=None, max_length=120)
    age: int | None = None
    gender: str | None = None
    lifestyle: str | None = None
    height_cm: int | None = None
    body_type: str | None = None
    skin_tone: str | None = None
    style_goal: str | None = None
    preferred_colors: str | None = None
    preferred_fits: str | None = None
    preferred_silhouettes: str | None = None
    comfort_priority: str | None = None
    formality_preference: str | None = None
    modesty_preference: str | None = None
    style_inspirations: str | None = None
    confidence_signals: str | None = None
    weight_kg: int | None = Field(default=None, ge=20, le=350)
    chest_cm: int | None = Field(default=None, ge=40, le=200)
    waist_cm: int | None = Field(default=None, ge=40, le=200)
    hips_cm: int | None = Field(default=None, ge=40, le=200)
    shoulder_cm: int | None = Field(default=None, ge=20, le=80)
    inseam_cm: int | None = Field(default=None, ge=30, le=120)
    body_shape: str | None = Field(default=None, max_length=40)
    top_size: str | None = Field(default=None, max_length=20)
    bottom_size: str | None = Field(default=None, max_length=20)
    preferred_bottom_fit: str | None = Field(default=None, max_length=40)
    work_dress_code: str | None = Field(default=None, max_length=40)
    work_days: str | None = Field(default=None, max_length=40)  # "mon,tue,wed"
    shoe_size: str | None = Field(default=None, max_length=20)
    undertone: str | None = Field(default=None, max_length=40)
    hair_color: str | None = Field(default=None, max_length=40)
    hair_length: str | None = Field(default=None, max_length=40)
    metal_preference: str | None = Field(default=None, max_length=40)
    accessory_preferences: str | None = Field(default=None, max_length=300)
    preferred_patterns: str | None = Field(default=None, max_length=300)
    avoid_colors: str | None = Field(default=None, max_length=300)
    avoid_materials: str | None = Field(default=None, max_length=300)
    usual_occasions: str | None = Field(default=None, max_length=300)
    climate: str | None = Field(default=None, max_length=40)
    budget_range: str | None = Field(default=None, max_length=40)
    favorite_brands: str | None = Field(default=None, max_length=300)

    # The app leaves nulls out of its requests, so 0 or "" is how it clears a field.
    @field_validator("*", mode="before")
    @classmethod
    def blank_is_unset(cls, value):
        return None if value in ("", 0) and value is not False else value


class ProfileResponse(ProfileUpdate):
    id: int
    email: EmailStr
    role: str = "user"  # user or admin
    email_verified: bool | None = None  # None: cannot be confirmed because the server sends no emails
    model_config = {"from_attributes": True}


class PlanResponse(BaseModel):
    """The plan this person is on, what they have used of it, and what every plan gives and costs."""
    plan: Plan  # with the limits of this month
    plus_until: datetime | None
    month_ends: date  # the first day of the next month
    pieces: int
    pictures_month: int
    pictures_today: int
    scans_month: int
    suggestions_today: int
    plans: list[Plan]
