# Reseam migration: experimental branch

Modified by lavinhoque33, 2026-12-05.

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

## How to resume

1. **Refresh the inputs.** Fetch anddea (`origin`), and look at what changed on `origin/dev` after `3c2620137` and in
   the Reseam engine and Manager. Check whether anddea#1967 (mount) is fixed.
2. **Rebase the plan, not the code.** This branch has no fork code yet. If anddea moved on, start a new branch from the
   newer anddea release, or merge it here before any port work.
3. **Get the stage 0 decisions** from the owner: bundle name, keys, crash collection, license notices.
4. **Build.** You need JDK 17 (Gradle may run on 21) and `ANDROID_HOME`. The Gradle plugin `app.reseam.workspace`
   comes from Reseam's Maven at `https://git.reseam.app/api/packages/reseam/maven`. `./gradlew unsignedBundle` packs
   and loads the bundle; `./gradlew bundle` needs a matching `RESEAM_BIN` and a signing key.
5. **Port stage 0.** Use `api-mapping.md` as the cookbook. The fork's code on `rvx-latest` is the reference for
   behavior.
6. **Root proof.** Test on the rooted Moto over wireless ADB with the fork's device rules. Mount the result, and
   compare it with a normal install and with the Morphe build's root module.
7. **Report go or no-go** to the owner before stage 1.

Rules that still apply on this branch:
- Never push to `rvx-latest` from here.
- Fast-forward pushes only. Never stash, reset, checkout, restore or force-push.
- Owner decisions in the project notes still hold (downloads, Android Auto, crossfade, settings conventions).
