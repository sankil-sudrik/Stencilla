"""Make the studio pictures of every body shape and build in backend/app/assets from the six in scripts/mannequin.

Run it only when those pictures or the numbers below change:  pip install pillow numpy  &&  python scripts/make_mannequins.py
"""
from concurrent.futures import ProcessPoolExecutor
from pathlib import Path

import numpy as np
from PIL import Image

ROOT = Path(__file__).parent.parent
ASSETS = ROOT / "backend/app/assets"
ZOOM = 3  # work larger than the result, so edges stay smooth
MIDDLE = 187.5
# Height in the picture of: chin, neck, shoulders, armpits, waist, hips, knees, floor
HEIGHTS = {
    "male": {"full": (90, 112, 135, 178, 213, 250, 355, 450),
             "upper": (106, 135, 166, 225, 272, 322, 464, 592),
             "lower": (-125, -93, -60, 2, 52, 105, 257, 393)},
    "female": {"full": (90, 112, 130, 163, 197, 250, 355, 450),
               "upper": (106, 135, 160, 203, 248, 322, 464, 592),
               "lower": (-125, -93, -66, -27, 25, 105, 257, 393)},
}
# Half widths of shoulders, chest, waist and hips, as drawn in the app's profile (BodyFigures.kt)
SHAPES = {
    "female": {"hourglass": (.105, .088, .064, .105), "triangle": (.088, .074, .070, .114), "rectangle": (.095, .080, .074, .088),
               "inverted_triangle": (.122, .096, .070, .080), "oval": (.100, .100, .112, .104)},
    "male": {"trapezoid": (.126, .102, .076, .084), "rectangle": (.110, .092, .086, .088), "inverted_triangle": (.142, .112, .072, .076),
             "triangle": (.100, .088, .096, .106), "oval": (.112, .106, .122, .106)},
}
DRAWN = {"male": "trapezoid", "female": "hourglass"}  # the shapes in scripts/mannequin
PIT = {"male": 1.2, "female": 1.03}  # from the middle to where the arm meets the chest, in armpit-to-waist heights
BUILDS = {"slim": (.94, .90, .88, .91), "average": (1, 1, 1, 1), "full": (1.07, 1.13, 1.22, 1.14)}
STRENGTH = {"male": .65, "female": .9}  # how much of the difference between two shapes is shown
WIDEST = {"male": (1.2, 1.25, 1.42, 1.28), "female": (1.2, 1.25, 1.7, 1.28)}  # wider than this, the arms would have to stand away from the body


def body(picture):
    """Per row: half width of the torso (or of both legs together) and the distance at which the arms begin."""
    mask = np.abs(picture - picture[15, 15]).sum(2) > 28
    middle = int(MIDDLE * ZOOM)
    torso, arms = np.zeros(len(mask)), np.full(len(mask), np.nan)
    for y, row in enumerate(mask[:, middle:]):
        edges = np.flatnonzero(np.diff(np.r_[0, row.astype(int), 0]))
        parts = [(a, b) for a, b in zip(edges[::2], edges[1::2]) if b - a > 4 * ZOOM]
        if parts:
            torso[y] = parts[0][1]
            if len(parts) > 1:
                arms[y] = parts[1][0]
    return torso, arms


