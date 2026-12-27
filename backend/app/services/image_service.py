"""Outfit pictures from FLUX.2 on Cloudflare Workers AI."""
import base64
import logging
from collections import Counter

import httpx

from app.core.config import settings
from app.services.groq_service import AIServiceError

logger = logging.getLogger(__name__)
MAX_REFERENCES = 4  # model limit; each photo must also be smaller than 512x512


class ImagesNotConfigured(AIServiceError):
    pass


class DailyLimitReached(AIServiceError):
    pass


Slot = tuple[str, str, int | None]  # name, description, index of the photo that shows it
_ORDINALS = ("first", "second", "third", "fourth")


# What the picture of a single piece shows of the mannequin
_FRAMES = {
    "top": "from the neck to the thighs, arms relaxed at the sides",
    "outerwear": "from the neck to the knees, arms relaxed at the sides",
    "bottom": "from the waist to the feet",
    "dress": "whole body from head to feet",
    "shoes": "only the lower legs and feet, turned slightly to the side",
    "bag": "from the shoulders to the knees, the bag carried the usual way",
    "watch": "close view of one wrist and hand",
    "belt": "close view from the waist to the thighs",
    "eyewear": "close view of the head",
    "headwear": "close view of the head and shoulders",
    "scarf": "head and upper body",
}


# The prompts end with the clothes: the model may read only the first 512 tokens (about 2,000 characters).
def _piece_prompt(slot: str, description: str, photos: int) -> str:
    frame = _FRAMES.get(slot, "close view of the part of the body where it is worn")
    source = "in the reference image" if photos == 1 else (
        "in the first reference image; the second reference image is a close-up of its fabric")
    copy = (f"Reproduce it exactly as {source}: same colour, pattern, print and its place, fabric texture, cut, length and "
            "details. Take only this piece from the reference images.") if photos else ""
    return (
        f"Studio catalogue photo of a plain, faceless, light grey mannequin wearing exactly one piece, front view, {frame}, "
        "soft even daylight, plain warm off-white background. The whole piece is in the frame, sharp and well lit, and fills "
        "most of it; the rest of the mannequin is bare light grey.\n"
        f"{copy}\n"
        f"The piece ({slot}): {description}"
    )


def build_prompt(slots: list[Slot], photos: int = 0) -> str:
    """FLUX.2 has no negative prompts and tends to draw what is named, so this only says what should be there."""
    if len(slots) == 1:
        return _piece_prompt(slots[0][0], slots[0][1], photos)
    shared = Counter(photo for _, _, photo in slots)
    seen: Counter = Counter()
    lines = []
    for slot, description, photo in slots:
        source = ""
        if photo is not None:
            seen[photo] += 1
            place = f", piece {seen[photo]} of {shared[photo]} from left to right" if shared[photo] > 1 else ""
            source = f" (the one in the {_ORDINALS[photo]} reference image{place})"
        lines.append(f"- {slot}{source}: {description}")
    return (
        "Full-length studio fashion photo of a plain, faceless, light grey mannequin wearing one complete outfit, "
        "front view, whole body from head to feet in frame, soft even daylight, plain warm off-white background.\n"
        "Reproduce every referenced piece exactly as in its reference image: same colour, pattern, print, fabric, cut, length "
        "and details. Take only the clothing from the reference images. Each piece is worn the usual way and clearly visible; "
        "the rest of the mannequin is bare light grey.\n"
        f"The outfit consists of exactly {len(slots)} pieces:\n" + "\n".join(lines)
    )


def generate_picture(slots: list[Slot], photos: list[tuple[bytes, str]]) -> bytes:
    """Return the encoded picture."""
    if not (settings.CLOUDFLARE_ACCOUNT_ID and settings.CLOUDFLARE_API_TOKEN):
        raise ImagesNotConfigured("Cloudflare credentials are missing")

    # Every field goes in `files` because the model only accepts multipart, even without photos.
    # Anything up to one megapixel costs the same, so use most of it in a portrait shape.
    form: list = [("prompt", (None, build_prompt(slots, len(photos)))), ("width", (None, "768")), ("height", (None, "1024"))]
    form += [(f"input_image_{n}", (f"{n}", data, content_type)) for n, (data, content_type) in enumerate(photos)]
    url = f"https://api.cloudflare.com/client/v4/accounts/{settings.CLOUDFLARE_ACCOUNT_ID}/ai/run/{settings.CLOUDFLARE_IMAGE_MODEL}"
    try:
        resp = httpx.post(url, headers={"Authorization": f"Bearer {settings.CLOUDFLARE_API_TOKEN}"}, files=form, timeout=80)
        if resp.is_error:
            logger.warning("Cloudflare refused the picture: %s %s", resp.status_code, resp.text[:300])
        if resp.status_code == 429 and "daily" in resp.text.lower():
            raise DailyLimitReached(resp.text[:200])
        resp.raise_for_status()
        body = resp.json()
        return base64.b64decode((body.get("result") or body)["image"])
    except AIServiceError:
        raise
    except Exception as exc:
        logger.warning("Outfit picture failed: %s", type(exc).__name__)
        raise AIServiceError(str(exc)) from exc
