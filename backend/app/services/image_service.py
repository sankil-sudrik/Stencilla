"""Outfit pictures from FLUX.2 on Cloudflare Workers AI."""
import base64
import logging
import re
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
_VIEWS = {"top": "half", "outerwear": "half", "bottom": "lower"}  # one of these alone, anything else shows the full figure

# The mannequin has the body of the person: scripts/make_mannequins.py makes a studio picture for each of these.
_BODIES = {path.name.removesuffix("-full.jpg") for path in _STUDIO.glob("*-full.jpg")}
_USUAL_SHAPE = {"male": "trapezoid", "female": "rectangle"}
_BUILDS = {"slim": "slim", "petite": "slim", "average": "average", "athletic": "average", "muscular": "average", "tall": "average",
           "curvy": "average", "broad": "full", "plus_size": "full"}
_BUILD_WORDS = {"slim": "a slim ", "average": "an average ", "full": "a full, plus-size "}


def body_of(user) -> str | None:
    """The studio body closest to this person's profile, like "female-hourglass-slim". None when the profile says nothing about it."""
    build = _BUILDS.get(user.body_type or "")
    if not build and user.height_cm and user.weight_kg:
        bmi = user.weight_kg / (user.height_cm / 100) ** 2
        build = "slim" if bmi < 19.5 else "full" if bmi > 27 else "average"
    if not (build or user.body_shape or user.gender in _USUAL_SHAPE):
        return None
    gender = user.gender if user.gender in _USUAL_SHAPE else "male"
    shape = "hourglass" if user.body_type == "curvy" and not user.body_shape else user.body_shape
    body = f"{gender}-{shape}-{build or 'average'}"
    return body if body in _BODIES else f"{gender}-{_USUAL_SHAPE[gender]}-{build or 'average'}"


def _physique(body: str | None) -> str:
    if not body:
        return ""
    gender, shape, build = body.split("-")
    return (f"It has {_BUILD_WORDS[build]}{gender} body with {'an' if shape[0] in 'aeiouh' else 'a'} {shape.replace('_', ' ')} shape: keep "
            "these proportions and let the clothes fit and drape over them. ")


# Details the picture model gets wrong when it only reads their name.
_MEANINGS = {
    ("camp collar", "cuban collar", "resort collar", "camp shirt"): "Camp collar: a wide one-piece collar without a collar stand or top button, lying "
        "completely flat and open on the chest in a V-shaped notch, like a pyjama shirt.",
    ("mandarin", "band collar", "nehru", "chinese collar"): "Band collar: a short upright band around the neck without any collar points.",
    ("shawl collar", "shawl lapel"): "Shawl collar: one smooth, rounded lapel without a notch.",
    ("henley",): "Henley neck: round neck without a collar and a short row of buttons below it.",
}


def _meanings(text: str) -> str:
    words = f" {re.sub('[^a-z]+', ' ', text.lower())} "
    return "".join(f" {meaning}" for names, meaning in _MEANINGS.items() if any(f" {name} " in words for name in names))


def _view(slots: list[Slot]) -> str:
    return _VIEWS.get(slots[0][0], "full") if len(slots) == 1 else "full"


def _basics(worn: set[str], view: str) -> str:
    """Plain clothes for what the look leaves out, so nothing is shown on a half dressed mannequin."""
    if view == "half":
        return ("The mannequin is a half-body display form that ends at the hips on a slim metal stand, exactly as in the first image; the piece "
                "hangs freely over the hips, with only the stand and the plain background below its hem. "
                + ("Under the piece is a plain white T-shirt. " if "outerwear" in worn else ""))
    if len(worn) == 1 or "dress" in worn:
        return ""
    return (("" if "bottom" in worn else "The legs wear plain dark blue straight-leg jeans. ")
            + ("" if "top" in worn else "Under the outfit is a plain white T-shirt. "))


def build_prompt(slots: list[Slot], photos: int = 0, body: str | None = None) -> str:
    """FLUX.2 has no negative prompts and tends to draw what is named, so this only says what should be there.
    The clothes come last: the model may read only the first 512 tokens (about 2,000 characters)."""
    studio = (
        f"Edit the first reference image: dress its mannequin in {'one piece of clothing' if len(slots) == 1 else 'one complete outfit'}. "
        "Keep everything else of the first image exactly as it is: the straight front view, camera angle, distance and crop, "
        "the pose with arms at the sides, the body size and place, the soft studio light and the plain warm off-white background. "
        f"{_physique(body)}The mannequin stays the same smooth, faceless, light grey mannequin without hair, skin or facial features.\n"
        f"{_basics({slot for slot, _, _ in slots}, _view(slots))}"
    )
    if len(slots) == 1:
        slot, description, _ = slots[0]
        source = "the second reference image" + ("; the third reference image is a close-up of it" if photos > 1 else "")
        copy = (f"Reproduce the piece exactly as in {source}: same colour, pattern, print and its place, fabric texture, cut, length "
                "and details" + (", above all the exact shape of the collar or neckline" if slot in ("top", "outerwear", "dress") else "")
                + ". Take only this piece from there. "
                "Where the description below differs from the photo, follow the description: the owner corrected it. ") if photos else ""
        return f"{studio}{copy}It is worn the usual way, whole and sharp.\nThe piece ({slot}): {description}{_meanings(description)}"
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
        f"The outfit consists of exactly {len(slots)} pieces:\n" + "\n".join(lines) + _meanings(" ".join(lines))
    )


def generate_picture(slots: list[Slot], photos: list[tuple[bytes, str]], body: str | None = None) -> bytes:
    """Return the encoded picture."""
    if not (settings.CLOUDFLARE_ACCOUNT_ID and settings.CLOUDFLARE_API_TOKEN):
        raise ImagesNotConfigured("Cloudflare credentials are missing")

    # App versions up to 7 send up to four photos: the piece in the last one is then drawn from its description.
    slots = [(slot, text, photo if photo is not None and photo < MAX_PHOTOS else None) for slot, text, photo in slots]
    photos = photos[:MAX_PHOTOS]
    references = [((_STUDIO / f"{body or 'standard'}-{_view(slots)}.jpg").read_bytes(), "image/jpeg"), *photos]

    # Every field goes in `files` because the model only accepts multipart, even without photos.
    # Anything up to one megapixel costs the same, so use most of it in a portrait shape.
    form: list = [("prompt", (None, build_prompt(slots, len(photos), body))), ("width", (None, "768")), ("height", (None, "1024"))]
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
