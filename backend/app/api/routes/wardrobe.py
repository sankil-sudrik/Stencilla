import json
from fastapi import APIRouter, Depends, File, Form, HTTPException, Query, UploadFile
from fastapi.concurrency import run_in_threadpool
from sqlalchemy.orm import Session
from app.api.deps import get_current_user
from app.api.routes.verifier import SIGS
from app.core.config import settings
from app.db.session import get_db
from app.models.user import User
from app.schemas.outfit import (
    ClothingTagResponse, FoundPieces, WardrobeAnalyticsRequest, WardrobeAnalyticsResponse,
)
from app.services import cache
from app.services.groq_service import (
    AIServiceError, find_pieces, generate_ai_wardrobe_suggestion, service_was_down, twice,
)
from app.services.wardrobe_analytics import compute_analytics, search_items, filter_items
from app.services.usage import give_back, take_scan, take_tip

MAX_IMAGE_BYTES = 10 * 1024 * 1024
router = APIRouter(prefix="/wardrobe", tags=["wardrobe"])


@router.post("/pieces", response_model=FoundPieces)
async def tag_pieces(
    image: UploadFile = File(...),
    correction: str | None = Form(None, max_length=600),
    current_user: User = Depends(get_current_user), db: Session = Depends(get_db),
):
    """The tags of every piece in the photo and where it is. The photo is not stored; the tags are kept for a week, without
    whose they are, for when the same photo comes again."""
    image_bytes = await image.read(MAX_IMAGE_BYTES + 1)
    if len(image_bytes) > MAX_IMAGE_BYTES:
        raise HTTPException(status_code=413, detail="Image too large (max 10 MB)")
    if not image_bytes:
        raise HTTPException(status_code=400, detail="Empty image")
    # Read from the photo itself: app versions up to 4 call every photo a JPEG.
    content_type = next((t for t, sigs in SIGS.items() if image_bytes.startswith(sigs)), None)
    if not content_type:
        raise HTTPException(status_code=415, detail="Only JPEG, PNG, and WebP images are supported")
    # Whoever corrects a reading wants a new one.
    name = None if correction else cache.key("photo", settings.GROQ_VISION_MODEL, image_bytes)
    if name and (kept := await run_in_threadpool(cache.find, name)):
        return FoundPieces(**kept)
    user_id = current_user.id
    await run_in_threadpool(take_scan, db, current_user)
    try:
        found = await run_in_threadpool(twice, "Clothing recognition", lambda: FoundPieces(
            pieces=find_pieces(image_bytes, content_type=content_type, correction=correction)))
    except AIServiceError as exc:
        if service_was_down(exc):
            await run_in_threadpool(give_back, db, user_id, "scan")
        raise HTTPException(status_code=502, detail="Tagging service unavailable") from exc
    if name and all(piece.ai_image_description for piece in found.pieces):  # an incomplete reading is worth another try
        await run_in_threadpool(cache.keep, name, found.model_dump(), 7 * cache.DAY)
    return found


@router.post("/tag", response_model=ClothingTagResponse)
async def tag_item(found: FoundPieces = Depends(tag_pieces)):
    """Only the main piece, for app versions up to 6."""
    return found.pieces[0]


@router.post("/analytics", response_model=WardrobeAnalyticsResponse)
def wardrobe_analytics(
    payload: WardrobeAnalyticsRequest,
    current_user: User = Depends(get_current_user), db: Session = Depends(get_db),
):
    """Compute wardrobe overview, smart categories, and top colors from client-sent tag data.
    Also returns an AI suggestion sentence. Nothing sent here is stored; the sentence is kept for a day,
    without whose it is, for when the same closet comes again."""
    result = compute_analytics(payload)
    user_id, goal, colors = current_user.id, current_user.style_goal, current_user.preferred_colors
    items = [i.model_dump() for i in payload.items]
    name = cache.key("tip", settings.GROQ_TEXT_MODEL, json.dumps([items, goal, colors], default=str))
    if kept := cache.find(name):
        result.ai_suggestion = kept
    elif take_tip(db, current_user):
        result.ai_suggestion = generate_ai_wardrobe_suggestion(items, goal, colors)
        if result.ai_suggestion:
            cache.keep(name, result.ai_suggestion, cache.DAY)
        else:
            give_back(db, user_id, "tip")
    return result


@router.post("/search")
def wardrobe_search(
    payload: WardrobeAnalyticsRequest,
    query: str = Query(default="", max_length=100),
    current_user: User = Depends(get_current_user),
):
    """Text search over wardrobe tags. Client sends full local wardrobe, server returns matching IDs."""
    matched = search_items(payload.items, query)
    return {"item_ids": [i.id for i in matched], "count": len(matched)}


@router.post("/filter")
def wardrobe_filter(
    payload: WardrobeAnalyticsRequest,
    category: str | None = Query(default=None),
    formality: str | None = Query(default=None),
    season: str | None = Query(default=None),
    color: str | None = Query(default=None),
    current_user: User = Depends(get_current_user),
):
    """Filter wardrobe by category (tops/bottoms/dresses/outers/shoes/bags/accessories),
    formality, season, or color. Returns matching item IDs."""
    matched = filter_items(payload.items, category=category, formality=formality, season=season, color=color)
    return {"item_ids": [i.id for i in matched], "count": len(matched), "filter_applied": {
        "category": category, "formality": formality, "season": season, "color": color,
    }}
