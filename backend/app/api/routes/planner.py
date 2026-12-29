import datetime
from fastapi import APIRouter, Depends, HTTPException, Query
from sqlalchemy.orm import Session
from app.api.deps import get_current_user
from app.api.routes.outfits import build_slots, style_outfit, styling_failed
from app.db.session import get_db
from app.models.user import User
from app.models.planner import PlannerEvent
from app.schemas.planner import (
    PlannerEventCreate, PlannerEventResponse, PlannerEventUpdate,
    OutfitForEventRequest, OutfitForEventResponse,
)

router = APIRouter(prefix="/planner", tags=["planner"])
MAX_EVENTS = 1000


def _fmt(dt: datetime.datetime) -> str:
    return dt.isoformat() if dt else ""


def _to_response(e: PlannerEvent) -> PlannerEventResponse:
    return PlannerEventResponse(
        id=e.id, title=e.title, event_date=e.event_date, event_time=e.event_time,
        occasion=e.occasion, dress_code=e.dress_code, notes=e.notes,
        planned_outfit_ids=e.planned_outfit_ids, is_trip=e.is_trip,
        trip_end_date=e.trip_end_date, created_at=_fmt(e.created_at), updated_at=_fmt(e.updated_at),
    )


@router.get("/events", response_model=list[PlannerEventResponse])
def list_events(
    from_date: str | None = Query(default=None, description="YYYY-MM-DD"),
    to_date: str | None = Query(default=None, description="YYYY-MM-DD"),
    limit: int | None = Query(default=None, ge=1, le=500),
    after: int = 0,
    current_user: User = Depends(get_current_user),
    db: Session = Depends(get_db),
):
    """One page of `limit` events, starting behind the id `after`. Apps up to 1.8 send neither and get everything."""
    q = db.query(PlannerEvent).filter(PlannerEvent.user_id == current_user.id)
    if from_date:
        q = q.filter(PlannerEvent.event_date >= from_date)
    if to_date:
        q = q.filter(PlannerEvent.event_date <= to_date)
    if limit:
        events = q.filter(PlannerEvent.id > after).order_by(PlannerEvent.id).limit(limit)
    else:
        events = q.order_by(PlannerEvent.event_date.asc(), PlannerEvent.event_time.asc())
    return [_to_response(e) for e in events]


@router.post("/events", response_model=PlannerEventResponse, status_code=201)
def create_event(
    payload: PlannerEventCreate,
    current_user: User = Depends(get_current_user),
    db: Session = Depends(get_db),
):
    if db.query(PlannerEvent).filter(PlannerEvent.user_id == current_user.id).count() >= MAX_EVENTS:
        raise HTTPException(status_code=409, detail="Your planner is full. Delete some old events first.")
    event = PlannerEvent(
        user_id=current_user.id, title=payload.title, event_date=payload.event_date,
        event_time=payload.event_time, occasion=payload.occasion, dress_code=payload.dress_code,
        notes=payload.notes, planned_outfit_ids=payload.planned_outfit_ids,
        is_trip=payload.is_trip, trip_end_date=payload.trip_end_date,
    )
    db.add(event)
    db.commit()
    db.refresh(event)
    return _to_response(event)


@router.put("/events/{event_id}", response_model=PlannerEventResponse)
def update_event(
    event_id: int,
    payload: PlannerEventUpdate,
    current_user: User = Depends(get_current_user),
    db: Session = Depends(get_db),
):
    event = db.query(PlannerEvent).filter(
        PlannerEvent.id == event_id, PlannerEvent.user_id == current_user.id).first()
    if not event:
        raise HTTPException(status_code=404, detail="Event not found")
    for field, value in payload.model_dump(exclude_unset=True).items():
        setattr(event, field, value)
    event.updated_at = datetime.datetime.now(datetime.timezone.utc)
    db.commit()
    db.refresh(event)
    return _to_response(event)


@router.delete("/events/{event_id}", status_code=204)
def delete_event(
    event_id: int,
    current_user: User = Depends(get_current_user),
    db: Session = Depends(get_db),
):
    event = db.query(PlannerEvent).filter(
        PlannerEvent.id == event_id, PlannerEvent.user_id == current_user.id).first()
    if not event:
        raise HTTPException(status_code=404, detail="Event not found")
    db.delete(event)
    db.commit()


@router.post("/events/{event_id}/outfit", response_model=OutfitForEventResponse)
def outfit_for_event(
    event_id: int,
    payload: OutfitForEventRequest,
    current_user: User = Depends(get_current_user),
    db: Session = Depends(get_db),
):
    """AI outfit suggestion tailored to a specific planned event.
    The event's title, occasion, dress_code, and notes are all passed to the AI as context,
    so future outfit suggestions for events will automatically take schedule into account."""
    event = db.query(PlannerEvent).filter(
        PlannerEvent.id == event_id, PlannerEvent.user_id == current_user.id).first()
    if not event:
        raise HTTPException(status_code=404, detail="Event not found")

    user_id = current_user.id
    result = style_outfit(
        db, current_user, payload.wardrobe_items, occasion=event.occasion or event.title, dress_code=event.dress_code,
        notes=event.notes, calendar_event=event.title,
    )
    try:
        chosen = [s["item_id"] for s in build_slots(result.get("slots"), {i.id: i for i in payload.wardrobe_items}, None)]
    except (KeyError, TypeError, ValueError) as exc:  # the model returned JSON in the wrong shape
        raise styling_failed(db, user_id) from exc

    # Save chosen outfit IDs back to the event so the calendar strip can show them
    db.query(PlannerEvent).filter(PlannerEvent.id == event_id, PlannerEvent.user_id == user_id).update(
        {"planned_outfit_ids": ",".join(chosen), "updated_at": datetime.datetime.now(datetime.timezone.utc)})
    db.commit()

    return OutfitForEventResponse(
        item_ids=chosen,
        reasoning=result.get("reasoning"),
        avatar_description=result.get("avatar_description"),
    )
