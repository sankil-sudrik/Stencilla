"""Run from backend/: pip install -r requirements.txt pytest && python -m pytest tests"""
import asyncio
import base64
import json
import logging
import re
import subprocess
import threading
import time
import os
import sys
import tempfile
import types
import uuid
from dataclasses import replace
from datetime import datetime, timedelta, timezone
from http.server import BaseHTTPRequestHandler, ThreadingHTTPServer
from pathlib import Path

import httpx
import pytest

# Work in a temp dir so the tests never see the real .env or stencilla_dev.db.
sys.path.insert(0, str(Path(__file__).resolve().parents[1]))
os.chdir(tempfile.mkdtemp())
for key in ("DATABASE_URL", "GROQ_API_KEY", "RENDER", "CLOUDFLARE_ACCOUNT_ID", "CLOUDFLARE_API_TOKEN", "EMAIL_API_KEY",
            "UPSTASH_REDIS_REST_URL", "UPSTASH_REDIS_REST_TOKEN", "OTEL_EXPORTER_OTLP_ENDPOINT", "RENDER_GIT_COMMIT"):
    os.environ.pop(key, None)
# All tests together share these; the tests of a limit set it themselves.
for key in ("SCANS_PER_DAY_TOTAL", "SUGGESTIONS_PER_DAY_TOTAL", "TIPS_PER_DAY_TOTAL", "SIGN_UPS_PER_DAY", "REQUESTS_PER_MINUTE"):
    os.environ[key] = "100000"

from fastapi.testclient import TestClient  # noqa: E402
from sqlalchemy import inspect, text  # noqa: E402

from app.api.routes import outfits, planner, stylenotes, wardrobe  # noqa: E402
from app.core import plans, security, telemetry, traffic  # noqa: E402
from app.core.breaker import Breaker, ServiceDown  # noqa: E402
from app.core.config import Settings, settings  # noqa: E402
from app.db.migrations import create_and_update  # noqa: E402
from app.db.session import engine  # noqa: E402
from app.main import _ensure_columns, app  # noqa: E402
from app.models.closet import ClosetRecord  # noqa: E402
from app.models.user import User  # noqa: E402
from app.services import cache, email_service, groq_service, image_service  # noqa: E402

SHIRT = {"id": "a", "category": "top"}


@pytest.fixture(scope="module")
def client():
    with TestClient(app, raise_server_exceptions=False) as c:
        yield c


@pytest.fixture(autouse=True)
def nothing_is_paused():
    for breaker in (groq_service._vision, groq_service._text, image_service._pictures, cache._redis):
        breaker.reset()


@pytest.fixture
def auth(client):
    creds = {"email": f"{uuid.uuid4().hex}@example.com", "password": "correct-horse"}
    assert client.post("/auth/register", json=creds).status_code == 200
    token = client.post("/auth/login", json=creds).json()["access_token"]
    return {"Authorization": f"Bearer {token}"}


@pytest.fixture
def mailbox(monkeypatch):
    """The codes that would have been mailed, as (address, code)."""
    mails = []

    def post(url, headers, json, timeout):
        mails.append((json["to"][0]["email"], re.search(r"\d{6}", json["textContent"]).group()))
        return httpx.Response(201, json={"messageId": "1"})

    monkeypatch.setattr(settings, "EMAIL_API_KEY", "key")
    monkeypatch.setattr(email_service, "httpx", types.SimpleNamespace(post=post, HTTPError=httpx.HTTPError))
    return mails


def test_health(client):
    assert client.get("/health").status_code == 200
    assert client.head("/health").status_code == 200
    assert client.get("/health/db").json() == {"status": "ok"}
    assert client.head("/health/db").status_code == 200


def test_auth_rejects_bad_credentials(client, auth):
    assert client.get("/users/me", headers={"Authorization": "Bearer nope"}).status_code == 401
    email = client.get("/users/me", headers=auth).json()["email"]
    assert client.post("/auth/login", json={"email": email, "password": "wrong"}).status_code == 401
    assert client.post("/auth/register", json={"email": email, "password": "correct-horse"}).status_code == 400


def test_register_rejects_short_password(client):
    assert client.post("/auth/register", json={"email": "s@example.com", "password": "123"}).status_code == 422


def test_profile_round_trip(client, auth):
    assert client.put("/users/me", json={"full_name": "Test", "age": 30}, headers=auth).json()["age"] == 30


def test_body_details_are_saved_checked_and_clearable(client, auth):
    saved = client.put("/users/me", json={"weight_kg": 70, "top_size": "M", "preferred_bottom_fit": "bootcut"}, headers=auth).json()
    assert (saved["weight_kg"], saved["top_size"], saved["preferred_bottom_fit"]) == (70, "M", "bootcut")
    assert client.put("/users/me", json={"weight_kg": 5}, headers=auth).status_code == 422
    cleared = client.put("/users/me", json={"weight_kg": 0, "top_size": ""}, headers=auth).json()
    assert (cleared["weight_kg"], cleared["top_size"]) == (None, None)


def test_work_days_and_dress_code_are_saved(client, auth):
    sent = {"work_days": "mon,tue", "work_dress_code": "business_casual"}
    saved = client.put("/users/me", json=sent, headers=auth).json()
    assert {key: saved[key] for key in sent} == sent


def test_clothing_tags_are_matched_to_the_app_choices():
    tags = groq_service._clean_tags({
        "category": "Top", "color_primary": "Navy blue", "color_primary_hex": "#1f2a44", "color_secondary": "off-white",
        "color_secondary_hex": "cream", "pattern": "Polka dot", "material": "100% Cotton", "fit": "wide leg", "season": None,
    })
    assert tags == {
        "category": "top", "color_primary": "navy", "color_primary_hex": "#1F2A44", "color_secondary": "white",
        "color_secondary_hex": None, "pattern": "polka_dot", "material": "cotton", "fit": "wide_leg", "season": None,
    }
    one_colour = groq_service._clean_tags({"color_primary": "turquoise", "color_secondary": "none", "color_secondary_hex": "#FFFFFF"})
    assert (one_colour["color_primary"], one_colour["color_secondary"], one_colour["color_secondary_hex"]) == ("turquoise", None, None)


def test_details_become_one_line_each():
    details = {
        "style": "mid-wash mom jeans", "closure": {"type": "zip fly", "button": "1 copper button"}, "pockets": ["2 front", "2 back"],
        "distressing": "None", "lining": None, "hem": "not visible", "print": "", "leg_shape": "tapered\n to the ankle", "stretch": True,
    }
    assert groq_service._describe(details) == (
        "Style: mid-wash mom jeans\nClosure: zip fly, 1 copper button\nPockets: 2 front, 2 back\nLeg shape: tapered to the ankle"
    )
    assert groq_service._describe("Plain white shirt") == "Plain white shirt"
    assert [groq_service._describe(nothing) for nothing in (None, {}, [], {"hem": None}, 3 > 2)] == [None] * 5
    long = groq_service._describe({f"part {i}": "x" * 500 for i in range(20)})
    assert len(long) <= groq_service.MAX_DESCRIPTION and all(len(line) > 200 for line in long.split("\n"))  # no half lines


def test_every_piece_in_a_photo_is_found(client, auth, monkeypatch):
    reply = {"pieces": [
        {"category": "Top", "subcategory": "polo", "color_primary": "Navy blue", "box": [120, 80.4, 860, 520],
         "details": {"neckline": "ribbed polo collar", "closure": "3 white buttons"}},
        {"category": "bottom", "color_primary": "grey", "box": [200, 500, 210, 990]},  # too narrow to cut out
        {"category": "shoes", "box": [0, 0, 1500, 900]}, "not a piece",
    ]}

    asked = []

    def answer(**request):
        asked.append(request["messages"][0]["content"][1]["text"])
        message = types.SimpleNamespace(content=json.dumps(reply))
        return types.SimpleNamespace(choices=[types.SimpleNamespace(message=message)])

    completions = types.SimpleNamespace(completions=types.SimpleNamespace(create=answer))
    monkeypatch.setattr(groq_service, "_groq", lambda: types.SimpleNamespace(chat=completions))
    photo = {"image": ("a.jpg", JPEG, "image/jpeg")}
    pieces = client.post("/wardrobe/pieces", files=photo, headers=auth).json()["pieces"]
    assert [(p["category"], p["box"]) for p in pieces] == [("top", [120, 80, 860, 520]), ("bottom", None), ("shoes", None)]
    assert [p["ai_image_description"] for p in pieces] == ["Neckline: ribbed polo collar\nClosure: 3 white buttons", None, None]
    main = client.post("/wardrobe/tag", files=photo, headers=auth).json()  # what app versions up to 6 ask
    assert (main["subcategory"], main["color_primary"]) == ("polo", "navy") and "box" not in main
    again = {"correction": 'Read as "navy polo". The owner says: it is a dress'}
    assert client.post("/wardrobe/pieces", files=photo, data=again, headers=auth).status_code == 200
    assert "it is a dress" in asked[-1] and "earlier reading" not in asked[0]
    assert client.post("/wardrobe/pieces", files=photo, data={"correction": "x" * 601}, headers=auth).status_code == 422
    reply["pieces"] = []
    assert client.post("/wardrobe/pieces", files=photo, headers=auth).status_code == 502
    assert client.post("/wardrobe/pieces", files=photo).status_code == 401


