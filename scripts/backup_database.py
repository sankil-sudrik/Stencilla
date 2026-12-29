"""Saves every table of the server's database to one file, or puts such a file back into an empty database.

The database address is read from DATABASE_URL, so it never shows up in a command line. backup.ps1 sets it.
    python backup_database.py save <folder>
    python backup_database.py restore <file>     (start the server once on the new database first: it creates the tables)
    python backup_database.py check <file>       (does the database hold exactly what the file holds?)
"""
import gzip
import json
import os
import sys
from datetime import datetime
from pathlib import Path

import psycopg2
from psycopg2 import sql

KEEP = 12


def tables_of(conn) -> dict:
    conn.set_session(isolation_level="REPEATABLE READ", readonly=True)  # all tables as they were at the same moment
    with conn, conn.cursor() as cur:
        cur.execute("SELECT tablename FROM pg_tables WHERE schemaname = 'public' AND tablename <> 'database_updates' ORDER BY tablename")
        tables = {}
        for (name,) in cur.fetchall():
            cur.execute(sql.SQL("SELECT row_to_json(t)::text FROM public.{} t").format(sql.Identifier(name)))
            tables[name] = [json.loads(row) for (row,) in cur.fetchall()]
    return tables


def save(conn, folder: Path) -> Path:
    tables = tables_of(conn)
    if not tables:
        raise SystemExit("The database has no tables: nothing was saved.")

    folder.mkdir(parents=True, exist_ok=True)
    file = folder / f"stencilla-{datetime.now():%Y-%m-%d-%H%M%S}.json.gz"
    partial = file.with_suffix(".part")
    with gzip.open(partial, "wt", encoding="utf-8") as f:
        json.dump(tables, f, ensure_ascii=False)
    if read(partial) != tables:
        raise SystemExit("The saved file is not complete. Please try again.")
    partial.rename(file)
    for old in sorted(folder.glob("stencilla-*.json.gz"))[:-KEEP]:
        old.unlink()
    print(f"Saved {file}: " + ", ".join(f"{name} {len(rows)}" for name, rows in tables.items()))
    return file


def read(file: Path) -> dict:
    with gzip.open(file, "rt", encoding="utf-8") as f:
        return json.load(f)


def restore(conn, file: Path) -> None:
    with conn, conn.cursor() as cur:  # everything or nothing
        for name, rows in read(file).items():
            table = sql.SQL("public.{}").format(sql.Identifier(name))
            cur.execute(sql.SQL("SELECT EXISTS (SELECT 1 FROM {})").format(table))
            if cur.fetchone()[0]:
                raise SystemExit(f"Table {name} is not empty: nothing was changed. Restore into a new database.")
            if not rows:
                continue
            for column in rows[0]:  # an older database can have columns that a new one no longer gets
                cur.execute(sql.SQL("ALTER TABLE {} ADD COLUMN IF NOT EXISTS {} TEXT").format(table, sql.Identifier(column)))
            columns = sql.SQL(", ").join(map(sql.Identifier, rows[0]))
            cur.execute(sql.SQL("INSERT INTO {t} ({c}) SELECT {c} FROM json_populate_recordset(NULL::{t}, %s)").format(t=table, c=columns),
                        [json.dumps(rows)])
            if "id" in rows[0]:  # new rows must not get a number that is taken
                cur.execute("SELECT pg_get_serial_sequence(%s, 'id')", [f'public."{name}"'])
                sequence = cur.fetchone()[0]
                if sequence:
                    cur.execute(sql.SQL("SELECT setval(%s, (SELECT max(id) FROM {}))").format(table), [sequence])
            print(f"{name}: {len(rows)}")


def check(conn, file: Path) -> None:
    now = tables_of(conn)
    for name, rows in read(file).items():
        columns = rows[0] if rows else ()  # a newer server may have added more
        same = [json.dumps({c: row.get(c) for c in columns}, sort_keys=True) for row in now.get(name, [])]
        if sorted(same) != sorted(json.dumps(row, sort_keys=True) for row in rows):
            raise SystemExit(f"Table {name} is not the same as in the file.")
    print("The database holds exactly what the file holds.")


if __name__ == "__main__":
    actions = {"save": save, "restore": restore, "check": check}
    if len(sys.argv) != 3 or sys.argv[1] not in actions:
        raise SystemExit(__doc__)
    connection = psycopg2.connect(os.environ["DATABASE_URL"], connect_timeout=30)
    try:
        actions[sys.argv[1]](connection, Path(sys.argv[2]))
    finally:
        connection.close()
