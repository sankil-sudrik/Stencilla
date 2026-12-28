from contextlib import asynccontextmanager
from fastapi import FastAPI, Request
from fastapi.middleware.cors import CORSMiddleware
from fastapi.responses import JSONResponse
from sqlalchemy import inspect, text
from sqlalchemy.exc import DataError, IntegrityError
from app.api.routes import (
    auth, closet, context, outfits, shopping, users,
    verifier, wardrobe, stylenotes, planner, settings as settings_router,
)
from app.core.config import settings
from app.db.session import Base, engine
from app.models import user  # noqa: F401


def _ensure_columns() -> None:
    inspector = inspect(engine)

    if "users" in inspector.get_table_names():
        existing_u = {c["name"] for c in inspector.get_columns("users")}
        bool_t = "BOOLEAN DEFAULT TRUE" if engine.dialect.name == "postgresql" else "INTEGER DEFAULT 1"
        user_cols = {
            "preferred_colors": "VARCHAR(300)", "preferred_fits": "VARCHAR(120)",
            "preferred_silhouettes": "VARCHAR(120)", "comfort_priority": "VARCHAR(40)",
            "formality_preference": "VARCHAR(40)", "modesty_preference": "VARCHAR(40)",
            "style_inspirations": "VARCHAR(500)", "confidence_signals": "VARCHAR(500)",
            "weight_kg": "INTEGER", "chest_cm": "INTEGER", "waist_cm": "INTEGER",
            "hips_cm": "INTEGER", "shoulder_cm": "INTEGER", "inseam_cm": "INTEGER",
            "body_shape": "VARCHAR(40)", "top_size": "VARCHAR(20)", "bottom_size": "VARCHAR(20)",
            "preferred_bottom_fit": "VARCHAR(40)",
            "work_dress_code": "VARCHAR(40)",
            "work_days": "VARCHAR(40)",
            "shoe_size": "VARCHAR(20)", "undertone": "VARCHAR(40)", "hair_color": "VARCHAR(40)",
            "hair_length": "VARCHAR(40)", "metal_preference": "VARCHAR(40)", "accessory_preferences": "VARCHAR(300)",
            "preferred_patterns": "VARCHAR(300)", "avoid_colors": "VARCHAR(300)", "avoid_materials": "VARCHAR(300)",
            "usual_occasions": "VARCHAR(300)", "climate": "VARCHAR(40)", "budget_range": "VARCHAR(40)",
            "favorite_brands": "VARCHAR(300)",
            "notification_outfit": bool_t, "notification_planner": bool_t,
            "notification_tips": bool_t, "privacy_analytics": bool_t,
        }
        with engine.begin() as conn:
            for name, type_ in user_cols.items():
                if name not in existing_u:
                    conn.execute(text(f"ALTER TABLE users ADD COLUMN {name} {type_}"))


def _lock_tables() -> None:
    """Supabase publishes tables through its own API; row level security without policies closes that door."""
    if engine.dialect.name == "postgresql":
        with engine.begin() as conn:
            for table in Base.metadata.sorted_tables:
                conn.execute(text(f"ALTER TABLE {table.name} ENABLE ROW LEVEL SECURITY"))


@asynccontextmanager
async def lifespan(app: FastAPI):
    Base.metadata.create_all(bind=engine)
    _ensure_columns()
    _lock_tables()
    yield


app = FastAPI(title=settings.APP_NAME, lifespan=lifespan)

app.add_middleware(
    CORSMiddleware,
    allow_origins=[],
    allow_methods=[],
    allow_headers=[],
)


# Postgres enforces column lengths and NOT NULL; report those as bad input, not a crash.
@app.exception_handler(DataError)
@app.exception_handler(IntegrityError)
def invalid_data(_: Request, __: Exception):
    return JSONResponse(status_code=422, content={"detail": "Invalid or conflicting data"})


@app.get("/health")
@app.head("/health", include_in_schema=False)  # uptime monitors ask with HEAD
def health_check():
    return {"status": "ok", "app": settings.APP_NAME}


app.include_router(auth.router)
app.include_router(users.router)
app.include_router(wardrobe.router)
app.include_router(closet.router)
app.include_router(outfits.router)
app.include_router(context.router)
app.include_router(verifier.router)
app.include_router(shopping.router)
app.include_router(stylenotes.router)
app.include_router(planner.router)
app.include_router(settings_router.router)
