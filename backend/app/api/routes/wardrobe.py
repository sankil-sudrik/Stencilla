from fastapi import APIRouter, Depends, File, Form, HTTPException, Query, UploadFile
from fastapi.concurrency import run_in_threadpool
from app.api.deps import get_current_user
from app.api.routes.verifier import SIGS
from app.models.user import User
from app.schemas.outfit import (
    ClothingTagResponse, FoundPieces, WardrobeAnalyticsRequest, WardrobeAnalyticsResponse, AiSuggestionRequest,
)
from app.services.groq_service import AIServiceError, find_pieces, generate_ai_wardrobe_suggestion, twice
from app.services.wardrobe_analytics import compute_analytics, search_items, filter_items

MAX_IMAGE_BYTES = 10 * 1024 * 1024
router = APIRouter(prefix="/wardrobe", tags=["wardrobe"])


@router.post("/pieces", response_model=FoundPieces)
async def tag_pieces(
    image: UploadFile = File(...),
    correction: str | None = Form(None, max_length=600),
    current_user: User = Depends(get_current_user),
):
    """The tags of every piece in the photo and where it is. The photo is not stored."""
    image_bytes = await image.read(MAX_IMAGE_BYTES + 1)
    if len(image_bytes) > MAX_IMAGE_BYTES:
        raise HTTPException(status_code=413, detail="Image too large (max 10 MB)")
    if not image_bytes:
        raise HTTPException(status_code=400, detail="Empty image")
    # Read from the photo itself: app versions up to 4 call every photo a JPEG.
    content_type = next((t for t, sigs in SIGS.items() if image_bytes.startswith(sigs)), None)
    if not content_type:
        raise HTTPException(status_code=415, detail="Only JPEG, PNG, and WebP images are supported")
    try:
        return await run_in_threadpool(twice, "Clothing recognition", lambda: FoundPieces(
            pieces=find_pieces(image_bytes, content_type=content_type, correction=correction)))
    except AIServiceError as exc:
        raise HTTPException(status_code=502, detail="Tagging service unavailable") from exc


@router.post("/tag", response_model=ClothingTagResponse)
async def tag_item(found: FoundPieces = Depends(tag_pieces)):
    """Only the main piece, for app versions up to 6."""
    return found.pieces[0]


@router.post("/analytics", response_model=WardrobeAnalyticsResponse)
def wardrobe_analytics(
    payload: WardrobeAnalyticsRequest,
    current_user: User = Depends(get_current_user),
):
    """Compute wardrobe overview, smart categories, and top colors from client-sent tag data.
    Also returns an AI suggestion sentence. Nothing sent here is stored."""
    result = compute_analytics(payload)
    # AI suggestion
    suggestion = generate_ai_wardrobe_suggestion(
        items=[i.model_dump() for i in payload.items],
        style_goal=current_user.style_goal,
        preferred_colors=current_user.preferred_colors,
    )
    result.ai_suggestion = suggestion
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


@router.post("/ai-suggestion")
def ai_wardrobe_suggestion(
    payload: AiSuggestionRequest,
    current_user: User = Depends(get_current_user),
):
    """Get a single AI-generated wardrobe improvement tip."""
    suggestion = generate_ai_wardrobe_suggestion(
        items=[i.model_dump() for i in payload.items],
        style_goal=payload.style_goal or current_user.style_goal,
        preferred_colors=payload.preferred_colors or current_user.preferred_colors,
    )
    return {"suggestion": suggestion}
