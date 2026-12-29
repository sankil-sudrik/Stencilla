"""Numbered changes to tables that already exist. Each runs once, in order, when the server starts.

Add new ones at the end and never change or remove an old one. The version before this one keeps running until the new
one has started, so a change must not break it: add columns (with a default), do not rename or drop them.
New tables need no entry here.
"""
from datetime import datetime, timedelta, timezone

from sqlalchemy import DateTime, Integer, inspect, text
from sqlalchemy.engine import Engine
from sqlalchemy.orm import Mapped, mapped_column

from app.db.session import Base

UPDATES = {
    1: "ALTER TABLE users ADD COLUMN email_verified BOOLEAN NOT NULL DEFAULT FALSE",
    2: "ALTER TABLE users ADD COLUMN plus_until TIMESTAMP",
    3: "ALTER TABLE users ADD COLUMN session_key VARCHAR(16)",
    4: "ALTER TABLE users ADD COLUMN role VARCHAR(10) NOT NULL DEFAULT 'user'",
}
COPY = "before_update"  # a schema of its own: the database's public API does not show it
KEEP_COPY = timedelta(days=7)


class DatabaseUpdate(Base):
    __tablename__ = "database_updates"

    number: Mapped[int] = mapped_column(Integer, primary_key=True, autoincrement=False)
    done_at: Mapped[datetime] = mapped_column(DateTime, nullable=False)


def create_and_update(engine: Engine) -> None:
    """Create missing tables, then bring existing ones up to date: all pending changes or none.

    On Postgres every table is first copied to the schema COPY, which holds only the newest copy and only for a week,
    because it also contains accounts that are deleted afterwards.
    shortcut: the copy needs as much space again as the tables, save it elsewhere once they fill half the database.
    """
    postgres = engine.dialect.name == "postgresql"
    now = datetime.now(timezone.utc).replace(tzinfo=None)
    with engine.begin() as conn:
        is_new = not inspect(conn).has_table("users")
        Base.metadata.create_all(bind=conn)
        done = dict(conn.execute(text("SELECT number, done_at FROM database_updates")).all())
        pending = [n for n in sorted(UPDATES) if n not in done]
        if postgres and (pending or max(done.values()) < now - KEEP_COPY):
            conn.execute(text(f"DROP SCHEMA IF EXISTS {COPY} CASCADE"))
        if postgres and pending and not is_new:
            conn.execute(text(f"CREATE SCHEMA {COPY}"))
            for table in inspect(conn).get_table_names(schema="public"):
                conn.execute(text(f'CREATE TABLE {COPY}."{table}" AS TABLE public."{table}"'))
        for number in pending:
            if not is_new:  # new tables already have everything
                conn.execute(text(UPDATES[number]))
            conn.execute(DatabaseUpdate.__table__.insert().values(number=number, done_at=now))
