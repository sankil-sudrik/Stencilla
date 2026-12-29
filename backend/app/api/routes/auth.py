import time

from fastapi import APIRouter, BackgroundTasks, Depends, HTTPException, status
from sqlalchemy.orm import Session
from app.api.deps import get_current_user
from app.core.config import settings
from app.core.security import create_access_token, hash_password, verify_password
from app.db.session import get_db
from app.models.closet import ClosetRecord
from app.models.email_code import EmailCode
from app.models.planner import PlannerEvent, StyleNote
from app.models.usage import Usage
from app.models.user import User
from app.schemas.user import (
    CodeOnly, EmailOnly, PasswordChange, PasswordConfirm, PasswordReset, TokenResponse, UserLogin, UserRegister,
)
from app.services.email_service import EmailFailed, TooManyCodes, send_code, send_reset_code, use_code
from app.services.usage import take_sign_up

router = APIRouter(prefix="/auth", tags=["auth"])

MAX_FAILURES, FAILURE_WINDOW = 10, 15 * 60
# shortcut: kept in this process's memory, move to the database when running more than one instance.
_failures: dict[str, list[float]] = {}


def _check_password(email: str, password: str, user: User | None, error: HTTPException) -> None:
    """Raise `error` for a wrong password, and 429 once an email has had too many of them."""
    key, now = email.lower(), time.monotonic()
    if len(_failures) > 5000:
        for k in [k for k, times in _failures.items() if now - times[-1] >= FAILURE_WINDOW]:
            del _failures[k]
    recent = [t for t in _failures.get(key, []) if now - t < FAILURE_WINDOW]
    if len(recent) >= MAX_FAILURES:
        raise HTTPException(status_code=status.HTTP_429_TOO_MANY_REQUESTS, detail="Too many attempts. Try again in 15 minutes.")
    if not user or not verify_password(password, user.hashed_password):
        _failures[key] = recent + [now]
        raise error
    _failures.pop(key, None)


@router.post("/register", response_model=TokenResponse)
def register(payload: UserRegister, db: Session = Depends(get_db)):
    if db.query(User).filter(User.email == payload.email).first():
        raise HTTPException(status_code=status.HTTP_400_BAD_REQUEST, detail="Email already registered")
    take_sign_up(db)
    user = User(email=payload.email, hashed_password=hash_password(payload.password), full_name=payload.full_name)
    db.add(user)
    db.commit()
    db.refresh(user)
    return TokenResponse(access_token=create_access_token(user.email, user.hashed_password))


@router.post("/login", response_model=TokenResponse)
def login(payload: UserLogin, db: Session = Depends(get_db)):
    user = db.query(User).filter(User.email == payload.email).first()
    _check_password(payload.email, payload.password, user,
                    HTTPException(status_code=status.HTTP_401_UNAUTHORIZED, detail="Invalid email or password"))
    return TokenResponse(access_token=create_access_token(user.email, user.hashed_password))


def _wrong_password() -> HTTPException:  # not 401: the session itself is still valid
    return HTTPException(status_code=status.HTTP_403_FORBIDDEN, detail="Password is incorrect")


@router.post("/change-password", response_model=TokenResponse)
def change_password(payload: PasswordChange, user: User = Depends(get_current_user), db: Session = Depends(get_db)):
    _check_password(user.email, payload.current_password, user, _wrong_password())
    user.hashed_password = hash_password(payload.new_password)
    db.commit()
    return TokenResponse(access_token=create_access_token(user.email, user.hashed_password))


def _needs_email() -> None:
    if not settings.EMAIL_API_KEY:
        raise HTTPException(status_code=status.HTTP_503_SERVICE_UNAVAILABLE,
                            detail="Codes cannot be sent by email yet. Please write to stencilla.ai@gmail.com.")


def _wrong_code() -> HTTPException:
    return HTTPException(status_code=status.HTTP_403_FORBIDDEN, detail="This code is wrong or no longer valid. You can ask for a new one.")


@router.post("/forgot-password", status_code=status.HTTP_204_NO_CONTENT, dependencies=[Depends(_needs_email)])
def forgot_password(payload: EmailOnly, tasks: BackgroundTasks):
    tasks.add_task(send_reset_code, payload.email)


@router.post("/reset-password", response_model=TokenResponse)
def reset_password(payload: PasswordReset, db: Session = Depends(get_db)):
    user = db.query(User).filter(User.email == payload.email).first()
    if not user or not use_code(db, user.id, "reset", payload.code):
        raise _wrong_code()
    user.hashed_password = hash_password(payload.new_password)
    user.email_verified = True  # the code was read in that mailbox
    db.commit()
    _failures.pop(user.email.lower(), None)
    return TokenResponse(access_token=create_access_token(user.email, user.hashed_password))


@router.post("/email/send-code", status_code=status.HTTP_204_NO_CONTENT, dependencies=[Depends(_needs_email)])
def send_email_code(user: User = Depends(get_current_user), db: Session = Depends(get_db)):
    try:
        send_code(db, user, "verify")
    except TooManyCodes as exc:
        raise HTTPException(status_code=status.HTTP_429_TOO_MANY_REQUESTS, detail="No more codes can be sent today. Please try again tomorrow.") from exc
    except EmailFailed as exc:
        raise HTTPException(status_code=status.HTTP_502_BAD_GATEWAY, detail="The email could not be sent. Please try again later.") from exc


@router.post("/email/confirm", status_code=status.HTTP_204_NO_CONTENT)
def confirm_email(payload: CodeOnly, user: User = Depends(get_current_user), db: Session = Depends(get_db)):
    if not use_code(db, user.id, "verify", payload.code):
        raise _wrong_code()
    user.email_verified = True
    db.commit()


@router.post("/delete-account", status_code=status.HTTP_204_NO_CONTENT)
def delete_account(payload: PasswordConfirm, user: User = Depends(get_current_user), db: Session = Depends(get_db)):
    _check_password(user.email, payload.password, user, _wrong_password())
    db.query(StyleNote).filter(StyleNote.user_id == user.id).delete()
    db.query(PlannerEvent).filter(PlannerEvent.user_id == user.id).delete()
    db.query(ClosetRecord).filter(ClosetRecord.user_id == user.id).delete()
    db.query(Usage).filter(Usage.user_id == user.id).delete()
    db.query(EmailCode).filter(EmailCode.user_id == user.id).delete()
    db.delete(user)
    db.commit()
