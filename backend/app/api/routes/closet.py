import json
from typing import Annotated, Literal

from fastapi import APIRouter, Depends, Form, HTTPException, Path, Query
from sqlalchemy import tuple_
from sqlalchemy.orm import Session
from app.api.deps import get_current_user
from app.core.plans import plan_of
from app.db.session import get_db
from app.models.closet import ClosetRecord
from app.models.user import User

MAX_RECORDS = 3000
Kind = Literal["item", "outfit", "feedback"]
RecordId = Annotated[str, Path(pattern=r"^[A-Za-z0-9-]{1,64}$")]
router = APIRouter(prefix="/closet", tags=["closet"])


def pieces_saved(db: Session, user_id: int) -> int:
    return db.query(ClosetRecord).filter_by(user_id=user_id, kind="item").count()


@router.get("")
def list_records(
    limit: Annotated[int | None, Query(ge=1, le=500)] = None,
    after: Annotated[str | None, Query(pattern=r"^(item|outfit|feedback)/[A-Za-z0-9-]{1,64}$")] = None,
    user: User = Depends(get_current_user), db: Session = Depends(get_db),
):
    """One page of `limit` records, starting behind the record `after` ("kind/id"). Apps up to 1.6 send neither and get everything."""
    rows = db.query(ClosetRecord).filter(ClosetRecord.user_id == user.id).order_by(ClosetRecord.kind, ClosetRecord.id)
    if after:
        rows = rows.filter(tuple_(ClosetRecord.kind, ClosetRecord.id) > tuple_(*after.split("/")))
    if limit:
        rows = rows.limit(limit)
    return [{"kind": r.kind, "id": r.id, "data": r.data} for r in rows]


@router.put("/{kind}/{record_id}", status_code=204)
def save_record(
    kind: Kind, record_id: RecordId,
    data: str = Form(max_length=8000),
    user: User = Depends(get_current_user), db: Session = Depends(get_db),
):
    """Create or replace one record. A photo sent along by an older app is ignored: photos stay on the phone."""
    try:
        valid = isinstance(json.loads(data), dict)
    except ValueError:
        valid = False
    if not valid:
        raise HTTPException(status_code=422, detail="Record data must be a JSON object")

    record = db.get(ClosetRecord, (user.id, kind, record_id))
    if not record:
        if db.query(ClosetRecord).filter(ClosetRecord.user_id == user.id).count() >= MAX_RECORDS:
            raise HTTPException(status_code=409, detail="Your closet backup is full")
        most = plan_of(user).pieces if kind == "item" else None
        if most is not None and pieces_saved(db, user.id) >= most:
            raise HTTPException(status_code=409, detail=f"The free plan keeps {most} pieces.")
        record = ClosetRecord(user_id=user.id, kind=kind, id=record_id)
        db.add(record)
    record.data = data
    db.commit()


@router.delete("/{kind}/{record_id}", status_code=204)
def delete_record(kind: Kind, record_id: RecordId, user: User = Depends(get_current_user), db: Session = Depends(get_db)):
    db.query(ClosetRecord).filter_by(user_id=user.id, kind=kind, id=record_id).delete()
    db.commit()
