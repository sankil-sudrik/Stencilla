"""Outfit pictures from FLUX.2 klein 4B on Cloudflare Workers AI."""
import base64
import logging

import httpx

from app.core.config import settings
from app.services.groq_service import AIServiceError

_MODEL = "@cf/black-forest-labs/flux-2-klein-4b"
logger = logging.getLogger(__name__)
MAX_REFERENCES = 4  # model limit; each photo must also be smaller than 512x512


class ImagesNotConfigured(AIServiceError):
    pass


class DailyLimitReached(AIServiceError):
    pass


def build_prompt(slots: list[tuple[str, str]], photo_count: int) -> str:
    lines = [
        f"- {slot}: {description}" + (f" (exactly as shown in reference image {n})" if n < photo_count else "")
        for n, (slot, description) in enumerate(slots)
    ]
    return (
        "Full-length studio fashion photo of one complete outfit worn by a plain, faceless, light grey mannequin, "
        "front view, head to toe in frame, soft daylight, plain warm off-white background.\n"
        "The outfit has exactly these pieces and nothing else:\n" + "\n".join(lines) + "\n"
        "Keep the colour, pattern and shape of every reference piece. No text, no added logos, no extra items."
    )


def generate_picture(slots: list[tuple[str, str]], photos: list[tuple[bytes, str]]) -> bytes:
    """Return the encoded picture. photos[i] shows slots[i]."""
    if not (settings.CLOUDFLARE_ACCOUNT_ID and settings.CLOUDFLARE_API_TOKEN):
        raise ImagesNotConfigured("Cloudflare credentials are missing")

    # Every field goes in `files` because the model only accepts multipart, even without photos.
    # Anything up to one megapixel costs the same, so use most of it in a portrait shape.
    form: list = [("prompt", (None, build_prompt(slots, len(photos)))), ("width", (None, "768")), ("height", (None, "1024"))]
    form += [(f"input_image_{n}", (f"{n}", data, content_type)) for n, (data, content_type) in enumerate(photos)]
    url = f"https://api.cloudflare.com/client/v4/accounts/{settings.CLOUDFLARE_ACCOUNT_ID}/ai/run/{_MODEL}"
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