def test_one_piece_is_drawn_alone_on_the_mannequin(client, auth, monkeypatch):
    drawn = {}

    def draw(slots, photos, body):
        drawn.update(body=body, prompt=image_service.build_prompt(slots, len(photos), body), photos=len(photos), view=image_service._view(slots))
        return JPEG

    monkeypatch.setattr(outfits, "generate_picture", draw)
    photo = ("images", ("a.jpg", JPEG, "image/jpeg"))
    for photo_index in (0, None):
        one = {"slots": json.dumps([{"slot": "bottom", "description": "blue jeans", "photo": photo_index}])}
        assert client.post("/outfits/image", data=one, files=[photo, photo], headers=auth).status_code == 200
    assert drawn["photos"] == 2 and drawn["view"] == "lower" and "faceless" in drawn["prompt"] and "close-up of it" in drawn["prompt"]
    assert "follow the description: the owner corrected it" in drawn["prompt"]
    assert client.post("/outfits/image", data=one, files=[photo] * 3, headers=auth).status_code == 400
    # Older app versions can still ask for a human model: they get the mannequin too.
    assert client.post("/outfits/image", data={**one, "figure": "female"}, files=[photo], headers=auth).status_code == 200
    assert drawn["body"] is None and "faceless" in drawn["prompt"]
    # The mannequin has the body from the profile, and a top alone is shown on a half figure without legs.
    top = {"slots": json.dumps([{"slot": "top", "description": "Neckline: camp collar", "photo": 0}])}
    for profile, body in [({"gender": "female", "body_shape": "hourglass", "body_type": "plus_size"}, "female-hourglass-full"),
                          ({"body_type": None, "height_cm": 180, "weight_kg": 60}, "female-hourglass-slim"),
                          ({"gender": "male", "body_shape": "../../x"}, "male-trapezoid-slim")]:
        assert client.put("/users/me", json=profile, headers=auth).status_code == 200
        assert client.post("/outfits/image", data=top, files=[photo] * 2, headers=auth).status_code == 200
        assert drawn["body"] == body and (image_service._STUDIO / f"{body}-half.jpg").exists()
    assert drawn["view"] == "half" and "ends at the hips" in drawn["prompt"] and "jeans" not in drawn["prompt"]
    assert "V-shaped notch" in drawn["prompt"] and "a slim male body" in drawn["prompt"]


def test_picture_instructions_fit_what_the_model_reads():
    """The description comes last, so everything before it has to leave room in the first 2,000 characters or so."""
    for slots in ([("top", "", 0)], [(s, "", None) for s in ("outerwear", "shoes")]):
        assert len(image_service.build_prompt(slots, 2, "male-inverted_triangle-full")) < 1700
    assert all((image_service._STUDIO / f"{body}-{view}.jpg").exists() for body in image_service._BODIES for view in ("half", "lower"))


def test_every_profile_column_is_added_to_an_existing_database(client):
    # Databases created before a column existed only get it through _ensure_columns().
    with engine.begin() as conn:
        conn.execute(text("ALTER TABLE users DROP COLUMN weight_kg"))
        conn.execute(text("ALTER TABLE users DROP COLUMN favorite_brands"))
    _ensure_columns()
    names = {c["name"] for c in inspect(engine).get_columns("users")}
    assert set(User.__table__.columns.keys()) <= names


def test_records_are_private_to_their_owner(client, auth):
    note = client.post("/stylenotes", json={"title": "Mine"}, headers=auth).json()
    event = client.post("/planner/events", json={"title": "Dinner", "event_date": "2030-01-01"}, headers=auth).json()
    other = {"email": f"{uuid.uuid4().hex}@example.com", "password": "correct-horse"}
    other_auth = {"Authorization": "Bearer " + client.post("/auth/register", json=other).json()["access_token"]}
    assert client.get("/stylenotes", headers=other_auth).json() == []
    assert client.delete(f"/stylenotes/{note['id']}", headers=other_auth).status_code == 404
    assert client.delete(f"/planner/events/{event['id']}", headers=other_auth).status_code == 404


def test_invalid_data_is_a_client_error(client, auth):
    note = client.post("/stylenotes", json={"title": "Mine"}, headers=auth).json()
    assert client.put(f"/stylenotes/{note['id']}", json={"title": None}, headers=auth).status_code == 422


def test_outfit_handles_nulls_from_the_model(client, auth, monkeypatch):
    reply = {"slots": [{"slot": "top", "item_id": "a"}, {"slot": "shoes", "item_id": "ghost"}],
             "factors": None, "alternatives": None, "shopping_suggestions": None}
    monkeypatch.setattr(outfits, "generate_outfit", lambda **_: reply)
    r = client.post("/outfits/suggest", json={"occasion": "work", "wardrobe_items": [SHIRT]}, headers=auth)
    assert r.status_code == 200 and r.json()["item_ids"] == ["a"]


def test_malformed_model_reply_is_a_502(client, auth, monkeypatch):
    monkeypatch.setattr(outfits, "generate_outfit", lambda **_: {"slots": [{"id": "a"}]})
    r = client.post("/outfits/suggest", json={"occasion": "work", "wardrobe_items": [SHIRT]}, headers=auth)
    assert r.status_code == 502
    monkeypatch.setattr(wardrobe, "find_pieces", lambda *_, **__: [{"category": ["top"]}])
    r = client.post("/wardrobe/tag", files={"image": ("a.jpg", b"\xff\xd8\xff", "image/jpeg")}, headers=auth)
    assert r.status_code == 502


def test_outfit_is_retried_once_and_the_reason_logged(client, auth, monkeypatch, caplog):
    replies = []

    def flaky(**_):
        reply = replies.pop(0)
        if reply is None:
            raise outfits.AIServiceError("model hiccup")
        return reply

    monkeypatch.setattr(outfits, "generate_outfit", flaky)
    body = {"occasion": "work", "wardrobe_items": [{"id": "a", "category": "top"}]}
    replies[:] = [None, {"slots": [{"slot": "top", "item_id": "a"}]}]
    assert client.post("/outfits/suggest", json=body, headers=auth).json()["item_ids"] == ["a"]
    assert "model hiccup" in caplog.text
    replies[:] = [None, None]
    assert client.post("/outfits/suggest", json=body, headers=auth).status_code == 502
    assert replies == []


def test_event_outfit(client, auth, monkeypatch):
    event = client.post("/planner/events", json={"title": "Dinner", "event_date": "2030-01-01"}, headers=auth).json()
    url = f"/planner/events/{event['id']}/outfit"
    assert client.post(url, json={"event_id": event["id"], "wardrobe_items": [{"category": "top"}]}, headers=auth).status_code == 422
    body = {"event_id": event["id"], "wardrobe_items": [SHIRT]}
    monkeypatch.setattr(outfits, "generate_outfit", lambda **_: {"slots": None})
    assert client.post(url, json=body, headers=auth).json()["item_ids"] == []
    monkeypatch.setattr(outfits, "generate_outfit", lambda **_: {"slots": [{"slot": "top", "item_id": SHIRT["id"]}]})
    assert client.post(url, json=body, headers=auth).json()["item_ids"] == [SHIRT["id"]]


