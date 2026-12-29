"""Run by GitHub after the tests of a push to main: puts this version on Render, watches it for a few minutes and goes back
to the version before when it does not work. Needs RENDER_API_KEY; without it, it does nothing."""
import json
import os
import sys
import time
import urllib.error
import urllib.request

API = os.environ.get("RENDER_API", "https://api.render.com/v1")
SITE = os.environ.get("SITE", "https://stencilla.onrender.com")
PAUSE = float(os.environ.get("PAUSE", 10))  # seconds between two looks; the tests make it short
BUILD_LOOKS, WATCH_LOOKS, BROKEN = 150, 18, 4  # 25 minutes to build, 3 to watch, 4 bad looks in a row are not a hiccup
FAILED = {"build_failed", "update_failed", "pre_deploy_failed"}
REPLACED = {"canceled", "deactivated"}


def render(path: str, body: dict | None = None):
    """Asks Render; a short failure there is tried again, but only when nothing is changed by asking twice."""
    request = urllib.request.Request(API + path, None if body is None else json.dumps(body).encode(), {
        "Authorization": f"Bearer {os.environ['RENDER_API_KEY']}", "Content-Type": "application/json"})
    for tries_left in ((2, 1, 0) if body is None else (0,)):
        try:
            with urllib.request.urlopen(request, timeout=30) as answer:
                return json.loads(answer.read() or b"null")
        except OSError as exc:
            if not tries_left or getattr(exc, "code", 500) in (400, 401, 403, 404):
                sys.exit(f"Render answered {path.split('/')[-1]} with {exc}")
            time.sleep(PAUSE)


def status_of(path: str) -> int:
    try:
        with urllib.request.urlopen(SITE + path, timeout=60) as answer:  # asleep, the free server needs up to a minute
            return answer.status
    except urllib.error.HTTPError as exc:
        return exc.code
    except OSError:
        return 0


def works() -> bool:
    """The server, its database and the sign-in check."""
    seen = [status_of(path) for path in ("/health", "/health/db", "/users/me/plan")]
    if seen != [200, 200, 401]:
        print("Not as expected (server, database, sign-in):", seen, flush=True)
    return seen == [200, 200, 401]


def stays_up() -> bool:
    """False after BROKEN bad looks in a row."""
    bad = 0
    for _ in range(WATCH_LOOKS):
        bad = 0 if works() else bad + 1
        if bad == BROKEN:
            return False
        time.sleep(PAUSE)
    return bad == 0 or works()


def deploys(service: str) -> list[dict]:
    return [each["deploy"] for each in render(f"/services/{service}/deploys?limit=50")]


def wait_until_live(service: str, deploy_id: str) -> str:
    for _ in range(BUILD_LOOKS):
        status = render(f"/services/{service}/deploys/{deploy_id}")["status"]
        if status == "live" or status in FAILED | REPLACED:
            return status
        time.sleep(PAUSE)
    return "not ready in time"


def main(commit: str) -> str | None:
    """What went wrong, or None."""
    service = next((s["service"]["id"] for s in render("/services?limit=100")
                    if s["service"].get("serviceDetails", {}).get("url") == SITE), None)
    if not service:
        return f"This Render key does not show the server {SITE}."
    worked_before = works() or works()

    def of_this_commit():
        return next((d for d in deploys(service) if (d.get("commit") or {}).get("id") == commit), None)

    deploy = of_this_commit()  # Render may have started it by itself
    if deploy and deploy["status"] == "live":
        worked_before = True  # what was just seen is already the new version
    if not deploy:
        deploy = render(f"/services/{service}/deploys", {"commitId": commit}) or {}
        for _ in range(12):  # a queued one has no number yet
            if deploy.get("id"):
                break
            time.sleep(PAUSE)
            deploy = of_this_commit() or {}
        else:
            return "Render did not start the update. The version before still runs."
    status = wait_until_live(service, deploy["id"])
    if status in REPLACED:
        print("A newer update took over; that one is checked by its own run.")
        return None
    if status != "live":
        return f"The update did not start ({status}). The version before still runs."
    print("The new version is live. Watching it.", flush=True)
    if stays_up():
        print("The new version works.")
        return None
    if not worked_before:
        return "The server does not work, but it did not work before this update either. Nothing was changed back."
    now = deploys(service)
    if next((d["id"] for d in now if d["status"] == "live"), None) != deploy["id"]:
        return "The server does not work, but another version is live by now. Nothing was changed back."
    before = next((d for d in now if d["status"] == "deactivated" and (d.get("commit") or {}).get("id") != commit), None)
    if not before:
        return "The new version does not work and there is no version before to go back to."
    back = render(f"/services/{service}/rollback", {"deployId": before["id"]})
    status = wait_until_live(service, back["id"])
    ok = status == "live" and (works() or stays_up())
    return ("The new version did not work. "
            + (f"The version before ({before['commit']['id'][:7]}) is back and works." if ok else
               f"Going back to the version before did not help ({status}). Please look at Render now."))


if __name__ == "__main__":
    if not os.environ.get("RENDER_API_KEY"):
        print("::notice::RENDER_API_KEY is not set in the repository's secrets, so the update is not checked.")
    elif problem := main(os.environ["GITHUB_SHA"]):
        print(f"::error::{problem}")
        sys.exit(1)
