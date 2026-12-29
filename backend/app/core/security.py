import hashlib
import threading
from datetime import datetime, timedelta, timezone
import jwt
from passlib.context import CryptContext
from app.core.config import settings
from app.models.user import User

# The first scheme makes new hashes, the others are only read. Argon2id goes first one update after this one: the version
# before must be able to read every hash, or going back to it would lock people out.
_pwd_ctx = CryptContext(schemes=["bcrypt", "argon2"], deprecated="auto",
                        argon2__memory_cost=19456, argon2__time_cost=2, argon2__parallelism=1)
_hashing = threading.Semaphore(4)  # each Argon2id hash takes 19 MB, and the server has 512


def hash_password(plain: str) -> str:
    with _hashing:
        return _pwd_ctx.hash(plain)


def verify_password(plain: str, hashed: str) -> bool:
    with _hashing:
        return _pwd_ctx.verify(plain, hashed)


def is_outdated(hashed: str) -> bool:
    return _pwd_ctx.needs_update(hashed)


def session_key(user: User) -> str:
    """Changes with the password, but not when the same password gets a newer kind of hash."""
    return user.session_key or hashlib.sha256(user.hashed_password.encode()).hexdigest()[:16]


def set_password(user: User, plain: str) -> None:
    user.hashed_password, user.session_key = hash_password(plain), None


def create_access_token(user: User) -> str:
    """The token carries the session key, so changing the password signs out every other device."""
    expire = datetime.now(timezone.utc) + timedelta(minutes=settings.ACCESS_TOKEN_EXPIRE_MINUTES)
    return jwt.encode({"sub": user.email, "pwd": session_key(user), "exp": expire}, settings.JWT_SECRET, algorithm=settings.JWT_ALGORITHM)


def decode_token(token: str) -> dict:
    return jwt.decode(token, settings.JWT_SECRET, algorithms=[settings.JWT_ALGORITHM])


def token_matches_password(payload: dict, user: User) -> bool:
    return payload.get("pwd") == session_key(user)