def test_hosted_service_refuses_insecure_defaults():
    with pytest.raises(ValueError):
        Settings(RENDER=True)
    with pytest.raises(ValueError):
        Settings(RENDER=True, JWT_SECRET="x" * 32)
    Settings(RENDER=True, JWT_SECRET="x" * 32, DATABASE_URL="postgresql://u:p@h/db")


def _slots(client, auth, monkeypatch, items, picked, **extra):
    monkeypatch.setattr(outfits, "generate_outfit", lambda **_: {"slots": [{"slot": s, "item_id": i} for s, i in picked]})
    r = client.post("/outfits/suggest", json={"occasion": "work", "wardrobe_items": items, **extra}, headers=auth)
    body = r.json()
    assert body["item_ids"] == [s["item_id"] for s in body["slots"]]
    return {s["slot"]: s["item_id"] for s in body["slots"]}


def test_outfit_slots_are_consistent(client, auth, monkeypatch):
    monkeypatch.setattr(plans, "FREE", replace(plans.FREE, suggestions_day=9))
    items = [{"id": "d", "category": "Dress"}, {"id": "t", "category": "top"}, {"id": "t2", "category": "top"},
             {"id": "b", "category": "bottom"}, {"id": "w", "category": "watch"}, {"id": "x", "category": "old label"}]
    # The item's own category wins over the model's label, and each slot holds one item.
    assert _slots(client, auth, monkeypatch, items, [("shoes", "w"), ("top", "t"), ("top", "t2"), ("bag", "x")]) == {
        "top": "t", "bag": "x", "watch": "w"}
    # A dress is never mixed with a top or bottom, and the item the user asked for always stays.
    assert _slots(client, auth, monkeypatch, items, [("dress", "d"), ("bottom", "b")]) == {"dress": "d"}
    assert _slots(client, auth, monkeypatch, items, [("dress", "d"), ("watch", "w")], anchor_item_id="t") == {"top": "t", "watch": "w"}


JPEG = b"\xff\xd8\xffphoto"
LOOK = {"slots": json.dumps([{"slot": "top", "description": "white shirt"}, {"slot": "shoes", "description": "black boots"}])}


def test_outfit_picture(client, auth, monkeypatch):
    photo = [("images", ("a.jpg", JPEG, "image/jpeg"))]
    assert client.post("/outfits/image", data=LOOK, files=photo).status_code == 401  # signed in only
    assert client.post("/outfits/image", data=LOOK, headers=auth).status_code == 503  # not configured
    monkeypatch.setattr(settings, "CLOUDFLARE_ACCOUNT_ID", "acc")
    monkeypatch.setattr(settings, "CLOUDFLARE_API_TOKEN", "tok")
    real_post, sent = httpx.post, {}

    def cloudflare(status, body):
        def handler(request):
            sent.update(url=str(request.url), body=request.read())
            return httpx.Response(status, json=body)

        def post(url, **kw):
            with httpx.Client(transport=httpx.MockTransport(handler)) as c:
                return c.post(url, **kw)
        monkeypatch.setattr(image_service.httpx, "post", post)

    cloudflare(200, {"success": True, "result": {"image": base64.b64encode(JPEG).decode()}})
    r = client.post("/outfits/image", data=LOOK, files=photo, headers=auth)
    assert (r.status_code, r.content, r.headers["content-type"]) == (200, JPEG, "image/jpeg")
    assert "/accounts/acc/ai/run/" in sent["url"] and (image_service._STUDIO / "standard-full.jpg").read_bytes() in sent["body"] and b"input_image_1" in sent["body"]
    assert b"top (the one in the second reference image): white shirt\n" in sent["body"] and b"shoes: black boots\r\n" in sent["body"]
    together = {"slots": json.dumps([{**slot, "photo": 0} for slot in json.loads(LOOK["slots"])])}
    assert client.post("/outfits/image", data=together, files=photo, headers=auth).status_code == 200
    assert b"shoes (the one in the second reference image, piece 2 of 2 from left to right): black boots\r\n" in sent["body"]
    # Older app versions send four photos: with the studio picture only three fit, the fourth piece is described.
    four = {"slots": json.dumps([{"slot": s, "description": "x", "photo": n} for n, s in enumerate(("top", "bottom", "shoes", "bag"))])}
    assert client.post("/outfits/image", data=four, files=photo * 4, headers=auth).status_code == 200
    assert b"input_image_3" in sent["body"] and b"input_image_4" not in sent["body"] and b"- bag: x" in sent["body"]

    cloudflare(429, {"errors": [{"message": "you have used up your daily free allocation of 10,000 neurons"}]})
    assert client.post("/outfits/image", data=LOOK, files=photo, headers=auth).status_code == 429
    cloudflare(200, {"result": {}})
    assert client.post("/outfits/image", data=LOOK, headers=auth).status_code == 502
    monkeypatch.setattr(image_service.httpx, "post", real_post)


def test_outfit_picture_rejects_bad_uploads(client, auth):
    def status(files, data=LOOK):
        return client.post("/outfits/image", data=data, files=files, headers=auth).status_code
    assert status([("images", ("a.jpg", b"not a photo", "image/jpeg"))]) == 415
    assert status([("images", ("a.jpg", JPEG + b"0" * 1024 * 1024, "image/jpeg"))]) == 413
    assert status([("images", ("a.jpg", JPEG, "image/jpeg"))] * 3) == 400
    assert status([], {"slots": "[]"}) == 422
    assert status([], {"slots": json.dumps([{"slot": "top", "description": "tee", "photo": 0}])}) == 422


def test_the_stylist_sees_short_numbers_and_every_category(monkeypatch):
    tops = [{"id": f"0000000{n:03}-aaaa", "category": "top"} for n in range(100)]
    dirty = {"id": "dirty-shoes", "category": "shoes", "laundry_state": "dirty"}
    shoes = {"id": "11111111-bbbb", "category": "shoes", "color_primary": "white"}
    asked = {}

    def answer(**request):
        asked.update(request)
        reply = {"slots": [{"slot": "top", "item_id": "1"}, {"slot": "shoes", "item_id": "3"}, {"slot": "bag", "item_id": "999"}],
                 "alternatives": [{"item_ids": ["2"], "label": "x", "reason": "y"}]}
        message = types.SimpleNamespace(message=types.SimpleNamespace(content=json.dumps(reply)))
        return types.SimpleNamespace(choices=[message])

    completions = types.SimpleNamespace(completions=types.SimpleNamespace(create=answer))
    monkeypatch.setattr(groq_service, "_groq", lambda: types.SimpleNamespace(chat=completions))
    result = groq_service.generate_outfit({}, tops + [dirty, shoes], "work", anchor_id=tops[99]["id"],
                                          preference_summary=f"avoid_repeat_ids={tops[0]['id']}, 0000000")
    prompt = asked["messages"][0]["content"]
    assert [s["item_id"] for s in result["slots"]] == [tops[99]["id"], shoes["id"], None]
    assert result["alternatives"][0]["item_ids"] == [tops[0]["id"]]
    assert "Must include item: 1" in prompt and "avoid_repeat_ids=2" in prompt and "\n3: shoes, white\n" in prompt
    assert "-aaaa" not in prompt and "\n80: " in prompt and "\n81: " not in prompt


def _account(client):
    creds = {"email": f"{uuid.uuid4().hex}@example.com", "password": "correct-horse"}
    return creds, {"Authorization": "Bearer " + client.post("/auth/register", json=creds).json()["access_token"]}


def test_changing_the_password_signs_out_other_devices(client):
    creds, old = _account(client)
    change = {"current_password": "wrong", "new_password": "battery-staple"}
    assert client.post("/auth/change-password", json=change, headers=old).status_code == 403
    change["current_password"] = creds["password"]
    new = {"Authorization": "Bearer " + client.post("/auth/change-password", json=change, headers=old).json()["access_token"]}
    assert client.get("/users/me", headers=old).status_code == 401
    assert client.get("/users/me", headers=new).status_code == 200
    assert client.post("/auth/login", json=creds).status_code == 401


