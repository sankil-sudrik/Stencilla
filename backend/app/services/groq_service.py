"""Central Groq AI service — all LLM/vision calls go through here.

The token limits leave room for reasoning tokens, and reasoning_effort must be a value the
configured model accepts, so check both when changing GROQ_TEXT_MODEL or GROQ_VISION_MODEL.
"""
import base64
import json
import logging
import re
from collections.abc import Callable
from itertools import zip_longest
from typing import TypeVar
from groq import Groq
from app.core.config import settings

T = TypeVar("T")
logger = logging.getLogger(__name__)
_client: Groq | None = None


def _groq() -> Groq:
    global _client
    if _client is None:
        _client = Groq(api_key=settings.GROQ_API_KEY)
    return _client


class AIServiceError(Exception):
    pass


def twice(what: str, ask: Callable[[], T]) -> T:
    """The models sometimes fail or answer in the wrong shape once and then get it right."""
    for last_try in (False, True):
        try:
            return ask()
        except (AIServiceError, ValueError, TypeError) as exc:
            logger.warning("%s failed: %s: %s", what, type(exc).__name__, str(exc)[:300])
            if last_try:
                raise AIServiceError(str(exc)) from exc


def _extract_json(text: str) -> dict:
    text = text.strip()
    match = re.search(r"```(?:json)?\s*([\s\S]+?)\s*```", text)
    if match:
        text = match.group(1)
    start = text.find("{")
    end = text.rfind("}") + 1
    if start == -1 or end == 0:
        raise AIServiceError(f"No JSON found in response: {text[:200]}")
    try:
        return json.loads(text[start:end])
    except json.JSONDecodeError as e:
        raise AIServiceError(f"JSON parse error: {e}") from e


TAG_COLORS = ("black", "white", "grey", "navy", "blue", "green", "olive", "brown", "beige", "cream", "red", "maroon",
              "pink", "purple", "orange", "yellow", "gold", "silver")
TAG_PATTERNS = ("solid", "striped", "checked", "floral", "printed", "polka_dot", "graphic", "embroidered", "textured")
TAG_MATERIALS = ("cotton", "linen", "denim", "wool", "silk", "leather", "polyester", "rayon", "knit", "fleece", "suede",
                 "metal")


def _clean_tags(tags: dict) -> dict:
    """Make the model's free text match the app's choices: 'Light Blue' becomes 'blue'; a broken hex code is dropped."""
    for key, allowed in (("category", OUTFIT_SLOTS), ("color_primary", TAG_COLORS), ("color_secondary", TAG_COLORS),
                         ("pattern", TAG_PATTERNS), ("material", TAG_MATERIALS), ("formality", ()), ("season", ()), ("fit", ())):
        value = tags.get(key)
        if not isinstance(value, str):
            continue  # a wrong type is refused by the response schema
        value = value.strip().lower().replace("gray", "grey")
        joined = value.replace(" ", "_")
        listed = next((word for word in re.split(r"[\s_-]+", value) if word in allowed), value if allowed else joined)
        tags[key] = None if value in ("", "none", "null", "n/a") else joined if joined in allowed else listed
    for name, key in (("color_primary", "color_primary_hex"), ("color_secondary", "color_secondary_hex")):
        value = tags.get(key)
        valid = tags.get(name) and isinstance(value, str) and re.fullmatch(r"#[0-9a-fA-F]{6}", value.strip())
        tags[key] = value.strip().upper() if valid else None
    return tags


MAX_PIECES = 6


def _clean_box(box: object) -> list[int] | None:
    """[left, top, right, bottom] on a 0-1000 scale, or None when it can't be used to cut the piece out of the photo."""
    if not (isinstance(box, list) and len(box) == 4 and all(type(n) in (int, float) and 0 <= n <= 1000 for n in box)):
        return None
    left, top, right, bottom = map(round, box)
    return [left, top, right, bottom] if right - left >= 20 and bottom - top >= 20 else None


