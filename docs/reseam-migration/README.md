# Reseam migration: experimental branch

Modified by lavinhoque33, 2026-12-04.

**Status: revived by the owner on 2026-12-03; stages 0–3 done, with production v1.60.0 ported; stage 4 is next.**
The fork's releases stay on Morphe (`rvx-latest`). Never merge this branch into `rvx-latest`, and never publish a
bundle, tag or release from it until the owner approves the cutover.

- **Branch base:** anddea v5.0.0-dev.1 `3c2620137`, the first anddea release on Reseam. The migration commit is
  `9d2d12975` "refactor: Migrate to Reseam patcher": 4,826 files, +175k / −202k lines.
- **Fork reference:** `rvx-latest` at `33e79b2a6` (v1.58.0 code). The common base with anddea is `cb4e35f7d`
  (anddea v4.4.0-dev.9).
- **Asked in:** [#123](https://github.com/lavinhoque33/revanced-patches/issues/123).

Files here:
- `fork-inventory.md`: every fork change since `cb4e35f7d`, by feature area, with port difficulty and stage.
- `api-mapping.md`: Morphe → Reseam translation table, with anddea's file pairs as examples and the gaps.
- `tooling-distribution.md`: build, release, feed, builder and root modules, users, privacy and license.
- `trial-merge/`: the conflicts of a trial merge of anddea v5 into the fork, done in a throwaway clone.

The reports were written in the local workspace. Their paths are relative to the project folder
(`A youtube rvx/`, with `PROGRESS.md` and `work/`), not to this repository.

## Verdict

- **Size: big.** The port touches the fork's whole delta, about 15 times Batch B (129 files). Every feature needs
  device verification again.
- **Feasible**, with one hard gate: root (mount) installs.
- **Strategy:** start from pinned anddea v5 (this branch) and re-apply the fork area by area. Do not merge
  `origin/dev` into the fork: the trial merge gives 1,281 conflicted files.
- **Morphe stays the production line** until a Reseam pilot passes root, settings migration and playback parity.

## Numbers

| Measure | Value |
|---|---|
| Fork commits on top of anddea v4.4.0-dev.9 | 702 |
| Files changed (non-test / test) | 1,987 (1,644 / 343), +261k / −35k lines |
| Kotlin patch sources (API rewrite) | 369 files, +49k / −9k |
| Java/Kotlin extension sources (mostly move-only) | 777 files, +129k / −19k |
| Resources, protos, manifests | 467 files |
| Unit tests | 464 test classes, ~5,395 tests; 95 sources use Robolectric, 17 of 21 patch tests use Morphe/dexlib |
| Trial merge | 1,281 conflicted files: 865 file location, 258 modify/delete, 139 content, 25 rename/delete, 4 rename/rename |
| Fork deletions that v5 still has | 35 of 37, e.g. the legacy `DownloadsPatch` and `DownloadedMarkFilter`: they must stay removed |

Largest areas, by non-test files and trial conflicts:
- Music downloads and offline: 213 files, 270 conflicts.
- YouTube player: 220 files, 200 conflicts.
- Branding and icons: 217 files, 30 conflicts.
- YouTube misc.: 147 files, 104 conflicts.
- Shared framework: 123 files, 82 conflicts.
- Settings host: 103 files, 102 conflicts.

Downloads, crossfade and Android Auto together: 512 files, 409 conflict records.

## Gates and risks

1. **Root mount (blocker).** In mount mode Reseam drops every patch that changes the manifest, and every patch that
   depends on one.
   - anddea#1967: Reseam Manager Mount applies 0 patches, because the settings patch edits the manifest.
   - The builder's root modules need the same proof.
   - A settings dependency graph without manifest edits is required.
2. **Settings data.** Storage moves from `revanced.xml` to `reseam.<bundle>.xml`. Backups move from flat `.txt` to
   JSON with a bundle name.
   - anddea's `SettingsMigration` covers anddea's keys only.
   - Fork-only settings, the download libraries and a rollback need their own migration and tests.
3. **Silent hook differences.**
   - Reseam's access flags match a subset, while Morphe's match exactly.
   - Point hooks tell branch arrivals apart from fall-through.
   - A clean patch run does not prove that a hook landed in the right place. Each hook needs runtime proof.
4. **Extensions.**
   - Reseam's D8 setup targets API 26, while the fork has an API-21 legacy-theme path.
   - Duplicate extension classes are rejected.
   - The optional offline-player DEX needs a check.
5. **Patch options.** File-path options accept folders only. This affects translation and icon ZIP imports.
6. **Injected runtime.** Every patched app gets Reseam's runtime, which includes automatic crash collection.
   - Reports stay on the device (up to 10, with up to 2,000 logcat lines each).
   - They are handed to Reseam Manager over local IPC; no upload client was found.
   - This needs an owner decision on privacy.
7. **Users.** Morphe Manager cannot load `.reseam` bundles.
   - Users switch to Reseam Manager or UP Manager and patch again.
   - An update in place needs the same package and the same APK signing key.
   - A new Ed25519 bundle-signing key is needed.
8. **Stability.**
   - The Reseam engine had 8 releases in 15 days, and Manager 1.0 shipped on 2026-11-19.
   - A bundle loads only on its own release line (major version).
   - anddea v5 has open regressions: #1967 (root) and #1969 (Shorts flyout crash).
9. **License.** The AGPL-3.0 runtime goes into patched apps.
   - Keep "Copyright (C) 2026 Reseam contributors".
   - Never present the fork as Reseam; there are no trademark rights.
10. **Double work.** While the port runs, every fix on the Morphe line must also land on the Reseam line.

## Advantages

- anddea's fixes and features become mergeable again. anddea's dev is Reseam-only, so on Morphe every upstream
  change is a hand port.
- **Safer hooks:** a typed code API (`before`, `after`, `redirectTo`, `reserveLocal`, captures). It removes the
  hand-counted indices and register juggling behind earlier verifier failures.
- **Better code lookup:** target `explain` and `rankBy`, call indexes, and `bind` paths for obfuscated objects.
- **Settings and resources:** a settings schema with translations, icons and dynamic choices, and resource edits
  without a decode and rebuild.
- **Faster patching:** the engine is written in Rust.
- **Signed bundles:** Reseam Manager updates them automatically, and UP Manager loads both formats.

Lost or harder:
- Ports of Morphe features need a translation to the Reseam API. The owner's policy is to port Morphe feature
  candidates.
- Morphe Manager users have to move.

## Stage 0 result

Owner decisions: bundle `rvx-lavin`, engine, CLI and Gradle plugin 1.4.0, crash collection kept for the pilot (to be
decided before any public release), test keys now and the production key at cutover, package names `anddea.youtube`
and `anddea.youtube.music` kept for in-place updates. Root is proven on a Magisk emulator first, the Moto later.
Superseded on 2026-12-07: the Reseam branch defaults to `com.lavin33.rvx.youtube(.music)`, and a Legacy preset keeps
the `anddea` names. Morphe keeps `anddea`.

Ported: a mount-safe YouTube settings host (stock settings row opens the Reseam panel, no manifest edits), the
offline player host moved out of the settings dependency, YouTube Disable "Continue watching?" prompt and Hide Shorts
dimming, Music Settings shortcut and Disable audio ducking, and a one-time migration of those four settings from
`revanced.xml`.

Host results (test bundle `v0.0.0-stage0-int`, 2,604 `shared/common` tests passing):

| App and version | Normal install | Mount |
|---|---|---|
| YouTube 21.39.525 | 90 | 86 (was 0) |
| YouTube 20.05.46 | 90 | 86 |
| YouTube Music 9.40.51 | 47 | 44 |
| YouTube Music 8.30.54 | 46 | 43 |

Mount builds keep the stock manifest byte for byte. Left out of mount builds only: GmsCore support, Custom branding,
PoToken provider and, on YouTube, Override YouTube Music buttons.

Emulator results (Android 14, Magisk 26.4):
- Settings migration from a v1.59.0 Morphe build: both apps, once, no re-copy.
- Normal installs from the CLI, Reseam Manager 1.5.0 (90 and 47 applied) and UP Manager 2.2.0-dev.2 with runtime
  1.0.12 (90/90): the apps start and the RVX settings open.
- Mount from the CLI and from Reseam Manager 1.5.0 (86 applied); survives a reboot; unmount restores stock.
- Reseam Manager 1.4.0 loads the bundle and completes a run.
- Not proven at runtime: Continue watching prompt and audio ducking (no controllable trigger on the emulator).

Still open before a cutover: the Moto (KernelSU) mount, the API-21 legacy-theme path, signed-in testing, and the
fork's newer app versions (YouTube 21.45.90, Music 9.45.51).

## Stage 1 result

Ported:
- **Settings:**
  - Staged migration of every fork setting from `revanced.xml` to `reseam.rvx-lavin.xml`, one key at a time.
    A setting whose feature isn't ported yet stays in `revanced.xml` until its stage.
  - Import of Morphe backups, from a file or pasted text without braces.
  - Settings search, recent colors, glass dialogs, the About card, and patch information. 23 locales.
- **Shared foundations:** Mobile Web stream transport, network proxy, Litho helpers and copy text.
- **Version support:** YouTube 21.45.90 (the fork's #52 port) and Music 9.45.51, plus the legacy form-factor
  selector for YouTube 20.05.46.
- **Packaging:**
  - The Music legacy-theme helper ships as its own `--min-api 21` DEX, and the offline player as its own lazy DEX.
  - Compile-only stubs, the `portedTest` suite, unsigned-only CI, and `work/reseam/tools/candidate.py`.

Host results (test bundle `v0.0.0-stage1-int2`): `portedTest` ran 2,674 tests with no failures.

| App | Versions | Normal install | Mount |
|---|---|---|---|
| YouTube | 21.39.525, 21.13.164, 20.05.46, 21.45.90 | 90 | 86 |
| YouTube Music | 9.40.51, 9.15.51, 9.45.51, 6.20.51 (forced) | 46 | 43 |
| YouTube Music | 8.30.54, 8.28.54, 8.12.54 | 45 (lyrics skipped) | 42 |

Mount manifests are byte-identical to stock. Music counts are one lower than in stage 0 because every Music
artifact disables v5's legacy `Downloads` patch. That patch stays in the tree until stage 6, which replaces it with
the fork's downloads.

Emulator results (Android 14, Magisk 26.4, signed out):
- **Migration from a v1.59.0 Morphe build** (booleans, lists, sliders, text):
  - YouTube kept 5 of 5 values, and the unported key stayed in `revanced.xml`.
  - Music kept 4 of 4 values.
  - A value reset in Reseam stays reset.
  - Updates between Reseam builds keep every key (664 of 664), including a downgrade and Music 6.20 → 9.40.
- **Backup import:** works from both routes. It fills settings that are still pending and never overwrites a
  value already set in Reseam.
- **Settings host:** search, every page with a color row, recent colors, glass dialogs, patch information with
  long-press copy, and the About card and debug copy all work.
- **Version checks:**
  - YouTube 21.39.525 and 21.45.90: start, playback, seek, quality menu and Shorts work.
  - Music 9.40.51 and 6.20.51: start, legacy-theme cards and local-file playback work.
- **Root:** mount works for YouTube 21.39.525 and 21.45.90 and for Music 9.40.51, and survives a reboot.
- **ART verify scan:** all six candidate APKs have no hard failures.

Found and fixed during the round: the color-history hook passed a `View` where ART expected a `LinearLayout`. ART
rejected the runtime's color editor, so search and every page with a color row crashed.

Known gaps:
- **Music 6.20.51:** the old navigation-theme hook logs `NoSuchFieldException` and is skipped. Fork #102 removed
  this hook, and stage 2 (Music chrome) ports that change.
- **Not proven yet:** signed-in use, catalog playback in Music, the Moto (KernelSU) mount, and arm64 runtime.
- **Search:** the live-chat translation pages are missing from the settings search index.
- **Emulator quirk:** after about 20 page cycles, stacked `SettingsActivity` windows swallowed taps until the app
  was restarted. Repeat this check on the Moto.

Owner decisions (2026-12-04):
1. **Android 5–6:** dropped. Reseam builds need Android 7 (API 24); after the cutover no Morphe builds are kept
   for older Android.
2. **Catalog:** stable versions only. YouTube 21.45.90 and Music 9.45.51 stay reachable with `--ignore-versions`
   (or "any version" in a manager).
3. **Crash collection:** stays on for now, without an off switch.

## Stage 2 result

Ported:
- **Branding and icons:** app name and launcher icon variants, splash packs, player icon styles (Automatic, Thin,
  Bold, Fluent, Phosphor) chosen at runtime, settings icon styles, and the comment GIF and live chat gift icons.
- **SponsorBlock:** segment alignment that applies live, skip behavior shown in each category summary, a cache of
  revisited segments, and offline segments kept in one store.
- **Music chrome:** the Search and Settings tabs, the toolbar Samples button, a Premium footer label that can be
  turned back on, the overlay filters, feed filters, the Library New button, force portrait, media notification
  controls, Don't recommend artist, album song matching, and the navigation icons without the old theme hook.
- **YouTube account, privacy and system chrome:** Ghost mode, request privacy, individual inbox notifications,
  native Cast and playback controls, the account picker, status bar, system font, animations, form factor, PiP
  dismiss, and pause on audio interruption.
- **YouTube interaction:** comment and description filters, search within channels, the thumbnail queue button,
  Local queue, the Video delay button and dialog, the seekbar thumb reset, Return YouTube Dislike counts, and pages
  in settings search results.

Decisions made during the port:
- Custom branding icons come from a folder option, because Reseam has no ZIP option.
- Video delay automation is its own patch for normal installs and is on by default. Root mount builds keep the
  manual delay.
- The Music overlay filter patches are on by default; each filter has a setting.
- Hide status bar keeps the fork's setting key.
- The Music Premium menu promotion is not ported, because Music has no element-proto parser yet.

Host results (test bundle `v0.0.0-stage2-int`): 2,937 tests with no failures.

| App | Versions | Normal install | Mount |
|---|---|---|---|
| YouTube | 21.39.525, 21.13.164, 20.05.46, 21.45.90 | 102 | 97 |
| YouTube Music | 9.40.51, 9.15.51, 9.45.51, 6.20.51 (forced) | 50 | 47 |
| YouTube Music | 8.30.54, 8.28.54, 8.12.54 | 49 (lyrics skipped) | 46 |

Mount manifests are byte-identical to stock.

Emulator results (Android 14, Magisk, signed out, four rounds):
- **ART verify scan:** no hard failures.
- **Updates and migration:**
  - Updating from stage 1 keeps every setting.
  - Migration from a v1.59.0 Morphe build moves the stage 2 settings, including hide status bar, Ghost mode, Video
    delay, Local queue and the compact like button.
- **Branding:** Music shows the chosen splash pack on every cold start. The Morphe build shows the stock splash
  first.
- **Player controls:** every icon style renders on YouTube 21.39.525 and 21.45.90 and on the root mount, including
  the mute button and the swipe control icons.
- **SponsorBlock:** dragging, alignment changes, turning it off with the player open, category summaries and
  skipping work.
- **Interaction:** these work:
  - channel search and settings search;
  - the Video delay button (tap opens the dialog, long press resets) and the automation broadcast;
  - adding a thumbnail to the queue, 0.05× speed, the thumb reset, dislike counts and Hide Share.
- **Music 6.20.51:** the old navigation-theme hook is gone.
- **Settings host:** after 20 page cycles, no stacked windows.

Emulator results (Android 14, signed in to the test account, two rounds):
- **YouTube:** both 21.39.525 and 21.45.90 start signed in, with the Subscriptions button restored when the server
  moves it into Home.
- **Ghost mode:** these work:
  - the toolbar, player and menu controls;
  - channel rules and the local history;
  - keeping Ghost videos out of the watch history.
- **Other YouTube checks:** the account picker, dislike counts, comment and description filters, Hide Share,
  SponsorBlock skipping and the Video delay range all work.
- **Queue:** the player menu queues the playing video. With Local queue on, the You tab history shelf shows no queue
  item, as in the fork.
- **Music 9.40.51:** these work:
  - the Settings tab;
  - the Samples, toolbar Samples and Search tab toggles;
  - the replaced Search and Settings icons;
  - the feed filters, the overlay filters and the Premium footer (after a restart);
  - the Library New button, force portrait and the media notification controls.
- **Music 6.20.51:** the replaced Settings icon works. The server blocks this version's feed even with the version
  spoof.

Found and fixed during the rounds:
- A class name with a stray backslash crashed YouTube at launch.
- ART rejected two hooks: the settings icon hook and a Ghost mode guard.
- The mute button crashed the player controls: first a bitmap tag around vector glyphs, then, with the Automatic
  style, empty icon wrappers.
- The Video delay setting had no slider range, so every audio frame logged an error.
- Signed-in YouTube crashed at launch when the server moved Subscriptions into Home: the restored button list had
  the wrong list type.
- Play in Ghost mode and the player menu queue item were missing from the menus.
- Music install builds registered none of their component filters (feed shelves, action buttons, menus and
  others), because the package was renamed before the filters were added.
- Replaced Music tabs showed the Search and Settings labels with the old Samples and Upgrade icons.

Known gaps:
- **Local queue:** pressing Next plays YouTube's recommendation and leaves the queued videos waiting. The Morphe
  v1.59.0 build does the same, signed in and signed out, so this is not a port regression. When a queued video ends,
  the next queued video plays.
- **Not proven yet:**
  - ungrouped notifications (the test inbox is empty);
  - Cast Play, Queue and Companion (no cast target);
  - pause on audio interruption, and the thumbnail accessibility action;
  - Music 6.20.51 on ARM.
- **Carried to stage 3:**
  - Shorts speed education;
  - the Watch Later overlay queue glyph, Minimal Miniplayer styling and the Always Repeat glyph;
  - the fork's rounded overlay icons;
  - the Music playlist request identity, the album music video delta and the Light theme preview colors;
  - the Premium menu promotion.
- **Carried to stage 6:** removal of the v5 download code and protos, the offline loop glyph, and the offline
  SponsorBlock picker.

## Stage 3 result

Ported:
- **Feed:**
  - card layouts, with corner radius and dynamic colors;
  - feed view counts, subtitle hiding, and Home channel names;
  - the Classic thumbnail queue and Watch Later badges;
  - navigation spacing, with Reset to the native order;
  - toolbar button order, and the signed-in Home bell;
  - News and Shopping start pages;
  - the comments search button on every panel header, and Gemini search grounding.
- **Glass:**
  - glass menus, with first-frame rendering, landscape sheets, video tint and four update rates;
  - the glass navigation bar and Minimal miniplayer, and glass snack bars;
  - the Mainstage palette and the dark-only elevated player;
  - glass for the Music miniplayer and navigation bar.
- **Shorts:** the custom action download for the visible Short, icon styles, hiding the speed tutorial on 21.39+,
  menu item hiding, play/pause background opacity, and Skip live Shorts.
- **Music:**
  - Song/Video switching for same and different IDs;
  - first-in first-out Add to queue, and the playlist tap actions;
  - A–B repeat, speed with or without pitch, and dynamic range compression;
  - the Premium menu toggle.
- **Overlay:**
  - swipe controls in portrait, with separate side and top/bottom overlay styles and overlay colors;
  - overlay icon types and margins;
  - the overlay quality button, which shows the current quality and opens the quality sheet with Auto.
- **Player:**
  - dislike counts in every action bar layout;
  - Auto in the quality picker on 20.05.46 and 21.x;
  - Always Repeat with pause after repeat;
  - Minimal miniplayer, and the collapse top-bar fix on 21.39 and 21.45;
  - fullscreen scale, rolling numbers, and the seekbar thumbnail preview, precise seek and double-tap seek.
- **Local queue Next:** on 21.05+, the player and notification Next buttons play the local queue first.

Decisions made during the port:
- **Music Light theme:** gated off. Reseam 1.4.0 can't write the `mcc816` resource qualifier the theme needs.
  Stored or imported `light` values are kept and read as the default.
- **Precompile legacy themes** (YouTube and Music patch option, off by default): skipped with a warning on Reseam
  1.4.0 for the same reason, instead of failing the patch run. Android 8–10 then get the colors they get with the
  option off. Both gates lift themselves once the engine can write MCC/MNC qualifiers.
- **Shorts shelf filter:** the Shorts slice's version is used; it includes the Feed thumbnail classifier.
- **Quality button and timestamp:** while the overlay quality button shows, the timestamp doesn't repeat the
  quality, and a tap on the timestamp uses YouTube's own action.

Host results (test bundle `v0.0.0-stage3-int2`): 3,467 tests with no failures.

| App | Versions | Normal install | Mount |
|---|---|---|---|
| YouTube | 21.39.525, 21.13.164, 20.05.46, 21.45.90 | 106 | 101 |
| YouTube Music | 9.40.51, 9.45.51, 6.20.51 (forced) | 57 | 54 |
| YouTube Music | 8.12.54 | 56 (lyrics skipped) | 53 |

Mount manifests are byte-identical to stock. The candidate script now fails any case that applies no selected
patches, or a different number than expected.

Emulator results (Android 14):
- **Signed in to the test account, four rounds:**
  - **YouTube 21.39.525:**
    - Local queue Next from the player, the notification, an empty queue and the video end;
    - the overlay quality button with Auto; swipe controls in portrait and fullscreen; all three icon types;
    - Minimal miniplayer; the four action bar layouts with dislike votes;
    - the seekbar preview, precise seek and double-tap seek;
    - the Save to Watch later overlay button opening the queue sheet;
    - feed card layouts and the thumbnail queue button;
    - the News start page; toolbar order and reset;
    - Shorts menu hiding, icon styles and opacity.
  - **YouTube 21.45.90:** launch, playback, the miniplayer and Local queue Next work.
  - **Music 9.40.51:** the Premium footer, A–B repeat, speed, and the glass miniplayer and navigation bar work.
    Light is not offered.
- **Root emulator, signed out:**
  - The ART verify scan shows no hard failures in all six APKs.
  - Mounted YouTube plays, and both mounted apps open RVX settings.

Found and fixed during the rounds:
- The fork's own bottom sheets, such as the playback speed sheet, had no glass, because the port had dropped one
  call. After the fix, the speed sheet is glass in landscape, on the watch page, in portrait and as the legacy list,
  with no opaque first frame. The playlist snack bar is glass too.

Known gaps:
- **Comments search:** reopening comments on the same video keeps the search, by design, as in the fork.
- **Proven on 2026-12-05** (emulator-5556 and two Moto rounds, `work/reseam/p160/`):
  - the Music Song/Video switch (same video ID; no gap) and the queue order (Play next, then Add to queue FIFO);
  - Music 6.20.51 on ARM, after two fixes: the action button hook read a null register, and the server blocked 6.20
    until the browse version is spoofed to 8.04.51, as in production;
  - both apps launch from the root mount and open RVX settings.
- **Still unproven:** how pitch sounds (no device log shows the pitch value), playback on the root mount (the
  mounted apps use the device's personal account), and Hide Lens (21.39.525 shows no Lens button).
- **Follow-ups, done 2026-12-05:**
  - `37104141f`: the seekbar thumbnail patch warns when it can't find its hook, and the glass dialogs pass their
    panel again.
  - The local queue lag didn't come back. That round found a production bug instead: in the background, Next
    dropped the queued video. Production fixed it, and `b11a665e4` ports the fix; all background and foreground
    queue cases pass on emulator-5556 and the Moto.

## Production v1.60.0 port
Ported on 2026-12-05 (`exp/reseam` `37104141f..cc92231af`, then the 6.20 and queue fixes up to `b11a665e4`):
- #131 (Members only videos), #129 (Show full video title), #122 (live chat Super Chat button), #117 (Shorts Lens);
- #127 (Settings sections, as the default-on `settingsSectionsPatch`; see the slice notes for what Reseam's panel
  shows differently);
- #126 (six Music Feed shelves, 7.25+) and the Explore compass icon;
- #105 (glass live blur, Battery Saver tint, list popups, Sort comments popup);
- the PR #128 Japanese strings.

Host proof at `b11a665e4`: 3,540 tests, 0 failures. Every matrix case applied with 0 failed:
- YouTube 20.05.46, 21.13.164, 21.39.525 and 21.45.90: 107 install, 102 mount;
- Music 9.40.51, 9.45.51 and forced 6.20.51: 58 install, 55 mount;
- Music 8.12.54: 57 install, 54 mount (1 skipped, as before).

Device proof: emulator-5556 and the Moto passed every check that could run. Members only (#131), Show full video
title (#129), the Super Chat button (#122), Hide Trends, the glass changes, the settings sections in both apps and
the Music shelf settings all work.

**Stage 3 is closed.**

## Stage 4 result

- **Music:** Discord Rich Presence, Jam queue sharing, Last.fm and ListenBrainz scrobbling, Smart Shuffle,
  and the live lyrics strip and Lyrics button. Discord and Jam are install-only and have no settings or
  playback hooks in mount builds. Smart Shuffle, scrobbling and lyrics do not need Jam.
- **YouTube:** Video effects (#132), including the player flyout and custom effect editor. YouTube below
  20.51 retains the stock renderer and gets a patch warning.
- **Version limits:** Jam requires Music 9.00 or later. Smart Shuffle is enabled only on 9.15.51, 9.40.51
  and 9.45.51. Unsupported versions do not expose these features. Jam's participant autoplay header is
  not forced; the autoplay limit and refresh still apply.

Host acceptance for `v0.0.0-s4-int`: `portedTest` ran 3,787 cases, one skipped, zero failures. All 28 patch
runs finished with zero failures. Every mount output retained its stock manifest. Music runs disabled
Downloads. Patch counts include patches that apply a version gate without installing hooks.

| App versions | Install applied | Mount applied |
| --- | ---: | ---: |
| YouTube 20.05.46, 21.13.164, 21.39.525, experimental 21.45.90 | 108 | 103 |
| Music 9.15.51, 9.40.51, experimental 9.45.51 | 62 | 57 |
| Music 8.12.54, 8.28.54, 8.30.54 (one skipped) | 61 | 57 |
| Music 7.25.53, 6.20.51 (forced) | 62 | 58 |

Music 9.40.51 also passed with Smart Shuffle as the only selected patch on install and mount.
The combined APKs keep both Smart Shuffle and **Add to queue in tap order** active. YouTube's Chrome bindings
and background Next checks passed. Receipts: `work/reseam/stage4/int-retry/`.

**Video effects runtime, YouTube 21.39.525 on emulator-5556:** Black and white applied to the first video
with either a saved preset or a new selection in Settings, and to a Short. The flyout opened after a
deep-link activity restart. Effects switch without an app restart; a paused frame can retain its old effect
until playback advances. SwiftShader could not test HDR. Receipts: `work/reseam/stage4/int-device/`.

**HDR runtime, YouTube 21.39.525 on Moto Edge+ 2023:** Black and white changed the playing video while
retaining a 10-bit BT.2020/PQ surface at 480p60 HDR. Turning the effect off restored color on the same
clip. With the effect on, switching to an SDR clip restored an sRGB surface and playback continued.
The ARM APK passed ART with zero hard failures. HLG, Dolby Vision, HDR10+ dynamic metadata and higher
HDR resolutions were not verified. Receipts: `work/reseam/stage4/hdr-moto/`.

**Music follow-up:** The first integrated 9.40.51 APK failed ART verification in the now-playing
presenter. The Jam label hook now replaces the text call without changing the caller's register type.
Focused Jam and Smart Shuffle tests passed after the fix. Install and mount both patched on 9.15.51,
9.40.51 and 9.45.51 with the same counts; the emitted label calls are present only in install builds.
Receipts: `work/reseam/stage4/label-fix/`.

On emulator-5556, the replacement Music APK passed ART (49,288 classes, zero hard failures) and cold
launch. The Scrobbling and Discord settings appeared in order, and Jam appeared under Player. A mismatched
Discord redirect was rejected without storing credentials. Scrobbling metadata options followed the service
switches. The live lyrics strip opened a timed lyrics panel. Jam left stock play, pause, seek, add and remove
working when off; after enabling it and restarting, the Jam bar opened the missing-companion dialog.
Smart Shuffle's header long press toggled the setting without starting playback.
Receipts: `work/reseam/stage4/music-device/`.

The follow-up verified **Settings & backup → Settings as text** by changing a setting and observing the
new value in the export. The visible export contained no authentication fields; the full file was not
saved. The host scrobbling test separately checks that exports strip the three Last.fm and ListenBrainz
login fields. With a public playlist, Smart Shuffle fetched radio recommendations, inserted marked
tracks, and played one via Next. Timed lyrics held on pause and advanced on resume.
Receipts: `work/reseam/stage4/music-device-followup/`.

**Music 9.40.51 cutover checks on emulator-5556:** On an owned playlist, Keep saved the recommendation and
cleared its marker; Dismiss removed only the selected queue entry and left the playlist unchanged. For a
public source, canceling the picker kept the marker and saving to an existing owned playlist cleared it.
With Jam off, dragging the queue handle changed what played next. Two native Add to queue actions appeared
in tap order; placement in an unshuffled,
radio-extended queue was not verified. The exact mount payload cold-launched and played a local file to
completion. Scrobbling was present; Discord and Jam were absent.
Receipts: `work/reseam/stage4/music-device-cutover/`, including `owned-dismiss/`.

**Smart Shuffle → Keep → New playlist:** The picker now clears the Suggested marker after Music confirms
creation for the selected track. On 5556, canceling left the marker and created no list. Creating a private
playlist saved the exact track and cleared its marker before navigation. Saving a second suggestion to the
existing list still worked. The 9.40.51 APK passed ART. All 125 focused Smart Shuffle tests and six
install/mount checks passed across 9.15.51, 9.40.51 and 9.45.51.
Receipts: `work/reseam/stage4/keep-create-final/`.

**Still unverified for cutover:** Discord presence and live Last.fm and ListenBrainz delivery (no disposable
accounts supplied); Jam Layer pairing and peer sync (deferred); streaming from the mounted Music build.
Music 9.15.51 and 9.45.51 were checked on the host, not on a device.

**Stage 4 port and scoped device checks are complete.** This is not a release or a production cutover.

## Staged plan

**Stage 0, go/no-go:**
- Decide the bundle name, the signing keys, the privacy stance on crash collection and the license notices.
- Port 3–4 patches: one switch, one settings entry without manifest edits, one resource plus bytecode patch, and one
  extension reference.
- Prove that the signed bundle loads in Reseam Manager and UP Manager.
- Prove mount on the Moto.
- Stop here if root can't reach parity.

**Stage 1, foundations:**
- The shared patch framework, a mount-safe settings host, and settings migration for fork keys and old backups.
- Resource and ID helpers, version gates, and extension packaging.
- JVM and Robolectric tests, and the candidate scripts on the Reseam CLI.

**Stages 2–7, features:**
- **Stage 2, small and medium features:** branding and icons, SponsorBlock, YouTube misc., Music chrome.
- **Stage 3:** player, feed, Shorts and glass menus.
- **Stage 4, Music add-ons:** Discord, Jam and scrobbling, Smart Shuffle, lyrics.
- **Stage 5:** crossfade and fades. Keep the fork's own PCM path, not anddea's crossfade.
- **Stage 6:** both download stacks. Keep the fork's implementation, and keep removed features removed.
- **Stage 7:** Android Auto. Use Morphe's Android Auto patch as ported in the fork, with the fork's downloads layout.

**Stage 8, tooling cutover:**
- The builder moves to the Reseam CLI, root modules included.
- Move the `patches.json` feed, the update notice and the release flow.
- Run a pilot channel first. Then ship one stable switch release with migration steps, and support the Morphe source
  for a while.

Every stage ends with:
- the suites;
- patch runs on all supported versions (Music 6.20.51 forced where supported);
- an emulator or Moto round for the features in that stage.

## Stage 6 scope — downloads

Base: `1a6f3775f1e1c91967e1af5d5e20b9eea5f79c19` on `fork/exp/reseam`. Behavior reference: fork Morphe
`33bce57f803eb61b8cd871d8ff5e19629cbbb1f6`. Replace both legacy stacks, not just their settings. Use the
existing Reseam settings, app hosts, and optional YouTube player packaging; do not merge the production branch.

| Slice | Deliverable |
| --- | --- |
| Music routing and storage | One compact global selector: Stream download (default), Device files, or YouTube Music / external app. Port the actual song, album and playlist actions, quality controls, storage, export and deletion. Device files and private stream copies retain separate ownership. Delegated mode keeps the Downloads card on YouTube Music's native path. |
| Music offline playback and Library | Port StreamSwap, OfflineReplay and the native queue/Library hooks. Keep Downloads a chip in the Library; keep stream-copy playlists in Library → Playlists and group loose downloads under **No Playlist** in the download flow. Online chip rows open the normal playlist. Restart restores the Library, not the chip, with working Back. Restore stream-copy badges on the header and track rows (including album rows), not device-file marks. |
| YouTube actions and playback | Port built-in/external actions, including playlist, feed and cold-first Shorts; resolve both sides of the 21.04 playlist hook split. Wire the existing optional PCM DEX into the real download player's factory. Keep offline Library and resume, the separate online watch route for eligible local video, captions, offline SponsorBlock and the offline loop glyph. Preserve the optional VoT MP3, batch controls and portable export. |
| Joint cutover | After both replacements work, remove the old native download bridges, settings, proto hooks, legacy marks, and the obsolete response cache. Remove `offline.proto`, `saved_video.proto` and `EntityKeys` only after migrating their direct callers in both apps. Keep the shared parser, live spoof hooks and settings migration. |

### First proofs — x86_64, Android 14

- **Music 9.40.51:** With legacy Downloads disabled, cold-started without a default network or any prior online
  playback template. Opened a genuinely saved two-track playlist through Library → Downloads → native playlist
  detail. Both tracks read committed local files and advanced PCM output. Native Next selected the second track.
- **YouTube 21.39.525:** Used a Reseam mount with the stock manifest unchanged. Opened a seeded local MP4 from
  the offline Library. H.264 video and decoded 48 kHz PCM advanced through the whole clip and after seeking.
  Back returned to the Library and settings, including after the Library activity was destroyed and recreated.

Both proofs require explicit patch selection and are limited to the versions above. Host tests, APK signatures,
and ART verification passed. See `work/reseam/stage6/proof3/device/summary.md` for Music and
`work/reseam/stage6/proof4/device/summary.md` for the fixed YouTube mount. The emulator was restored and stopped.

This is not full Stage 6 acceptance: Music used downloads saved by the existing fork; YouTube used a seeded file
and did not test acquisition. No acoustic capture, ARM device, or Android Auto checks were run. YouTube's ordinary
software-license screen could not be reached from About in the signed-out test. The restored Music APK and state
were verified; its launch with the stock packages visible remained blocked by the known emulator microG issue.

### Integration and compatibility

- Use stock activities and download/playback services in mount builds, without adding a manifest dependency.
  Preserve ordinary license launches and service lifecycle. Cover Android 15 timeout handling on YouTube
  20.05.46, whose stock service lacks the timeout override; cover the missing destroy override on 21.13.164.
  Keep one shared `OfflinePlaybackEngine` ABI and one optional relocated YouTube PCM implementation.
- Prove local bytes with the network on and lyrics/radio still working, then cut the network and prove the
  Library and playback work immediately, including after a previous online session. Individual song copies
  start from local audio by default; a saved playlist video rendition supplies both Song and Video on one
  timeline. Both pills must seek and switch without audio interruption. Check every downloaded album row,
  native Next/Previous, and that single-song Download never redirects to the stock Premium card.
- Let Jam and Smart Shuffle find their stock queue hooks before download wrappers. Reuse the existing queue
  helpers and trailing indicator slot where supported; their 9.00+ gate is not a substitute for the fork's
  8.x route. Compose FIFO enqueue, Playlist Track Tap, local-source priority, Song/Video ownership and PCM
  crossfade through their existing boundaries. Check repeated occurrences, Next after a mode switch, and
  coexistence of Smart Shuffle and stream-copy badges.
- Music StreamSwap/replay candidates: 8.12.54, 8.28.54, 8.30.54, 9.15.51, 9.40.51 and experimental 9.45.51.
  7.25.53 is a forced device-file control, not a Stream target; forced 6.20.51 is a gated control. Gate
  optional Library, resume and sync paths on their own native hooks; do not advertise unsupported modes.
  YouTube: 20.05.46, 21.13.164, 21.39.525 and experimental 21.45.90; separately verify the offline player's
  API 26 minimum and pre-29 storage path.

### Acceptance and handoff

- Run focused store/migration, stream/seek, queue, PCM and export tests. Verify emitted install and mount APKs
  with the production **Downloads** (Music) or **Hook download actions** (YouTube) patch selected, and with that
  patch excluded as the stock control. The preview selectors and legacy stacks have been removed.
- Check signatures, stock mount manifests, ART, and the version gates. The optional PCM DEX must not link into
  Music or YouTube with **Hook download actions** excluded. With **Spoof video streams** excluded, YouTube
  must still play downloads in the built-in player, without offering the stock watch route.
- Run signed-in online/offline and reconnect checks on 5556, including previously saved data, restart and
  rollback. Verify export cancellation, revoked storage access, and audio/video and metadata retention.
  Keep the same package and certificate for upgrade tests. Real ARM codecs, root mount and storage access
  on the Moto need a separately approved round; emulator and host checks are not hardware proof.
- Hand Stage 7 saved playlist IDs, order, artwork, availability and local playback dispatch. Android Auto
  browse/Play All and downloaded-playlist presentation belong to Stage 7, not this stage. Stage 8 owns the
  builder, root modules, feed, update notice, pilot and eventual stable cutover.

### Host verification

The `v0.0.0-s6-int26` bundle passed 568 focused tests with zero failures or skips. The signed bundle SHA-256 is
`1ef92105e363f06d1069dd7c1ba4cb8bd699a417dddacd8d0fc98c9e42ef2471`; the unsigned SHA-256 is
`69800ae8e4ca543677759bc1906cc832c3cb1e40bdb78715b43cd1ca1cd5f554`.

| Install and mount targets | Emitted behavior |
| --- | --- |
| Music 8.12.54 and 8.28.54 | Downloads actions, Stream, replay and queue enabled; playlist sync unavailable. |
| Music 8.30.54, 9.15.51, 9.40.51 and experimental 9.45.51 | Downloads actions, Stream, replay, queue and playlist sync enabled. |
| Forced Music 7.25.53 and 6.20.51 | 7.25.53 exposes Device files and delegated actions only. 6.20.51 has no download hooks; its v2-only APKs verify from API 24, not API 23. |
| YouTube 20.05.46, 21.13.164, 21.39.525 and experimental 21.45.90 | Built-in downloader, one PCM provider and the Spoof-dependent stock watch route. The Downloads toolbar entry is available on 21.39.525 and 21.45.90. The older versions retain their stock service lifecycle, including the inherited timeout or teardown callbacks. |
| Both download patches excluded; YouTube Spoof excluded separately | Excluding a download patch removes its capabilities and optional PCM provider. Excluding only Spoof keeps the built-in downloader and PCM, and removes **Play downloads in YouTube's player** and the native watch hooks. |

All mount manifests match stock byte for byte. The Music 8.x targets skip the separate Lyrics patch by design;
that skip does not remove the download hooks. The verified Music artifacts are in `work/reseam/stage6/int26/matrix`
and the forced controls are in `int21/matrix`. The YouTube artifacts are in `int24/matrix`, whose YouTube bundle
members are byte-identical to `int26`. The Spoof exclusion is in `int22/matrix/youtube-spoof-off`; its install
package is stock because the GmsCore rename depends on Spoof.

### Production emulator evidence

The signed-in installs on 5556 (Android 14, x86_64) and the exact mount ART scans are recorded in
`work/reseam/stage6/device-production-int26/summary.md`. Connected playback and the stock mount runs
are recorded in `device-production-int26-r3/summary.md` alongside it. The loose-download, restart,
license and Spoof-off controls are in `device-production-int26-r4/summary.md`. All four production APKs
passed ART with zero hard rejections; Music's previous `gll` rejection did not recur.

| APK | SHA-256 | ART VerifyClass lines |
| --- | --- | ---: |
| Music 9.40.51 install | `c796ba0e0301da620609e99bdf4a52ceb32647eae1b4a250d711b92cae274362` | 52,445 |
| Music 9.40.51 mount | `42fe0362adb4787458d07ea2f6352b1b6e6e54991727b4ed3d8f6e8b10857f6b` | 51,987 |
| YouTube 21.39.525 install | `c2963368ada1feeb0631b3d5de32d6e5f1d0d7d1487c3501f17cffce4e9b695a` | 71,740 |
| YouTube 21.39.525 mount | `d1dbf164240ca61d867dc97fb9ce61ad97b4879421c34b7e650ef732683cec5f` | 71,948 |

- **Music:** Signed-in Home and Library rendered. The download selector showed its icon, three compact
  translucent rows and Info; both Stream quality controls remained enabled. An individual download
  committed 3,916,043 bytes of Opus audio (itag 251) without opening Premium. The app also committed an
  audio-only playlist and a video-backed playlist (VP9 243 and AVC 134 with Opus 251). Saved playlists
  appeared among normal Library playlists; header, track and album-row checkmarks appeared. After a
  network cut following online playback, Library → Downloads showed the playlists without a spinner.
  Playback advanced from 0:41 to 0:48 with 48 kHz stereo PCM while the network was unreachable.
  A separate connected run logged local reads of both the raw audio copy and the video pair's Opus
  audio (`logs/music-online-streamswap.txt`, `logs/music-online-cwz.txt`). The same video later swapped
  into a live response (`logs/music-current-item.txt`, `stored=false`). The Downloads chip opened the
  ordinary playlist without prompting for a redownload. Start mix played an online-only item; the
  device run reported successful lyrics fetch/cache writes but did not capture a rendered lyrics panel.
  With the network cut, separate seeks advanced the Song and Video pills, and native Next and Previous
  selected the expected tracks. The timeline advanced across a Song → Video → Song round trip; no
  sample-level interruption or acoustic measurement was made. After cold restart, the Library screenshot
  shows unselected Downloads/Device files chips, unlike the selected chip after tapping Downloads.
  Back returns to the launcher (`shots/46`–`48`, the unselected and selected states are distinct).
  A separate run captured selected Downloads before force-stop and unselected Library after relaunch
  with no network; an online cold start also showed the ordinary Library. A fresh individual stream
  copy appeared only inside **No Playlist**, not as a loose row on the Downloads shelf.
- **YouTube:** The typed **Built-in downloader** switch was enabled through the UI. Watch → Download
  opened the quality picker and saved the CC-BY Sintel Trailer through MediaStore: 12,035,291 bytes,
  SHA-256 `321ee77f…f32dc`, H.264 1920×818 with stereo AAC. With the network unreachable the Downloads
  page opened the acquired video, showed resume state, and rendered moving frames including after
  a seek to 0:33. No fixture was used for either app's acquisition.
  Another real 360p acquisition (2,229,478 bytes) opened from Downloads into the native watch player
  while connected: the log announces the local stream for the acquired ID, and watch frames advanced.
- **Mounts:** Binding over the preinstalled APK made PackageManager drop both stock packages on rescan.
  Unmount and reboot restored them. Using temporary stock overrides under `/data/app` and `reseam mount`
  instead worked: the live hashes matched, both mounted apps launched signed out, Music showed RVX's
  download selector, and YouTube survived activity recreation. Ordinary **Third Party Notices** opened
  through the stock license activity; the About link itself was not exercised. Reopening the library
  with activity destruction enabled preserved the resume row.
- **Spoof-off:** The exact mount (`69bbe93702c092e02fc7eb52617258f96202a7279704ead3f8b4951bf47c52b3`)
  had no stock-watch setting. With no network, the built-in player decoded H.264, advanced frames,
  sought to the requested position, and wrote 44.1 kHz stereo PCM. This control indexed the unchanged
  Sintel file acquired in the install test; it proves playback, not acquisition in the mounted app.
- **Rollback:** Baseline APKs and preference sets re-hashed exactly. Temporary overrides, test media and
  mounts were removed, and stock APK paths, network and emulator settings were restored before
  shutdown. The final receipt records app-managed cache churn and an app-removed Music `.guide` file;
  the existing test account and microG were not modified.

### ARM64 Moto verification

The dedicated Moto (Android 14, arm64-v8a) ran same-package, same-certificate updates of the two GmsCore
test apps. The signed `int26/moto-arm64` patch runs completed without failures; `apksigner` verified both.
The device evidence is in `work/reseam/stage6/device-production-int26-moto/summary.md`.

| Signed install | SHA-256 |
| --- | --- |
| Music 9.40.51 | `c007ce0ad715ac54b8cccf2cb307913ba12dd7ad32393965e89bd37171725548` |
| YouTube 21.39.525 | `5310dd29aefeed74e5fbafb23cb67ee138efc726b75dca9525341961d93d027e` |

- **Music:** Stream saved a private Opus copy and showed the green badge. Device files saved a different
  track as a shared Ogg/Opus file without the Stream badge. Canceling the SAF folder picker left the
  source files unchanged and produced no copy. The delegated mode opened the stock Downloads UI.
  With no default network, the Stream copy supplied local reads, played 48 kHz PCM and sought forward.
- **YouTube:** A feed-card Download opened the correct video's picker. After enabling **Show external
  downloader menu** and force-stopping the app, the first Short's Download resolved the currently
  displayed Short. A separate Watch acquisition of the CC-BY Sintel trailer yielded a 2,229,478-byte
  H.264/AAC file; fully offline, the built-in player advanced frames with active 48 kHz PCM. The seek
  control was not exposed in the sampled Moto player state; the emulator seek proof is separate.
- **Rollback:** Both baseline APKs re-hashed exactly. The test media was removed, existing shared media
  remained intact, app settings and permissions were restored, and network connectivity returned.
  No root-module app or account was changed.

### Remaining rollout checks

- The tested public YouTube playlist exposed no Download action in its header or overflow. On
  21.39.525 the patch changes visibility on an existing `OfflineArrowView` and intercepts the native
  playlist download command. Neither hook adds a missing header action or overflow item. The exact
  APK contains both hooks, but the Moto run showed no action to invoke. Playlist acquisition and
  the stock eligibility decision remain unverified. The Moto independently verified that feed and
  Shorts actions open the picker for the correct video.
- Signed out, the 21.39.525 mount's Watch → Download showed "No downloadable quality found for this
  video" for Sintel. The cause is not the mount. Both YouTube downloaders used the playback list
  `TV_SABR, ANDROID_CREATOR`, inherited from anddea `6a53d5aaae`. `TV_SABR` answers without format
  URLs, and `ANDROID_CREATOR` is skipped without a sign-in, so no client was left. The built-in
  downloader and the VOT audio downloader now use their own `DOWNLOAD_CLIENTS` list, `TV_SIMPLY,
  ANDROID_CREATOR`. This is the order that fixed anddea#1934 on a signed-out Moto. The playback
  fallback list and the default client later followed Morphe 1.62.0 (`TV_SIMPLY, ANDROID_CREATOR`,
  default `VISIONOS_1_02`), so `TV_SABR` is only an optional choice. The Moto A/B
  (`work/reseam/stage6/device-int27-moto/summary.md`) confirmed it with Sintel
  in YouTube incognito. The Stage 6 APK showed the toast: `TV_SABR` returned no stream, and
  `ANDROID_CREATOR` was skipped as not logged in. The `int27` APK (`6790fb50…`) resolved 5 video streams
  through `TV_SIMPLY`, in incognito and signed in. The VOT path was not exercised on a device.
- In incognito, the Sintel Watch page stops with "This action isn't allowed" on the Stage 6 and `int27` APKs, so
  the Moto A/B opened Download from the search result's card menu. Stage 6 did not cause it: the Stage 4 build
  (`fcb1ff46…`) fails the same way, while the root-module stock YouTube 21.39.525 plays in incognito.
  TV SABR, TV Simply and visionOS 1.02 all fail. The app's own Onesie request breaks with `ERR_QUIC_PROTOCOL_ERROR`,
  or `ERR_INCOMPLETE_CHUNKED_ENCODING` with QUIC disabled, and signed-in playback works.
  Receipts: `work/reseam/stage6/device-int27-incognito-watch/` and `work/reseam/stage6/device-incognito-quic/`.
  A production-fork control (`fork/rvx-latest` `49d03a6d2`, `7627c7e1…`) fails the same way, so this is a
  GmsCore incognito defect, not a Reseam regression (`work/reseam/stage6/device-prod-incognito/`).
- `:shared:common:test` used to fail on `ThemeColorListPreferenceTest > arbitraryColorsAreOfferedOnAndroid11`:
  Robolectric (`ShadowArscApkAssets9`) ran out of memory late in the full run, under Gradle's 512 MB default
  heap. It failed the same way on a clean `303b84cc3`; the `int26` build had only reused a cached result.
  The test heap is now 2 GB. `int28` ran all 4,453 tests with no failures (1 skipped).
- The SAF picker cancellation was verified on the Moto. Active-copy cancellation, revoked destination
  access and repeated Music queue positions passed focused tests but were not exercised on a device.
- Music's video-backed playlist replay was exercised on x86_64, not ARM. No physical root mount,
  pre-29 device storage, Android 15+ service timeout or acoustic output was verified.

The earlier `proof3/device` Music replay uses donor-saved data; `proof4/device` tests seeded YouTube
H.264/PCM and activity recreation. Neither substitutes for a production acquisition result.

## Stage 7 result — Android Auto

The Morphe Android Auto patch is on by default for Music 9.15 and newer. It adds car browse, search,
and Settings without needing Downloads. Opening a playlist shows its songs; **Play all** starts it.
Stream copies stay in **Library → Playlists**, including **Downloaded songs**. **Downloaded playlists**
contains only device-file playlists. The **Android Auto downloaded playlists** setting keeps
its existing key and default.

### Host verification

The focused run passed 276 tests, including 108 Android Auto tests. The signed `int12` bundle passed
all 48 Music cases: install and mount for each target, with Android Auto plus Downloads, Android Auto
alone, and Downloads alone. No patch failed and all 24 mount manifests matched stock byte for byte.

| Music version | ABI | Android Auto result when selected |
| --- | --- | --- |
| 9.15.51 | x86_64 | Full Android Auto |
| 9.40.51 | x86_64, ARM64 | Full Android Auto |
| 9.45.51 (forced, experimental) | ARM64 | Full Android Auto |
| 8.12.54, 8.28.54, 8.30.54 | x86_64 | Certificate predicate only; full Android Auto skipped |
| 6.20.51 (forced) | ARM64 | Certificate predicate only; full Android Auto skipped |

The APK checks found the handset switch only when both patches were selected on a full Android Auto
target. It is on by default and changes take effect without restarting. The full Android Auto mounts
with Downloads added no stock media or car classes and no duplicate RVX runtime classes. See
`work/reseam/stage7/int12/anchors.md` and the per-case `matrix.md` and `summary.json` receipts.

| Signed artifact | SHA-256 |
| --- | --- |
| `rvx-lavin-v0.0.0-s7-int12.reseam` | `6e2b5cda4179594b03064d901d2f1b90025d7c04d52d1998ec4218af5974938a` |
| Music 9.40.51 ARM64 Moto install | `65229e32f611472ef7b60d5c7a720659bfcafe54eacc0cc8f045b54afcb2916c` |
| Music 9.40.51 ARM64 mount companion | `023d2fa7ce03b728bd3bc5c9e8f66ed049dd45f0436fab32519e569bebe4228a` |

The Moto install uses `com.lavinhoque33.rvx.resume`. It and the stock-manifest companion are under
`int12/moto/` and `int12/arm64-mount/`. Both retain `lib/arm64-v8a/libelements.so` and use the same
test signer as the `pilot10` install.

### ARM64 Moto verification

- `int12` (minimal selection): Car browse and search results, the switch after reopening Playlists, and warm
  offline playback worked. Online car starts and cold offline **Play all** hit the background gate.
  Receipt: `work/reseam/stage7/device-int12-dhu/summary.md`.
- `int14` (full defaults): Car search, playlists and radio played online; lyrics rendered; cold and warm offline
  starts worked. Connected stream-copy playback still used network audio.
  Receipt: `work/reseam/stage7/device-int14-dhu/summary.md`.
- `int16` (full defaults): Car and handset played connected stream copies from local files without a failed
  online request. Lyrics, an online-only mix track, switch refresh within one second, and cold offline
  **Play all** at about 1.2 s passed. A separate mix start crashed in the queue callback.
  Receipt: `work/reseam/stage7/device-int16-dhu/summary.md`.
- `int18` (full defaults): Three handset mixes advanced to an uncached track without crashing. Connected car
  **Play all** read the local file (`source=FILE`); cold offline **Play all** started in about one second and
  **Next** worked. No class errors, crashes, `UNPLAYABLE_IN_BACKGROUND`, or `PlaybackServiceException`.
  Receipt: `work/reseam/stage7/device-int18-dhu/summary.md`.

On the handset, open **Profile → Settings → RVX** and tap the **RVX** pill with the magnifying glass. On `int18`,
searching `auto` found **Advanced › Android Auto downloaded playlists**. Tapping the result toggled the switch;
its original state was restored. To open the switch directly with Settings sections enabled, use
**Miscellaneous → Advanced**.

**Open observation:** Two of five handset **Start mix** presses (06:03:06 and 06:07:12) played only the saved
seed, with **Next** disabled. In both cases the 900 ms unanswered-start watchdog redispatched the seed as
`PPSVrvx:songs` even though the reachability probe had succeeded. The same fallback ran on two successful
presses; those subsequently applied a 20-item mix. The watchdog and local response path are also in production
`fork/rvx-latest`. The logs do not show why the original mix failed to apply on the two misses or establish a
Reseam-specific cause (`device-int18-dhu/logs/round.log.gz`).

A rooted ART scan and a physical mount were not performed.

## Production v1.62.0 port

Ported on 2026-12-07 on `reseam/p162` (from `82484f9865`), in six slices merged into one integration branch. All 38
production commits from v1.60.0 to v1.62.0 are covered. A re-audit against Morphe v1.62.0 (`bdbd72591`) then found
smaller gaps. Four fix slices and a last build (`int6`) closed every one that app code can close.

Parity here means: all app features of Morphe v1.62.0, except the differences listed under "Differences from Morphe
v1.62.0" below. Gap audit and per-slice receipts are in `work/reseam/p162/` (`parity-audit.md`,
`{settings,music,player,shorts,overlay,feed}.md`, `fix-{ytrows,ytflags,music,shared}.md`, `int6/summary.md`).

Ported in the six slices:
- **Settings:** title-only root rows, the RVX entry under its heading on 21.45, Experimental flags titles kept with
  moved settings, Change share sheet back in Advanced, and a 56 dp search pill.
- **Music:** Video effects (9.15+), the merged glass miniplayer and navigation dock (9.39+, opt-in), and Discord
  login in a settings WebView. Discord is now mountable.
- **Player:** custom fullscreen scale with 16:10 and 3:2, vertical video alignment, negative video delay, the
  restored old playlist button, separate Chapters and In this video buttons (21.39/21.45), and smooth seekbar.
- **Shorts:** Clear screen button (21.39+), horizontal Shorts swipe lanes, the vertical overlay opposite the swipe
  start, and Shorts scrolling in incognito.
- **Overlay:** glass popup clipping, floating menu animations, Minimal miniplayer fade with the drag, and floating
  miniplayer snap to the nearest side and stop auto-move on scroll.
- **Feed:** independent Visit the Community filter, Premium and per-feed duration filters, the description Dislikes
  row and like-count badge positions, Ghost search privacy and external-link prompt, and Mark as watched.

Fixed after the re-audit:
- **YouTube settings:** Channel search dialog switch, the Additional settings (More) flyout switch with migration of
  its preview key, thumbnail-border switch, You-tab account switcher shortcut, Ghost mode active switch, and both
  fullscreen swipe switches (also on 20.05.46). The language list has Irish and Hebrew, default video quality stops
  at 2160p, and the Start page order, the Hide handle, Search comments and glass navigation bar defaults match.
  Ghost history offers 100, 500, 2,000 or Unlimited. The downloader selections and the seekbar thumb file name
  migrate, and the rows that lacked icons have them.
- **YouTube Debugging and spoofing:** the Feature flags manager, Morphe's spoof default (`VISIONOS_1_02`) and
  playback fallback (`TV_SIMPLY`, `ANDROID_CREATOR`), and Custom player icons from a ZIP.
- **Music:** Playback source inspector (row and player-menu shortcut, on versions with stream downloads), Export logs
  to file, the 12 lyrics keys and the settings menu filter keys migrate, the Jam participant autoplay header, Discord
  app visibility on install, Zen mode and Hide Song/Video on 6.20, glass miniplayer defaults (25%, album tint on),
  and Morphe's Start page order (no Search on 6.20).
- **Both apps:** Custom translations and the bundled translation selection, locale filtering of the compiled
  resources and of YouTube's language picker, the Translations link, and the Patches update notice with a message
  when a manual check fails. YouTube 21.45.90 and Music 9.45.51 are catalog entries and patch without
  `--ignore-versions`. Android Auto on Music below 9.15 no longer forces Certificate spoof, and the Material You
  labels, required options and two warning texts match Morphe.

### Differences from Morphe v1.62.0

The re-audit's open list is empty: every difference that app code can fix is fixed (`int6/summary.md`). What remains
comes from the engine, the root packaging, or a deliberate choice.

**Engine and Manager limits (engine 1.4.0):**
- **Music Light theme** is not offered. The engine can't write the `mcc816` resource qualifier it needs yet. Stored
  or imported `light` values are kept and read as the default.
- **Precompile legacy themes** (both apps, off by default) is accepted and then skipped with a warning, for the same
  reason. Android 8–10 get the colors they get with the option off.
- **YouTube Feature flags manager:** double and long flags are hooked only on 21.35 and newer, so on 20.05.46 and
  21.13.164 the manager can't change them (the engine's register allocator rejects the injection there; Morphe hooks
  them). Boolean, string and bootstrap flags work on every version.
- **Custom player icons ZIP:** the CLI takes the ZIP directly. Reseam Manager's path picker takes folders only, so
  pick a folder that holds the ZIP or the unpacked icons. **Custom translations** works the same way: the CLI takes
  `strings.xml`, Manager needs its folder.
- **Experimental versions:** YouTube 21.45.90 and Music 9.45.51 are listed without an "experimental" label. Morphe
  marks both experimental. Reseam 1.4.0 has no such flag. Both patch with no failures on the host.

**Root (mount) installs.** Mount output keeps the stock manifest, so the patches that change it are left out:
- YouTube (6): Override YouTube Music buttons, PoToken provider, Custom branding, GmsCore support, Video delay
  automation, Ghost mode share target.
- Music (5): Jam queue sharing, Custom branding, PoToken provider, GmsCore support, Discord app visibility.
- The rest of each app mounts: manual video delay, Ghost's external-link chooser, and Music's Discord dialog and media
  hooks stay. Only the `com.discord` visibility query goes.
- Morphe's root build packages the PoToken provider, Override YouTube Music buttons, Ghost share target, Video delay
  automation and Jam queue sharing, but they don't work there either. Moto round r7 (`work/reseam/p162/moto-r7/`)
  checked the installed Morphe root modules (patches 1.39.0; the mechanism doesn't depend on the version): their APKs
  declare the PoToken service and provider, the delay receiver, the Jam bridge service and extra `<queries>`, but
  Android registered only the stock manifest, because the module binds the APK after the boot-time package scan.
  Every explicit call failed ("does not exist", "Could not find provider", no receiver). So these leave-outs lose
  nothing that works on Morphe root. Morphe's root selections leave out GmsCore support and Custom branding too.
- The Reseam mount build ran on the rooted Moto in r7 (YouTube 21.39.525, Music 9.40.51): both apps cold-launch,
  RVX settings open and show `1.62.0-reseam-preview.1`, the mounted manifest is identical to stock, and no crash.
  Playback in the mounted apps was not run (they use the owner's personal account).

**Patch selection:**
- Disable continue watching prompt and Hide Shorts dimming are part of their parent patches, not separate entries in
  a manager's patch list. Their in-app switches stay.
- Video delay automation, Ghost mode share target and Discord app visibility are separate patches that apply to
  normal installs only.

**Settings and player presentation:**
- **Settings search:** only the idle search pill is resized (56 dp, `30589ff45`). The open search field is the
  runtime's own `SearchBar`, which already has the native geometry.
- **Minimal miniplayer** keeps Reseam's inline glass layout and padding (`287ab84c5`). `MinimalSlideContent` is
  ported, so its controls still fade with the drag. `GlassMinimalMiniplayer` is not wired.
- **Ghost link chooser** is plain, not translucent. It opens through YouTube's private URL alias, so the mount
  manifest stays stock.

**Updates, settings and data:**
- **Update notice** reads the Reseam bundle index and opens a compatible manager to repatch. It never offers an APK.
  A prerelease defaults to Development, where stable Morphe v1.62.0 defaults to Stable. A stable Reseam build
  defaults to Stable.
- **Settings migration is one-way.** A same-package, same-signature upgrade fills recognized keys into Reseam's store
  without overwriting existing Reseam values. Nothing syncs back. Morphe's flat backup imports as fill-only. Reseam's
  own backup is a different format and is not a Morphe backup.
- **Crash reports and settings snapshots are local only.** The Reseam runtime saves recent crash reports and redacted
  snapshots of changed settings on the device. Nothing is uploaded. Normal installs get the crash provider; mount
  installs don't.

**Reseam-only extras:** both apps add settings accent and winter controls. YouTube adds the independent feed
download flyout and autogenerated-chapter controls, glass edge and round switches, miniplayer spacing, and the patch
options `rvxSettingsLabel` and `useStockIcons`. Music adds glass spacing and opt-in Apple Music animated artwork.

**Distribution and platform:** one signed `.reseam` bundle and index, for a Reseam-compatible manager. Morphe Manager
can't load it. There are no prebuilt APKs or root modules for the preview: you patch your own APK, and root users
mount locally. Patched apps need Android 7 (API 24) or newer; Android 5–6 are not supported.

**Package names (Reseam only):** the GmsCore support defaults are `com.lavin33.rvx.youtube` and
`com.lavin33.rvx.youtube.music`; Morphe keeps `anddea.youtube` and `anddea.youtube.music`. A **Legacy** preset
selects the old names for an in-place update. The Override YouTube Music buttons target defaults to the new Music
name; an in-place update from Morphe stores Morphe's default (`anddea.youtube.music`) so its buttons keep opening the
same app. Mount builds keep Google's package names.

### Host verification

- Full suite at `int7` (`reseam/p162` at `cd3917edc`): 5,176 tests, 0 failures, 0 errors, 1 skipped
  (`WordAnimationUtilsTest`, not touched). The first merged run at `c807bb3f2` had 5,125 tests. Two integration
  fixes came from it: `c807bb3f2` gives `AsyncVoteCountsTest` its own Robolectric sandbox (restart-bound flags were
  frozen by an earlier class), and `425651101` places Video effects in the Music video id hook order (the
  recommended preset failed without it).
- Full-default matrix on `int7`, 0 failed in all 13 cases, every APK passes `apksigner verify`, both mount manifests
  byte-identical to stock:

| Case | Applied | Skipped | Unmountable |
| --- | ---: | ---: | ---: |
| YouTube 21.39.525 ARM64 install / mount | 111 / 105 | 0 | 0 / 6 |
| YouTube 21.13.164, 20.05.46, 21.45.90 install | 111 | 0 | 0 |
| Music 9.40.51 ARM64 install / mount | 68 / 63 | 0 | 0 / 5 |
| Music 9.15.51, 9.45.51, 6.20.51 (forced) install | 68 | 0 | 0 |
| Music 8.30.54, 8.28.54, 8.12.54 install | 67 | 1 | 0 |

Against the first merged matrix (`int3`), YouTube has one more selected patch (the Patches update notice) and Music
has two more (the update notice and Discord app visibility). Discord app visibility is install-only, so Music mount
applies one more patch and leaves out one more. YouTube 21.45.90 and Music 9.45.51 now run without
`--ignore-versions`. New warnings are only the intended version gates: Clear screen needs 21.39, the glass dock needs
Music 9.39, Video effects skips below Music 9.15, and the Feature flags double and long hooks need YouTube 21.35.
Receipts: `work/reseam/p162/int2/matrix.md`, `int5/matrix.md`, `int6/summary.md` and `int7/summary.md`.

### ARM64 Moto verification

Full-default APKs over the test apps, signed in as the test account:
- `moto-r1` (YouTube `int3`): settings sections, smooth seekbar, negative delay, Custom 16:10 scale with Top
  alignment, the old playlist button, Shorts Clear screen, glass menus, the Visit the Community migration and the
  like-count badges passed. No crash or `VerifyError`, including the Clear screen constructor hook.
- `moto-r2-music` (Music `int3`): settings sections, Video effects (video mode only), the glass dock with its
  translated controls, and playlist, Downloads chip and song/video switch smoke passed. The Discord login dialog
  opens in settings, but Discord answers "unsupported browser" in the WebView. Production `bdbd72591` has the same
  WebView setup, so this is not a Reseam regression.
- `moto-r3-yt` (YouTube `int3`): Shorts horizontal Volume lane, the vertical overlay on the opposite side, Mark as
  watched from a feed card, the Minimal miniplayer fade and the floating snap passed. The Ghost **Ask every time**
  prompt crashed in `Shell_UrlActivity` (`createPeer() called outside of onCreate`); fixed in `73cb9c8b4`.
- `moto-r4-ghost` (YouTube `int4`): the Ghost prompt opens cold and warm, each choice plays once, and an active Ghost
  session skips it. No crash.
- `moto-r5` (both apps, `int6`): the visionOS default and client order, the channel search dialog toggle, hiding
  More, the thumbnail-border row, the You-tab account switcher, the Ghost active switch and history list, the
  fresh-install defaults, Irish and Hebrew, quality lists up to 2160p, the Feature flags manager, the update
  notice's offline Check now toast, the Translations link and the icons passed in YouTube. Music passed the
  playback source inspector (row and menu long-press), Export logs, the settings menu filter, the Start page order
  and the offline update toast. It found the channel search sort chip showing a raw object name, fixed in
  `102c86378`. Its online update check returns 404 until the `reseam-preview-feed` index is published.
- `moto-r6` (both apps, `int7`): the sort chip reads `Relevance ▼` and follows each sort. The Music Miniplayer page
  opens from Player with blur 20, album tint on and opacity 25. Android Auto on the DHU connects, shows the browse
  root, opens a playlist's song list without starting it, and Play all plays.

Not proven on the device: the description Dislikes row, which 21.39.525 does not render in its horizontal
Likes/Views/Date strip (production rewrites the same element); the Hide Chapters button (no chaptered fixture);
Bottom alignment on a 16:9 video; and Discord presence.

Not proven on the device: Android Auto cached-file playback and the **Downloaded playlists** folder, which lists
device-file downloads only (the test app uses Stream mode, as in production).

## Production v1.70.0 port

Ported from 2026-12-16 to 2026-12-18 on `reseam/p170` (from `4204b5fda`, preview 1), against Morphe `4e1fa25fb`:
v1.70.0 (`aa2d51560`) plus one later Music fix, "Keep shuffled stream downloads in the selected playlist". The
catch-up audit found production's head still at `4e1fa25fb`, so nothing arrived after the freeze. The release is
`1.70.0-reseam-preview.1`. It needs Reseam engine 1.6.0 (next section).

Parity here means: all app features of Morphe v1.70.0 plus that fix, except the differences listed under
"Differences from Morphe v1.70.0" below. The plan, the parity audit and the receipts are in `work/reseam/p170/`
(`plan.md`, `parity-audit.md`, `result-*.md`, `int/*/summary.md`). The re-audit (Q1) accounts for all 141 commits
after v1.62.0.

Ported, in four waves with fix slices after each:
- **Wave 0, foundations:** engine 1.6.0, YouTube 21.49.128 and Music 9.50.51 (both listed first), and a shared HTTP
  transport (IPv4 fallback, cancellation, Android 17 background playback). A POST body without `setDoOutput(true)`
  copied from Morphe threw, so visitor data was never fetched; fixed here with two tests.
- **Wave 1, YouTube:** Continue watching on startup and the Minimal miniplayer fixes, Hold gesture with the drag-up
  launcher, live stream speed, overlay button order and Legacy speed list, Hide Chapters / In this video on old
  versions, smooth seekbar in Shorts, the custom OpenAI-compatible provider, caption timing offset and generated
  captions, voice over resume, feed filters and watched videos, Interface ambient colors, Glass thumbnail badges,
  Shorts glow, swipe previews and rail buttons, wide search bar, Classic channel header and Force system font.
- **Wave 1, Music and shared:** stream downloads, queue, shuffle and Android Auto startup, glass navigation bar,
  album redirects, lyrics and Discord fixes, settings search from any page on the typed schema, and the Cast
  transport.
- **Wave 2:** YouTube native Cast (Restore old Cast behavior), Casting without ads, Music speakers (Cast, Sonos,
  UPnP), the Settings assistant, the RVX Runtime 1.1 client for mount builds, video copies for stream downloads and
  Android Auto search over downloads.
- **Wave 3:** translation sync (tr, ja, ru, uk), then fixes from the re-audit: Music Lyrics and Related after
  reconnect, Shorts menu scope and effects, downloader pickers and watch counts, the recommended YouTube version,
  and the settings-export policy.

### Differences from Morphe v1.70.0

What remains comes from the engine, the root packaging or a deliberate choice. The re-audit's last open gaps are
closed (`parity-audit.md`, then `int/w2c`).

**Engine and Manager limits (engine 1.6.0):**
- **Music Light theme** is not offered, and **Precompile legacy themes** is skipped with a warning: the engine can't
  write the `mcc816` and MCC/MNC qualifiers yet (`engine16/`, `result-E0Engine16.md`). On Music 9.50.51 the light
  comment composer and wordmark wait for the same support (`result-V2Music950.md`).
- **YouTube Feature flags manager:** double and long flags are hooked only on 21.35 and newer (patch logs of
  `int/w2c-m/yt2005-arm64-v8a-install` and `int/w2b-ext-arm/yt2113-arm64-v8a-install`).
- **Experimental versions:** 21.45.90 and 9.45.51 are listed without the label; Reseam 1.6.0 can't mark a version
  experimental.
- **Custom player icons ZIP and Custom translations:** as for preview 1, the CLI takes the file and the Manager
  picker takes folders. Manager 1.10.0 was not run.

**Root (mount) installs.** Mount output keeps the stock manifest, so the patches that change it are left out
(`int/w2c-m/*mount*/summary.json`, event `left out of mount`):
- YouTube 21.49.128 and 21.39.525 (7): Casting without ads, Music client discovery, PoToken provider service,
  Custom branding, GmsCore support, Video delay automation, Ghost mode share target. 20.05.46 (5): the same without
  Casting without ads and Ghost mode share target.
- Music 9.50.51 and 9.40.51 (5): Jam bridge service, PoToken provider service, Custom branding, GmsCore support,
  Discord app visibility. Music 8.30.54 also leaves out Casting (`c4/m-old-arm/`), because its stock manifest lacks
  `ACCESS_LOCAL_NETWORK`; so do 9.15.51 and the other 8.x. 9.40.51 and newer declare it
  (`audit-casting.md`, "Manifest, Android permissions"), so Music Casting mounts there.
- **RVX Runtime 1.1** replaces the manifest entries these patches added, for apps mounted over the stock package.
  The client is in both apps. The Runtime serves Ghost share-target links, Music Discord Rich Presence, Music Jam
  through the Jam Layer, the local PoToken provider, YouTube video delay automation and the Music button target. It
  trusts only the stock package names with Google's signature, so it accepts a mount and never a renamed or
  re-signed install. The test install reports "Not detected / Module not found" and logs nothing
  (`int/moto-m/summary.md`, part D). The **RVX Runtime status** row in Miscellaneous shows the state. Moto round M
  (module 1.1.0, signer `e3f986bc…`) showed Connected in both root apps with each feature available; none of the
  features was exercised through the Runtime. The status sheet's "Get the Runtime" link points at the `runtime`
  branch of this repository.
- **Music button target:** the default stays `com.lavin33.rvx.youtube.music`, also in a mounted YouTube. A user with
  Google's Music package mounted has to change it. The RVX Music button node was not present in the mounted
  YouTube's player in round M, so this was not exercised.
- Mount builds don't include the **Settings assistant** (install-only, off by default).
- Round M cast from the mounted YouTube to "Living Room TV": with Restore old Cast behavior off, picking another
  video ended the session; on, the session stayed, closing the player kept casting, and swiping down minimized it.
  "Living Room TV 2" is not on the network any more.

**Patch selection:**
- Disable continue watching prompt and Hide Shorts dimming are part of their parent patches. Their in-app switches
  stay.
- Install-only separate patches: Video delay automation, Ghost mode share target, Discord app visibility, Casting
  without ads, Jam bridge service, PoToken provider service, Music client discovery, and the Settings assistant.

**Settings and player presentation:**
- **Settings search** resizes only the idle pill. Reseam's search bar has no hook for the one-time label highlight in
  choice dialogs and no separate focus for an inline switch row (`result-S1SettingsSearch.md`, "Gaps against
  Morphe"). The search tips card is ported (`q1t`). A long press on a greyed result reveals the parent toggle on
  YouTube (the slice's contract); Morphe reveals the dependent row.
- **Minimal miniplayer** and **Ghost link chooser** are unchanged from the v1.62 port (see above).
- **Music speakers:** the Cast transport is byte-identical to Morphe's. A speaker that belongs to a stereo pair
  ("Living Room speaker" is a Nest Audio in "Living Room pair") answers the launch with `NOT_ALLOWED`. The app now
  toasts "… refused the connection. If it is part of a speaker pair or group, choose the pair or group instead."
  (`int/moto-k/summary.md`, `c4b`). The Cast button label keeps reading "Cast. Disconnected" while streaming; Morphe
  does not update it either.
- **Speaker track-end fallback:** `TrackEnd` plus `SpeakerManager.advancePastEnd()` skips once when a speaker plays
  1.5 s past a known duration. It guards the stall Moto round K hit twice. In round L, five of five track ends
  advanced by themselves and the fallback line never appeared, so it is proven by host tests only
  (`int/moto-l/summary.md`).
- **Translations:** tr, ja, ru and uk match Morphe where a Morphe text maps safely to the Reseam string. Typed
  coverage after T1: tr 4,353 of 4,929 YouTube strings (was 3,288), ja 4,156, ru 4,382, uk 4,363. T1b and T1c added
  the Q1 strings, placeholder-aware matches, the Ghost runtime strings for all four and the update notice (YouTube
  after T1c: tr 4,381, ja 4,168, ru 4,403, uk 4,394; Music: tr 1,631, ja 1,264, ru 1,642, uk 1,634). The rest are
  Reseam-only texts, texts Morphe lacks, or English that differs (`t1/`, `t1b/`, `t1c/`). Other languages were not
  touched. As in Morphe, RVX → Language changes the settings screens only; the Ghost chooser follows the system
  language (`int/emu-w2d/`, `t1d` finding).

**Settings assistant and Casting without ads:** both are ported from Morphe and are install-only. The assistant
(separate R8-built DEX, consent-gated 186 MB model download) ran on the x86_64 emulator only
(`int/emu-a1/`, `int/emu-w2b/`). "(no ads)" casting (YouTube 21.23+) ran on the emulator without a receiver: the Cast
menu lists the entries only for discovered devices and does not crash (`int/emu-w2b/`). It was not cast to a TV.

**Updates, settings and data**, and **Distribution and platform** are as in the v1.62 port: one-way settings
migration, local crash reports, Reseam-only extras, Android 7 or newer, and the same default package names with the
**Legacy** preset. The backup policy changed: exports keep `revanced_settings_search_entries`, and Music asks before
adding the Last.fm and ListenBrainz logins (unticked by default); exports with an OpenRouter or custom API key warn
first (`int/w1-emu-b/summary.md`).

**GmsCore and new package names (user note):** with GmsCore, a patched app with a new package name picks the first
account GmsCore knows without asking (`plan.md`, owner's carried-over note; no device receipt in this port).

**Findings that are production behavior, not Reseam regressions** (details in `plan.md`):
- The Music Video pill on a downloaded song with an audio-only copy shows "Video not available" online. The
  VC slice made more songs get a video copy (the C24 playlist download paired 5 of 8 and saved 5 video copies,
  where it saved 2); two stay audio-only because the search is ambiguous (`int/moto-h/summary.md`).
- The separate **Downloaded Playlists** list exists for device-file downloads only; stream copies join Library →
  Playlists. No local search over stream copies exists in production; the port added one for Android Auto
  (`int/moto-g/summary.md`).
- A manual **Next** in the car never runs the radio restriction; the natural end of a shuffled downloaded playlist
  does (`int/moto-f/summary.md`).
- Album redirects keep Morphe's 45 s duration limit; the Thriller short film (13:42) vs the album song (5:58) isn't
  matched.
- Production bugs found: visitor data is never fetched since v1.68.0, the media notification seek hook patches a
  feature flag on 21.49, the Minimal miniplayer Play/Pause label never updates, and bilingual captions skip ordinary
  auto-generated tracks with `variant=gemini`. Reseam has fixes for the first three and carries the last as in
  production. Downloads: a mid-download googlevideo redirect to another host stalls the song download (same in
  both; not fixed), and a failed range download was reported as "Unbalanced enter/exit" (fixed in Reseam, `q1z`).

### Host verification

- Integration builds, each on a merge of the slices so far (CLI 1.6.0, `--cli reseam/bin/reseam-1.6`):

| Build | Tests | YouTube 21.49.128 install / mount | Music 9.50.51 install / mount |
| --- | ---: | ---: | ---: |
| `int/w0d` (wave 0) | 5,210 | 111 / 105 | 68 / 63 |
| `int/w1d` (wave 1) | 5,901 | 115 / 109 | 69 / 64 |
| `int/w2a` (+ AA search, VC, R1, C2) | 5,986 | 118 / 112 | 71 / 66 |
| `int/w2b` (+ A1, C3, C4, R1 fixes) | 6,044 | 119 / 112 | 72 / 67 |
| `int/w2c` (+ Q1 fixes, T1) | 6,118 | 119 / 112 | 72 / 67 |
| `int/w2d` (+ q1x, q1t, t1c, q1z) | 6,119 | 119 / 112 | 72 / 67 |

  All cases 0 failed, mount manifests identical to stock. `int/w2c-m/matrix.md` also has YouTube 21.39.525
  118 / 111 and 20.05.46 118 / 113, Music 9.40.51 72 / 67. Binary XML checks of every output pass
  (`int/w2c-axml.txt`, `int/w2d-axml.txt`, 0 failures). `int/w2b-ext-*` patch the other versions (YouTube 21.45.90
  and 21.13.164: 118; Music 9.45.51 72, 9.15.51 72, 8.30.54 and 8.28.54 and 8.12.54 71, 6.20.51 forced 72); 6.20.51's
  run exits 1 only on the default `apksigner` floor (minSdk 21 wants a v1 signature) and verifies with the floor at 24
  (`int/w2b-ext-620/signature-minsdk24.txt`).
- Final bundle (signed with the preview key, SHA-256 `9b8b22fcbfa76decd7138fe8a5b409e8e7b865078fccb2ba54d5366e3af5639f`,
  `bundle list --trust` shows the signer trusted): 6,119 tests, signed smoke matrix (install / mount applied)
  YouTube 21.49.128 119 / 112, 21.39.525 118 / 111, 20.05.46 118 / 113, Music 9.50.51 and 9.40.51 72 / 67, 0 failed,
  every mount manifest stock-identical, binary XML checks pass (`release/final-smoke/`, `release/final-axml.txt`).
- New warnings are only the intended version gates: Continue watching on startup needs 21.30, Hide watched videos 20.22,
  Interface ambient colors 21.30, Casting without ads 21.23, Music Casting 8.12, Music Lyrics and Related after
  reconnect 9.40, Feature flags double and long flags 21.35. On 20.05.46 the native Cast video selection decision is
  not found, so Restore old Cast behavior warns and skips its part there.

### Device verification

Emulator rounds (x86_64 `rvxtest`, install builds, prefs restored after each round):
- Wave 0: `int/w0b-device/` (11 settings steps, lyrics, Return YouTube Dislike, SponsorBlock, caption translation,
  background playback and **Check now** against the preview 1 index), `int/w0c-device/` (YouTube 21.49.128 launch,
  playback, fullscreen, Shorts, miniplayer, settings), `int/w0d-device/` (the media notification seek hook moves
  +30 s / −10 s exactly, visitor data fetched in 139 ms, Music 9.45.51 plays and shows the bundle version).
- Wave 1: `pa/device/`, `f1/device/`, `int/w1-emu-a` to `int/w1-emu-i` (Continue watching, Minimal bar, smooth Shorts
  seekbar, custom provider, voice over, captions, feed filters, Shorts swipe, hold gesture, settings search,
  live stream speed). They found a crash of YouTube 20.05.46 at every launch (a stale seekbar read after the engine
  inserted an alignment NOP; fixed in `48927dc39`, then launched and played) and a crash when typing in settings
  search (a row with no title); both were fixed.
- Wave 2: `int/emu-w2a` (Casting page, row default off, restart prompt on panel close; the RVX Runtime row was
  missing and fixed), `int/emu-a1/` and `int/emu-w2b/` (assistant consent, download, suggestions, icons, guide card,
  C3 page), `int/emu-w2c-yt/` (Shorts menus and effects, downloader sheets, tablet counts, icons) and
  `int/emu-w2c-ytm/` (reconnect Lyrics and Related, backup opt-in 6 of 6, navigation note). All pass.
- Final fixes: `int/emu-q1x/` (the Downloads chip lists new downloads without a restart; it found the "Unbalanced
  enter/exit" failure) and `int/emu-w2d/` on the `w2d` build (6 of 6 first downloads stored, offline playback from
  the file, search tips in both apps, Turkish and Japanese settings text).
- `int/emu-q1w/` on the final bundle: the YouTube downloader saves an auto-generated SRT and a manual VTT subtitle
  with their videos, both play with captions on the Downloads page. Before `q1w` the dependency shrink dropped enum
  `values()` methods (commons-lang3, gson, okhttp, protobuf), so the subtitle step threw an
  `ExceptionInInitializerError`; the root build now adds the standard enum keep rule.

Moto rounds (Moto Edge+ 2023, Android 14, ARM64, USB; test packages `com.lavinhoque33.rvx.*` with the test account,
root apps only for mount checks; each owner-approved; every APK put on the phone passed the root ART verify scan with
0 hard failures):
- `int/moto-a`: YouTube 21.49.128 and Music 9.50.51 install builds: playback, background playback, queue, shuffle
  keeps the tapped song, Song/Video pill, seekbar position, lyrics, settings.
- `int/moto-b`, `moto-f`, `moto-m`: root mounts of the wave 0, wave 1 and wave 2 builds over stock 21.49.128 / 9.50.51:
  one bind per app, manifests identical to stock, both apps start, RVX settings open and show the bundle and engine
  version, relaunch after `am kill` is fine. Round B saw an empty feed for about five minutes in the first process
  after the stock update; round F's first and second cold process had the feed within 5 s. Round M added the Runtime
  1.1.0 module: Connected in both apps; and the C2 cast check above.
- `int/moto-n`: the Restore old Cast behavior switch on the mounted YouTube saves within 1 s and the "Restart to apply
  changes?" prompt shows on leaving the settings, three of three times. Round M's apparent failure was a wrong key in
  its restore step.
- `int/moto-o`, on the first final bundle (same code apart from `q1w`): both apps start and show
  `1.70.0-reseam-preview.1 · Engine 1.6.0`; on Music 9.50.51 a song downloads on the first try, plays offline, and
  after reconnecting Lyrics and Related fill in, twice. It found the downloader subtitle failure fixed in `q1w`.
- `int/moto-c`, `moto-e`, `moto-h`: Music 9.50.51 shuffle, undo, offline library, Downloads chip, instant offline
  playback, queue tap, checkmark, crossfade, glass bar and dock, album redirects, video copies after the VC fix.
  Round C found a crash opening Music settings (an icon row XML; fixed in `54eaba46e`). Its Song/Video pill failure
  was a test error. Round E's Thriller redirect miss is the 45 s limit, as in production.
- `int/moto-d`, `moto-g`: Android Auto on the desktop head unit: browse, playlist song list, Play all, downloaded
  playlists online and offline, reconnect, Smart Shuffle Keep, and offline search (offline answers in about 1 s,
  no match shows "No items" in about 3 s, online unchanged, server blocked: the downloaded song after about 30 s).
- `int/moto-i`: YouTube Casting page and the duplicate filter pass (each receiver once). No session ever connected on
  a GmsCore install, with the setting off or on.
- `int/moto-j`, `moto-k`, `moto-l`: Music speakers: Casting row and the Cast button; "Living Room pair" connects,
  pause, seek, Next, volume and disconnect work, and the phone continues at the same position; "Living Room speaker"
  gives the new toast. Track ends: 5 of 5 advanced on the receiver.

Not proven on a device: casting without ads to a receiver (C3), Sonos and UPnP speakers, the speaker track-end
fallback, the Settings assistant on a phone (and Gemini Nano), features served through the RVX Runtime (Ghost
share, Discord, Jam, video delay, button target, PoToken), the Music button node in a mounted YouTube, Android 17, a
network that drops IPv6, Force system font's visible effect (all seven hook sites are in the 21.49.128 dex; the
emulator comparison was not conclusive), the Shorts overlay position bar, the Hype row, the in-app **Check now** on a
physical phone. The final bundle ran on the emulator (`int/emu-q1w/`); the Moto rounds ran on earlier builds of this
branch, the last one on the first final bundle.

## Engine 1.6.0

From the v1.70 port on, the bundle builds with Gradle plugin 1.6.0 and needs Reseam engine 1.6.0 or newer (Reseam
Manager 1.10.0 requires it). The app runtime comes from the engine that patches, so the RVX settings hooks into its
private classes follow 1.6.0:
- `settingsPage` takes the page as an `OpenPage`; the hooks read its id where they read the page id before, and the
  search navigator wraps a page id in an `OpenPage`.
- Theme, icon and artwork previews decorate the titles of the options `TextualRowsKt.dialogOptions` builds.
- A section label is now the first child of its row group; the patch-information copy reads it there.
- Single-value sliders get Reseam's own step buttons; the RVX "−"/"+" buttons stay on range sliders only.
- Reseam keeps the root page's search query when it rebuilds the page, so RVX search mode comes back with it.

Reseam 1.6.0 still can't write MCC/MNC qualifiers or label versions as experimental, so the Music Light theme gate and
the experimental-version note above still apply. The bundle no longer patches completely on engine 1.4.x.

## How to resume

The current build is `1.70.0-reseam-preview.1` on `reseam/p170`, based on Morphe v1.70.0 plus `4e1fa25fb`. Preview 1
(`1.62.0-reseam-preview.1`, `reseam/p162`) is published and stays in the index. The release documents are in
`work/reseam/p170/release/` (`release-notes.md`, `publish-plan.md`).

1. **Refresh the inputs.** Fetch the fork's production branch (`fork/rvx-latest`) and see what moved after
   `4e1fa25fb`. Check the Reseam engine and Manager releases: Reseam 1.6.0 is the baseline, and MCC/MNC qualifiers
   (Music Light theme, Precompile legacy themes) and an experimental-version label would close two differences.
2. **Plan the next port like the last one.** Cut the production range into slices with a port map per area, run them
   in waves from `reseam/p170`, and end with a catch-up and parity audit (`work/reseam/p170/plan.md` is the model).
   Production changes after `4e1fa25fb` start the next `N.N.N-reseam-preview.N` number.
3. **Build.** You need JDK 17 (Gradle may run on 21) and `ANDROID_HOME`. The Gradle plugin `app.reseam.workspace`
   comes from Reseam's Maven at `https://git.reseam.app/api/packages/reseam/maven`. `./gradlew unsignedBundle` packs
   and loads the bundle; `./gradlew bundle` needs a matching `RESEAM_BIN` and a signing key. Run the matrix with
   `--cli reseam/bin/reseam-1.6`.
4. **Check the matrix and the mount manifests.** Every supported version, install and mount, with 0 failed and mount
   manifests identical to stock; then a binary XML check of every output.
5. **Device proof.** Emulator first; Moto rounds need the owner's approval each time (rooted Moto over USB, test
   packages, test account, fork device rules). Root mounts also need the RVX Runtime 1.1 module.
6. **Publish** only with the owner's approval, from `work/reseam/p170/release/publish-plan.md`.

Rules that still apply on this branch:
- Never push to `rvx-latest` from here.
- Fast-forward pushes only. Never stash, reset, checkout, restore or force-push.
- Owner decisions in the project notes still hold (downloads, Android Auto, crossfade, settings conventions).
