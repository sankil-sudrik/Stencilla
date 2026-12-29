from sqlalchemy import BigInteger, Integer, String
from sqlalchemy.orm import Mapped, mapped_column
from app.db.session import Base


class EmailCode(Base):
    """The newest code mailed to an account for one purpose: "reset" the password or "verify" the address."""
    __tablename__ = "email_codes"

    user_id: Mapped[int] = mapped_column(Integer, primary_key=True, autoincrement=False)
    kind: Mapped[str] = mapped_column(String(10), primary_key=True)
    code_hash: Mapped[str] = mapped_column(String(64), nullable=False)
    expires: Mapped[int] = mapped_column(BigInteger, nullable=False)  # seconds since 1970
    tries: Mapped[int] = mapped_column(Integer, nullable=False, default=0)
