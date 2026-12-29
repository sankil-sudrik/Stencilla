from sqlalchemy import create_engine
from sqlalchemy.orm import declarative_base, sessionmaker
from app.core.config import settings


def _normalize(url: str) -> str:
    # Supabase gives postgresql:// (or legacy postgres://); force the psycopg2 driver
    if url.startswith("postgres://"):
        url = "postgresql://" + url[len("postgres://"):]
    if url.startswith("postgresql://"):
        url = "postgresql+psycopg2://" + url[len("postgresql://"):]
    return url


# hide_parameters: the text of a database error goes to the log and must not hold what people saved.
if settings.DATABASE_URL:
    url = _normalize(settings.DATABASE_URL)
    engine = create_engine(url, pool_pre_ping=True, pool_size=5, max_overflow=5, pool_recycle=300, hide_parameters=True)
else:
    # Local dev fallback
    url = "sqlite:///./stencilla_dev.db"
    engine = create_engine(url, connect_args={"check_same_thread": False}, hide_parameters=True)

SessionLocal = sessionmaker(autocommit=False, autoflush=False, bind=engine)
Base = declarative_base()


def get_db():
    db = SessionLocal()
    try:
        yield db
    finally:
        db.close()
