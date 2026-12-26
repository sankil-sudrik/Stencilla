from datetime import datetime, timezone
from sqlalchemy import DateTime, Integer, LargeBinary, String, Text
from sqlalchemy.orm import Mapped, mapped_column
from app.db.session import Base


class ClosetRecord(Base):
    """Backup of one thing the app keeps on the phone, so that a new installation gets it back."""
    __tablename__ = "closet_records"

    user_id: Mapped[int] = mapped_column(Integer, primary_key=True, autoincrement=False)
    kind: Mapped[str] = mapped_column(String(10), primary_key=True)
    id: Mapped[str] = mapped_column(String(64), primary_key=True)
    data: Mapped[str] = mapped_column(Text, nullable=False)  # the app's own JSON, never interpreted here
    # shortcut: photos live in the database (~250 KB each, the free plan holds 500 MB), move them to object storage before it fills up.
    photo: Mapped[bytes | None] = mapped_column(LargeBinary, nullable=True, deferred=True)
    updated_at: Mapped[datetime] = mapped_column(DateTime, default=lambda: datetime.now(timezone.utc),
                                                  onupdate=lambda: datetime.now(timezone.utc))
