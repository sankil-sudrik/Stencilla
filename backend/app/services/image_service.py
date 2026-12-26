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


def build_prompt(slots: list[Slot]) -> str:
    """FLUX.2 has no negative prompts and tends to draw what is named, so this only says what should be there."""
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
        f"The outfit consists of exactly {len(slots)} piece{'s' if len(slots) > 1 else ''}:\n" + "\n".join(lines) + "\n"
        "Reproduce every referenced piece exactly as in its reference image: same colour, pattern, print, fabric, cut, length "
        "and details. Take only the clothing from the reference images. Each piece is worn the usual way and clearly visible; "
        "the rest of the mannequin is bare light grey."
    )


def generate_picture(slots: list[Slot], photos: list[tuple[bytes, str]]) -> bytes:
    """Return the encoded picture."""
    if not (settings.CLOUDFLARE_ACCOUNT_ID and settings.CLOUDFLARE_API_TOKEN):
        raise ImagesNotConfigured("Cloudflare credentials are missing")

    # Every field goes in `files` because the model only accepts multipart, even without photos.
    # Anything up to one megapixel costs the same, so use most of it in a portrait shape.
    form: list = [("prompt", (None, build_prompt(slots))), ("width", (None, "768")), ("height", (None, "1024"))]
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