def test_deleting_the_account_removes_its_data(client, mailbox):
    creds, auth = _account(client)
    client.post("/stylenotes", json={"title": "Mine"}, headers=auth)
    client.post("/planner/events", json={"title": "Dinner", "event_date": "2030-01-01"}, headers=auth)
    client.put("/closet/item/a", data={"data": "{}"}, headers=auth)
    client.post("/auth/email/send-code", headers=auth)
    with engine.connect() as conn:
        uid = conn.execute(text("SELECT id FROM users WHERE email = :e"), {"e": creds["email"]}).scalar_one()
    assert client.post("/auth/delete-account", json={"password": "wrong"}, headers=auth).status_code == 403
    assert client.post("/auth/delete-account", json={"password": creds["password"]}, headers=auth).status_code == 204
    assert client.get("/users/me", headers=auth).status_code == 401
    with engine.connect() as conn:
        for table in ("style_notes", "planner_events", "closet_records", "daily_usage", "email_codes"):
            assert conn.execute(text(f"SELECT count(*) FROM {table} WHERE user_id = :u"), {"u": uid}).scalar() == 0
    client.post("/auth/register", json=creds)
    assert client.get("/users/me", headers=auth).status_code == 401  # an old token never opens a new account


def test_closet_backup_comes_back_and_stays_private(client, auth):
    url = "/closet/item/a-1"
    # older apps still send a photo; it must not be stored
    assert client.put(url, data={"data": '{"name": "Tee"}'}, files={"photo": ("p", b"\xff\xd8\xff shirt")}, headers=auth).status_code == 204
    assert client.put(url, data={"data": '{"name": "Navy tee"}'}, headers=auth).status_code == 204
    assert client.get("/closet", headers=auth).json() == [
        {"kind": "item", "id": "a-1", "data": '{"name": "Navy tee"}'}]
    assert "photo" not in ClosetRecord.__table__.columns

    _, stranger = _account(client)
    assert client.get("/closet", headers=stranger).json() == []
    client.delete(url, headers=stranger)
    assert len(client.get("/closet", headers=auth).json()) == 1
    assert client.get("/closet").status_code == 401

    assert client.put("/closet/other/a", data={"data": "{}"}, headers=auth).status_code == 422
    assert client.put("/closet/item/a_b", data={"data": "{}"}, headers=auth).status_code == 422
    assert client.put(url, data={"data": "[]"}, headers=auth).status_code == 422
    assert client.delete(url, headers=auth).status_code == 204
    assert client.get("/closet", headers=auth).json() == []


def test_repeated_wrong_passwords_are_blocked(client):
    creds, _ = _account(client)
    for _ in range(10):
        assert client.post("/auth/login", json={**creds, "password": "wrong"}).status_code == 401
    assert client.post("/auth/login", json=creds).status_code == 429


def test_wrong_passwords_are_counted_in_redis_without_the_email(client, redis):
    creds, _ = _account(client)
    wrong = {**creds, "password": "wrong"}
    assert client.post("/auth/login", json=wrong).status_code == 401
    assert [n for n, _ in redis.values()] == [1] and creds["email"] not in str(redis)
    assert client.post("/auth/login", json=creds).status_code == 200 and not redis
    for _ in range(10):
        client.post("/auth/login", json=wrong)
    assert client.post("/auth/login", json=creds).status_code == 429
    cache._counts.clear()
    redis["down"] = True
    assert client.post("/auth/login", json=creds).status_code == 200


def test_a_picture_turn_holds_for_every_copy_of_the_server(client, auth, redis, monkeypatch):
    monkeypatch.setattr(outfits, "generate_picture", lambda *a: JPEG)
    monkeypatch.setattr(outfits, "MAX_WAIT", 0)
    assert _picture(client, auth).status_code == 200 and not redis  # given back
    turn = f"drawing:{client.get('/users/me', headers=auth).json()['id']}"
    redis[turn] = ("other server", 120)
    assert _picture(client, auth).status_code == 409
    assert redis == {turn: ("other server", 120)} and not outfits._drawing
    redis["down"] = True
    assert _picture(client, auth).status_code == 200


def test_a_newer_kind_of_hash_keeps_every_device_signed_in(client, monkeypatch):
    def stored(me):
        email = client.get("/users/me", headers=me).json()["email"]
        with engine.connect() as conn:
            return conn.execute(text("SELECT hashed_password FROM users WHERE email = :e"), {"e": email}).scalar()

    def login(creds):
        reply = client.post("/auth/login", json=creds)
        assert reply.status_code == 200
        return {"Authorization": "Bearer " + reply.json()["access_token"]}

    before = security._pwd_ctx.copy(schemes=["bcrypt", "argon2"])
    with monkeypatch.context() as patch:
        patch.setattr(security, "_pwd_ctx", before)
        creds, phone = _account(client)
    assert stored(phone).startswith("$2b$")
    tablet = login(creds)
    assert stored(phone) == stored(tablet) and stored(tablet).startswith("$argon2id$v=19$m=19456,t=2,p=1$")
    assert client.post("/auth/login", json={**creds, "password": "wrong"}).status_code == 401
    with monkeypatch.context() as patch:
        patch.setattr(security, "_pwd_ctx", before)
        laptop = login(creds)  # the version before reads it too, should an update be taken back
    assert all(client.get("/users/me", headers=device).status_code == 200 for device in (phone, tablet, laptop))
    change = {"current_password": creds["password"], "new_password": "battery-staple"}
    assert client.post("/auth/change-password", json=change, headers=laptop).status_code == 200
    assert [client.get("/users/me", headers=device).status_code for device in (phone, tablet, laptop)] == [401] * 3


def test_only_an_admin_sees_usage_and_gives_plus(client):
    (creds, me), (_, boss) = _account(client), _account(client)
    my_id = client.get("/users/me", headers=me).json()["id"]
    client.put("/users/me", json={"role": "admin"}, headers=me)
    assert client.get("/users/me", headers=me).json()["role"] == "user"
    plus = f"/admin/users/{my_id}/plus"
    for reply in (client.get("/admin/usage", headers=me), client.get("/admin/users", headers=me),
                  client.post(plus, json={"days": 30}, headers=me)):
        assert reply.status_code == 403
    assert client.get("/admin/usage").status_code == 401

    _sql(client, boss, "UPDATE users SET role = 'admin' WHERE id = :me")
    _used(client, me, "picture", 0, 3)
    usage = client.get("/admin/usage?days=2", headers=boss).json()
    assert len(usage["days"]) == 2 and usage["days"][0]["used"].keys() == usage["limits"].keys()
    assert usage["accounts"] >= 2
    [found] = client.get("/admin/users", params={"q": creds["email"].upper()}, headers=boss).json()
    assert (found["id"], found["plan"], found["pictures"]) == (my_id, "Free", 3)
    assert client.get("/admin/users", params={"q": "%"}, headers=boss).json() == []

    def give(days):
        return client.post(plus, json={"days": days}, headers=boss)

    give(30)
    left = datetime.fromisoformat(give(30).json()["plus_until"]) - datetime.now(timezone.utc).replace(tzinfo=None)
    assert timedelta(days=59) < left <= timedelta(days=60) and _my_plan(client, me)["plan"]["name"] == "Plus"
    assert give(0).json()["plan"] == "Free" and give(-1).status_code == 422
    assert client.post("/admin/users/999999/plus", json={"days": 1}, headers=boss).status_code == 404


def test_an_admin_stops_an_account_and_lets_it_in_again(client):
    (creds, me), (_, boss) = _account(client), _account(client)
    ids = [client.get("/users/me", headers=who).json()["id"] for who in (me, boss)]
    _sql(client, boss, "UPDATE users SET role = 'admin' WHERE id = :me")

    def stop(user_id, stopped, who=boss):
        return client.post(f"/admin/users/{user_id}/stopped", json={"stopped": stopped}, headers=who)

    assert stop(ids[1], True, me).status_code == 403 and client.get("/users/me", headers=boss).status_code == 200
    assert stop(ids[0], True).json()["role"] == "stopped"
    for reply in (client.get("/users/me", headers=me), client.post("/auth/login", json=creds)):
        assert reply.status_code == 403 and "stopped" in reply.json()["detail"]
    assert client.post("/auth/login", json={**creds, "password": "wrong"}).status_code == 401  # says nothing to strangers
    assert stop(ids[0], False).json()["role"] == "user" and client.get("/users/me", headers=me).status_code == 200
    assert stop(ids[1], True).status_code == 409 and stop(999999, True).status_code == 404