def soft(values, size=24 * ZOOM + 1):
    """Round off the corners between the heights."""
    return np.convolve(np.pad(values, size // 2, mode="edge"), np.ones(size) / size, mode="valid")


def reshape(bare, picture, gender, view, widths):
    """Widen or narrow the body row by row. The arms keep their width and move aside."""
    chin, neck, shoulders, armpits, waist, hips, knees, floor = (h * ZOOM for h in HEIGHTS[gender][view])
    rows = np.arange(len(picture))
    s, c, w, h = widths
    scale = soft(np.interp(rows, [chin, shoulders, armpits, waist, hips, knees, floor], [1, s, c, w, h, 1 + (h - 1) * .6, 1]))
    torso, arms = body(bare)
    pit = PIT[gender] * (waist - armpits)
    hanging = np.flatnonzero(~np.isnan(arms) & (rows > armpits) & (rows < knees))
    first, last = hanging[0], hanging[-1]
    arms = np.interp(rows, [min(armpits, first - 1), *hanging, last + 12 * ZOOM], [pit, *arms[hanging], arms[last]])
    gap = np.interp(rows, [min(armpits, first - 1), first], [0, arms[first] - torso[first]])  # opens slowly, or the arm gets a step
    torso = np.where(rows < first, np.minimum(arms, pit) - gap, torso)
    arms[last + 12 * ZOOM:] = np.nan  # only background beside the legs
    shift = np.interp(rows, [shoulders, armpits], [pit * (s - 1), pit * (c - 1)])
    apart = (rows >= first) & (rows <= last)
    down = np.maximum(rows - armpits, 1)
    # Turn the arms outwards just enough to stay clear of the waist and hips
    need = (torso * scale + np.minimum(arms - torso, 2 * ZOOM) - arms - shift)[apart] / down[apart]
    turn = max(0, need[down[apart] > 12 * ZOOM].max(initial=0))
    shift = shift + np.where(rows < armpits, 0, turn * down)
    # Where the chest still reaches the arm, the arm moves aside over a longer stretch, or it gets a step
    push = np.where(apart, np.maximum(torso * scale - arms - shift, 0), 0)
    near = 12 * ZOOM
    shift = soft(shift + np.lib.stride_tricks.sliding_window_view(np.pad(push, near), 2 * near + 1).max(1))

    x = np.arange(picture.shape[1]) - MIDDLE * ZOOM
    result = np.empty_like(picture)
    for y in rows:
        if np.isnan(arms[y]):
            source = np.abs(x) / scale[y]
        else:
            source = np.interp(np.abs(x), [0, torso[y] * scale[y], max(arms[y] + shift[y], torso[y] * scale[y] + .01), 9999],
                               [0, torso[y], arms[y], arms[y] + 9999 - max(arms[y] + shift[y], torso[y] * scale[y] + .01)])
        at = np.clip(np.sign(x) * source + MIDDLE * ZOOM, 0, len(x) - 1)
        for channel in range(3):
            result[y, :, channel] = np.interp(at, np.arange(len(x)), picture[y, :, channel])
    return result


def half(picture):
    """The mannequin of the upper view without legs: it ends at the hips, on a metal stand. Long coats still fit in the picture."""
    height, width, _ = picture.shape
    y, x = np.mgrid[0:height, 0:width] / ZOOM
    side = np.abs(x - MIDDLE)
    hips = soft(body(picture)[0], 9)[:, None] / ZOOM
    end = 326 + 7 * np.sqrt(np.clip(1 - (side / hips[326 * ZOOM]) ** 2, 0, 1))
    picture = picture * (1 - .3 * np.exp(-((y - end) / 3.5) ** 2) * np.clip(hips - side, 0, 1))[..., None]  # the rounded lower edge
    below = (np.clip((y - end) * ZOOM, 0, 1) * (side < hips + 5))[..., None]
    picture = picture * (1 - below) + picture[:, 6:7] * below

    def metal(inside, across):
        nonlocal picture
        inside = np.clip(inside * ZOOM, 0, 1)[..., None]
        light = (165 + 65 * np.exp(-((across + .3) / .3) ** 2) - 45 * across ** 2)[..., None]
        picture = picture * (1 - inside) + light * inside

    metal((1 - np.hypot((x - MIDDLE) / 36, (y - 484) / 5)) * 5, (x - MIDDLE) / 36)
    metal(np.where(y > end, np.minimum(4 - side, 484 - y), -1), np.clip((x - MIDDLE) / 4, -1, 1))
    return picture


def make(gender, view):
    name = "" if gender == "male" else "female-"
    small = Image.open(ROOT / f"scripts/mannequin/{name}{view}.jpg").convert("RGB")
    picture = np.asarray(small.resize((small.width * ZOOM, small.height * ZOOM), Image.LANCZOS)).astype(float)
    look, dressed = ("half", half(picture)) if view == "upper" else (view, picture)  # a top alone needs no legs

    def save(name, made):
        image = Image.fromarray(made.clip(0, 255).astype("uint8"))
        image.resize(small.size, Image.LANCZOS).save(ASSETS / f"{name}-{look}.jpg", quality=88, optimize=True)

    if gender == "male":
        save("standard", dressed)
    drawn = np.array(SHAPES[gender][DRAWN[gender]])
    for shape, widths in SHAPES[gender].items():
        for build, factor in BUILDS.items():
            widths_now = np.minimum((np.array(widths) / drawn) ** STRENGTH[gender] * factor, WIDEST[gender])
            save(f"{gender}-{shape}-{build}", reshape(picture, dressed, gender, view, widths_now))


if __name__ == "__main__":
    ASSETS.mkdir(exist_ok=True)
    with ProcessPoolExecutor(6) as pool:
        list(pool.map(make, *zip(*((g, v) for g in HEIGHTS for v in HEIGHTS[g]))))