def find_pieces(image_bytes: bytes, content_type: str = "image/jpeg") -> list[dict]:
    """The tags of every piece in the photo and where it is, the main one first."""
    b64 = base64.standard_b64encode(image_bytes).decode()
    prompt = (
        "You are a fashion AI that catalogues clothes. Find every separate piece of clothing or accessory that is clearly "
        f"visible in this photo, the largest or most central first, at most {MAX_PIECES}. "
        "If a person wears the clothes, always list at least the main top and bottom (or the dress), then an open outer "
        "layer, shoes and accessories. A pair of shoes, a matching set of jewelry, or one piece shown from two sides is one "
        "piece. Leave out what is mostly hidden, cut off or only in the background. Never list the same piece twice. "
        'Return ONLY valid JSON (no markdown, no explanation): {"pieces": [...]}, where each piece has these keys: '
        "box, category, subcategory, color_primary, color_primary_hex, color_secondary, color_secondary_hex, pattern, "
        "formality, season, material, fit, ai_image_description. "
        "box is [left, top, right, bottom] around the whole piece, as whole numbers from 0 to 1000 relative to the width and "
        "height of the photo. "
        "ai_image_description is at most 60 words from which someone could draw exactly this piece without the photo: exact "
        "type, neckline or collar, sleeves, closure, length and hem; the pattern with its size, spacing, direction and "
        "colours; any print, logo or text with its wording, colours, size and place; the look of the fabric (weave, knit, "
        "shine, wash, fading) and the shade of each colour; pockets, seams and hardware. Mention only what is visible, not "
        "the person or background. "
        "category must be one of: top, bottom, dress, outerwear, shoes, bag, watch, jewelry, belt, eyewear, headwear, "
        "scarf, accessory; put the specific type (e.g. t-shirt, jeans, saree, sneakers, ring) in subcategory. "
        f"color_primary and color_secondary must each be one of: {', '.join(TAG_COLORS)}; pick the closest name. "
        "color_secondary is null unless a second colour is clearly visible. The _hex keys hold the real shade of that "
        "colour on the fabric in normal light, as #RRGGBB (for example sage green is color green with hex #9CAF88). "
        f"pattern must be one of: {', '.join(TAG_PATTERNS)}. material must be one of: {', '.join(TAG_MATERIALS)}. "
        "formality must be one of: casual, smart_casual, business_casual, formal, athletic, loungewear. "
        "season must be one of: spring, summer, autumn, winter, all_season. "
        "fit depends on category. For bottom: skinny, slim, straight, tapered, bootcut, flared, wide_leg, baggy. "
        "For top, dress or outerwear: slim, fitted, regular, relaxed, loose, oversized. For anything else: null."
    )
    try:
        resp = _groq().chat.completions.create(
            model=settings.GROQ_VISION_MODEL,
            messages=[{"role": "user", "content": [
                {"type": "image_url", "image_url": {"url": f"data:{content_type};base64,{b64}"}},
                {"type": "text", "text": prompt},
            ]}],
            max_completion_tokens=2048,
            reasoning_effort="none",
            temperature=0.1,
            response_format={"type": "json_object"},
        )
        found = _extract_json(resp.choices[0].message.content or "").get("pieces")
        pieces = [{**_clean_tags(p), "box": _clean_box(p.get("box"))} for p in found or [] if isinstance(p, dict)]
        if not pieces:
            raise AIServiceError("No clothing found in the photo")
        return pieces[:MAX_PIECES]
    except AIServiceError:
        raise
    except Exception as exc:
        raise AIServiceError(str(exc)) from exc


# Doubles as the category list used when tagging photos, so an item's category is also its slot.
# Ordered by how much each piece matters in the outfit picture.
OUTFIT_SLOTS = ("dress", "top", "bottom", "outerwear", "shoes", "bag", "watch", "jewelry", "belt", "eyewear",
                "headwear", "scarf", "accessory")


def _strict(properties: dict) -> dict:
    """Object schema in the form strict mode needs: every key required, nothing extra."""
    return {"type": "object", "properties": properties, "required": list(properties), "additionalProperties": False}