@pytest.mark.parametrize("url, thing", [("/planner/events", {"title": "Dinner", "event_date": "2027-01-0{}"}),
                                        ("/stylenotes", {"title": "Note {}", "body": "text"})])
def test_planner_and_notes_come_in_pages(client, url, thing):
    _, me = _account(client)
    for n in (3, 1, 2):
        assert client.post(url, json={k: v.format(n) for k, v in thing.items()}, headers=me).status_code == 201
    everything = {x["id"] for x in client.get(url, headers=me).json()}
    first = client.get(url, params={"limit": 2}, headers=me).json()
    rest = client.get(url, params={"limit": 2, "after": first[-1]["id"]}, headers=me).json()
    assert (len(first), len(rest)) == (2, 1) and {x["id"] for x in first + rest} == everything
    assert client.get(url, params={"limit": 501}, headers=me).status_code == 422


def test_picture_failure_reason_is_logged_without_the_token(monkeypatch, caplog):
    monkeypatch.setattr(image_service.settings, "CLOUDFLARE_ACCOUNT_ID", "acc")
    monkeypatch.setattr(image_service.settings, "CLOUDFLARE_API_TOKEN", "secret-token")
    refused = httpx.Response(403, text="Authentication error", request=httpx.Request("POST", "https://x.test"))
    monkeypatch.setattr(image_service.httpx, "post", lambda *a, **k: refused)
    with pytest.raises(image_service.AIServiceError):
        image_service.generate_picture([("top", "navy tee", None)], [])
    assert "403 Authentication error" in caplog.text
    assert "secret-token" not in caplog.text


JPEG = b"\xff\xd8\xff" + b"0" * 100


def _picture(client, auth):
    return client.post("/outfits/image", data={"slots": '[{"slot": "top", "description": "navy tee", "photo": 0}]'},
                       files=[("images", ("a.jpg", JPEG, "image/jpeg"))], headers=auth)


def _all_pictures_today():
    with engine.connect() as conn:
        return conn.execute(text("SELECT count FROM daily_usage WHERE user_id = 0 AND kind = 'picture'")).scalar() or 0


def test_pictures_are_limited_per_person_and_for_everybody(client, auth, monkeypatch):
    def fail(*_, **__):
        raise groq_service.AIServiceError("no picture")

    monkeypatch.setattr(plans, "FREE", replace(plans.FREE, pictures_day=2))
    before = _all_pictures_today()
    monkeypatch.setattr(outfits, "generate_picture", fail)
    assert [_picture(client, auth).status_code for _ in range(3)] == [502] * 3  # a failed picture does not count
    assert _all_pictures_today() == before
    monkeypatch.setattr(outfits, "generate_picture", lambda *_, **__: JPEG)
    assert [_picture(client, auth).status_code for _ in range(3)] == [200, 200, 429]
    assert _all_pictures_today() == before + 2

    _, other = _account(client)
    monkeypatch.setattr(settings, "PICTURES_PER_DAY_TOTAL", before + 2)
    assert _picture(client, other).status_code == 429
    monkeypatch.setattr(settings, "PICTURES_PER_DAY_TOTAL", before + 3)
    assert _picture(client, other).status_code == 200


def _sql(client, headers, statement, **values):
    """Run [statement] with :me as this person's id."""
    me = client.get("/users/me", headers=headers).json()["id"]
    with engine.begin() as conn:
        conn.execute(text(statement), {"me": me, **values})


def _plus(client, headers, days):
    _sql(client, headers, "UPDATE users SET plus_until = :t WHERE id = :me", t=(datetime.now(timezone.utc) + timedelta(days=days)).strftime("%Y-%m-%d %H:%M:%S.%f"))


def _joined(client, headers, days_ago):
    _sql(client, headers, "UPDATE users SET created_at = :t WHERE id = :me",
         t=(datetime.now(timezone.utc) - timedelta(days=days_ago)).strftime("%Y-%m-%d %H:%M:%S.%f"))


def _used(client, headers, kind, days_ago, n):
    day = (datetime.now(timezone.utc) - timedelta(days=days_ago)).date().isoformat()
    _sql(client, headers, "INSERT INTO daily_usage (user_id, day, kind, count) VALUES (:me, :day, :kind, :n)", day=day, kind=kind, n=n)


def _my_plan(client, headers):
    return client.get("/users/me/plan", headers=headers).json()


def test_the_month_is_limited_until_somebody_has_plus(client, monkeypatch):
    _, me = _account(client)
    monkeypatch.setattr(outfits, "generate_picture", lambda *_, **__: JPEG)
    _joined(client, me, 5)  # the first month gives more
    _used(client, me, "picture", 5, 29)
    assert [_picture(client, me).status_code for _ in range(2)] == [200, 429]
    _joined(client, me, 35)
    assert _my_plan(client, me)["pictures_month"] == 30 and _picture(client, me).status_code == 429
    refused = _picture(client, me).json()["detail"]
    renews = datetime.now(timezone.utc).date() + timedelta(days=25)
    assert "this month's 10 pictures" in refused and f"on {renews.day} {renews:%B}" in refused
    _plus(client, me, days=1)
    assert _picture(client, me).status_code == 200
    mine = _my_plan(client, me)
    assert (mine["plan"]["name"], mine["pictures_month"], mine["pictures_today"], mine["suggestions_today"]) == ("Plus", 31, 2, 0)
    assert mine["month_ends"] == renews.isoformat() and mine["plus_until"]
    assert [(p["name"], p["price_month"], p["price_year"]) for p in mine["plans"]] == [("Free", 0, 0), ("Plus", 199, 1499)]
    _plus(client, me, days=-1)  # it ran out
    assert _picture(client, me).status_code == 429
    assert _my_plan(client, me)["plan"]["name"] == "Free"


def test_a_month_is_thirty_days_from_the_day_somebody_joined(client):
    _, me = _account(client)
    _used(client, me, "scan", 6, 12)
    limits = {}
    for days in (0, 29, 30, 36, 37, 60):
        _joined(client, me, days)
        mine = _my_plan(client, me)
        limits[days] = (mine["plan"]["scans_month"], mine["plan"]["pictures_month"], mine["scans_month"])
    assert limits == {0: (30, 30, 0), 29: (30, 30, 12), 30: (15, 10, 0), 36: (15, 10, 12), 37: (15, 10, 12), 60: (15, 10, 0)}


def test_everybody_together_has_a_limit_too(client, monkeypatch):
    (_, me), (_, other) = _account(client), _account(client)
    monkeypatch.setattr(outfits, "generate_outfit", lambda **_: {"slots": [{"slot": "top", "item_id": "a"}]})
    ask = lambda who: client.post("/outfits/suggest", json={"occasion": "work", "wardrobe_items": [SHIRT]}, headers=who)  # noqa: E731
    with engine.connect() as conn:
        before = conn.execute(text("SELECT count FROM daily_usage WHERE user_id = 0 AND kind = 'outfit'")).scalar() or 0
    monkeypatch.setattr(settings, "SUGGESTIONS_PER_DAY_TOTAL", before + 2)
    assert [ask(me).status_code for _ in range(3)] == [200, 200, 429]
    assert "You have used today's 2" in ask(me).json()["detail"]
    refused = ask(other)
    assert refused.status_code == 429 and "for everybody" in refused.json()["detail"]
    assert _my_plan(client, other)["suggestions_today"] == 0


def test_a_failed_suggestion_does_not_count(client, monkeypatch):
    _, me = _account(client)
    event = client.post("/planner/events", json={"title": "Dinner", "event_date": "2030-01-01"}, headers=me).json()["id"]

    def fail(**_):
        raise groq_service.AIServiceError("busy")

    for answer in (fail, lambda **_: {"slots": [{}]}):  # no answer, and one in the wrong shape
        monkeypatch.setattr(outfits, "generate_outfit", answer)
        for url in ("/outfits/suggest", f"/planner/events/{event}/outfit"):
            body = {"occasion": "work", "event_id": event, "wardrobe_items": [SHIRT]}
            assert client.post(url, json=body, headers=me).status_code == 502
    assert _my_plan(client, me)["suggestions_today"] == 0


