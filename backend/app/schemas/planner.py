from pydantic import BaseModel, Field
from app.schemas.outfit import MAX_ITEMS, WardrobeItemInput


class StyleNoteCreate(BaseModel):
    title: str = Field(max_length=120)
    body: str | None = Field(default=None, max_length=10000)
    tags: str | None = Field(default=None, max_length=300)   # comma-separated, e.g. "minimal,summer"


class StyleNoteUpdate(BaseModel):
    title: str | None = Field(default=None, max_length=120)
    body: str | None = Field(default=None, max_length=10000)
    tags: str | None = Field(default=None, max_length=300)


class StyleNoteResponse(BaseModel):
    id: int
    title: str
    body: str | None
    tags: str | None
    created_at: str
    updated_at: str
    model_config = {"from_attributes": True}


class PlannerEventCreate(BaseModel):
    title: str = Field(max_length=200)
    event_date: str = Field(max_length=10)   # YYYY-MM-DD
    event_time: str | None = Field(default=None, max_length=5)   # HH:MM
    occasion: str | None = Field(default=None, max_length=60)
    dress_code: str | None = Field(default=None, max_length=60)
    notes: str | None = Field(default=None, max_length=5000)
    planned_outfit_ids: str | None = Field(default=None, max_length=2000)
    is_trip: bool = False
    trip_end_date: str | None = Field(default=None, max_length=10)


class PlannerEventUpdate(BaseModel):
    title: str | None = Field(default=None, max_length=200)
    event_date: str | None = Field(default=None, max_length=10)
    event_time: str | None = Field(default=None, max_length=5)
    occasion: str | None = Field(default=None, max_length=60)
    dress_code: str | None = Field(default=None, max_length=60)
    notes: str | None = Field(default=None, max_length=5000)
    planned_outfit_ids: str | None = Field(default=None, max_length=2000)
    is_trip: bool | None = None
    trip_end_date: str | None = Field(default=None, max_length=10)


class PlannerEventResponse(BaseModel):
    id: int
    title: str
    event_date: str
    event_time: str | None
    occasion: str | None
    dress_code: str | None
    notes: str | None
    planned_outfit_ids: str | None
    is_trip: bool
    trip_end_date: str | None
    created_at: str
    updated_at: str
    model_config = {"from_attributes": True}


class OutfitForEventRequest(BaseModel):
    event_id: int
    wardrobe_items: list[WardrobeItemInput] = Field(max_length=MAX_ITEMS)


class OutfitForEventResponse(BaseModel):
    item_ids: list[str]
    reasoning: str | None
    avatar_description: str | None = None
