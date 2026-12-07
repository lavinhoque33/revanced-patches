# Modified by lavinhoque33, 2026-12-04.

from argparse import ArgumentParser
import json
from pathlib import Path
from zipfile import ZipFile


ASSETS = "assets/reseam/rvx-lavin"
MISC = "revanced_preference_screen_misc"
SWITCH = "morphe_music_android_auto_downloaded_playlists"
DOWNLOAD_METHOD = "morphe_music_download_method_selector"


def require(condition, message):
    if not condition:
        raise ValueError(message)


def check(apk, grouped):
    with ZipFile(apk) as archive:
        schema = json.loads(archive.read(f"{ASSETS}/settings.json"))
        strings = {}

        def text(ref):
            table = ref["table"]
            if table not in strings:
                strings[table] = json.loads(archive.read(f"{ASSETS}/strings/{table}/default.json"))
            return strings[table][ref["name"]]

        pages = {page["id"]: page for page in schema["pages"]}
        matches = [(section["page"], row) for section in schema["sections"]
                   for row in section["settings"] if row["key"] == SWITCH]
        require(len(matches) == 1, "expected one visible Android Auto switch")
        page_id, row = matches[0]
        page = pages.get(page_id)
        require(page_id == MISC and page is not None and not page.get("parent"),
                "the Android Auto switch must be on a reachable root page")
        title = text(page["title"])
        heading = text(page["heading"]) if page.get("heading") else None
        expected_route = ("Miscellaneous", "Advanced") if grouped else (None, "Miscellaneous")
        require((heading, title) == expected_route, f"unexpected route: {(heading, title)}")
        methods = [(section["page"], setting) for section in schema["sections"]
                   for setting in section["settings"] if setting["key"] == DOWNLOAD_METHOD]
        expected_downloads = "revanced_settings_screen_downloads" if grouped else MISC
        require(len(methods) == 1 and methods[0][0] == expected_downloads,
                "the APK does not have the expected full/minimal downloads layout")
        require(row["type"] == "toggle" and row["default"] is True and row["restart"] is False,
                "the switch must default to on and apply without restarting")
        require(set(row["code"]) == {"enabled", "change"}, "switch availability or live-change callback missing")
        require(text(row["title"]) == "Android Auto downloaded playlists" and bool(text(row["summary"])),
                "the Android Auto switch title or summary is missing")
        has_icon = bool((row.get("icon") or {}).get("paths"))
        method_has_icon = bool((methods[0][1].get("icon") or {}).get("paths"))
        require(has_icon and method_has_icon if grouped else has_icon == method_has_icon,
                "the switch icon must follow the installed preference icon layout")
        print(" → ".join(part for part in (heading, title, text(row["title"])) if part))


if __name__ == "__main__":
    parser = ArgumentParser(description="Check the Android Auto switch routes in two patched Music APKs.")
    parser.add_argument("full_defaults", type=Path)
    parser.add_argument("minimal_auto_downloads", type=Path)
    args = parser.parse_args()
    check(args.full_defaults, grouped=True)
    check(args.minimal_auto_downloads, grouped=False)
