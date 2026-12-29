import asyncio
import logging
import secrets
from contextlib import asynccontextmanager
from typing import Annotated

from fastapi import APIRouter, Depends, File, Form, HTTPException, Response, UploadFile
from fastapi.concurrency import run_in_threadpool
from pydantic import Field, TypeAdapter, ValidationError
from sqlalchemy.orm import Session
from app.api.deps import get_current_user
from app.api.routes.verifier import ALLOWED, SIGS
from app.db.session import get_db
from app.models.user import User
from app.schemas.outfit import OutfitRequest, OutfitResponse, PictureSlot, WardrobeItemInput
from app.schemas.user import ProfileUpdate
from app.services import cache
from app.services.groq_service import OUTFIT_SLOTS, AIServiceError, generate_outfit, twice
from app.services.image_service import DailyLimitReached, ImagesNotConfigured, body_of, generate_picture
from app.services.usage import give_back, take_picture, take_suggestion

MAX_REFERENCE_BYTES = 1024 * 1024
_picture_slots = TypeAdapter(Annotated[list[PictureSlot], Field(min_length=1, max_length=len(OUTFIT_SLOTS))])

# People whose picture is being made or waiting right now: one at a time each, and PICTURES_AT_ONCE for everybody.
# With the time limit of the picture service the wait must fit in the 90 seconds after which the app gives up.
# One at a time each holds for all copies of the server (cache.claim), the places are for each copy by itself.
_drawing: set[int] = set()
PICTURES_AT_ONCE = 3
_places = asyncio.Semaphore(PICTURES_AT_ONCE)  # first come, first served
MAX_WAIT = 25
TURN = 120  # seconds until a turn nobody gave back ends by itself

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


def style_outfit(db: Session, user: User, items: list[WardrobeItemInput], **context) -> dict:
    """The stylist's answer for this user, with the ids of [items] in it. Ends the use of [db]: objects read before are detached."""
    # The app no longer asks the last two, so an old answer nobody can see or change must not steer the outfit.
    profile = ProfileUpdate.model_validate(user, from_attributes=True).model_dump(
        exclude={"full_name", "preferred_silhouettes", "confidence_signals"}, exclude_none=True)
    wardrobe = [i.model_dump(exclude_none=True) for i in items]
    user_id = user.id
    take_suggestion(db, user)
    try:
        return twice("Outfit suggestion", lambda: generate_outfit(profile=profile, wardrobe_items=wardrobe, **context))
    except AIServiceError as exc:
        raise styling_failed(db, user_id) from exc


def styling_failed(db: Session, user_id: int) -> HTTPException:
    """No outfit came out of it, so it does not count."""
    give_back(db, user_id, "outfit")
    return HTTPException(status_code=502, detail="Styling service unavailable")


@router.post("/suggest", response_model=OutfitResponse)
def suggest_outfit(payload: OutfitRequest, current_user: User = Depends(get_current_user), db: Session = Depends(get_db)):
    if not payload.wardrobe_items:
        raise HTTPException(status_code=400, detail="No wardrobe items provided. Add some pieces to your closet first.")
    if payload.anchor_item_id is not None and payload.anchor_item_id not in {i.id for i in payload.wardrobe_items}:
        raise HTTPException(status_code=404, detail="Anchor item not found in the provided wardrobe")

    user_id = current_user.id
    result = style_outfit(
        db, current_user, payload.wardrobe_items,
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
        raise styling_failed(db, user_id) from exc


def _busy(why: str) -> HTTPException:  # 409: the app tries again in a minute
    return HTTPException(status_code=409, detail=f"{why} Please try again in a minute.")


@asynccontextmanager
async def _turn(user_id: int):
    """Wait for this person's earlier picture, then for a free place, together at most MAX_WAIT seconds."""
    give_up = asyncio.get_running_loop().time() + MAX_WAIT
    try:
        async with asyncio.timeout_at(give_up):
            while user_id in _drawing:
                await asyncio.sleep(1)
    except TimeoutError as exc:
        raise _busy("Another picture of yours is still being made.") from exc
    _drawing.add(user_id)
    turn, mark = f"drawing:{user_id}", secrets.token_hex(8)  # for the other copies of the server
    try:
        # not under timeout_at: a claim cut off halfway would still arrive after its release
        while not await run_in_threadpool(cache.claim, turn, mark, TURN):
            if asyncio.get_running_loop().time() >= give_up:
                raise _busy("Another picture of yours is still being made.")
            await asyncio.sleep(1)
        try:
            async with asyncio.timeout_at(give_up):
                await _places.acquire()
        except TimeoutError as exc:
            raise _busy("Many pictures are being made right now.") from exc
        try:
            yield
        finally:
            _places.release()
    finally:
        _drawing.discard(user_id)
        await run_in_threadpool(cache.release, turn, mark)


@router.post("/image", response_class=Response, responses={200: {"content": {"image/jpeg": {}}}})
async def outfit_picture(
    slots: str = Form(max_length=10000),
    images: list[UploadFile] = File(default=[]),
    current_user: User = Depends(get_current_user), db: Session = Depends(get_db),
):
    """One picture of the whole outfit, or of one piece on the mannequin when there is a single slot; then a second image may
    show its fabric close up. `slots` is a JSON list of {slot, description, photo}, where photo is the index of
    the image that shows it. Slots with the same photo stand side by side in it, in this order. App versions up to 4 send
    no photo: there images[i] shows slots[i]. Up to 1.8.0 they also send a `figure`, which no longer changes anything."""
    try:
        look = _picture_slots.validate_json(slots)
    except ValidationError as exc:
        raise HTTPException(status_code=422, detail="Invalid outfit slots") from exc
    if len(images) > (2 if len(look) == 1 else min(4, len(look))):
        raise HTTPException(status_code=400, detail="Too many photos")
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
            raise HTTPException(status_code=413, detail="Photo too large (max 1 MB)")
        if content_type not in ALLOWED or not data.startswith(SIGS[content_type]):
            raise HTTPException(status_code=415, detail="Only JPEG, PNG, and WebP images are supported")
        photos.append((data, content_type))

    user_id, body = current_user.id, body_of(current_user)
    await run_in_threadpool(db.close)  # no connection is held while waiting
    try:
        async with _turn(user_id):
            await run_in_threadpool(take_picture, db, current_user)
            try:
                picture = await run_in_threadpool(generate_picture, [(s.slot, s.description, s.photo) for s in look], photos, body)
            except AIServiceError:
                await run_in_threadpool(give_back, db, user_id, "picture")
                raise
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
