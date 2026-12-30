from datetime import datetime, timezone
from sqlalchemy import Boolean, DateTime, Integer, String, false
from sqlalchemy.orm import Mapped, mapped_column
from app.db.session import Base


class User(Base):
    __tablename__ = "users"

    id: Mapped[int] = mapped_column(Integer, primary_key=True)
    email: Mapped[str] = mapped_column(String(255), unique=True, index=True, nullable=False)
    hashed_password: Mapped[str] = mapped_column(String(255), nullable=False)
    session_key: Mapped[str | None] = mapped_column(String(16), nullable=True)  # see core/security.py
    role: Mapped[str] = mapped_column(String(10), default="user", server_default="user", nullable=False)  # user, admin or stopped
    email_verified: Mapped[bool] = mapped_column(Boolean, default=False, server_default=false(), nullable=False)
    plus_until: Mapped[datetime | None] = mapped_column(DateTime, nullable=True)  # UTC; empty or past: the free plan

    full_name: Mapped[str | None] = mapped_column(String(120), nullable=True)
    age: Mapped[int | None] = mapped_column(Integer, nullable=True)
    gender: Mapped[str | None] = mapped_column(String(30), nullable=True)
    lifestyle: Mapped[str | None] = mapped_column(String(40), nullable=True)
    height_cm: Mapped[int | None] = mapped_column(Integer, nullable=True)
    body_type: Mapped[str | None] = mapped_column(String(40), nullable=True)
    skin_tone: Mapped[str | None] = mapped_column(String(40), nullable=True)
    style_goal: Mapped[str | None] = mapped_column(String(60), nullable=True)
    preferred_colors: Mapped[str | None] = mapped_column(String(300), nullable=True)
    preferred_fits: Mapped[str | None] = mapped_column(String(120), nullable=True)
    preferred_silhouettes: Mapped[str | None] = mapped_column(String(120), nullable=True)
    comfort_priority: Mapped[str | None] = mapped_column(String(40), nullable=True)
    formality_preference: Mapped[str | None] = mapped_column(String(40), nullable=True)
    modesty_preference: Mapped[str | None] = mapped_column(String(40), nullable=True)
    style_inspirations: Mapped[str | None] = mapped_column(String(500), nullable=True)
    confidence_signals: Mapped[str | None] = mapped_column(String(500), nullable=True)

    weight_kg: Mapped[int | None] = mapped_column(Integer, nullable=True)
    chest_cm: Mapped[int | None] = mapped_column(Integer, nullable=True)
    waist_cm: Mapped[int | None] = mapped_column(Integer, nullable=True)
    hips_cm: Mapped[int | None] = mapped_column(Integer, nullable=True)
    shoulder_cm: Mapped[int | None] = mapped_column(Integer, nullable=True)
    inseam_cm: Mapped[int | None] = mapped_column(Integer, nullable=True)
    body_shape: Mapped[str | None] = mapped_column(String(40), nullable=True)
    top_size: Mapped[str | None] = mapped_column(String(20), nullable=True)
    bottom_size: Mapped[str | None] = mapped_column(String(20), nullable=True)
    preferred_bottom_fit: Mapped[str | None] = mapped_column(String(40), nullable=True)
    work_dress_code: Mapped[str | None] = mapped_column(String(40), nullable=True)
    work_days: Mapped[str | None] = mapped_column(String(40), nullable=True)
    shoe_size: Mapped[str | None] = mapped_column(String(20), nullable=True)
    undertone: Mapped[str | None] = mapped_column(String(40), nullable=True)
    hair_color: Mapped[str | None] = mapped_column(String(40), nullable=True)
    hair_length: Mapped[str | None] = mapped_column(String(40), nullable=True)
    metal_preference: Mapped[str | None] = mapped_column(String(40), nullable=True)
    accessory_preferences: Mapped[str | None] = mapped_column(String(300), nullable=True)
    preferred_patterns: Mapped[str | None] = mapped_column(String(300), nullable=True)
    avoid_colors: Mapped[str | None] = mapped_column(String(300), nullable=True)
    avoid_materials: Mapped[str | None] = mapped_column(String(300), nullable=True)
    usual_occasions: Mapped[str | None] = mapped_column(String(300), nullable=True)
    climate: Mapped[str | None] = mapped_column(String(40), nullable=True)
    budget_range: Mapped[str | None] = mapped_column(String(40), nullable=True)
    favorite_brands: Mapped[str | None] = mapped_column(String(300), nullable=True)

    # Settings
    notification_outfit: Mapped[bool] = mapped_column(Boolean, default=True)
    notification_planner: Mapped[bool] = mapped_column(Boolean, default=True)
    notification_tips: Mapped[bool] = mapped_column(Boolean, default=True)
    privacy_analytics: Mapped[bool] = mapped_column(Boolean, default=True)

    created_at: Mapped[datetime] = mapped_column(DateTime, default=lambda: datetime.now(timezone.utc))