_TEXT = {"type": "string"}
_IDS = {"type": "array", "items": _TEXT}
_OUTFIT_FORMAT = {"type": "json_schema", "json_schema": {"name": "outfit", "strict": True, "schema": _strict({
    "slots": {"type": "array", "items": _strict({
        "slot": {"type": "string", "enum": list(OUTFIT_SLOTS)}, "item_id": _TEXT,
    })},
    "reasoning": _TEXT,
    "shopping_suggestions": {"type": "array", "items": _strict({"item": _TEXT, "reason": _TEXT})},
    "avatar_description": _TEXT,
    "factors": {"type": "array", "items": _strict({"label": _TEXT, "score": {"type": "integer"}, "explanation": _TEXT})},
    "alternatives": {"type": "array", "items": _strict({"item_ids": _IDS, "label": _TEXT, "reason": _TEXT})},
})}}


MAX_STYLED_ITEMS = 80  # shortcut: keeps a request under the free 8,000 tokens a minute, raise it on a paid Groq plan


def _shortlist(items: list[dict], anchor_id: str | None) -> list[dict]:
    """The pieces the model chooses from: the anchor first, then the others in turns per category, ready to wear first."""
    ready_first = sorted(items, key=lambda i: (i.get("availability") or "available", i.get("laundry_state") or "clean")
                         != ("available", "clean"))
    groups: dict[str, list[dict]] = {}
    for item in ready_first:
        if item["id"] != anchor_id:
            groups.setdefault((item.get("category") or "").strip().lower(), []).append(item)
    anchor = [i for i in items if i["id"] == anchor_id][:1]
    return (anchor + [i for turn in zip_longest(*groups.values()) for i in turn if i])[:MAX_STYLED_ITEMS]


def _item_line(item: dict) -> str:
    """One piece in a few tokens; what is normal, like being clean, is left out."""
    colors = "/".join(c for c in (item.get("color_primary"), item.get("color_secondary")) if c)
    parts = [item.get("category"), item.get("subcategory"), colors, item.get("pattern"), item.get("material"),
             item.get("fit") and f"{item['fit']} fit", item.get("formality"), item.get("season")]
    parts += [item.get(key) for key, normal in (("condition", "good"), ("availability", "available"), ("laundry_state", "clean"))
              if item.get(key) != normal]
    parts.append(item.get("repair_note") and f"needs repair: {item['repair_note']}")
    return ", ".join(str(p) for p in parts if p)


