from fastapi import Depends, HTTPException, status
from fastapi.security import HTTPAuthorizationCredentials, HTTPBearer
from sqlalchemy.orm import Session
from app.core.security import decode_token, token_matches_password
from app.db.session import get_db
from app.models.user import User

_bearer = HTTPBearer()


def refuse_stopped(user: User) -> None:
    """403, not 401: every version of the app shows the text of a 403."""
    if user.role == "stopped":
        raise HTTPException(status_code=status.HTTP_403_FORBIDDEN,
                            detail="This account has been stopped. Please write to stencilla.ai@gmail.com.")


def get_current_user(
    credentials: HTTPAuthorizationCredentials = Depends(_bearer),
    db: Session = Depends(get_db),
) -> User:
    try:
        payload = decode_token(credentials.credentials)
        email = payload["sub"]
    except Exception:
        raise HTTPException(status_code=status.HTTP_401_UNAUTHORIZED, detail="Invalid or expired token")
    user = db.query(User).filter(User.email == email).first()
    if not user or not token_matches_password(payload, user):
        raise HTTPException(status_code=status.HTTP_401_UNAUTHORIZED, detail="Please sign in again")
    refuse_stopped(user)
    return user


def get_admin(user: User = Depends(get_current_user)) -> User:
    if user.role != "admin":
        raise HTTPException(status_code=status.HTTP_403_FORBIDDEN, detail="Only for the Stencilla team")
    return user