def test_one_tip_a_day_and_a_failed_one_does_not_count(client, monkeypatch):
    _, me = _account(client)
    tips = ["", "Buy a belt.", "Buy a hat."]
    monkeypatch.setattr(wardrobe, "generate_ai_wardrobe_suggestion", lambda *_: tips.pop(0))
    ask = lambda: client.post("/wardrobe/analytics", json={"items": [SHIRT]}, headers=me).json()["ai_suggestion"]  # noqa: E731
    assert [ask() for _ in range(3)] == ["", "Buy a belt.", ""]


def test_the_same_request_twice_is_done_once(client):
    (_, me), (_, other) = _account(client), _account(client)
    note = lambda who, key, title="a": client.post("/stylenotes", json={"title": title}, headers={**who, **key})  # noqa: E731
    key = {"Idempotency-Key": "k1"}
    first, again = note(me, key), note(me, key)
    assert first.status_code == again.status_code == 201 and first.json() == again.json()
    assert note(other, key).json()["id"] != first.json()["id"]  # never somebody else's answer
    note(me, {"Idempotency-Key": "k2"})
    note(me, {})
    assert len(client.get("/stylenotes", headers=me).json()) == 3
    assert [note(me, {"Idempotency-Key": "k3"}, title).status_code for title in ("x" * 1000, "a")] == [422, 201]  # a refusal is not kept


def test_the_second_request_waits_for_the_first():
    """Two at the same moment, the way a double tap arrives; when the first one fails the second one runs with its own data."""
    runs = []

    async def slow(scope, receive, send):
        runs.append(await traffic.SameRequestOnce._read(receive))
        await asyncio.sleep(0.05)
        status = 500 if scope["path"] == "/fails" and len(runs) == 1 else 200
        await send({"type": "http.response.start", "status": status, "headers": []})
        await send({"type": "http.response.body", "body": b"%d" % len(runs)})

    async def both(path):
        runs.clear()
        transport = httpx.ASGITransport(app=traffic.SameRequestOnce(slow, max_body=100))
        async with httpx.AsyncClient(transport=transport, base_url="http://test") as http:
            ask = lambda: http.post(path, content=b"hello", headers={"Authorization": "me", "Idempotency-Key": "k"})  # noqa: E731
            return [(r.status_code, r.text) for r in await asyncio.gather(ask(), ask())]

    assert asyncio.run(both("/works")) == [(200, "1"), (200, "1")] and runs == [b"hello"]
    assert asyncio.run(both("/fails")) == [(500, "1"), (200, "2")] and runs == [b"hello"] * 2


def test_answers_are_not_kept_forever(monkeypatch):
    monkeypatch.setattr(traffic, "KEPT_ANSWERS", 2)

    async def answer(scope, receive, send):
        await send({"type": "http.response.start", "status": 200, "headers": []})
        await send({"type": "http.response.body", "body": b""})

    async def ask():
        once = traffic.SameRequestOnce(answer, max_body=100)
        async with httpx.AsyncClient(transport=httpx.ASGITransport(app=once), base_url="http://test") as http:
            for n in range(5):
                await http.post("/a", content=b"x", headers={"Authorization": "me", "Idempotency-Key": str(n)})
        return len(once._runs)

    assert asyncio.run(ask()) == 2


def test_one_internet_address_cannot_flood_the_server(client, monkeypatch):
    monkeypatch.setattr(settings, "REQUESTS_PER_MINUTE", 2)
    monkeypatch.setattr(settings, "RENDER", True)
    monkeypatch.setattr(traffic.time, "time", lambda: 6e9)  # a minute of its own that does not end
    ask = lambda address, path="/users/me": client.get(path, headers={"CF-Connecting-IP": address} if address else {}).status_code  # noqa: E731
    assert [ask("203.0.113.5") for _ in range(3)] == [401, 401, 429]
    assert ask("203.0.113.6") == 401 and ask("203.0.113.5", "/health") == 200
    assert [ask(f"2001:db8::{n}") for n in range(3)] == [401, 401, 429]  # one customer, many IPv6 addresses
    assert {ask(None) for _ in range(4)} == {401}  # nobody is locked out when the address is unknown


def test_the_free_plan_keeps_forty_pieces(client):
    _, me = _account(client)
    save = lambda kind, n: client.put(f"/closet/{kind}/{n}", data={"data": "{}"}, headers=me).status_code  # noqa: E731
    assert {save("item", n) for n in range(40)} == {204}
    assert [save("item", 40), save("item", 1), save("outfit", 1)] == [409, 204, 204]  # changing one and outfits still work
    assert client.put("/users/me", json={"plus_until": "2999-01-01T00:00:00", "plan": "Plus"}, headers=me).status_code == 200
    assert _my_plan(client, me)["plan"]["name"] == "Free"  # nobody can give it to themselves
    client.delete("/closet/item/1", headers=me)
    assert [save("item", 40), save("item", 41)] == [204, 409]
    _plus(client, me, days=30)
    assert save("item", 41) == 204
    _plus(client, me, days=-1)  # everything saved before stays and can be changed
    assert save("item", 41) == 204 and client.get("/users/me/plan", headers=me).json()["pieces"] == 41


def test_one_picture_at_a_time_per_person(client, auth, monkeypatch):
    me = client.get("/users/me", headers=auth).json()["email"]
    with engine.connect() as conn:
        my_id = conn.execute(text("SELECT id FROM users WHERE email = :e"), {"e": me}).scalar()
    monkeypatch.setattr(outfits, "generate_picture", lambda *_, **__: JPEG)
    monkeypatch.setattr(outfits, "MAX_WAIT", 0)
    monkeypatch.setattr(outfits, "_drawing", {my_id})
    assert _picture(client, auth).status_code == 409
    assert outfits._drawing == {my_id}  # the refused request must not end the running one's turn
    outfits._drawing.clear()
    assert _picture(client, auth).status_code == 200
    assert not outfits._drawing


def test_scans_suggestions_and_sign_ups_are_limited(client, auth, monkeypatch):
    monkeypatch.setattr(outfits, "generate_outfit", lambda **_: {"slots": [{"slot": "top", "item_id": "a"}]})
    monkeypatch.setattr(wardrobe, "find_pieces", lambda *_, **__: [])
    monkeypatch.setattr(settings, "SCANS_PER_DAY", 1)
    ask = {"occasion": "work", "wardrobe_items": [SHIRT]}
    assert [client.post("/outfits/suggest", json=ask, headers=auth).status_code for _ in range(3)] == [200, 200, 429]
    scan = {"image": ("a.jpg", JPEG, "image/jpeg")}
    assert client.post("/wardrobe/pieces", files=scan, headers=auth).status_code != 429
    assert client.post("/wardrobe/pieces", files=scan, headers=auth).status_code == 429
    monkeypatch.setattr(settings, "SIGN_UPS_PER_DAY", 1)
    refused = client.post("/auth/register", json={"email": "late@example.com", "password": "correct-horse"})
    assert refused.status_code == 429 and "tomorrow" in refused.json()["detail"]


def test_the_scans_of_a_month_are_limited_but_not_used_up_by_a_busy_service(client, monkeypatch):
    _, me = _account(client)
    scan = lambda: client.post("/wardrobe/pieces", files={"image": ("a.jpg", JPEG, "image/jpeg")}, headers=me)  # noqa: E731
    used = lambda: client.get("/users/me/plan", headers=me).json()["scans_month"]  # noqa: E731

    def busy(*_, **__):
        cause = groq_service.APIConnectionError(request=httpx.Request("POST", "https://example.com"))
        raise groq_service.AIServiceError("busy") from cause

    def nothing(*_, **__):
        raise groq_service.AIServiceError("No clothing found in the photo")

    monkeypatch.setattr(wardrobe, "find_pieces", busy)
    assert (scan().status_code, used()) == (502, 0)
    monkeypatch.setattr(wardrobe, "find_pieces", nothing)
    assert (scan().status_code, used()) == (502, 1)
    monkeypatch.setattr(plans, "FREE", replace(plans.FREE, scans_first_month=1))
    refused = scan()
    assert refused.status_code == 429 and "month" in refused.json()["detail"]
    _plus(client, me, days=1)
    assert (scan().status_code, used()) == (502, 2)


