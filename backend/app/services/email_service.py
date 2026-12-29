"""Six-digit codes by email. The mails go out over HTTPS because Render's free plan blocks the mail ports."""
import hashlib
import hmac
import logging
import secrets
import time

import httpx
from sqlalchemy import text
from sqlalchemy.orm import Session

from app.core.config import settings
from app.db.session import SessionLocal
from app.models.email_code import EmailCode
from app.models.user import User
from app.services.usage import give_back, take

VALID_MINUTES, MAX_TRIES = 15, 5
SUBJECTS = {"reset": "Your code for a new Stencilla password", "verify": "Your code to confirm your email for Stencilla"}
# One statement, so guesses sent at the same moment are all counted.
_TRY = text("""
    UPDATE email_codes SET tries = tries + 1
    WHERE user_id = :user_id AND kind = :kind AND tries < :most AND expires > :now RETURNING code_hash
""")
logger = logging.getLogger("uvicorn.error")


class EmailFailed(Exception):
    pass


class TooManyCodes(Exception):
    pass


def _hash(user_id: int, kind: str, code: str) -> str:
    return hmac.new(settings.JWT_SECRET.encode(), f"{user_id}:{kind}:{code}".encode(), hashlib.sha256).hexdigest()


def _send(to: str, subject: str, body: str) -> None:
    try:
        answer = httpx.post(
            "https://api.brevo.com/v3/smtp/email",
            headers={"api-key": settings.EMAIL_API_KEY, "accept": "application/json"},
            json={"sender": {"name": settings.APP_NAME, "email": settings.EMAIL_FROM}, "to": [{"email": to}],
                  "subject": subject, "textContent": body},
            timeout=20,
        )
    except httpx.HTTPError as exc:
        logger.error("Email not sent: %s", type(exc).__name__)
        raise EmailFailed from exc
    if answer.is_error:
        logger.error("Email not sent: %s %s", answer.status_code, answer.text[:300].replace(to, "(address)"))
        raise EmailFailed


def send_code(db: Session, user: User, kind: str) -> None:
    """Mail a new code; an earlier one for the same purpose stops working."""
    user_id, email = user.id, user.email
    if not take(db, user_id, "email", settings.EMAILS_PER_DAY, settings.EMAILS_PER_DAY_TOTAL):
        raise TooManyCodes
    code = f"{secrets.randbelow(1_000_000):06d}"
    db.merge(EmailCode(user_id=user_id, kind=kind, code_hash=_hash(user_id, kind, code),
                       expires=int(time.time()) + VALID_MINUTES * 60, tries=0))
    db.commit()
    db.close()  # no connection is held while the mail is sent
    try:
        _send(email, SUBJECTS[kind], f"Your code is {code}\n\nEnter it in the Stencilla app within {VALID_MINUTES} minutes.\n\n"
                                     "If you did not ask for it, ignore this email. Never give the code to anybody.")
    except EmailFailed:
        give_back(db, user_id, "email")
        raise


def send_reset_code(email: str) -> None:
    """Runs after the answer was sent, so neither its content nor its timing tells whether the account exists."""
    with SessionLocal() as db:
        user = db.query(User).filter(User.email == email).first()
        if user:
            try:
                send_code(db, user, "reset")
            except TooManyCodes:
                logger.warning("Reset code not sent: today's emails are used up")
            except EmailFailed:
                pass  # logged where it happened


def use_code(db: Session, user_id: int, kind: str, code: str) -> bool:
    """True once for the right code. Every call counts as a try."""
    expected = db.execute(_TRY, {"user_id": user_id, "kind": kind, "most": MAX_TRIES, "now": int(time.time())}).scalar()
    right = expected is not None and hmac.compare_digest(expected, _hash(user_id, kind, code))
    if right:
        db.query(EmailCode).filter_by(user_id=user_id, kind=kind).delete()
    db.commit()
    return right
