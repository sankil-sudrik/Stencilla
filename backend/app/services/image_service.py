"""Outfit pictures from FLUX.2 on Cloudflare Workers AI."""
import base64
import logging
from collections import Counter
from pathlib import Path

import httpx

from app.core.breaker import Breaker
from app.core.config import settings
from app.services.groq_service import AIServiceError

logger = logging.getLogger(__name__)
_pictures = Breaker("ai pictures", was_down=lambda exc: isinstance(exc, httpx.TransportError) or (
    isinstance(exc, httpx.HTTPStatusError) and (exc.response.status_code == 429 or exc.response.is_server_error)))
MAX_PHOTOS = 3  # the model takes 4 references, each smaller than 512x512, and the studio picture is the first

class ImagesNotConfigured(AIServiceError):
    pass


class DailyLimitReached(AIServiceError):
    pass


Slot = tuple[str, str, int | None]  # name, description, index of the photo that shows it
_ORDINALS = ("second", "third", "fourth")  # the first reference is the studio picture

# Every picture starts from the same studio picture, so mannequin, pose, camera, light and background never change.
_STUDIO = Path(__file__).parent.parent / "assets"
_VIEWS = {"top": "upper", "outerwear": "upper", "bottom": "lower"}  # anything else shows the full figure

# Who wears the clothes. The models are invented people.
# shortcut: a face described in words varies a little, add a studio picture of each model when that is not enough
_MODEL = ("Replace the mannequin by a real human model in exactly the same pose, size and place: {}. Where the clothes leave "
          "the body bare, the model wears a plain, fitted light grey T-shirt, leggings and socks.")
FIGURES = {
    "mannequin": "The mannequin stays the same smooth, faceless, light grey mannequin without hair, skin or facial features.",
    "male": _MODEL.format("always the same man, 30 years old, athletic build, warm light brown skin, oval face, straight nose, dark brown "
                          "eyes, short neat black hair parted on the left, clean-shaven, calm closed-mouth expression, eyes on the camera"),
    "female": _MODEL.format("always the same woman, 30 years old, slim build, warm light brown skin, oval face, straight nose, dark brown "
                            "eyes, black hair in a low bun with a middle part, no jewellery, calm closed-mouth expression, eyes on the camera"),
}


def _view(slots: list[Slot]) -> str:
    return _VIEWS.get(slots[0][0], "full") if len(slots) == 1 else "full"


def build_prompt(slots: list[Slot], photos: int = 0, figure: str = "mannequin") -> str:
    """FLUX.2 has no negative prompts and tends to draw what is named, so this only says what should be there.
    The clothes come last: the model may read only the first 512 tokens (about 2,000 characters)."""
    studio = (
        f"Edit the first reference image: dress its mannequin in {'one piece' if len(slots) == 1 else 'one complete outfit'}. "
        "Keep everything else of the first image exactly as it is: the straight front view, camera angle, distance and crop, "
        "the pose with arms at the sides, the body size and place, the soft studio light and the plain warm off-white background. "
        f"{FIGURES[figure]}\n"
    )
    if len(slots) == 1:
        slot, description, _ = slots[0]
        source = "the second reference image" + ("; the third reference image is a close-up of its fabric" if photos > 1 else "")
        copy = (f"Reproduce the piece exactly as in {source}: same colour, pattern, print and its place, fabric texture, cut, length "
                "and details. Take only this piece from there. "
                "Where the description below differs from the photo, follow the description: the owner corrected it. ") if photos else ""
        return f"{studio}{copy}It is worn the usual way, whole and sharp.\nThe piece ({slot}): {description}"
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
        f"{studio}Reproduce every referenced piece exactly as in its reference image: same colour, pattern, print, fabric, cut, "
        "length and details. Take only the clothing from there. "
        "Where a description differs from the photo, follow the description. Each piece is worn the usual way and clearly visible.\n"
        f"The outfit consists of exactly {len(slots)} pieces:\n" + "\n".join(lines)
    )


def generate_picture(slots: list[Slot], photos: list[tuple[bytes, str]], figure: str = "mannequin") -> bytes:
    """Return the encoded picture."""
    if not (settings.CLOUDFLARE_ACCOUNT_ID and settings.CLOUDFLARE_API_TOKEN):
        raise ImagesNotConfigured("Cloudflare credentials are missing")

    # App versions up to 7 send up to four photos: the piece in the last one is then drawn from its description.
    slots = [(slot, text, photo if photo is not None and photo < MAX_PHOTOS else None) for slot, text, photo in slots]
    photos = photos[:MAX_PHOTOS]
    references = [((_STUDIO / f"{_view(slots)}.jpg").read_bytes(), "image/jpeg"), *photos]

    # Every field goes in `files` because the model only accepts multipart, even without photos.
    # Anything up to one megapixel costs the same, so use most of it in a portrait shape.
    form: list = [("prompt", (None, build_prompt(slots, len(photos), figure))), ("width", (None, "768")), ("height", (None, "1024"))]
    form += [(f"input_image_{n}", (f"{n}", data, content_type)) for n, (data, content_type) in enumerate(references)]
    url = f"https://api.cloudflare.com/client/v4/accounts/{settings.CLOUDFLARE_ACCOUNT_ID}/ai/run/{settings.CLOUDFLARE_IMAGE_MODEL}"

    def ask() -> dict:
        resp = httpx.post(url, headers={"Authorization": f"Bearer {settings.CLOUDFLARE_API_TOKEN}"}, files=form, timeout=60)
        if resp.is_error:
            logger.warning("Cloudflare refused the picture: %s %s", resp.status_code, resp.text[:300])
        if resp.status_code == 429 and "daily" in resp.text.lower():
            raise DailyLimitReached(resp.text[:200])
        resp.raise_for_status()
        return resp.json()

    try:
        body = _pictures.call(ask)
        return base64.b64decode((body.get("result") or body)["image"])
    except AIServiceError:
        raise
    except Exception as exc:
        logger.warning("Outfit picture failed: %s", type(exc).__name__)
        raise AIServiceError(str(exc)) from exc