def test_too_much_data_is_refused(client, auth, monkeypatch):
    post = lambda url, **body: client.post(url, json=body, headers=auth).status_code  # noqa: E731
    assert post("/outfits/suggest", occasion="x" * 301, wardrobe_items=[SHIRT]) == 422
    assert post("/outfits/suggest", occasion="work", wardrobe_items=[SHIRT] * 3001) == 422
    assert post("/stylenotes", title="a", body="x" * 10001) == 422
    huge = {"image": ("a.jpg", JPEG + b"0" * (12 * 1024 * 1024), "image/jpeg")}
    assert client.post("/wardrobe/pieces", files=huge, headers=auth).status_code == 413
    monkeypatch.setattr(planner, "MAX_EVENTS", 1)
    monkeypatch.setattr(stylenotes, "MAX_NOTES", 1)
    assert [post("/planner/events", title="a", event_date="2027-01-01") for _ in range(2)] == [201, 409]
    assert [post("/stylenotes", title="a") for _ in range(2)] == [201, 409]


def test_the_second_try_waits_as_long_as_the_service_asks(monkeypatch):
    waits = []
    monkeypatch.setattr(groq_service.time, "sleep", waits.append)

    def refuse(after):
        def ask():
            cause = Exception("busy")
            cause.response = httpx.Response(429, headers={"retry-after": after} if after else {})
            raise groq_service.AIServiceError("busy") from cause
        return ask

    for after in ("4", "900", "soon", None):
        with pytest.raises(groq_service.AIServiceError):
            groq_service.twice("Test", refuse(after))
    assert waits == [4, groq_service.MAX_PAUSE, 0, 0]


def test_the_request_log_has_no_personal_data(client, auth, caplog):
    with caplog.at_level("INFO", logger="uvicorn.error"):
        client.delete("/closet/item/secret-id?query=red+dress", headers=auth)
    line = next(r.getMessage() for r in caplog.records if "closet" in r.getMessage())
    assert line.startswith("DELETE /closet/{kind}/{") and "secret" not in line and "dress" not in line


def _other(code):
    return "000000" if code != "000000" else "111111"


def test_a_forgotten_password_is_reset_with_the_mailed_code(client, mailbox):
    creds, old_auth = _account(client)
    ask = {"email": creds["email"]}
    known, unknown = client.post("/auth/forgot-password", json=ask), client.post("/auth/forgot-password", json={"email": "no@example.com"})
    assert (known.status_code, known.content) == (unknown.status_code, unknown.content) == (204, b"")
    assert [to for to, _ in mailbox] == [creds["email"]]
    with engine.connect() as conn:
        assert mailbox[0][1] not in str(conn.execute(text("SELECT * FROM email_codes")).all())  # only a hash is stored

    new = {**ask, "code": mailbox[0][1], "new_password": "another-horse"}
    assert client.post("/auth/reset-password", json={**new, "code": _other(new["code"])}).status_code == 403
    assert client.post("/auth/reset-password", json={**new, "email": "no@example.com"}).status_code == 403
    assert client.post("/auth/reset-password", json={**new, "new_password": "short"}).status_code == 422
    # a code to confirm the address must not open the account, and the other way round
    client.post("/auth/email/send-code", headers=old_auth)
    if mailbox[1][1] != new["code"]:
        assert client.post("/auth/reset-password", json={**new, "code": mailbox[1][1]}).status_code == 403

    reply = client.post("/auth/reset-password", json=new)
    fresh = {"Authorization": "Bearer " + reply.json()["access_token"]}
    assert client.get("/users/me", headers=fresh).json()["email_verified"] is True
    assert client.get("/users/me", headers=old_auth).status_code == 401  # other devices are signed out
    assert client.post("/auth/login", json={**creds, "password": "another-horse"}).status_code == 200
    assert client.post("/auth/reset-password", json=new).status_code == 403  # a code works once


def test_a_code_ends_after_five_tries_and_after_its_time(client, mailbox, monkeypatch):
    creds, _ = _account(client)
    ask = {"email": creds["email"]}
    new = {**ask, "new_password": "another-horse"}
    client.post("/auth/forgot-password", json=ask)
    for _ in range(5):
        assert client.post("/auth/reset-password", json={**new, "code": _other(mailbox[-1][1])}).status_code == 403
    assert client.post("/auth/reset-password", json={**new, "code": mailbox[-1][1]}).status_code == 403
    monkeypatch.setattr(email_service, "VALID_MINUTES", 0)
    client.post("/auth/forgot-password", json=ask)
    assert client.post("/auth/reset-password", json={**new, "code": mailbox[-1][1]}).status_code == 403


def test_an_address_is_confirmed_and_codes_are_limited(client, auth, mailbox, monkeypatch):
    assert client.get("/users/me", headers=auth).json()["email_verified"] is False
    client.put("/users/me", json={"email_verified": True}, headers=auth)
    assert client.get("/users/me", headers=auth).json()["email_verified"] is False  # not by the app's word
    monkeypatch.setattr(settings, "EMAILS_PER_DAY", 1)
    assert client.post("/auth/email/send-code", headers=auth).status_code == 204
    assert client.post("/auth/email/send-code", headers=auth).status_code == 429
    assert client.post("/auth/email/confirm", json={"code": _other(mailbox[0][1])}, headers=auth).status_code == 403
    assert client.post("/auth/email/confirm", json={"code": mailbox[0][1]}, headers=auth).status_code == 204
    assert client.get("/users/me", headers=auth).json()["email_verified"] is True


def test_a_mail_that_fails_is_not_counted_and_no_key_means_no_codes(client, auth, mailbox, monkeypatch):
    monkeypatch.setattr(settings, "EMAILS_PER_DAY", 1)
    working = email_service.httpx.post
    email_service.httpx.post = lambda *_, **__: httpx.Response(401, json={"message": "bad key"})
    assert client.post("/auth/email/send-code", headers=auth).status_code == 502
    email_service.httpx.post = working
    assert client.post("/auth/email/send-code", headers=auth).status_code == 204
    monkeypatch.setattr(settings, "EMAIL_API_KEY", "")
    assert client.post("/auth/email/send-code", headers=auth).status_code == 503
    assert client.post("/auth/forgot-password", json={"email": "no@example.com"}).status_code == 503
    assert client.get("/users/me", headers=auth).json()["email_verified"] is None


def test_the_closet_comes_in_pages(client, auth):
    for url in ("item/b", "outfit/a", "item/a", "feedback/x", "item/a-2"):
        client.put(f"/closet/{url}", data={"data": "{}"}, headers=auth)
    everything = client.get("/closet", headers=auth).json()
    pages, after = [], None
    while page := client.get("/closet", params={"limit": 2, **({"after": after} if after else {})}, headers=auth).json():
        assert len(page) <= 2
        pages += page
        after = f"{page[-1]['kind']}/{page[-1]['id']}"
    assert pages == everything and len(pages) == 5
    assert client.get("/closet?after=item", headers=auth).status_code == 422


def test_pictures_wait_for_a_free_place(client, monkeypatch):
    at_once, most, lock = 0, 0, threading.Lock()

    def draw(*_, **__):
        nonlocal at_once, most
        with lock:
            at_once += 1
            most = max(most, at_once)
        time.sleep(0.3)
        with lock:
            at_once -= 1
        return JPEG

    monkeypatch.setattr(outfits, "generate_picture", draw)
    people = [_account(client)[1] for _ in range(5)]

    def everybody():
        codes = []
        threads = [threading.Thread(target=lambda a=a: codes.append(_picture(client, a).status_code)) for a in people]
        [t.start() for t in threads]
        [t.join() for t in threads]
        return sorted(codes)

    assert everybody() == [200] * 5 and most == outfits.PICTURES_AT_ONCE
    monkeypatch.setattr(outfits, "MAX_WAIT", 0.1)
    assert everybody() == [200, 200, 200, 409, 409]
    monkeypatch.setattr(outfits, "MAX_WAIT", 25)
    assert everybody() == [200] * 5  # those who gave up left no place blocked


def test_an_older_database_gets_the_new_column_once(client):
    with engine.begin() as conn:
        for column in ("email_verified", "plus_until", "session_key", "role"):
            conn.execute(text(f"ALTER TABLE users DROP COLUMN {column}"))
        conn.execute(text("DELETE FROM database_updates"))
    create_and_update(engine)
    create_and_update(engine)
    assert {"email_verified", "plus_until", "session_key", "role"} <= {c["name"] for c in inspect(engine).get_columns("users")}


