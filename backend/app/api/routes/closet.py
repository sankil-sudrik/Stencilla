import json
from typing import Annotated, Literal

from fastapi import APIRouter, Depends, File, Form, HTTPException, Path, Response, UploadFile
from sqlalchemy.orm import Session
from app.api.deps import get_current_user
from app.api.routes.verifier import SIGS
from app.db.session import get_db
from app.models.closet import ClosetRecord
from app.models.user import User

MAX_PHOTO_BYTES = 2 * 1024 * 1024
MAX_RECORDS = 5000
Kind = Literal["item", "outfit", "feedback"]
RecordId = Annotated[str, Path(pattern=r"^[A-Za-z0-9-]{1,64}$")]
router = APIRouter(prefix="/closet", tags=["closet"])


def _photo_type(photo: bytes) -> str | None:
    return next((t for t, sigs in SIGS.items() if photo.startswith(sigs)), None)


@router.get("")
def list_records(user: User = Depends(get_current_user), db: Session = Depends(get_db)):
    rows = db.query(ClosetRecord.kind, ClosetRecord.id, ClosetRecord.data, ClosetRecord.photo.isnot(None)).filter(
        ClosetRecord.user_id == user.id)
    return [{"kind": kind, "id": id_, "data": data, "has_photo": has_photo} for kind, id_, data, has_photo in rows]


@router.put("/{kind}/{record_id}", status_code=204)
def save_record(
    kind: Kind, record_id: RecordId,
    data: str = Form(max_length=20000),
    photo: UploadFile | None = File(default=None),
    user: User = Depends(get_current_user), db: Session = Depends(get_db),
):
    """Create or replace one record. Without `photo` the stored photo stays."""
    try:
        valid = isinstance(json.loads(data), dict)
    except ValueError:
        valid = False
    if not valid:
        raise HTTPException(status_code=422, detail="Record data must be a JSON object")
    content = photo.file.read(MAX_PHOTO_BYTES + 1) if photo else None
    if content is not None:
        if len(content) > MAX_PHOTO_BYTES:
            raise HTTPException(status_code=413, detail="Photo too large (max 2 MB)")
        if not _photo_type(content):
            raise HTTPException(status_code=415, detail="Only JPEG, PNG, and WebP images are supported")

    record = db.get(ClosetRecord, (user.id, kind, record_id))
    if not record:
        if db.query(ClosetRecord).filter(ClosetRecord.user_id == user.id).count() >= MAX_RECORDS:
            raise HTTPException(status_code=409, detail="Your closet backup is full")
        record = ClosetRecord(user_id=user.id, kind=kind, id=record_id)
        db.add(record)
    record.data = data
    if content is not None:
        record.photo = content
    db.commit()


@router.get("/{kind}/{record_id}/photo", response_class=Response)
def get_photo(kind: Kind, record_id: RecordId, user: User = Depends(get_current_user), db: Session = Depends(get_db)):
    record = db.get(ClosetRecord, (user.id, kind, record_id))
    if not record or not record.photo:
        raise HTTPException(status_code=404, detail="Photo not found")
    return Response(content=record.photo, media_type=_photo_type(record.photo))


@router.delete("/{kind}/{record_id}", status_code=204)
def delete_record(kind: Kind, record_id: RecordId, user: User = Depends(get_current_user), db: Session = Depends(get_db)):
    db.query(ClosetRecord).filter_by(user_id=user.id, kind=kind, id=record_id).delete()
    db.commit()
