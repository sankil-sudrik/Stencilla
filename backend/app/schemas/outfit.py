from typing import Annotated

from pydantic import BaseModel, Field, StringConstraints

# Far above what the app sends; they only stop requests that are made to be expensive.
Short = Annotated[str, StringConstraints(max_length=300)]
Long = Annotated[str, StringConstraints(max_length=2000)]
MAX_ITEMS = 3000


class WardrobeItemInput(BaseModel):
    id: Short
    category: Short | None = None
    subcategory: Short | None = None
    color_primary: Short | None = None
    color_secondary: Short | None = None
    pattern: Short | None = None
    formality: Short | None = None
    season: Short | None = None
    material: Short | None = None
    fit: Short | None = None
    brand: Short | None = None
    size: Short | None = None
    condition: Short | None = None
    availability: Short | None = None
    laundry_state: Short | None = None
    repair_note: Long | None = None


class OutfitRequest(BaseModel):
    occasion: Short
    dress_code: Short | None = None
    wardrobe_items: list[WardrobeItemInput] = Field(max_length=MAX_ITEMS)
    anchor_item_id: Short | None = None
    notes: Long | None = None
    weather_temp: float | None = None
    weather_condition: Short | None = None
    calendar_event: Short | None = None
    preference_summary: Long | None = None


class ShoppingSuggestion(BaseModel):
    item: str
    reason: str


class OutfitFactor(BaseModel):
    label: str
    score: int
    explanation: str


class OutfitAlternative(BaseModel):
    item_ids: list[str]
    label: str
    reason: str


class OutfitSlot(BaseModel):
    slot: str
    item_id: str


class OutfitResponse(BaseModel):
    occasion: str
    slots: list[OutfitSlot] = []
    item_ids: list[str]
    reasoning: str | None
    shopping_suggestions: list[ShoppingSuggestion]
    avatar_description: str | None = None
    factors: list[OutfitFactor] = []
    alternatives: list[OutfitAlternative] = []


class PictureSlot(BaseModel):
    slot: str = Field(min_length=1, max_length=20)
    description: str = Field(min_length=1, max_length=1500)
    photo: int | None = Field(default=None, ge=0)


class ClothingTagResponse(BaseModel):
    category: str | None = None
    subcategory: str | None = None
    color_primary: str | None = None
    color_secondary: str | None = None
    color_primary_hex: str | None = None
    color_secondary_hex: str | None = None
    pattern: str | None = None
    formality: str | None = None
    season: str | None = None
    material: str | None = None
    fit: str | None = None
    needs_clarification: bool = False
    clarification_question: str | None = None
    ai_image_description: str | None = None


class FoundPiece(ClothingTagResponse):
    box: list[int] | None = None  # [left, top, right, bottom], 0-1000; None when the whole photo shows the piece


class FoundPieces(BaseModel):
    pieces: list[FoundPiece]


class OutfitVerificationResponse(BaseModel):
    fit_feedback: str
    color_feedback: str
    proportion_feedback: str
    overall_feedback: str
    cautions: list[str] = []


# Wardrobe analytics (computed server-side from client-sent tag data)
class WardrobeAnalyticsRequest(BaseModel):
    items: list[WardrobeItemInput] = Field(max_length=MAX_ITEMS)
    outfit_count: int = 0
    total_items: int = 0


class CategoryCount(BaseModel):
    category: str
    count: int


class ColorEntry(BaseModel):
    color: str
    count: int


class SmartCategory(BaseModel):
    label: str       # "Workwear", "Casual", "Party", "Ethnic", "Sport"
    count: int
    item_ids: list[str]


class WardrobeAnalyticsResponse(BaseModel):
    total_items: int
    outfit_count: int
    utilization_pct: int          # 0-100
    top_colors: list[ColorEntry]
    category_breakdown: list[CategoryCount]
    smart_categories: list[SmartCategory]
    ai_suggestion: str            # One AI-generated insight sentence