def _groq_says(monkeypatch, content):
    """Every question to the AI gets content(); the questions are in the list this returns."""
    asked = []

    def answer(**request):
        asked.append(request)
        message = types.SimpleNamespace(content=content())
        return types.SimpleNamespace(choices=[types.SimpleNamespace(message=message)])

    completions = types.SimpleNamespace(completions=types.SimpleNamespace(create=answer))
    monkeypatch.setattr(groq_service, "_groq", lambda: types.SimpleNamespace(chat=completions))
    return asked


@pytest.fixture
def redis(monkeypatch):
    """What Redis holds, as {name: (answer, seconds)}; "down" in it makes every command fail."""
    held = {}

    def post(url, json, timeout, headers):
        assert (url, headers["Authorization"]) == ("https://redis.test", "Bearer secret")
        if "down" in held:
            raise httpx.ConnectTimeout("too slow")
        if json[0] == "GET":
            result = held.get(json[1], (None,))[0]
        elif json[0] == "DEL":
            result = int(held.pop(json[1], None) is not None)
        elif json[0] == "EVAL":
            _, script, _, name, *args = json
            kept = held.get(name, (0,))[0]
            if script == cache._COUNT:
                held[name], result = (kept + 1, args[0]), kept + 1
            elif script == cache._CLAIM:
                result = int(name not in held)
                held.setdefault(name, tuple(args))
            else:
                assert script == cache._RELEASE
                result = int(kept == args[0] and held.pop(name) is not None)
        else:
            held[json[1]], result = (json[2], json[4]), "OK"
        return httpx.Response(200, json={"result": result}, request=httpx.Request("POST", url))

    monkeypatch.setattr(settings, "UPSTASH_REDIS_REST_URL", "https://redis.test")
    monkeypatch.setattr(settings, "UPSTASH_REDIS_REST_TOKEN", "secret")
    monkeypatch.setattr(cache, "httpx", types.SimpleNamespace(post=post))
    return held


def test_the_same_photo_is_read_once(client, redis, monkeypatch):
    piece = {"category": "top", "details": {"neckline": "polo collar"}}
    asked = _groq_says(monkeypatch, lambda: json.dumps({"pieces": [piece]}))

    def scan(me, photo=JPEG, **data):
        reply = client.post("/wardrobe/pieces", files={"image": ("a.jpg", photo, "image/jpeg")}, data=data, headers=me)
        assert reply.status_code == 200
        return reply.json()

    def scans_left(me):
        return _my_plan(client, me)["scans_month"]

    me, other = _account(client)[1], _account(client)[1]
    first, left = scan(me), scans_left(me)
    assert scan(me) == scan(other) == first and len(asked) == 1 and scans_left(me) == left
    assert [seconds for _, seconds in redis.values()] == [7 * cache.DAY]
    assert client.post("/wardrobe/pieces", files={"image": ("a.jpg", JPEG, "image/jpeg")}).status_code == 401
    scan(me, correction="it is a dress")
    scan(me, photo=JPEG + b"1")
    assert len(asked) == 3
    del piece["details"]  # an incomplete reading is not kept
    scan(me, photo=JPEG + b"2")
    scan(me, photo=JPEG + b"2")
    assert len(asked) == 5
    redis["down"] = True
    scan(me)
    assert len(asked) == 6


def test_the_same_closet_gets_its_tip_once(client, redis, monkeypatch):
    asked = _groq_says(monkeypatch, lambda: "Add a belt.")
    ask = lambda items: client.post("/wardrobe/analytics", json={"items": items}, headers=me).json()["ai_suggestion"]  # noqa: E731
    me = _account(client)[1]
    assert [ask([SHIRT]), ask([SHIRT])] == ["Add a belt."] * 2 and len(asked) == 1
    me = _account(client)[1]
    ask([SHIRT, {"id": "b", "category": "shoes"}])
    assert len(asked) == 2


def test_a_service_that_is_down_is_left_alone_for_a_while(monkeypatch):
    now, asked = [1000.0], []
    monkeypatch.setattr("app.core.breaker.time", types.SimpleNamespace(monotonic=lambda: now[0]))
    breaker = Breaker("test", was_down=lambda exc: isinstance(exc, OSError), limit=2, pause=30)

    def ask(error=None):
        def service():
            asked.append(error)
            if error:
                raise error
            return "answer"
        try:
            return breaker.call(service)
        except Exception as exc:
            return type(exc)

    ask(OSError()), ask(ValueError()), ask(OSError())  # a bad photo is not a service that is down
    assert ask() == "answer"
    ask(OSError()), ask(OSError())
    assert ask() is ServiceDown and len(asked) == 6
    now[0] += 31
    assert ask(OSError()) is OSError and ask() is ServiceDown
    now[0] += 31
    assert [ask(), ask()] == ["answer", "answer"]


def test_a_paused_service_costs_nobody_a_scan(client, auth, monkeypatch):
    monkeypatch.setattr(groq_service._vision, "_failures", groq_service._vision.limit)
    monkeypatch.setattr(groq_service._vision, "_closed_until", time.monotonic() + 60)
    before = _my_plan(client, auth)["scans_month"]
    photo = {"image": ("a.jpg", JPEG + b"paused", "image/jpeg")}
    assert client.post("/wardrobe/pieces", files=photo, headers=auth).status_code in (502, 503)
    assert _my_plan(client, auth)["scans_month"] == before


def test_a_log_line_is_json():
    record = logging.LogRecord("uvicorn.error", logging.INFO, "", 0, "GET %s", ("/x",), None)
    record.request = {"route": "/x", "status": 200}
    line = json.loads(telemetry.JsonLines().format(record))
    assert (line["level"], line["message"], line["route"], line["status"]) == ("INFO", "GET /x", "/x", 200)


def test_times_traces_and_logs_are_sent_without_personal_data():
    """In a process of its own, because it is set up once at the start."""
    received = {}

    class Receiver(BaseHTTPRequestHandler):
        def do_POST(self):
            body = self.rfile.read(int(self.headers["content-length"]))
            received[self.path] = received.get(self.path, b"") + body
            assert self.headers["authorization"] == "Basic abc"
            self.send_response(200)
            self.end_headers()

        def log_message(self, *_):
            pass

    receiver = ThreadingHTTPServer(("127.0.0.1", 0), Receiver)
    threading.Thread(target=receiver.serve_forever, daemon=True).start()
    script = """
import logging
logging.getLogger("uvicorn").setLevel("INFO")  # as uvicorn does
from fastapi.testclient import TestClient
from app.main import app
from app.services import groq_service
with TestClient(app) as client:
    me = {"email": "private@example.com", "password": "correct-horse"}
    client.post("/auth/register", json=me)
    client.delete("/closet/item/private-id?query=private", headers={"Authorization": "Bearer private"})
    client.get("/health")
def bad(): raise ValueError("private answer")
try: groq_service.twice("Tagging", bad)
except groq_service.AIServiceError: pass
try: groq_service._vision.call(bad)
except ValueError: pass
"""
    env = {**os.environ, "PYTHONPATH": str(Path(__file__).resolve().parents[1]), "OTEL_EXPORTER_OTLP_COMPRESSION": "none",
           "OTEL_EXPORTER_OTLP_ENDPOINT": f"http://127.0.0.1:{receiver.server_port}/otlp",
           "OTEL_EXPORTER_OTLP_HEADERS": "Authorization=Basic%20abc"}
    done = subprocess.run([sys.executable, "-c", script], cwd=tempfile.mkdtemp(), env=env, capture_output=True, text=True, timeout=60)
    receiver.shutdown()
    assert done.returncode == 0, done.stderr
    traces, times, logs = (received[f"/otlp/v1/{kind}"] for kind in ("traces", "metrics", "logs"))
    assert b"POST /auth/register" in traces and b"database INSERT" in traces and b"ask ai photos" in traces
    assert b"http.server.request.duration" in times and b"/closet/{kind}" in times and b"outside.call.duration" in times
    assert b"POST /auth/register 200" in logs and b"Tagging failed: ValueError" in logs
    everything = traces + times + logs
    assert b"private" not in everything and b"/health" not in everything
