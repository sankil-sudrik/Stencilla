import logging
from typing import Annotated

from fastapi import APIRouter, Depends, File, Form, HTTPException, Response, UploadFile
from fastapi.concurrency import run_in_threadpool
from pydantic import Field, TypeAdapter, ValidationError
from app.api.deps import get_current_user
from app.api.routes.verifier import ALLOWED, SIGS
from app.models.user import User
from app.schemas.outfit import OutfitRequest, OutfitResponse, PictureSlot, WardrobeItemInput
from app.schemas.user import ProfileUpdate
from app.services.groq_service import OUTFIT_SLOTS, AIServiceError, generate_outfit, twice
from app.services.image_service import MAX_REFERENCES, DailyLimitReached, ImagesNotConfigured, generate_picture

MAX_REFERENCE_BYTES = 1024 * 1024
_picture_slots = TypeAdapter(Annotated[list[PictureSlot], Field(min_length=1, max_length=len(OUTFIT_SLOTS))])

logger = logging.getLogger(__name__)
router = APIRouter(prefix="/outfits", tags=["outfits"])


def build_slots(raw: list | None, items: dict[str, WardrobeItemInput], anchor_id: str | None) -> list[dict]:
    """One closet item per slot, the anchor always kept, and a dress never combined with a top or bottom."""
    picks = [(s["slot"], s["item_id"]) for s in raw or []]
    if anchor_id:
        picks.insert(0, (next((slot for slot, i in picks if i == anchor_id), "accessory"), anchor_id))
    chosen: dict[str, str] = {}
    for slot, item_id in picks:
        if item_id not in items or item_id in chosen.values():
            continue
        category = (items[item_id].category or "").strip().lower()
        slot = category if category in OUTFIT_SLOTS else slot
        clash = {"dress": ("top", "bottom"), "top": ("dress",), "bottom": ("dress",)}.get(slot, ())
        if slot in OUTFIT_SLOTS and slot not in chosen and not any(c in chosen for c in clash):
            chosen[slot] = item_id
    return [{"slot": s, "item_id": chosen[s]} for s in OUTFIT_SLOTS if s in chosen]


def style_outfit(user: User, items: list[WardrobeItemInput], **context) -> dict:
    """The stylist's answer for this user, with the ids of [items] in it."""
    # The app no longer asks the last two, so an old answer nobody can see or change must not steer the outfit.
    profile = ProfileUpdate.model_validate(user, from_attributes=True).model_dump(
        exclude={"full_name", "preferred_silhouettes", "confidence_signals"}, exclude_none=True)
    wardrobe = [i.model_dump(exclude_none=True) for i in items]
    try:
        return twice("Outfit suggestion", lambda: generate_outfit(profile=profile, wardrobe_items=wardrobe, **context))
    except AIServiceError as exc:
        raise HTTPException(status_code=502, detail="Styling service unavailable") from exc


@router.post("/suggest", response_model=OutfitResponse)
def suggest_outfit(payload: OutfitRequest, current_user: User = Depends(get_current_user)):
    if not payload.wardrobe_items:
        raise HTTPException(status_code=400, detail="No wardrobe items provided. Add some clothing photos first.")
    if payload.anchor_item_id is not None and payload.anchor_item_id not in {i.id for i in payload.wardrobe_items}:
        raise HTTPException(status_code=404, detail="Anchor item not found in the provided wardrobe")

    result = style_outfit(
        current_user, payload.wardrobe_items,
        occasion=payload.occasion, dress_code=payload.dress_code, anchor_id=payload.anchor_item_id,
        notes=payload.notes, weather_temp=payload.weather_temp,
        weather_condition=payload.weather_condition, calendar_event=payload.calendar_event,
        preference_summary=payload.preference_summary,
    )

    try:
        closet = {i.id: i for i in payload.wardrobe_items}
        slots = build_slots(result.get("slots"), closet, payload.anchor_item_id)

        factors = []
        for factor in result.get("factors") or []:
            if isinstance(factor, dict) and factor.get("label") and factor.get("explanation"):
                try:
                    score = max(0, min(100, int(factor.get("score", 0))))
                except (TypeError, ValueError):
                    score = 0
                factors.append({"label": str(factor["label"])[:40], "score": score,
                                 "explanation": str(factor["explanation"])[:240]})

        alternatives = []
        for alt in result.get("alternatives") or []:
            if not isinstance(alt, dict):
                continue
            ids = [i for i in alt.get("item_ids") or [] if i in closet]
            if ids and alt.get("reason"):
                alternatives.append({"item_ids": ids, "label": str(alt.get("label", "Alternative"))[:50],
                                      "reason": str(alt["reason"])[:240]})

        return OutfitResponse(
            occasion=payload.occasion, slots=slots, item_ids=[s["item_id"] for s in slots], reasoning=result.get("reasoning"),
            shopping_suggestions=result.get("shopping_suggestions") or [],
            avatar_description=result.get("avatar_description"),
            factors=factors[:5], alternatives=alternatives[:3],
        )
    except (KeyError, TypeError, ValueError) as exc:  # the model returned JSON in the wrong shape
        raise HTTPException(status_code=502, detail="Styling service unavailable") from exc


@router.post("/image", response_class=Response, responses={200: {"content": {"image/jpeg": {}}}})
async def outfit_picture(
    slots: str = Form(max_length=10000),
    images: list[UploadFile] = File(default=[]),
    current_user: User = Depends(get_current_user),
):
    """One picture of the whole outfit, or of one piece on the mannequin when there is a single slot; then a second image may
    show its fabric close up. `slots` is a JSON list of {slot, description, photo}, where photo is the index of
    the image that shows it. Slots with the same photo stand side by side in it, in this order. App versions up to 4 send
    no photo: there images[i] shows slots[i]."""
    try:
        look = _picture_slots.validate_json(slots)
    except ValidationError as exc:
        raise HTTPException(status_code=422, detail="Invalid outfit slots") from exc
    if len(images) > (2 if len(look) == 1 else min(MAX_REFERENCES, len(look))):
        raise HTTPException(status_code=400, detail="Too many clothing photos")
    if all(s.photo is None for s in look):
        for n, (slot, _) in enumerate(zip(look, images)):
            slot.photo = n
    if any(s.photo is not None and s.photo >= len(images) for s in look):
        raise HTTPException(status_code=422, detail="Invalid outfit slots")

    photos = []
    for upload in images:
        content_type = (upload.content_type or "").lower()
        data = await upload.read(MAX_REFERENCE_BYTES + 1)
        if len(data) > MAX_REFERENCE_BYTES:
            raise HTTPException(status_code=413, detail="Clothing photo too large (max 1 MB)")
        if content_type not in ALLOWED or not data.startswith(SIGS[content_type]):
            raise HTTPException(status_code=415, detail="Only JPEG, PNG, and WebP images are supported")
        photos.append((data, content_type))

    try:
        picture = await run_in_threadpool(generate_picture, [(s.slot, s.description, s.photo) for s in look], photos)
    except ImagesNotConfigured as exc:
        raise HTTPException(status_code=503, detail="Outfit pictures are not set up on the server yet.") from exc
    except DailyLimitReached as exc:
        raise HTTPException(status_code=429, detail="Today's free outfit pictures are used up. Try again tomorrow.") from exc
    except AIServiceError as exc:
        raise HTTPException(status_code=502, detail="The picture could not be made. Please try again.") from exc
    media_type = next((t for t, sigs in SIGS.items() if picture.startswith(sigs)), None)
    if not media_type:
        raise HTTPException(status_code=502, detail="The picture could not be made. Please try again.")
    return Response(content=picture, media_type=media_type)