def generate_outfit(
    profile: dict,
    wardrobe_items: list[dict],
    occasion: str,
    dress_code: str | None = None,
    anchor_id: str | None = None,
    notes: str | None = None,
    weather_temp: float | None = None,
    weather_condition: str | None = None,
    calendar_event: str | None = None,
    preference_summary: str | None = None,
) -> dict:
    # The model sees 1, 2, 3... instead of long ids: fewer tokens, and nothing it can misspell.
    items = _shortlist(wardrobe_items, anchor_id)
    numbers = {item["id"]: str(n) for n, item in enumerate(items, 1)}
    ids = {number: item_id for item_id, number in numbers.items()}

    context_parts = [f"Occasion: {occasion}"]
    if dress_code:
        context_parts.append(f"Dress code: {dress_code}")
    if weather_temp is not None:
        context_parts.append(f"Weather: {weather_temp}°C, {weather_condition or 'unknown'}")
    if calendar_event:
        context_parts.append(f"Calendar event: {calendar_event}")
    if notes:
        context_parts.append(f"User notes: {notes}")
    if preference_summary:
        summary = re.sub(r"[0-9a-f][0-9a-f-]{7,}", lambda m: numbers.get(m.group(), "-"), preference_summary)
        context_parts.append(f"Preference history: {summary}")
    if anchor_id in numbers:
        context_parts.append(f"Must include item: {numbers[anchor_id]}")

    wardrobe = "\n".join(f"{n}: {_item_line(item)}" for n, item in enumerate(items, 1))
    profile_json = json.dumps({k: v for k, v in profile.items() if v is not None}, ensure_ascii=False)

    prompt = f"""You are Stencilla, an expert AI fashion stylist. Choose a complete outfit from the wardrobe.

USER PROFILE: {profile_json}

CONTEXT: {' | '.join(context_parts)}

WARDROBE (one item per line, as id: tags):
{wardrobe}

Return ONLY valid JSON with keys:
- slots: the outfit as a list of {{slot, item_id}}, at most one item per slot, using only ids from the wardrobe. Use either a dress or a top with a bottom. Add shoes, outerwear, watch, bag and other accessories only when the wardrobe has one that suits the outfit
- reasoning: short explanation (1-2 sentences) of why this outfit works
- shopping_suggestions: list of {{item, reason}} for any gaps (max 3, empty list if wardrobe is complete)
- avatar_description: short text like "Wearing a cream linen blazer over a white tee, dark slim trousers and white sneakers" — describe the full look naturally
- factors: list of up to 5 {{label, score (0-100), explanation}} rating aspects like color harmony, occasion fit
- alternatives: list of up to 2 alternative outfit options as {{item_ids, label, reason}}

Skip items marked as unavailable, in the laundry or in need of repair unless no others exist.
In every text, name pieces by what they are and never by their id."""

    try:
        resp = _groq().chat.completions.create(
            model=settings.GROQ_TEXT_MODEL,
            messages=[{"role": "user", "content": prompt}],
            max_completion_tokens=4096,
            reasoning_effort="low",
            temperature=0.3,
            response_format=_OUTFIT_FORMAT,
        )
        result = _extract_json(resp.choices[0].message.content or "")
        for pick in result.get("slots") or []:
            pick["item_id"] = ids.get(str(pick["item_id"]).strip())
        for option in result.get("alternatives") or []:
            option["item_ids"] = [ids.get(str(number).strip()) for number in option["item_ids"]]
        return result
    except AIServiceError:
        raise
    except Exception as exc:
        raise AIServiceError(str(exc)) from exc


def verify_outfit(image_bytes: bytes, content_type: str = "image/jpeg") -> dict:
    b64 = base64.standard_b64encode(image_bytes).decode()
    prompt = (
        "You are a fashion consultant. Analyze this outfit photo and return ONLY valid JSON with keys: "
        "fit_feedback (string), color_feedback (string), proportion_feedback (string), "
        "overall_feedback (string), cautions (list of strings, empty if none). "
        "Be concise, constructive and specific. No markdown."
    )
    try:
        resp = _groq().chat.completions.create(
            model=settings.GROQ_VISION_MODEL,
            messages=[{"role": "user", "content": [
                {"type": "image_url", "image_url": {"url": f"data:{content_type};base64,{b64}"}},
                {"type": "text", "text": prompt},
            ]}],
            max_completion_tokens=1024,
            reasoning_effort="none",
            temperature=0.2,
        )
        return _extract_json(resp.choices[0].message.content or "")
    except AIServiceError:
        raise
    except Exception as exc:
        raise AIServiceError(str(exc)) from exc


def generate_ai_wardrobe_suggestion(items: list[dict], style_goal: str | None, preferred_colors: str | None) -> str:
    """Generate a single actionable wardrobe insight sentence."""
    summary = "; ".join(_item_line(item) for item in items[:30])  # cap to keep tokens low
    ctx = []
    if style_goal:
        ctx.append(f"Style goal: {style_goal}")
    if preferred_colors:
        ctx.append(f"Preferred colors: {preferred_colors}")

    prompt = (
        f"Analyze this wardrobe summary and give ONE short, specific, actionable fashion tip "
        f"(max 20 words). Context: {', '.join(ctx) or 'none'}. "
        f"Wardrobe: {summary}. Return only the tip text, no JSON."
    )
    try:
        resp = _groq().chat.completions.create(
            model=settings.GROQ_TEXT_MODEL,
            messages=[{"role": "user", "content": prompt}],
            max_completion_tokens=1024,
            reasoning_effort="low",
            temperature=0.5,
        )
        return (resp.choices[0].message.content or "Build a capsule wardrobe with 3-4 neutral base pieces.").strip()
    except Exception:
        return "Add more versatile neutral pieces to unlock more outfit combinations."
