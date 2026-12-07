# Copyright (C) 2026 lavinhoque33
# Licensed under the GNU General Public License v3.0 or later.
# Written by lavinhoque33, 2026-12-04.

"""Check that a patched Music APK links the Miniplayer settings page from Player and ships Morphe's glass defaults.

The Reseam settings screen lists a page's links itself: a child page is shown right after the row named by its
``after`` key, or first when that row is not on the parent page. This script repeats that rule on the packaged
``settings.json`` so a dropped link, an empty page or a changed default is caught without a device.
"""

from argparse import ArgumentParser
import json
from pathlib import Path
from zipfile import ZipFile


ASSETS = "assets/reseam/rvx-lavin"
PLAYER = "revanced_preference_screen_player"
MINIPLAYER = "morphe_music_miniplayer_screen"

# Morphe v1.62.0 music/settings/Settings.java, miniplayer and navigation bar glass.
MORPHE_GLASS_DEFAULTS = {
    "morphe_music_miniplayer_glass": False,
    "morphe_music_miniplayer_glass_merge_navigation_bar": False,
    "morphe_music_miniplayer_glass_opacity": 25.0,
    "morphe_music_miniplayer_glass_blur": 20.0,
    "morphe_music_miniplayer_glass_rim": 50.0,
    "morphe_music_miniplayer_glass_light": False,
    "morphe_music_miniplayer_glass_album_tint": True,
    "morphe_music_miniplayer_glass_spinning_artwork": False,
    "morphe_music_miniplayer_glass_hide_progress_bar": False,
    "morphe_music_miniplayer_glass_corner_radius": 18.0,
    "morphe_music_miniplayer_glass_artwork_padding": 7.0,
    "morphe_music_navigation_bar_glass": False,
    "morphe_music_navigation_bar_glass_opacity": 20.0,
    "morphe_music_navigation_bar_glass_blur": 20.0,
    "morphe_music_navigation_bar_glass_rim": 50.0,
    "morphe_music_navigation_bar_glass_light": False,
    "morphe_music_navigation_bar_glass_album_tint": False,
    "morphe_music_navigation_bar_glass_hide_indicator": False,
    "morphe_music_navigation_bar_glass_height": 100.0,
    "morphe_music_navigation_bar_glass_width": 100.0,
    "morphe_music_navigation_bar_glass_button_spacing": 48.0,
}


def require(condition, message):
    if not condition:
        raise ValueError(message)


def page_rows(schema, page_id):
    """The rows the settings screen draws for a page, as ("setting" | "link", id) in order."""
    sections = [section for section in schema["sections"] if (section["page"] or "") == page_id and section["settings"]]
    keys = {row["key"] for section in sections for row in section["settings"]}
    children = [page for page in schema["pages"] if (page.get("parent") or "") == page_id]
    rows = [("link", page["id"]) for page in children if page.get("after") not in keys]
    for section in sections:
        for row in section["settings"]:
            rows.append(("setting", row["key"]))
            rows.extend(("link", page["id"]) for page in children if page.get("after") == row["key"])
    return rows


def defaults(schema):
    found = {row["key"]: row.get("default") for row in schema["stored"]}
    for section in schema["sections"]:
        found.update({row["key"]: row.get("default") for row in section["settings"]})
    return found


def read_schema(apk):
    """The packaged schema and a function resolving a title or summary to its default text."""
    with ZipFile(apk) as archive:
        schema = json.loads(archive.read(f"{ASSETS}/settings.json"))
        tables = {ref["table"] for page in schema["pages"] for ref in (page["title"], page.get("summary"))
                  if ref and "table" in ref}
        strings = {table: json.loads(archive.read(f"{ASSETS}/strings/{table}/default.json")) for table in tables}
    return schema, lambda ref: strings[ref["table"]][ref["name"]]


def check(apk):
    schema, text = read_schema(apk)
    pages = {page["id"]: page for page in schema["pages"]}
    miniplayer = pages.get(MINIPLAYER)
    require(miniplayer is not None, "the Miniplayer page is not in the schema")
    require(miniplayer.get("parent") == PLAYER, f"the Miniplayer page hangs under {miniplayer.get('parent')}")
    require(text(miniplayer["title"]) == "Miniplayer" and bool(text(miniplayer["summary"])),
            "the Miniplayer page title or summary is missing")
    require(any(kind == "setting" for kind, _ in page_rows(schema, MINIPLAYER)), "the Miniplayer page has no rows")

    player = page_rows(schema, PLAYER)
    require(("link", MINIPLAYER) in player, "the Player page has no Miniplayer link")
    page = pages[PLAYER]
    while page.get("parent"):
        require(("link", page["id"]) in page_rows(schema, page["parent"]), f"{page['id']} is not linked")
        page = pages[page["parent"]]
    require(("link", page["id"]) in page_rows(schema, ""), f"{page['id']} is not linked from the root")

    shipped = defaults(schema)
    mismatched = {key: (shipped[key], expected) for key, expected in MORPHE_GLASS_DEFAULTS.items()
                  if key in shipped and shipped[key] != expected}
    require(not mismatched, f"glass defaults differ from Morphe (shipped, Morphe): {mismatched}")
    glass = sorted(key for key in MORPHE_GLASS_DEFAULTS if key in shipped)

    index = player.index(("link", MINIPLAYER))
    around = [f"{kind}:{name}" for kind, name in player[max(index - 1, 0):index + 2]]
    print(f"{apk.name}: Player → {text(miniplayer['title'])}; Player rows {around}; "
          f"{len(glass)} of {len(MORPHE_GLASS_DEFAULTS)} glass defaults shipped, all equal to Morphe")


if __name__ == "__main__":
    parser = ArgumentParser(description="Check the Miniplayer page link and glass defaults of patched Music APKs.")
    parser.add_argument("apks", nargs="+", type=Path)
    for apk in parser.parse_args().apks:
        check(apk)
