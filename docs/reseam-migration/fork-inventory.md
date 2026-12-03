# Reseam scoping: complete fork delta inventory

**Recommendation: B with a migration gate.** Keep Morphe as the supported release line while preparing a separate, pinned `3c2620137` Reseam integration. Reapply the fork’s *net behavior* by feature, not its commit history, and do not ship until the current install/update route and both app baselines are demonstrably equivalent. [INFERENCE] The upstream translation is valuable for shared infrastructure and small changes; it does not supply the fork’s major implementations. A source tree that compiles and reports “applied” is not a compatibility proof.

## Evidence and accounting

- Comparison: `git merge-base 33e79b2a6 origin/dev` → `cb4e35f7d` (anddea v4.4.0-dev.9). `git rev-list --count cb4e35f7d..33e79b2a6` → **702 commits**. Fork v1.58.0 snapshot is `33e79b2a6` (same tree as `bdd179375`), not just the release tag `b70718625`. anddea v5.0.0-dev.1 is `3c2620137`; migration commit `9d2d12975` is **4,826 files, +175,328 / −202,151**.
- Fork totals below use `git diff --stat`, `git diff --name-status -M`, and `git diff --numstat -M` at the pinned endpoints. One rename = one file under its destination feature; a Git A/D pair can still be a logical replacement. No diff of patcher upstream commits is included in the fork totals. Binary assets count as files, not text LOC. Test means `*/src/test/` or `tests/` (including harnesses, support code and fixtures). Generated patch/feed JSON and documentation are counted, not treated as code to port line-by-line.
- Every file has one primary owner area for accounting. Repeated changes to a path count once in the endpoint diff; aggregate XML, `Settings.java`, shared hooks and central icon maps count under their owner, not once for each consumer. Path/behavior attribution, difficulty and dependency sequencing are **[INFERENCE]**; statuses, line counts and conflict logs are observations. The full per-file ledger records the attribution.
- Conflicts below are diagnostic **records** from the five `conflict-*.txt` buckets, mapped to the fork path by direct name or common `src/…` suffix across the v5 layout. The order is **L** location, **MD** modify/delete, **C** content, **RD** rename/delete, **RR** rename/rename. Do not read a location conflict as a semantic rewrite, or lack of a conflict as evidence of compatibility. Assign RD and RR by source/fork destination; assign other records by their affected path.

Trial: **1,281 unique unmerged paths** (`conflicts.txt`) vs **1,291 conflict records** (`trial-merge.log` slices); duplicate/secondary diagnostics make those different measures. **865 / 1,291 = 67.0%** location records; **426 / 1,291 = 33.0%** other types. 11 diagnostic path(s) had no unambiguous fork delta mapping and were assigned by area path rule; their identifiers are noted below. Neither count is an estimate of files that need hand-porting.

**Difficulty [INFERENCE]:** M = mechanical moves/resources/runtime logic not coupled to the patcher; S = settings schema/UI integration; B = target queries, insertion, and generated bindings; H = deep bytecode, multi-version/runtime interactions, resource/manifest changes or specialized settings/extension packaging. Multiple letters indicate mixed work, not separate tallies. Stage is the integration order below.

| Feature area | Stage | Difficulty | Files A/M/D/R | Non-test files | Non-test + / − LOC | Test files | Test + / − LOC | Conflict L/MD/C/RD/RR |
|---|---:|:---:|---:|---:|---:|---:|---:|---:|
| Build, CI, releases, Manager feeds, update notice | 0 | H | 11/16/0/0 | 26 | 4,711 / 436 | 1 | 94 / 0 | 4/7/4/0/0 |
| Shared patch framework, networking, compatibility | 1 | B/H | 55/81/3/0 | 123 | 7,582 / 2,399 | 16 | 1,528 / 0 | 30/35/16/1/0 |
| Shared settings host, search, migration, translations | 1 | H | 32/80/2/1 | 103 | 12,666 / 6,393 | 12 | 1,293 / 0 | 19/76/5/1/1 |
| Branding, player and settings icons | 2 | M/S/H | 195/23/2/1 | 217 | 11,720 / 708 | 4 | 864 / 0 | 21/3/3/2/1 |
| SponsorBlock | 2 | S/B | 5/9/1/0 | 13 | 667 / 387 | 2 | 534 / 0 | 3/4/3/1/0 |
| YouTube misc., account, casting, privacy, notifications | 2 | S/B | 83/76/2/0 | 147 | 16,876 / 3,081 | 14 | 3,263 / 0 | 54/26/22/2/0 |
| Music chrome, navigation, account and filters | 2 | S/B | 28/30/0/0 | 46 | 2,721 / 1,243 | 12 | 1,647 / 0 | 19/19/9/0/0 |
| Music playback variants, A/V switch, DRC and queues | 3 | B/H | 45/6/0/0 | 43 | 7,156 / 30 | 8 | 1,071 / 0 | 24/4/1/0/0 |
| YouTube feed, search, navigation and cards | 3 | B/H | 62/42/1/1 | 78 | 14,433 / 1,207 | 28 | 4,322 / 12 | 44/22/12/1/1 |
| YouTube player, quality, miniplayer, swipe, action bar | 3 | B/H | 163/78/5/0 | 220 | 15,175 / 4,933 | 26 | 4,129 / 7 | 142/30/24/4/0 |
| YouTube Shorts | 3 | B/H | 91/11/2/0 | 96 | 6,853 / 578 | 8 | 1,092 / 0 | 19/7/4/2/0 |
| YouTube captions, Voice-over Translation and Gemini | 3 | S/B/H | 1/5/0/0 | 5 | 35 / 16 | 1 | 175 / 0 | 1/1/1/0/0 |
| Glass menus, theme, translucency and appearance | 3 | H | 58/20/2/0 | 64 | 11,123 / 1,584 | 16 | 3,264 / 0 | 31/7/10/1/0 |
| Music Discord Rich Presence | 4 | S/H | 24/0/0/0 | 19 | 3,524 / 0 | 5 | 418 / 0 | 23/0/0/0/0 |
| Music Jam and scrobbling | 4 | B/H | 42/0/0/0 | 41 | 10,669 / 0 | 1 | 114 / 0 | 32/0/0/0/0 |
| Music Smart Shuffle | 4 | H | 32/0/0/0 | 18 | 3,952 / 0 | 14 | 2,853 / 0 | 22/0/0/0/0 |
| Music lyrics | 4 | H | 9/39/0/0 | 32 | 3,842 / 395 | 16 | 1,235 / 7 | 9/2/10/0/0 |
| Music crossfade and playback fades | 5 | H | 31/3/2/0 | 23 | 6,148 / 5,146 | 13 | 3,641 / 0 | 21/2/1/0/0 |
| Music downloads, stream cache and offline Library | 6 | H | 299/12/8/0 | 213 | 45,945 / 1,879 | 106 | 18,594 / 0 | 253/6/5/6/0 |
| YouTube downloader, offline player and export | 6 | H | 77/22/7/0 | 80 | 11,659 / 4,322 | 26 | 3,788 / 0 | 59/7/9/4/0 |
| Music Android Auto and offline Auto surfaces | 7 | H | 50/0/0/1 | 37 | 8,493 / 4 | 14 | 1,476 / 0 | 35/0/0/0/1 |
| **Total** | — | — | **1,393/553/37/4** | **1,644** | **205,950 / 34,741** | **343** | **55,395 / 26** | **865/258/139/25/4** |

| File kind | Files | + / − LOC | Binary files |
|---|---:|---:|---:|
| Build, distribution, docs and metadata | 18 | 4,403 / 431 | 0 |
| Compile-only host stubs | 13 | 198 / 0 | 0 |
| Gradle test sources and fixtures | 332 | 54,186 / 26 | 8 |
| Java/Kotlin extension sources | 777 | 129,068 / 19,222 | 0 |
| Kotlin patch sources and generators | 369 | 49,381 / 9,153 | 0 |
| Resources, proto schemas and extension manifests | 467 | 22,900 / 5,935 | 37 |
| Standalone harnesses and fixtures | 11 | 1,209 / 0 | 0 |

### Morphe ports: cross-cutting, not additional files

`PROGRESS.md:10046–10101` (Batch A), `10129–10167` (Batch B), `10169–10205` (Auto follow-ups); these are measured commit-range net diffs, not extra rows to add to the endpoint table. Central settings strings, changelog and extension hosts are shared with other commits. The six Batch A code commits start **after** feed-sync commit `b1be4f931`; Batch B includes fork #119 as documented. Earlier Morphe ports are assigned to their features: Auto `dedab1076`; Jam `e80f3391c`; scrobbling/playlist tap/A-V/pitch `a92a2d4e6`; settings/status/nav `198d4a6fa`; speed `bcfe511eb`; shared copy text/volume/skip silence `0bb32d95e`; proxy `12e59bd2d`; YouTube feed cards/view count `0ec3329ee`, comments/channel search `d025f055a`, video delay/live Shorts/animations `fe5fb4474`, DeArrow/continue watching/PiP/captions `9ef96fdf0`.

| Port slice and risk [INFERENCE] | Net-diff range | Files A/M/D/R | Non-test files (+ / −) | Test files (+ / −) | Final-path trial conflicts L/MD/C/RD/RR¹ |
|---|---|---:|---:|---:|---:|
| Batch A: `.e` templates, ambient, quality menu, Music MediaSession/Jam, theme loop, PoToken, original audio (B/H) | `b1be4f931..95a309a09` | 6/52/1/0 | 45 (1,334 / 344) | 14 (742 / 15) | 24/11/10/1/0 |
| Batch B: Auto, counterpart selection, Discord, nav, lyrics, PCM fades (S/B/H) | `ad7124f08..abc6c0aca` | 67/62/0/0 | 98 (11,345 / 637) | 31 (3,065 / 4) | 64/9/13/0/0 |
| Batch B Auto follow-ups: settings subscription and owned-list paging (H) | `abc6c0aca..e2f917aab` | 3/7/0/0 | 7 (177 / 41) | 3 (150 / 20) | 6/1/1/0/0 |

¹ Overlapping overlay, matched by original/destination `src/…` suffix; later renames can affect this attribution. Counts can overlap both between batch rows and with the primary table.


## What to take from v5, and what not to resurrect

**Ancestry is not feature parity.** `git merge-base --is-ancestor` confirms the owner’s [YouTube downloader #1883](https://github.com/anddea/revanced-patches/pull/1883), `15305a359d` (Iram Tazim Hoque/Lavin), and [Music device-files downloader #1884](https://github.com/anddea/revanced-patches/pull/1884), `9b4d973eb` (lavinhoque33), are ancestors of the common base **and both tips**. They are shared starting points, not evidence that the later fork offline players/caches landed upstream. The fork’s `8188c908c` attribution commit is not in v5; preserve authorship credit on the touched headers in the new tree. The non-merge upstream range from the base contains seven commits: Aaron Veil’s migration `9d2d12975`, independent Apple Music artwork `cb7dc2c77` and Glass menus `83b6395f8`, translation sync `0df588919`; COOLak’s VoT `0e429b849` ([#1955](https://github.com/anddea/revanced-patches/pull/1955)); Max Hogan’s IPv6 request fallback `d061ba534` ([#1957](https://github.com/anddea/revanced-patches/pull/1957)); and bot release `3c2620137`. Keep nonconflicting upstream fixes, with a behavior check against the fork. No additional fork PR is evidenced in that range.

| Area | What v5 contains | What the port must preserve or add |
|---|---|---|
| Music downloads | The #1884-derived `interaction/downloads/DownloadsPatch.kt` plus upstream `NativeDownloadsPatch.kt`, `NativeFingerprints.kt` and `NativeDownloadsBridge` (under `apps/youtube-music/patch` and `shared/common`). The former already has Reseam points, bindings and a 7.25 gate. | Use the translated entry and dependency patterns, not the legacy implementation. Preserve the fork’s global three-mode choice, separate local-file and stream-cache ownership, online/native card routing, album row identity, full-offline library, restart/back, pause/resume/sync, export, availability and removal, offline copy playback/seek, and stream-checkmark semantics. `OfflineReplay`, `StreamSwap`, `PillVideoSwitch` and `PlaybackRequestIdentityInstaller.kt` are specific port payload. |
| YouTube downloads | #1883-derived `general/downloads/DownloadActionsPatch.kt` plus the v5 `general/downloads/native/` track. Upstream README calls it built-in/external plus offline Library, too. | Keep fork YouTube player route and module/ABI, external quick menus, offline captions/VoT/SponsorBlock metadata, batch selection and portable export, not parallel old `InAppDownloadsPatch`/`native` runtime. Treat Media3 relocation and optional DEX as first-class packaging work. |
| Android Auto | `music/utils/fix/androidauto/AndroidAutoCertificatePatch.kt` (certificate), not the fork’s full `music/misc/androidauto/AndroidAutoPatch.kt`/catalog code; compare README rows and both paths. | One Morphe-derived Auto implementation (`dedab1076` plus later port), no resurrected “Restore Android Auto playlists” patch. Port Auto settings/browse, play-all/track rows, shelf continuation fix, artwork and dispatch against fork Music downloads. Snapshot behavior per `PROGRESS.md:10228–10234`: stream-copy lists join AA Playlists with **Downloaded songs** last; separate **Downloaded playlists** holds device-file playlists. The same-day revert explicitly rejected separating stream lists here; do not reintroduce the reverted layout. Keep per-connection **Settings** refresh (`6eab53e95`, `AndroidAutoPatch.java:369,1176,1530`); final code separately retains a single **root** subscription (`:407,1174`). The extra per-connection root change is the part reverted by `33e79b2a6`. |
| Crossfade/fades | Its own `interaction/crossfade/CrossfadePatch.kt` and `Fingerprints.kt`, generated `CrossfadeManager` and player settings, already gated at 9.00. | Keep owned PCM path (`8bed3860b`), manual/auto advance, bounce/stop/teardown, mode handoff and #119 pause/resume/seek fades (`9e9032894`). Use v5 infra and settings conventions, not stock/upstream retention semantics or a VazerOG implementation. Native 9.40+ backport candidate is not a new requirement of this migration. |
| Lyrics | Existing third-party lyrics providers, UI, romanizers, and tests, translated around `layout/lyrics/LyricsPatch.kt` and `LyricsSettings.kt`. | Reapply actual provider/format/cache differences rather than overlay all sources; restore repeat/nested text handling, button on missing native lyrics, repaired miniplayer call, player live strip, language and clock fixes. v5 references crossfade’s `PauseVideoFingerprint` / `PlayVideoFingerprint`; make those shared native lifecycle dependencies explicit when replacing upstream crossfade. |
| Glass and Music chrome | `83b6395f8` adds both Glass menus wrappers and shared hooks. Existing translated Music navigation has glass miniplayer/nav rows and separate settings dialogs; `cb7dc2c77` adds Apple Music animated artwork, not a fork feature. | Do not substitute just because names overlap: fork decor/first-frame blur, video backdrop rate/fullscreen, queue sheet/reorder, navigation capsule, theme colors and old Music legacy bridge have separate behavior. Respect `.omp/AGENTS.md` exclusions of upstream Music glass/nav and use stock-matching settings icons and compact rows. |
| SponsorBlock / Shorts / player | SponsorBlock and Shorts components already exist; v5 still lists compile-time `Custom Shorts action buttons`, and upstream video action bar restore, legacy quality filter etc. are present. | Reconcile fork’s live new-segment alignment and settings search listeners, offline segment archive/revisit; keep one runtime Shorts icons choice instead of obsolete compile-time patch; preserve first-Short popup download target (including cold start), ambient/dimming/scrim, RYD pill, fork action-bar layouts, quality picker, overlay/seekbar/gesture controls and old-version miniplayer safety. |
| Smaller Morphe ports and fork-only features | v5 lists Search comments, Enhanced Ambient, DeArrow, PiP button, preferred captions, Skip silence, playlist improvements, Copy text, existing privacy settings other than Ghost mode, and VoT; none of this guarantees the fork’s changes. Force original audio has a reference to `45673827L` in a comment, not the fork’s Batch A hook. | No corresponding v5 README feature for full Android Auto, Discord, Smart Shuffle, Jam, scrobbling, network proxy, feed card layout/view count (an old `FeedCardLayoutPatch.java` exists), channel search, Ghost mode, video delay, or patches update notice. Port the feature deltas plus YouTube-specific settings/feed/player fixes. For VoT take `0e429b849` only after reconciling fork offline export and player paths. |

### Translation examples at the pinned revisions

Path abbreviations: **F** = `33e79b2a6:patches/src/main/kotlin/app/morphe/patches`; **Y/M** = `3c2620137:apps/{youtube,youtube-music}/patch/src/main/kotlin/app/morphe/patches`; **C** = `3c2620137:shared/common/patch/src/main/kotlin/app/morphe/patches`.

- **Small shared feature, non-mechanical:** F `shared/audiotracks/Fingerprints.kt:231` has the Batch A frame-rate flag; M `music/general/audiotracks/AudioTracksPatch.kt:40` and Y `youtube/general/audiotracks/AudioTracksPatch.kt:48` call `ForceOriginalAudioPatch.setEnabled` through generated bindings. C `shared/audiotracks/Fingerprints.kt:188` only notes the flag. Reuse the translated class and target structure, then port the new branch and version behavior; don't assume the shared patch inherited the fix.
- **Settings + hooks:** F `music/navigation/components/NavigationBarComponentsPatch.kt:123–174,333–428` uses mutable methods, match indices, raw `addInstructions`, `addSwitchPreference` and `updatePatchStatus`. M same suffix `:130–143,268–367` uses Reseam targets and points, `settings(musicSettings)`, `rows.show`/`rows.store`, generated binding and `markIncluded()`. Start with that schema for the fork Settings tab / Samples surfaces, matching the old keys/defaults and storage migration.
- **Custom UI:** F `music/layout/glassmenus/GlassMenusPatch.kt:28–45` builds rows from SDK XML helpers; M same suffix `:24–29` declares `glassMenusSettings(MusicSettingsPages.general)` and `installGlassMenusHooks()`. M `music/layout/lyrics/LyricsPatch.kt:11–56,74–96,256–310` uses generated extensions, schema callbacks and rows where F same suffix `:149–357,410` builds custom XML. F live-strip key `morphe_music_lyrics_player_live` has no v5 code match. Follow the v5 host pattern without overwriting fork feature logic. [Reseam settings](https://reseam.app/docs/authoring/settings/) and [bindings](https://reseam.app/docs/authoring/bindings/).
- **Heavy:** F `music/interaction/downloads/DownloadsPatch.kt:77–151,178–214,264,355` groups settings and splices labelled dispatch. M same suffix `:90–117` shows bindings/settings/gate, not a translation of that dispatcher. F `music/interaction/crossfade/CrossfadePatch.kt:234–261,358–428,683–759` has PCM install, raw options and generated lifecycle hook bodies; M same suffix `:128–169,184,267` translates a different engine. Use [points](https://reseam.app/docs/authoring/points/), [bytecode](https://reseam.app/docs/authoring/bytecode/) and published exports for fork-specific hooks; account for register allocation, control flow and ordering (especially stream pill / crossfade / MediaSession / lyrics).
- **Mechanical part:** copying an unchanged algorithm or drawable into the right v5 module is M. What isn't M: `@Export` declarations and generated bindings at every host boundary, `src/stubs/java`, resource owner paths, and runtime settings integration ([extensions contract](https://reseam.app/docs/authoring/extensions/)). v5 moves Java into `shared/common/src/main/java`, it does **not** require rewriting Java to Kotlin. Android dependencies only contribute classes under Reseam (not AAR resources), so port those explicitly where needed.

**Measured reuse check:** among live changed main files, shared extension sources have **243 same-suffix, differing v5 peers** and **510 without one**; patch Kotlin has **178 differing peers** and **180 without one**. Exact blob matches at the same logical suffix: **0**. This deliberately does not infer absence when a file was renamed/refactored, and a differing blob can be an attribution-only or API-only edit. Files unchanged from the common base are not included.

### Removals and supersessions: 37 Git deletions, 35 still have a v5 same-suffix path

The exact path crosswalk is below. A v5 path is not a product decision, and a Git D can be a rename/replacement below rename similarity threshold. Keep these behaviors off or replace them in the relevant feature stage; remove their settings registrations, patch list entries, tests and dependencies along with the code when they have no remaining caller.

- **Legacy downloaders and indicators:** Music `DownloadsPatch.java`, stock `NativeDownloadsPatch.kt`/`NativeFingerprints.kt`, `DownloadedMark*`, `NativeDownloadStatus`, legacy page/menu filters; YouTube `InAppDownloadsPatch.java`, `general/downloads/native/*`, and superseded support `BaseInAppDownloadsPatch`, `offline.proto`, `saved_video.proto`. Fork work continues in the retained `DownloadsPatch.kt`/`DownloadActionsPatch.kt` and newer `StreamDownloads`/offline families; don't interpret deletion as “remove downloads.” Music `d811c3de0` explicitly removes the **Mark downloaded songs** feature; retain the fork’s stream-copy badges. Reconcile shared `SponsorBlockOfflineStorage.java` removal with fork `OfflineSponsorSegments` rather than removing offline SB behavior.
- **Replaced UI/bytecode**: `ShortsActionButtonsPatch.kt` and `ShortsDownloadButton.java` yield to runtime icons and fork first-Short routing (`8f94de3c18` and subsequent fixes); `VideoQualityMenuFilter.java` yields to Batch A command-based picker (`ad2835d49`); `LithoSpannableStringPatch.kt`, old copy-text fingerprints and `TextComponentPatch.java` are not the fork's all-version copy text (`00faa8c006`, `PROGRESS.md:1133`). Some v5 users of the text component are not copy text, e.g. Music Downloads; migrate their behavior before pruning the shared hook. Fork replacements also take precedence over old action bar, feed card, miniplayer color, crossfade and notification forms. Old `CreditsPreference`, `CrossfadeEnabledPreference` and the two `empty_icon.png` assets are not additive features.

<details><summary>All deleted fork paths and their v5 lookup paths</summary>

| Owner | Deleted from fork | Same source/package or resource suffix in v5 |
|---|---|---|
| Glass menus, theme, translucency and appearance | `extensions/shared/src/main/java/app/morphe/extension/music/patches/ChangeMiniplayerColorPatch.java` | `shared/common/src/main/java/app/morphe/extension/music/patches/ChangeMiniplayerColorPatch.java` |
| Music downloads, stream cache and offline Library | `extensions/shared/src/main/java/app/morphe/extension/music/patches/DownloadsPatch.java` | `shared/common/src/main/java/app/morphe/extension/music/patches/DownloadsPatch.java` |
| Music downloads, stream cache and offline Library | `extensions/shared/src/main/java/app/morphe/extension/music/patches/components/DownloadedMarkFilter.java` | `shared/common/src/main/java/app/morphe/extension/music/patches/components/DownloadedMarkFilter.java` |
| Music downloads, stream cache and offline Library | `extensions/shared/src/main/java/app/morphe/extension/music/patches/components/PlaylistPageFilter.java` | `shared/common/src/main/java/app/morphe/extension/music/patches/components/PlaylistPageFilter.java` |
| Music downloads, stream cache and offline Library | `extensions/shared/src/main/java/app/morphe/extension/music/patches/components/SongMenuFilter.java` | `shared/common/src/main/java/app/morphe/extension/music/patches/components/SongMenuFilter.java` |
| Music downloads, stream cache and offline Library | `extensions/shared/src/main/java/app/morphe/extension/music/patches/downloads/DownloadedMark.java` | `shared/common/src/main/java/app/morphe/extension/music/patches/downloads/DownloadedMark.java` |
| Music downloads, stream cache and offline Library | `extensions/shared/src/main/java/app/morphe/extension/music/patches/downloads/NativeDownloadStatus.java` | `shared/common/src/main/java/app/morphe/extension/music/patches/downloads/NativeDownloadStatus.java` |
| Music crossfade and playback fades | `extensions/shared/src/main/java/app/morphe/extension/music/settings/preference/CrossfadeEnabledPreference.java` | — (no same-suffix v5 path) |
| Shared settings host, search, migration, translations | `extensions/shared/src/main/java/app/morphe/extension/music/utils/RestartUtils.java` | `shared/common/src/main/java/app/morphe/extension/music/utils/RestartUtils.java` |
| YouTube downloader, offline player and export | `extensions/shared/src/main/java/app/morphe/extension/shared/patches/BaseInAppDownloadsPatch.java` | `shared/common/src/main/java/app/morphe/extension/shared/patches/BaseInAppDownloadsPatch.java` |
| Shared patch framework, networking, compatibility | `extensions/shared/src/main/java/app/morphe/extension/shared/patches/TextComponentPatch.java` | `shared/common/src/main/java/app/morphe/extension/shared/patches/TextComponentPatch.java` |
| YouTube feed, search, navigation and cards | `extensions/shared/src/main/java/app/morphe/extension/youtube/patches/FeedCardLayoutPatch.java` | `shared/common/src/main/java/app/morphe/extension/youtube/patches/FeedCardLayoutPatch.java` |
| YouTube downloader, offline player and export | `extensions/shared/src/main/java/app/morphe/extension/youtube/patches/InAppDownloadsPatch.java` | `shared/common/src/main/java/app/morphe/extension/youtube/patches/InAppDownloadsPatch.java` |
| YouTube player, quality, miniplayer, swipe, action bar | `extensions/shared/src/main/java/app/morphe/extension/youtube/patches/RestoreOldVideoActionBarPatch.java` | `shared/common/src/main/java/app/morphe/extension/youtube/patches/RestoreOldVideoActionBarPatch.java` |
| YouTube player, quality, miniplayer, swipe, action bar | `extensions/shared/src/main/java/app/morphe/extension/youtube/patches/components/VideoQualityMenuFilter.java` | `shared/common/src/main/java/app/morphe/extension/youtube/patches/components/VideoQualityMenuFilter.java` |
| YouTube misc., account, casting, privacy, notifications | `extensions/shared/src/main/java/app/morphe/extension/youtube/patches/notifications/InboxResponseLogger.java` | `shared/common/src/main/java/app/morphe/extension/youtube/patches/notifications/InboxResponseLogger.java` |
| YouTube player, quality, miniplayer, swipe, action bar | `extensions/shared/src/main/java/app/morphe/extension/youtube/patches/player/ActionButtonsPatch.java` | `shared/common/src/main/java/app/morphe/extension/youtube/patches/player/ActionButtonsPatch.java` |
| YouTube player, quality, miniplayer, swipe, action bar | `extensions/shared/src/main/java/app/morphe/extension/youtube/patches/player/requests/ActionButtonRequest.kt` | `shared/common/src/main/java/app/morphe/extension/youtube/patches/player/requests/ActionButtonRequest.kt` |
| YouTube misc., account, casting, privacy, notifications | `extensions/shared/src/main/java/app/morphe/extension/youtube/patches/utils/EntityKeys.java` | `shared/common/src/main/java/app/morphe/extension/youtube/patches/utils/EntityKeys.java` |
| Shared settings host, search, migration, translations | `extensions/shared/src/main/java/app/morphe/extension/youtube/settings/preference/CreditsPreference.java` | — (no same-suffix v5 path) |
| SponsorBlock | `extensions/shared/src/main/java/app/morphe/extension/youtube/sponsorblock/SponsorBlockOfflineStorage.java` | `shared/common/src/main/java/app/morphe/extension/youtube/sponsorblock/SponsorBlockOfflineStorage.java` |
| YouTube Shorts | `extensions/shared/src/main/java/app/morphe/extension/youtube/videoplayer/ShortsDownloadButton.java` | `shared/common/src/main/java/app/morphe/extension/youtube/videoplayer/ShortsDownloadButton.java` |
| YouTube downloader, offline player and export | `extensions/shared/src/main/proto/app/morphe/extension/shared/innertube/offline.proto` | `shared/common/src/main/proto/app/morphe/extension/shared/innertube/offline.proto` |
| YouTube downloader, offline player and export | `extensions/shared/src/main/proto/app/morphe/extension/shared/innertube/saved_video.proto` | `shared/common/src/main/proto/app/morphe/extension/shared/innertube/saved_video.proto` |
| Music crossfade and playback fades | `patches/src/main/kotlin/app/morphe/patches/music/interaction/crossfade/Fingerprints.kt` | `apps/youtube-music/patch/src/main/kotlin/app/morphe/patches/music/interaction/crossfade/Fingerprints.kt` |
| Music downloads, stream cache and offline Library | `patches/src/main/kotlin/app/morphe/patches/music/interaction/downloads/NativeDownloadsPatch.kt` | `apps/youtube-music/patch/src/main/kotlin/app/morphe/patches/music/interaction/downloads/NativeDownloadsPatch.kt` |
| Music downloads, stream cache and offline Library | `patches/src/main/kotlin/app/morphe/patches/music/interaction/downloads/NativeFingerprints.kt` | `apps/youtube-music/patch/src/main/kotlin/app/morphe/patches/music/interaction/downloads/NativeFingerprints.kt` |
| Glass menus, theme, translucency and appearance | `patches/src/main/kotlin/app/morphe/patches/music/player/components/MiniplayerColorFingerprints.kt` | `apps/youtube-music/patch/src/main/kotlin/app/morphe/patches/music/player/components/MiniplayerColorFingerprints.kt` |
| Shared patch framework, networking, compatibility | `patches/src/main/kotlin/app/morphe/patches/shared/textcomponent/copytext/Fingerprints.kt` | `shared/common/patch/src/main/kotlin/app/morphe/patches/shared/textcomponent/copytext/Fingerprints.kt` |
| Shared patch framework, networking, compatibility | `patches/src/main/kotlin/app/morphe/patches/shared/textcomponent/copytext/LithoSpannableStringPatch.kt` | `shared/common/patch/src/main/kotlin/app/morphe/patches/shared/textcomponent/copytext/LithoSpannableStringPatch.kt` |
| YouTube downloader, offline player and export | `patches/src/main/kotlin/app/morphe/patches/youtube/general/downloads/native/Fingerprints.kt` | `apps/youtube/patch/src/main/kotlin/app/morphe/patches/youtube/general/downloads/native/Fingerprints.kt` |
| YouTube downloader, offline player and export | `patches/src/main/kotlin/app/morphe/patches/youtube/general/downloads/native/NativeDownloadsPatch.kt` | `apps/youtube/patch/src/main/kotlin/app/morphe/patches/youtube/general/downloads/native/NativeDownloadsPatch.kt` |
| YouTube downloader, offline player and export | `patches/src/main/kotlin/app/morphe/patches/youtube/general/downloads/native/OfflineDownloadResume.kt` | `apps/youtube/patch/src/main/kotlin/app/morphe/patches/youtube/general/downloads/native/OfflineDownloadResume.kt` |
| YouTube Shorts | `patches/src/main/kotlin/app/morphe/patches/youtube/layout/actionbuttons/ShortsActionButtonsPatch.kt` | `apps/youtube/patch/src/main/kotlin/app/morphe/patches/youtube/layout/actionbuttons/ShortsActionButtonsPatch.kt` |
| YouTube player, quality, miniplayer, swipe, action bar | `patches/src/main/kotlin/app/morphe/patches/youtube/player/action/VideoActionBarFingerprints.kt` | `apps/youtube/patch/src/main/kotlin/app/morphe/patches/youtube/player/action/VideoActionBarFingerprints.kt` |
| Branding, player and settings icons | `patches/src/main/resources/music/visual/icons/drawable-xxhdpi/empty_icon.png` | `apps/youtube-music/patch/src/main/resources/music/visual/icons/drawable-xxhdpi/empty_icon.png` |
| Branding, player and settings icons | `patches/src/main/resources/youtube/visual/icons/drawable-xxhdpi/empty_icon.png` | `apps/youtube/patch/src/main/resources/youtube/visual/icons/drawable-xxhdpi/empty_icon.png` |

</details>

## Tests: portable logic, but not drop-in Gradle parity

- **Fork tracked JVM tree** at `33e79b2a6`: `extensions/shared/src/test` **457 files (441 `*Test.java`/`*Test.kt`; 5,269 static `@Test` annotations)**, `patches/src/test` **21 files (all test classes; 97 annotations)**, `extensions/music-legacy-theme/src/test` **2 files (1 test class; 27 annotations)**, `extensions/offline-player/src/test` **1 file (1 test class; 2 annotations)**. Total **481 tracked JVM test-tree files, 464 `*Test` files, 5,395 static annotations**; also **43 tracked `tests/` harness/fixture files** and 3 pre-existing Python test-tree files. Static annotation counts are not JUnit invocation counts (parameterized inputs, class inclusion and suite composition differ). `PROGRESS.md:10204–10205` reports **5,418 invocations on the shared + patches suites** at `e2f917aab` (7 known order-dependent baseline failures); this is historical, not a run at this report's tip. Don't import new failures as part of that historical baseline.
- **v5** has **162 JVM test-tree files, 160 `*Test` files, 2,592 static `@Test` annotations** (161 files in `shared/common/src/test` and one `NotificationIconTest.java` at `shared/common/patch/src/test`). It also has 32 standalone harness/fixture files and 5 Python test-tree files. **Not zero:** `shared/common/build.gradle.kts:19–21` specifies JUnit 4.13.2, kxml2 and a real org.json; `shared/common/patch/build.gradle.kts:3–6` declares JUnit. `apps/{youtube,youtube-music}/patch/build.gradle.kts:1–5` only declares shared patch compile dependency, no app-unit JUnit configuration or tests; v5 PR CI `.github/workflows/build_pull_request.yml:30–34` calls only `unsignedBundle` (no explicit test step).
- Pure runtime Java tests and fixtures can generally move to `shared/common/src/test`, keeping package names and updating resource resolution/tests comparing old resource paths. Reseam [extension tests](https://reseam.app/docs/authoring/extensions/#test-it) have a mocked Android classpath, *not* Android Gradle Plugin `testReleaseUnitTest`. Fork `extensions/shared/build.gradle.kts:31–59,74–75` uses AGP return-default-value behavior, Robolectric 4.16.1, Byte Buddy and the separate stub module. Imports show **95** Robolectric-dependent test sources (94 shared + 1 offline-player), **one** shared source using Byte Buddy and **17 of 21** patch test sources referencing Morphe/Dexlib directly. Recreate required dependencies/test classpath or isolate Android UI tests in a dedicated AGP-compatible host suite, with no loss of assertions. Generated settings alter context initialization and preference namespace; test saving/reloading, imports and migration by user outcome rather than expecting legacy Java fields. Keep JSON implementation and protobuf fixtures in the correct modules (v5 `shared/common/build.gradle.kts:17–29`).
- Move patch tests by owner to app/shared patch modules and replace Morphe/Dexlib `MutableMethod`/smali fixtures with Reseam target and point fixtures or actual patch-APK checks. Keep standalone script checks with updated paths where meaningful; obsolete source-text assertions should not be recast as equivalent behavioral tests. `extensions/music-legacy-theme/build.gradle.kts:5–24` and `extensions/offline-player/build.gradle.kts:22–29,44–75` are missing v5 analogues; bring over legacy fixture and relocated PCM tests when bringing over their modules. A successful host test does not verify runtime bytecode on Android.

## Migration decision and verification gates

### A vs B vs C

- **A: merge upstream and resolve** — reject. The trial's 865 location records are scriptable bookkeeping at best; the 426 other records cluster at feature boundaries. Even after Git is clean, moved Morphe bytecode and XML won't compile against Reseam, generated settings collide with legacy switch trees, and old downloads/Shorts behavior silently returns. A second normalization merge might reduce location conflicts but does not address the two API designs or the fork’s intentionally replaced features.
- **B: start from pinned upstream and reapply behavior slices** — recommended. Use upstream as the implementation of common features, including translated Reseam source/resource/settings modules; lift fork runtime logic/assets/tests mechanically only when interfaces agree, and transplant semantic changes onto translated points. Three-way compare base/fork/v5 for each feature; avoid cherry-picking all 702 commits or copying the migration commit onto the old tree. Use independent integration commits per feature and one owner for shared extension boundaries, settings IDs, strings and module dependencies.
- **C: indefinitely maintain two complete engines or write a blanket Morphe shim** — reject [INFERENCE] (build signing, settings, host adapters and support matrix diverge). A short-lived parallel Reseam evaluation while the Morphe branch still receives stable releases is useful; don't claim interchangeability or make a second supported fork without a separate decision.
- **Upside:** aligned with upstream’s current layout, generated bindings checked when building, explicit match points/diagnostics, `--trace` for actual invocation, app-scoped settings and simpler bundling for ordinary modules. **Cost:** engine/Manager lockstep, required signing/trust and release/index rebuild, changed settings runtime/prefs, potential APK/manifest/DEX split and test-infra changes, root install risk. No observed build/patch time gain or end-user performance gain is claimed. Sources: [testing](https://reseam.app/docs/authoring/testing/), [publishing](https://reseam.app/docs/authoring/publishing/), [device/mount](https://reseam.app/docs/cli/device/).
- **Stop/go gate before mass port:** [anddea#1967](https://github.com/anddea/revanced-patches/issues/1967) reports Manager 1.4.0 applying zero patches in Mount mode on 21.39.525/21.13.164 (normal mode works); log lists `Settings for YouTube` and override-manifest patch as unmountable, causing dependency cascades. CLI docs distinguish `unmountable` from `failed`: this is a reported upstream manifest restriction, not proof the fork's existing prepatched APK/module install is incompatible. v5 `apps/youtube/patch/src/main/kotlin/app/morphe/patches/youtube/utils/settings/SettingsPatch.kt:388–405` corroborates the settings manifest edits: activity `configChanges`, `enableOnBackInvokedCallback` and text/plain intent filter. Prove the supported root workflow natively, including signature/manifest, split consistency, preserving existing app data and cold boot. If Manager mount is an advertised path and cannot apply the baseline, delay switch or the owner must explicitly accept a proven alternative. Do not bypass the limitation with skipped dependencies or a “success” count.
- **Distribution gate:** `3c2620137:settings.gradle.kts:1–18` pins workspace plugin 1.2.1; `manifest.toml:1–6`, `.github/workflows/release.yml:35–56` and `.github/scripts/publish-reseam.mjs` define index signing. Sign with the fork's own bundle key/identity; pin compatible CLI and Manager versions; keep the signing key separate from bundle execution. Don’t publish incompatible bytes under the existing `.mpp` feed. Fork `README.md:19–47`, `.github/workflows/sync-manager-feeds.yml:24`, `patches-bundle.json` and `PatchesUpdateNoticePatch.java:41–42` need a deliberate release/channel and upgrade mapping. Keep the updater a metadata-only re-patch notice, not a dependency on public patched APKs. Review upstream `LICENSE-Reseam` and Reseam's AGPL/NOTICE source obligations before distribution and don't imply Reseam endorsement. Builder integration is a real external dependency (`PROGRESS.md:10220–10224`), not counted in fork files. No changes/actions in either repo are part of this report.

### Stage order and acceptance checks

Counts roll up the primary rows (each file and diagnostic counted once). Stage 0 has a deliberately tiny proof-of-capability before broad engineering. Crossfade, both download stacks and Android Auto alone total **512 files, +99,744 / −11,351 text lines and 409 trial diagnostics**. Stages describe internal merge/verification order, **not** permission to ship partial Reseam replacements. Keep stable on Morphe until all stages cover the fork baseline; stages 1–3 can share a private candidate after independent checks, stages 4–7 can be layered onto it and shipped together only after integration. [INFERENCE] Start early minimal feasibility spikes for the optional extension and PCM boundaries while the foundation is being ported, without making incomplete feature paths user-visible.

| Stage | Files | Conflict records | Work and device acceptance [INFERENCE] |
|---:|---:|---:|---|
| 0 | 27 | 15 | Build/CI proof: on pinned v5 produce and independently sign one bundle; verify CLI/Manager load and tested root module route for both apps, existing data across install/reboot, no silent manifest dependency drops. Stand up test jobs, stable/dev index and update-notice dry-run without publishing. If root/distribution cannot meet the contract, stop before mass migration. |
| 1 | 254 | 184 | Foundation: app targets, version gates, shared extension/stubs/protos, settings schema/search/import/storage and shared Litho/template/player hooks. Check settings rendering/translation/icon and old preference recovery, sign-in/startup and playback on fork versions; verify only intended skips on forced Music 6.20. |
| 2 | 455 | 192 | Smaller vertical slices: branding, visual/icon assets, SponsorBlock UI, Music navigation and routine YouTube fixes. Exercise light/dark/AMOLED and stock-style icons/margins, default and variant branding, settings tab/hold, hot toggle/reset of SponsorBlock alignment, account/Cast/notifications, popup and activity lifecycle. |
| 3 | 593 | 393 | Player/feed/visual integration: Batch A `.e` forms, quality, ambient, force-original-audio fixes; Shorts and YouTube feed/player/caption/VoT and glass; Music A/V, DRC and queue foundations. Signed-in classic/new feed cards and feeds reload, cold first Shorts → long video → Shorts, menus/quality/scrim, 20.05 old controls, search/gesture flows, fullscreen video glass, captions/VoT timing, Music in-place Song/Video and counterpart selection with position preserved. |
| 4 | 146 | 98 | Feature extensions: port lyrics onto v5 base, then Discord/Jam/Smart Shuffle; use one shared Music element-proto dispatcher and media state. Check lyrics with/without native lyrics (live strip, miniplayer, seek/sync, cache and romaji), Discord real presence/off behavior and callback, Jam companion pairing and queue, scrobble once, Smart Shuffle recommendation and queue retain across skip. |
| 5 | 36 | 24 | Owned PCM crossfade/fades: native player handoff, skip/auto/seek/pause/resume, stop/dismiss, repeat-one, headphones/media buttons, no volume burst or duplicate player; pass combined audio/video + lyrics + queue selection and seek on each in-range Music version. Preserve 9.00 minimum for the feature. |
| 6 | 425 | 349 | Both download stacks: validate file and stream copies independently and mode transitions; Media3 package/ABI, DEX classes and cold offline player. Music: native card in external mode, checkmarks for stream copies only, stream playlist video reused in both pills, loose individual audio-first, online lyrics/radio with local media, native online playlist opening, warm-after-online and full offline no spinner, album clicked track, back/restart and identical jump-seek. YouTube: Library hand-off into player, long video and cold first Short, import/export, subtitles, audio selection, playback speed and SponsorBlock offline. |
| 7 | 51 | 36 | Android Auto last because it consumes Music download/cache and queue behavior. Default single Morphe-derived patch; warm/cold offline and connected after online, row vs Play all, owned and downloaded lists, cover art and shelf pagination, Settings after reconnect and after playback, For You on a real projection session. Keep Playlists/Downloaded songs and device-file Downloaded playlists arrangement per final snapshot; do not change handset Library layout. Then full default patch selections and release/rollback rehearsal. |

**Version and device gates**: Fork stable declared targets: YouTube `21.39.525`, `21.13.164`, `20.05.46`; Music `9.40.51`, `9.15.51`, `8.30.54`, `8.28.54`, `8.12.54`. Preserve experimental YouTube `21.45.90` and Music `9.45.51` without promoting them. v5 drops these two experimental entries (`shared/common/patch/.../utils/compatibility/Constants.kt:8–16` vs fork equivalents `:9–28`); preserve min-SDK/version metadata or prove Reseam's equivalent behavior. Forced Music `6.20.51` must either work or log a specific skip and not fail patching; no need to add it as a recommended target. Don't retarget versions the owner declined (`.omp/AGENTS.md`). Run the patched-version matrix with stock ARM inputs, normal defaults on declared targets and Reseam's documented `--ignore-versions` for 6.20; compare actual feature and dependency outcomes, not raw Morphe vs Reseam “applied” totals. ART-scan every changed APK before feature smoke. Device work is for the orchestrator/device agent on signed-in dedicated Moto over wireless; keep the existing test setup and login. `PROGRESS.md:10161–10167,10225–10230` lists pre-existing unverified Discord presence, Jam, AA For You, Samsung startup race, etc.; don't treat those as known-port passes.

**Concrete unanswered checks:** Can the release workflow generate and independently sign/import the expected branch/index format without publishing or changing old sources? Can Manager root mounting (if required) apply the same effective default preferences/features, and does the existing prepatched module path work independently? Can Reseam reproduce the optional relocated Media3 and legacy theme linkage without phantom classes/resources, and retain the existing settings/profile across an upgrade? Does each Reseam point hit at runtime on the affected app versions with no ART or decoder regression? What is the new targeted test task layout, and do focused old+new regression checks match before/after? Scope performed no builds, package patch runs, device commands or test runs.

## Feature owner handoff

Read these as patch boundaries, not assignments to copy everything in a directory. **F** and **C** are the pinned path prefixes above; **E** = `33e79b2a6:extensions/shared/src/main/java/app/morphe/extension`. The endpoint ledger is authoritative when a path has multiple consumers. Features that already match v5 baseline need coverage, not a new implementation.

| Owner area | Fork evidence and integration boundary |
|---|---|
| Build / distribution | `c50044166` adds the update notice; `bdd179375` updates Manager feeds. Compare fork `gradle/libs.versions.toml:3–4` (Morphe Patcher 2.1.0 + pinned smali), `patches/build.gradle.kts:34–49`, root `patches-list.json`/`patches-bundle.json` and `.github/scripts/sync-manager-feeds.py` with Reseam’s publishing script `:5–13`. Keep generated outputs generated. |
| Shared framework | F `shared/litho/LithoFilterPatch.kt`, `shared/textcomponent/copytext/`, `shared/misc/request/`, `shared/misc/proxy/` and `util/{BytecodeUtils,FreeRegisterProvider}.kt` delimit template, request, locale and register infrastructure. `5037769e5` extends Litho `.e` recognition; `12e59bd2d` adds shared proxy patch with Chromium stubs. Check with v5 IPv6 fallback `d061ba534` and retain version exports, stream-spoof route, GmsCore, PoToken, patch list/resource mapping and 21.45/9.45 compatibility fixes. |
| Settings host, search and translations | F `{music,youtube}/utils/settings/`, E `{music,youtube}/settings/Settings.java`, E `youtube/settings/YouTubeHostActivity.java:19`, `settings/search` and host strings/arrays drive settings search, import/export, restart and UI migration. `c2f143cc2`/`ad7124f08` show why search must chain the host's existing callbacks. Plan an upgrade case for known enum keys, defaults and opted-in non-default values, not a blanket copy of prior preferences; [Reseam settings runtime](https://reseam.app/docs/authoring/settings/#read-settings-in-extensions). |
| Branding and icons | F `{music,youtube}/layout/{branding,visual}/`, `patches/src/main/resources/youtube/playericons/` and E `youtube/videoplayer/` contain icon/assets logic (`8f9836cb2`, `cd9c02338`, `341ff56ab`, `1bd2a811c`). Keep fork launcher/splash independence and supported variants with positive fallback on missing assets. `cd75a0a84` documents 20.05 top-button fallback and first-layout settings initialization races. |
| SponsorBlock | E `youtube/sponsorblock/ui/NewSegmentLayout.java:142`, `SponsorBlockPreferenceGroup.java:430–431`, E `youtube/settings/Settings.java:1484` implement runtime alignment/drag reset; `7e9ca568f` adds segment persistence for offline playback. Use v5 core with fork runtime rows/icons and a single storage owner. |
| YouTube misc/account | F `youtube/misc/privacy/ghostplay/GhostPlayPatch.kt:253`, E `youtube/patches/ghostplay/GhostPlayPatch.java:39` and ghost resources cover native account picker/Ghost mode (`69e49dea2`, `PROGRESS.md:8508`). Notifications flattening/seen history (`02bfd1901`, `PROGRESS.md:8119`), Cast Play/Queue, form factor, share-sheet, status/footer/change-start integrations rely on current activity and version hooks; do not relabel YouTube’s You tab or restore a rejected classic Library implementation. |
| Music chrome / filters | F `music/navigation/components/` (`a17fe4099` Settings/Samples), `music/general/settingsshortcut/SettingsShortcutPatch.kt:42` (`f54b9507d`), `music/layout/overlayfilter/`, E `music/patches/{ads,components,flyout,navigation}/` and `9d2a7b08b` (reversible Premium footer). Reuse one generated-settings host; preserve tap/hold and hide/show interactions. |
| Music playback / A/V / queues | F `music/misc/{audiovideoswitch,audio,album}/`, `music/interaction/{loop,manualqueue,playlisttracktap,audioducking}/`, `shared/drc/` and E `music/patches/utils/MusicMediaSession.java`. `f345de639` adds durable song/video pairing (`PROGRESS.md:10140–10142`); `d4fe332ff` shifts skip to Music’s session instead of dispatching global buttons. Shared mode readback is consumed by downloads, crossfade, and Auto, so test same-id switch separately from selecting another ID. |
| YouTube feed / search | F `youtube/{feed,interaction/channelsearch,interaction/searchcomments,interaction/savetowatchlater,general/navigation}/`; `0ec3329ee`, `d025f055a`, `c8d66699d`, `b7a09697e` and `24095b4d6` (Classic thumbnail queue). `.e` support crosses feed, shorts, player and menus. Validate card geometry in actual signed-in Classic and regular state, not fixtures alone. |
| YouTube player / action bar | F `youtube/{player,video/playback,swipe/controls}/` and E `youtube/patches/video/AdvancedVideoQualityMenuPatch.java`; `2369ca4fe` custom layouts, `ad2835d49` / `95a309a09` quality picker, `06f19b13d` older miniplayer. Preserve native/rounded/legacy controls and compact gesture menus without preserving replaced hooks. |
| Shorts | F `youtube/shorts/components/`, `youtube/layout/{dimming,shortsicons}/` and E `youtube/patches/{shorts,shortsicons}/`; `8f94de3c18`, `PROGRESS.md:7682,7714,10061–10067`. One shared download entry routing should serve cold-first and active Shorts, with Shorts-specific ID/foreground/view lifecycle. |
| Captions / VoT / Gemini | Fork changed `youtube/general/autocaptions/Fingerprints.kt` and Gemini model/grounding (`59be8b34c`); much standalone VoT/captions work was already in the base. Don't interpret this small direct row as low dependency: fork `ede539ae2` adds downloads/CC/voice-over MP3 integration, counted in YouTube downloads. Merge upstream #1955 behavior without disrupting offline VoT or stale-seek guards. |
| Glass and theme | E `shared/patches/glassmenus/`, E `music/patches/{MusicGlassMiniplayer,MusicGlassNavigationBar}.java`, F `youtube/layout/theme/ThemePatch.kt:517,573`; `5f6177786`, `26d213caa`, `274bff034`, `6d2b07d3e`, `e08d82ea3`. Keep video-copy/snapshot rate and first-draw treatment, dynamic themes and 6.20 legacy bridge when enabled; don't equate the independent v5 glass implementation with the fork. |
| Discord / Jam / Smart Shuffle / lyrics | F `music/interaction/discordrpc/DiscordRpcPatch.kt:211`, `music/interaction/jam/JamPatch.kt:103`, `music/interaction/smartshuffle/SmartShufflePatch.kt:27` and `music/layout/lyrics/LyricsPatch.kt:410`. `54adc4558` and `PROGRESS.md:10143–10145` tie Discord login routing to the application registration (manifest activities and redirect; validate the existing or fork-owned registration rather than assuming a bundle rename suffices). Jam/scrobbling `e80f3391c` / `a92a2d4e6`; Smart Shuffle `9cd4668b0`; live lyrics `98635436c` / `60a8499b1`. Reuse media metadata without conflating presence, companion pairing, recommendation ordering and lyric UI state. |
| Crossfade / fades | `8bed3860b`, `9e9032894`, F `music/interaction/crossfade/` and E `music/patches/crossfade/`. Port native boundary discovery, liveness and cleanup at the same time; legacy-volume crossfade is not parity. `PROGRESS.md:10153–10156` records pause work-loop/seek buffer differences that need separate measurements. |
| Music downloads / stream cache | F `music/interaction/downloads/`, E `music/patches/downloads/StreamDownloads.java:29` and E `music/settings/Settings.java:588,610` (mode and migration), music `settings/host/values/arrays.xml:41–49` (stable `STREAM`, `DEVICE_FILES`, `DELEGATED`). Commits `682dc647b`, `62ce2c07a`, `2c307b09c`, `1f8c47b0a`, `b3aaa2434`, `d811c3de0`. Preserve compact three-choice menu, selectable quality and separate stream-copy vs file ownership. The intentional exclusion is the legacy upstream artifact path and redundant standalone marks, **not** the user-selectable Device files destination in the fork. |
| YouTube downloads / offline | F `youtube/general/downloads/DownloadActionsPatch.kt:145–148` wires the optional extension/extra DEX; `extensions/offline-player/build.gradle.kts:44–75,87–110` defines its relocated libraries, with the consumer ABI supplied by `extensions/shared/build.gradle.kts:18–29`. `411834ae1`, `7e9ca568f`, `ede539ae2`, `cce27fa43`. Preserve target-app UI and audio engine/platform ABI, and let new settings and resource modules consume the existing exported data format. |
| Android Auto | F `music/misc/androidauto/AndroidAutoPatch.kt:146`, E `music/patches/androidauto/AndroidAutoTrackPages.java:19–24`; `dedab1076`, `6c1c8cedb`, `6eab53e95`, `e2f917aab`, and final revert `33e79b2a6`. Keep shelf continuations (not section-list suggestions), version gates and proper dispatch of local copies vs online. `PROGRESS.md:10178–10205,10228–10244` distinguishes tested arrangements from the final snapshot; test final behavior, not the reverted candidate. |

## Accounting appendices

### Trial records assigned without an unambiguous fork path match

- `file_location` — `patches/src/main/resources/shared/custombranding/layout/morphe_icon_list_item.xml renamed to patches/src/main/resources/youtube/settings/layout/morphe_icon_list_item.xml in HEAD, inside a directory that was renamed in 3c2620137ebda34028d31af4330e22095e804000, suggesting it should perhaps be moved to shared/common/patch/src/main/resources/shared/settings/layout/morphe_icon_list_item.xml.` → Branding, player and settings icons
- `file_location` — `extensions/shared/src/main/java/app/morphe/extension/music/patches/ProtoMessage.java renamed to extensions/shared/src/main/java/app/morphe/extension/music/patches/androidauto/ProtoMessage.java in HEAD, inside a directory that was renamed in 3c2620137ebda34028d31af4330e22095e804000, suggesting it should perhaps be moved to shared/common/src/main/java/app/morphe/extension/music/patches/androidauto/ProtoMessage.java.` → Music Android Auto and offline Auto surfaces
- `file_location` — `extensions/shared/src/main/java/app/morphe/extension/youtube/patches/utils/FeedVideoCards.java renamed to extensions/shared/src/main/java/app/morphe/extension/youtube/patches/utils/FeedVideoCardsPatch.java in HEAD, inside a directory that was renamed in 3c2620137ebda34028d31af4330e22095e804000, suggesting it should perhaps be moved to shared/common/src/main/java/app/morphe/extension/youtube/patches/utils/FeedVideoCardsPatch.java.` → YouTube feed, search, navigation and cards
- `content` — `apps/youtube-music/settings/src/main/kotlin/app/morphe/extension/music/settings/PreferenceIcons.kt` → Shared settings host, search, migration, translations
- `content` — `apps/youtube/settings/src/main/kotlin/app/morphe/extension/youtube/settings/PreferenceIcons.kt` → Shared settings host, search, migration, translations
- `content` — `shared/common/src/main/java/app/morphe/extension/music/settings/preference/MusicGlassMiniplayerDialog.java` → Glass menus, theme, translucency and appearance
- `content` — `shared/common/src/main/java/app/morphe/extension/shared/settings/preference/GlassNavigationBarSizeDialog.java` → Glass menus, theme, translucency and appearance
- `content` — `shared/common/src/main/java/app/morphe/extension/shared/settings/preference/SeekBarsPreviewDialog.java` → Shared settings host, search, migration, translations
- `content` — `shared/common/src/main/java/app/morphe/extension/shared/ui/CustomListDialog.java` → Shared patch framework, networking, compatibility
- `content` — `shared/common/src/main/java/app/morphe/extension/youtube/settings/preference/GlassNavigationBarSizeDialog.java` → Glass menus, theme, translucency and appearance
- `content` — `shared/common/src/main/java/app/morphe/extension/youtube/settings/preference/NavigationBarOrderDialog.java` → YouTube feed, search, navigation and cards

### Complete endpoint file ledger

Fields are Git status, non- or test-scoped, added/removed text rows (`bin` for binary), and path. Renames include both paths. Zip/PNG/protobuf fixtures, generated artifacts and docs are intentionally retained in the accounting. The ledger is a scope map, not a list of files to copy.

<details><summary>Build, CI, releases, Manager feeds, update notice — 27 files</summary>

```text
M     main         +2/-1  .github/ISSUE_TEMPLATE/bug-report.yml
A     main       +186/-0  .github/scripts/sync-manager-feeds.py
A     main        +36/-0  .github/workflows/sync-manager-feeds.yml
A     main       +191/-0  .github/workflows/sync_upstream.yml
M     main     +1954/-17  CHANGELOG.md
M     main        +43/-0  NOTICE
M     main        +48/-0  README-template.md
M     main       +99/-12  README.md
M     main         +0/-7  build.gradle.kts
M     main         +0/-6  extensions/proguard-rules.pro
M     main        +24/-0  extensions/shared/build.gradle.kts
A     main       +122/-0  extensions/shared/src/main/java/app/morphe/extension/shared/patches/PatchesUpdateData.java
A     main       +219/-0  extensions/shared/src/main/java/app/morphe/extension/shared/patches/PatchesUpdateNoticePatch.java
A     main        +27/-0  extensions/shared/src/main/java/app/morphe/extension/shared/settings/preference/PatchesUpdateChannelPreference.java
A     main        +35/-0  extensions/shared/src/main/java/app/morphe/extension/shared/settings/preference/PatchesUpdateCheckPreference.java
A     test        +94/-0  extensions/shared/src/test/java/app/morphe/extension/shared/patches/PatchesUpdateDataTest.java
M     main         +2/-1  gradle.properties
M     main         +7/-5  gradle/libs.versions.toml
M     main         +4/-5  patches-bundle.json
M     main    +1591/-377  patches-list.json
M     main         +1/-0  patches/build.gradle.kts
M     main         +1/-1  patches/src/main/kotlin/app/morphe/generator/JsonPatchesFileGenerator.kt
M     main         +1/-2  patches/src/main/kotlin/app/morphe/generator/PatchesFileGenerator.kt
M     main         +2/-2  patches/src/main/kotlin/app/morphe/generator/ReadMeFileGenerator.kt
A     main        +45/-0  patches/src/main/kotlin/app/morphe/patches/music/misc/announcements/PatchesUpdateNoticePatch.kt
A     main        +39/-0  patches/src/main/kotlin/app/morphe/patches/shared/misc/announcements/PatchesUpdateNoticePatch.kt
A     main        +32/-0  patches/src/main/kotlin/app/morphe/patches/youtube/misc/announcements/PatchesUpdateNoticePatch.kt
```

</details>

<details><summary>Shared patch framework, networking, compatibility — 139 files</summary>

```text
M     main         +1/-1  extensions/shared/src/main/java/app/morphe/extension/music/patches/spoof/SpoofVideoStreamsPatch.java
M     main         +8/-5  extensions/shared/src/main/java/app/morphe/extension/music/patches/utils/InitializationPatch.java
A     main        +91/-0  extensions/shared/src/main/java/app/morphe/extension/shared/downloads/ExportNames.java
M     main        +1/-12  extensions/shared/src/main/java/app/morphe/extension/shared/innertube/requests/InnerTubeRoutes.kt
M     main         +2/-0  extensions/shared/src/main/java/app/morphe/extension/shared/oauth2/requests/OAuth2Requester.java
M     main        +13/-0  extensions/shared/src/main/java/app/morphe/extension/shared/patches/DrcAudioPatch.java
A     main       +284/-0  extensions/shared/src/main/java/app/morphe/extension/shared/patches/EnableDebuggingPatch.java
A     main        +18/-0  extensions/shared/src/main/java/app/morphe/extension/shared/patches/ExoPlayerInterface.java
A     main       +208/-0  extensions/shared/src/main/java/app/morphe/extension/shared/patches/FeatureFlagsStartupGuard.java
A     main        +36/-0  extensions/shared/src/main/java/app/morphe/extension/shared/patches/FeatureFlagsStartupState.java
M     main        +12/-0  extensions/shared/src/main/java/app/morphe/extension/shared/patches/ForceOriginalAudioPatch.java
M     main         +2/-1  extensions/shared/src/main/java/app/morphe/extension/shared/patches/GmsCoreSupport.java
A     main       +160/-0  extensions/shared/src/main/java/app/morphe/extension/shared/patches/LauncherAliasReconciler.java
M     main        +2/-10  extensions/shared/src/main/java/app/morphe/extension/shared/patches/MediaHttpHeader.java
M     main         +2/-9  extensions/shared/src/main/java/app/morphe/extension/shared/patches/MediaHttpRequest.java
M     main       +58/-34  extensions/shared/src/main/java/app/morphe/extension/shared/patches/NavigationSwipe.java
A     main       +280/-0  extensions/shared/src/main/java/app/morphe/extension/shared/patches/NetworkProxyPatch.java
M     main         +5/-0  extensions/shared/src/main/java/app/morphe/extension/shared/patches/PatchStatus.java
D     main        +0/-30  extensions/shared/src/main/java/app/morphe/extension/shared/patches/TextComponentPatch.java
A     main        +21/-0  extensions/shared/src/main/java/app/morphe/extension/shared/patches/WebMediaRequest.java
M     main         +5/-4  extensions/shared/src/main/java/app/morphe/extension/shared/patches/components/BufferPhraseFilter.java
A     main        +43/-0  extensions/shared/src/main/java/app/morphe/extension/shared/patches/components/LazyBufferFilter.java
M     main      +105/-55  extensions/shared/src/main/java/app/morphe/extension/shared/patches/components/LithoFilterPatch.java
A     main       +379/-0  extensions/shared/src/main/java/app/morphe/extension/shared/requests/CronetTransport.java
M     main        +61/-2  extensions/shared/src/main/java/app/morphe/extension/shared/requests/Requester.java
A     main        +52/-0  extensions/shared/src/main/java/app/morphe/extension/shared/requests/proxy/CronetFallbackHttpURLConnection.java
A     main       +402/-0  extensions/shared/src/main/java/app/morphe/extension/shared/requests/proxy/CronetHttpURLConnection.java
A     main       +152/-0  extensions/shared/src/main/java/app/morphe/extension/shared/requests/proxy/DeferredHttpURLConnection.java
A     main       +333/-0  extensions/shared/src/main/java/app/morphe/extension/shared/requests/proxy/DelegatingHttpURLConnection.java
A     main       +192/-0  extensions/shared/src/main/java/app/morphe/extension/shared/requests/proxy/FallbackHttpURLConnection.java
A     main        +40/-0  extensions/shared/src/main/java/app/morphe/extension/shared/requests/proxy/PlaintextHttpURLConnection.java
A     main        +63/-0  extensions/shared/src/main/java/app/morphe/extension/shared/requests/proxy/ProxyFallbackHttpURLConnection.java
M     main        +20/-1  extensions/shared/src/main/java/app/morphe/extension/shared/settings/preference/PoTokenProviderPreference.java
M     main         +3/-2  extensions/shared/src/main/java/app/morphe/extension/shared/spoof/ClientType.java
M     main        +14/-7  extensions/shared/src/main/java/app/morphe/extension/shared/spoof/InnerTubeRequestBody.java
M     main     +317/-940  extensions/shared/src/main/java/app/morphe/extension/shared/spoof/MwebSiteSession.java
M     main     +136/-245  extensions/shared/src/main/java/app/morphe/extension/shared/spoof/MwebStream.java
A     main       +108/-0  extensions/shared/src/main/java/app/morphe/extension/shared/spoof/PreferredClientCheck.java
M     main         +1/-0  extensions/shared/src/main/java/app/morphe/extension/shared/spoof/SabrContexts.java
M     main       +22/-10  extensions/shared/src/main/java/app/morphe/extension/shared/spoof/SabrRequestBody.java
M     main         +1/-0  extensions/shared/src/main/java/app/morphe/extension/shared/spoof/SabrResponseReader.java
M     main       +68/-94  extensions/shared/src/main/java/app/morphe/extension/shared/spoof/SpoofVideoStreamsPatch.java
A     main       +188/-0  extensions/shared/src/main/java/app/morphe/extension/shared/spoof/WebViewCheck.java
M     main         +7/-4  extensions/shared/src/main/java/app/morphe/extension/shared/spoof/js/JavaScriptManager.java
M     main        +11/-0  extensions/shared/src/main/java/app/morphe/extension/shared/spoof/potoken/PoTokenWebView.java
M     main       +37/-22  extensions/shared/src/main/java/app/morphe/extension/shared/spoof/requests/PlayerRoutes.java
M     main     +342/-127  extensions/shared/src/main/java/app/morphe/extension/shared/spoof/requests/StreamOrDetailsDataRequest.java
M     main         +4/-5  extensions/shared/src/main/java/app/morphe/extension/shared/spoof/requests/VisitorIdRequester.java
M     main         +1/-0  extensions/shared/src/main/java/app/morphe/extension/shared/translation/DeepLClient.java
M     main         +1/-0  extensions/shared/src/main/java/app/morphe/extension/shared/translation/TextTranslator.java
A     main        +64/-0  extensions/shared/src/main/java/app/morphe/extension/shared/ui/AlertDialogButtons.java
M     main         +5/-0  extensions/shared/src/main/java/app/morphe/extension/shared/ui/CustomDialog.java
M     main         +5/-0  extensions/shared/src/main/java/app/morphe/extension/shared/ui/Dim.java
M     main         +2/-0  extensions/shared/src/main/java/app/morphe/extension/shared/ui/IconSpan.java
A     main        +62/-0  extensions/shared/src/main/java/app/morphe/extension/shared/ui/ReminderDialog.java
M     main       +74/-49  extensions/shared/src/main/java/app/morphe/extension/shared/ui/SheetBottomDialog.java
M     main         +6/-0  extensions/shared/src/main/java/app/morphe/extension/shared/ui/ViewAnimations.java
M     main         +3/-7  extensions/shared/src/main/java/app/morphe/extension/shared/utils/BaseThemeUtils.java
A     main       +189/-0  extensions/shared/src/main/java/app/morphe/extension/shared/utils/ElementTemplates.java
M     main        +10/-0  extensions/shared/src/main/java/app/morphe/extension/shared/utils/IntentUtils.java
M     main         +2/-1  extensions/shared/src/main/java/app/morphe/extension/shared/utils/ResourceUtils.java
M     main         +2/-7  extensions/shared/src/main/java/app/morphe/extension/shared/utils/StringRef.java
M     main       +46/-29  extensions/shared/src/main/java/app/morphe/extension/shared/utils/Utils.java
M     main       +11/-16  extensions/shared/src/main/java/app/morphe/extension/youtube/patches/spoof/SpoofVideoStreamsPatch.java
M     main        +17/-6  extensions/shared/src/main/java/app/morphe/extension/youtube/settings/preference/SpoofVideoStreamsSideEffectsPreference.java
A     main        +53/-0  extensions/shared/src/main/proto/app/morphe/extension/shared/innertube/list_item_element.proto
A     main       +121/-0  extensions/shared/src/main/proto/app/morphe/extension/shared/innertube/music_video_action_bar_element.proto
M     main       +94/-13  extensions/shared/src/main/proto/app/morphe/extension/shared/innertube/player_response.proto
A     test        +87/-0  extensions/shared/src/test/java/app/morphe/extension/shared/patches/FeatureFlagsStartupStateTest.java
A     test        +70/-0  extensions/shared/src/test/java/app/morphe/extension/shared/patches/components/MusicDownloadsShelfFilterTest.java
A     test       +127/-0  extensions/shared/src/test/java/app/morphe/extension/shared/patches/components/MusicFeedShelvesFilterTest.java
A     test        +82/-0  extensions/shared/src/test/java/app/morphe/extension/shared/patches/components/MusicSpeedDialShelfFilterTest.java
A     test        +34/-0  extensions/shared/src/test/java/app/morphe/extension/shared/requests/proxy/LoopbackTestConnection.java
A     test       +121/-0  extensions/shared/src/test/java/app/morphe/extension/shared/spoof/MwebTransportTest.java
A     test        +45/-0  extensions/shared/src/test/java/app/morphe/extension/shared/spoof/WebViewCheckTest.java
A     test       +142/-0  extensions/shared/src/test/java/app/morphe/extension/shared/spoof/requests/SpoofClientRoutesTest.java
A     test       +136/-0  extensions/shared/src/test/java/app/morphe/extension/shared/ui/DialogButtonPressEffectTest.java
A     test       +123/-0  extensions/shared/src/test/java/app/morphe/extension/shared/utils/ElementTemplatesTest.java
A     test        +25/-0  extensions/shared/src/test/java/org/chromium/net/NetworkException.java
A     test        +31/-0  extensions/shared/src/test/resources/smartshuffle/captured-playlist-rows.json
M     main         +9/-0  extensions/shared/stub/src/main/java/android/support/v7/widget/RecyclerView.java
A     main        +15/-0  extensions/shared/stub/src/main/java/org/chromium/net/CronetEngine.java
A     main        +38/-0  extensions/shared/stub/src/main/java/org/chromium/net/Proxy.java
A     main        +16/-0  extensions/shared/stub/src/main/java/org/chromium/net/ProxyOptions.java
M     main        +44/-2  patches/src/main/kotlin/app/morphe/patches/music/general/spoofappversion/SpoofAppVersionPatch.kt
M     main         +7/-0  patches/src/main/kotlin/app/morphe/patches/music/misc/debugging/DebuggingPatch.kt
A     main       +100/-0  patches/src/main/kotlin/app/morphe/patches/music/misc/proxy/NetworkProxyPatch.kt
M     main         +3/-1  patches/src/main/kotlin/app/morphe/patches/music/utils/compatibility/Constants.kt
M     main        +5/-12  patches/src/main/kotlin/app/morphe/patches/music/utils/gms/Fingerprints.kt
M     main        +26/-3  patches/src/main/kotlin/app/morphe/patches/music/utils/patch/PatchList.kt
M     main         +7/-0  patches/src/main/kotlin/app/morphe/patches/music/utils/playservice/VersionCheckPatch.kt
A     main        +84/-0  patches/src/main/kotlin/app/morphe/patches/music/utils/proto/ElementProtoParserHook.kt
A     main        +44/-0  patches/src/main/kotlin/app/morphe/patches/music/utils/proto/Fingerprints.kt
M     main         +0/-9  patches/src/main/kotlin/app/morphe/patches/music/utils/resourceid/SharedResourceIdPatch.kt
M     main         +8/-0  patches/src/main/kotlin/app/morphe/patches/shared/Fingerprints.kt
M     main        +25/-0  patches/src/main/kotlin/app/morphe/patches/shared/audiotracks/AudioTracksPatch.kt
M     main        +47/-2  patches/src/main/kotlin/app/morphe/patches/shared/audiotracks/Fingerprints.kt
M     main       +20/-15  patches/src/main/kotlin/app/morphe/patches/shared/gms/GmsCoreSupportPatch.kt
M     main       +71/-36  patches/src/main/kotlin/app/morphe/patches/shared/litho/LithoFilterPatch.kt
M     main        +10/-2  patches/src/main/kotlin/app/morphe/patches/shared/misc/audio/silence/Fingerprints.kt
M     main         +3/-1  patches/src/main/kotlin/app/morphe/patches/shared/misc/audio/silence/SkipSilencePatch.kt
M     main        +20/-2  patches/src/main/kotlin/app/morphe/patches/shared/misc/media/MediaSessionHook.kt
A     main        +87/-0  patches/src/main/kotlin/app/morphe/patches/shared/misc/proxy/Fingerprints.kt
A     main        +80/-0  patches/src/main/kotlin/app/morphe/patches/shared/misc/proxy/NetworkProxyHooks.kt
M     main       +13/-22  patches/src/main/kotlin/app/morphe/patches/shared/misc/request/BuildRequestPatch.kt
M     main         +2/-3  patches/src/main/kotlin/app/morphe/patches/shared/misc/request/Fingerprints.kt
M     main      +100/-45  patches/src/main/kotlin/app/morphe/patches/shared/misc/request/MediaRequestPatch.kt
M     main         +1/-1  patches/src/main/kotlin/app/morphe/patches/shared/misc/spoof/Fingerprints.kt
M     main        +53/-8  patches/src/main/kotlin/app/morphe/patches/shared/misc/spoof/SpoofVideoStreamsPatch.kt
D     main        +0/-88  patches/src/main/kotlin/app/morphe/patches/shared/textcomponent/copytext/Fingerprints.kt
D     main       +0/-198  patches/src/main/kotlin/app/morphe/patches/shared/textcomponent/copytext/LithoSpannableStringPatch.kt
M     main        +15/-0  patches/src/main/kotlin/app/morphe/patches/youtube/misc/debugging/DebuggingPatch.kt
A     main       +168/-0  patches/src/main/kotlin/app/morphe/patches/youtube/misc/debugging/FeatureFlagsFingerprints.kt
A     main       +196/-0  patches/src/main/kotlin/app/morphe/patches/youtube/misc/debugging/FeatureFlagsPatch.kt
A     main        +60/-0  patches/src/main/kotlin/app/morphe/patches/youtube/misc/proxy/NetworkProxyPatch.kt
M     main       +34/-14  patches/src/main/kotlin/app/morphe/patches/youtube/utils/commandrouter/CommandRouterHookPatch.kt
M     main         +3/-1  patches/src/main/kotlin/app/morphe/patches/youtube/utils/compatibility/Constants.kt
M     main         +2/-1  patches/src/main/kotlin/app/morphe/patches/youtube/utils/engagement/Fingerprints.kt
A     main       +100/-0  patches/src/main/kotlin/app/morphe/patches/youtube/utils/feature/BooleanFeatureDecision.kt
M     main       +14/-10  patches/src/main/kotlin/app/morphe/patches/youtube/utils/fix/fullscreen/Fingerprints.kt
M     main       +12/-13  patches/src/main/kotlin/app/morphe/patches/youtube/utils/fix/fullscreen/FixFullscreenMoreVideosPatch.kt
M     main       +85/-46  patches/src/main/kotlin/app/morphe/patches/youtube/utils/fix/litho/Fingerprints.kt
M     main       +51/-37  patches/src/main/kotlin/app/morphe/patches/youtube/utils/fix/litho/LithoLayoutPatch.kt
M     main         +2/-2  patches/src/main/kotlin/app/morphe/patches/youtube/utils/fix/mediasession/FixMediaSessionStopPatch.kt
M     main         +1/-6  patches/src/main/kotlin/app/morphe/patches/youtube/utils/gms/AccountCredentialsInvalidTextPatch.kt
M     main        +1/-20  patches/src/main/kotlin/app/morphe/patches/youtube/utils/gms/Fingerprints.kt
M     main       +90/-12  patches/src/main/kotlin/app/morphe/patches/youtube/utils/patch/PatchList.kt
M     main        +10/-2  patches/src/main/kotlin/app/morphe/patches/youtube/utils/playservice/VersionCheckPatch.kt
A     main       +123/-0  patches/src/main/kotlin/app/morphe/patches/youtube/utils/resource/IconWrapperUtils.kt
M     main         +0/-3  patches/src/main/kotlin/app/morphe/patches/youtube/utils/resourceid/SharedResourceIdPatch.kt
M     main        +27/-0  patches/src/main/kotlin/app/morphe/util/BytecodeUtils.kt
M     main         +3/-1  patches/src/main/kotlin/app/morphe/util/FreeRegisterProvider.kt
M     main      +319/-33  patches/src/main/kotlin/app/morphe/util/ResourceUtils.kt
A     main        +48/-0  patches/src/main/kotlin/app/morphe/util/SettingsToolbarUtils.kt
A     main       +202/-0  patches/src/main/resources/third-party/APACHE-2.0.txt
A     test        +69/-0  patches/src/test/kotlin/app/morphe/patches/music/general/spoofappversion/SpoofAppVersionCompatibilityTest.kt
A     test       +104/-0  patches/src/test/kotlin/app/morphe/patches/shared/gms/PrimesConfigurationCheckTest.kt
A     test       +180/-0  tests/litho-current-element/LithoReplay.java.in
A     test       +152/-0  tests/litho-current-element/run.py
```

</details>

<details><summary>Shared settings host, search, migration, translations — 115 files</summary>

```text
M     main       +261/-2  extensions/shared/src/main/java/app/morphe/extension/music/patches/SettingsMenuFilterPatch.java
A     main       +131/-0  extensions/shared/src/main/java/app/morphe/extension/music/patches/SettingsMenuFilterSelections.java
A     main       +160/-0  extensions/shared/src/main/java/app/morphe/extension/music/patches/general/SettingsShortcutPatch.java
M     main         +5/-2  extensions/shared/src/main/java/app/morphe/extension/music/settings/ActivityHook.java
M     main      +322/-71  extensions/shared/src/main/java/app/morphe/extension/music/settings/Settings.java
A     main        +33/-0  extensions/shared/src/main/java/app/morphe/extension/music/settings/preference/ExportDeviceFilesPreference.java
A     main        +44/-0  extensions/shared/src/main/java/app/morphe/extension/music/settings/preference/MusicThemeColorListPreference.java
M     main         +4/-0  extensions/shared/src/main/java/app/morphe/extension/music/settings/preference/ReVancedPreferenceFragment.java
M     main        +11/-3  extensions/shared/src/main/java/app/morphe/extension/music/settings/preference/ResettableListPreference.java
M     main        +21/-0  extensions/shared/src/main/java/app/morphe/extension/music/settings/preference/YouTubeMusicPreferenceFragment.java
D     main        +0/-44  extensions/shared/src/main/java/app/morphe/extension/music/utils/RestartUtils.java
M     main        +60/-4  extensions/shared/src/main/java/app/morphe/extension/shared/patches/BaseSettingsMenuFilter.java
M     main       +51/-46  extensions/shared/src/main/java/app/morphe/extension/shared/patches/SettingsMenuFilterPickerPreference.java
M     main         +5/-0  extensions/shared/src/main/java/app/morphe/extension/shared/settings/BaseSettings.java
M     main        +71/-0  extensions/shared/src/main/java/app/morphe/extension/shared/settings/SharedYouTubeSettings.java
M     main       +88/-53  extensions/shared/src/main/java/app/morphe/extension/shared/settings/preference/AbstractPreferenceFragment.java
M     main       +176/-4  extensions/shared/src/main/java/app/morphe/extension/shared/settings/preference/ColorPickerPreference.java
A     main        +23/-0  extensions/shared/src/main/java/app/morphe/extension/shared/settings/preference/CopyablePreference.java
M     main       +22/-11  extensions/shared/src/main/java/app/morphe/extension/shared/settings/preference/CustomDialogListPreference.java
A     main       +250/-0  extensions/shared/src/main/java/app/morphe/extension/shared/settings/preference/FeatureFlagsBisect.java
A     main      +1053/-0  extensions/shared/src/main/java/app/morphe/extension/shared/settings/preference/FeatureFlagsManagerPreference.java
M     main        +26/-9  extensions/shared/src/main/java/app/morphe/extension/shared/settings/preference/IconListPreference.java
M     main         +4/-2  extensions/shared/src/main/java/app/morphe/extension/shared/settings/preference/NewSettingsIndicator.java
A     main       +169/-0  extensions/shared/src/main/java/app/morphe/extension/shared/settings/preference/ReadOnlyPreferenceCopy.java
M     main        +11/-3  extensions/shared/src/main/java/app/morphe/extension/shared/settings/preference/SeekBarsPreviewPreference.java
A     main        +39/-0  extensions/shared/src/main/java/app/morphe/extension/shared/settings/preference/SpoofClientListPreference.java
M     main       +139/-9  extensions/shared/src/main/java/app/morphe/extension/shared/settings/preference/ToolbarPreferenceFragment.java
M     main        +14/-2  extensions/shared/src/main/java/app/morphe/extension/shared/settings/search/BaseSearchResultsAdapter.java
M     main        +33/-4  extensions/shared/src/main/java/app/morphe/extension/shared/settings/search/BaseSearchViewController.java
A     main        +85/-0  extensions/shared/src/main/java/app/morphe/extension/shared/settings/search/ChainedPreferenceChangeListener.java
M     main     +451/-132  extensions/shared/src/main/java/app/morphe/extension/youtube/settings/Settings.java
M     main        +21/-4  extensions/shared/src/main/java/app/morphe/extension/youtube/settings/YouTubeActivityHook.java
M     main         +2/-2  extensions/shared/src/main/java/app/morphe/extension/youtube/settings/YouTubeHostActivity.java
A     main        +41/-0  extensions/shared/src/main/java/app/morphe/extension/youtube/settings/preference/AboutInfo.java
A     main       +252/-0  extensions/shared/src/main/java/app/morphe/extension/youtube/settings/preference/AboutPreference.java
D     main        +0/-38  extensions/shared/src/main/java/app/morphe/extension/youtube/settings/preference/CreditsPreference.java
A     main        +60/-0  extensions/shared/src/main/java/app/morphe/extension/youtube/settings/preference/GhostChannelsPreference.java
A     main        +75/-0  extensions/shared/src/main/java/app/morphe/extension/youtube/settings/preference/GhostHistoryLimitPreference.java
A     main        +65/-0  extensions/shared/src/main/java/app/morphe/extension/youtube/settings/preference/GhostHistoryPreference.java
M     main       +77/-38  extensions/shared/src/main/java/app/morphe/extension/youtube/settings/preference/YouTubePreferenceFragment.java
A     main        +47/-0  extensions/shared/src/main/java/app/morphe/extension/youtube/settings/preference/YouTubeThemeColorListPreference.java
M     main        +32/-0  extensions/shared/src/main/java/app/morphe/extension/youtube/settings/search/YouTubeSearchViewController.java
A     test       +117/-0  extensions/shared/src/test/java/app/morphe/extension/music/patches/SettingsMenuFilterSelectionsTest.java
A     test       +103/-0  extensions/shared/src/test/java/app/morphe/extension/music/patches/general/SettingsShortcutPatchTest.java
A     test       +133/-0  extensions/shared/src/test/java/app/morphe/extension/shared/settings/preference/FeatureFlagsBisectTest.java
A     test        +85/-0  extensions/shared/src/test/java/app/morphe/extension/shared/settings/preference/ReadOnlyPreferenceCopyTest.java
A     test        +89/-0  extensions/shared/src/test/java/app/morphe/extension/shared/settings/search/ChainedPreferenceChangeListenerTest.java
A     test        +52/-0  extensions/shared/src/test/java/app/morphe/extension/shared/translation/TranslationLanguageAliasTest.java
A     test       +142/-0  extensions/shared/src/test/java/app/morphe/extension/shared/utils/ResourceContextTest.java
A     test       +190/-0  extensions/shared/src/test/java/app/morphe/extension/youtube/patches/UiFixesTest.java
A     test        +73/-0  extensions/shared/src/test/java/app/morphe/extension/youtube/settings/LegacySettingsPlayerBindingsTest.java
A     test        +89/-0  extensions/shared/src/test/java/app/morphe/extension/youtube/settings/preference/AboutInfoTest.java
A     main       +118/-0  patches/src/main/kotlin/app/morphe/patches/music/general/settingsshortcut/SettingsShortcutIconResolver.kt
A     main        +70/-0  patches/src/main/kotlin/app/morphe/patches/music/general/settingsshortcut/SettingsShortcutPatch.kt
M     main        +19/-2  patches/src/main/kotlin/app/morphe/patches/music/layout/hide/settingsmenu/Fingerprints.kt
M     main      +138/-37  patches/src/main/kotlin/app/morphe/patches/music/layout/hide/settingsmenu/HideSettingsMenuFilterPatch.kt
M     main        +11/-7  patches/src/main/kotlin/app/morphe/patches/music/layout/translations/TranslationsPatch.kt
M     main         +5/-0  patches/src/main/kotlin/app/morphe/patches/music/utils/settings/CategoryType.kt
M     main         +4/-1  patches/src/main/kotlin/app/morphe/patches/music/utils/settings/ResourceUtils.kt
M     main       +62/-15  patches/src/main/kotlin/app/morphe/patches/music/utils/settings/SettingsPatch.kt
M     main         +1/-0  patches/src/main/kotlin/app/morphe/patches/shared/misc/settings/preference/InputType.kt
M     main      +104/-94  patches/src/main/kotlin/app/morphe/patches/shared/translations/BaseTranslationsPatch.kt
A     main        +34/-0  patches/src/main/kotlin/app/morphe/patches/youtube/layout/hide/settingsmenu/Fingerprints.kt
M     main       +42/-16  patches/src/main/kotlin/app/morphe/patches/youtube/layout/hide/settingsmenu/HideSettingsMenuFilterPatch.kt
M     main        +11/-7  patches/src/main/kotlin/app/morphe/patches/youtube/layout/translations/TranslationsPatch.kt
M     main       +23/-21  patches/src/main/kotlin/app/morphe/patches/youtube/utils/settings/ResourceUtils.kt
M     main     +197/-148  patches/src/main/kotlin/app/morphe/patches/youtube/utils/settings/SettingsPatch.kt
M     main        +95/-0  patches/src/main/resources/music/settings/host/values/arrays.xml
M     main      +592/-81  patches/src/main/resources/music/settings/host/values/strings.xml
M     main     +123/-104  patches/src/main/resources/music/translations/ar/strings.xml
M     main     +127/-107  patches/src/main/resources/music/translations/de-rDE/strings.xml
M     main     +127/-112  patches/src/main/resources/music/translations/es-rES/strings.xml
M     main     +122/-103  patches/src/main/resources/music/translations/fr-rFR/strings.xml
M     main     +122/-103  patches/src/main/resources/music/translations/hu-rHU/strings.xml
M     main     +127/-108  patches/src/main/resources/music/translations/in/strings.xml
M     main     +127/-110  patches/src/main/resources/music/translations/it-rIT/strings.xml
M     main     +123/-104  patches/src/main/resources/music/translations/ja-rJP/strings.xml
M     main     +127/-108  patches/src/main/resources/music/translations/ko-rKR/strings.xml
M     main     +126/-113  patches/src/main/resources/music/translations/pl-rPL/strings.xml
M     main     +122/-103  patches/src/main/resources/music/translations/pt-rBR/strings.xml
M     main     +127/-112  patches/src/main/resources/music/translations/ru-rRU/strings.xml
M     main     +122/-103  patches/src/main/resources/music/translations/tr-rTR/strings.xml
M     main     +127/-108  patches/src/main/resources/music/translations/uk-rUA/strings.xml
M     main     +122/-103  patches/src/main/resources/music/translations/zh-rCN/strings.xml
M     main     +122/-103  patches/src/main/resources/music/translations/zh-rTW/strings.xml
A     main        +11/-0  patches/src/main/resources/shared/settings/values/styles.xml
M     main      +266/-34  patches/src/main/resources/youtube/settings/host/values/arrays.xml
M     main     +957/-167  patches/src/main/resources/youtube/settings/host/values/strings.xml
R100  main         +0/-0  patches/src/main/resources/shared/custombranding/layout/morphe_icon_list_item.xml -> patches/src/main/resources/youtube/settings/layout/morphe_icon_list_item.xml
M     main     +609/-168  patches/src/main/resources/youtube/settings/xml/revanced_prefs.xml
M     main     +125/-147  patches/src/main/resources/youtube/translations/ar/strings.xml
M     main     +120/-139  patches/src/main/resources/youtube/translations/az-rAZ/strings.xml
M     main     +120/-140  patches/src/main/resources/youtube/translations/bn/strings.xml
M     main     +122/-148  patches/src/main/resources/youtube/translations/de-rDE/strings.xml
M     main     +122/-149  patches/src/main/resources/youtube/translations/el-rGR/strings.xml
M     main     +135/-159  patches/src/main/resources/youtube/translations/es-rES/strings.xml
M     main     +126/-136  patches/src/main/resources/youtube/translations/fa-rIR/strings.xml
M     main     +121/-148  patches/src/main/resources/youtube/translations/fr-rFR/strings.xml
M     main     +121/-148  patches/src/main/resources/youtube/translations/hu-rHU/strings.xml
M     main     +120/-140  patches/src/main/resources/youtube/translations/in/strings.xml
M     main     +130/-159  patches/src/main/resources/youtube/translations/it-rIT/strings.xml
M     main     +120/-141  patches/src/main/resources/youtube/translations/iw-rIL/strings.xml
M     main     +131/-153  patches/src/main/resources/youtube/translations/ja-rJP/strings.xml
M     main     +126/-148  patches/src/main/resources/youtube/translations/ko-rKR/strings.xml
M     main     +129/-159  patches/src/main/resources/youtube/translations/pl-rPL/strings.xml
M     main     +125/-146  patches/src/main/resources/youtube/translations/pt-rBR/strings.xml
M     main     +131/-161  patches/src/main/resources/youtube/translations/ru-rRU/strings.xml
M     main     +120/-140  patches/src/main/resources/youtube/translations/th-rTH/strings.xml
M     main     +121/-147  patches/src/main/resources/youtube/translations/tr-rTR/strings.xml
M     main     +134/-156  patches/src/main/resources/youtube/translations/uk-rUA/strings.xml
M     main     +126/-149  patches/src/main/resources/youtube/translations/vi-rVN/strings.xml
M     main     +120/-148  patches/src/main/resources/youtube/translations/zh-rCN/strings.xml
M     main     +125/-147  patches/src/main/resources/youtube/translations/zh-rTW/strings.xml
A     test        +54/-0  patches/src/test/java/app/morphe/patches/music/general/settingsshortcut/SettingsShortcutIconTest.java
A     test       +166/-0  tests/restart-dialog/run.py
```

</details>

<details><summary>Branding, player and settings icons — 221 files</summary>

```text
M     main     +382/-158  extensions/shared/src/main/java/app/morphe/extension/shared/patches/CustomBrandingPatch.java
A     main        +85/-0  extensions/shared/src/main/java/app/morphe/extension/shared/patches/CustomBrandingSplashSelection.java
A     main       +303/-0  extensions/shared/src/main/java/app/morphe/extension/shared/settings/preference/SplashIconListPreference.java
M     main      +103/-34  extensions/shared/src/main/java/app/morphe/extension/youtube/patches/general/FixPreferenceIconPatch.java
A     main        +59/-0  extensions/shared/src/main/java/app/morphe/extension/youtube/settings/icons/RvxSettingsIcon.java
A     main        +77/-0  extensions/shared/src/main/java/app/morphe/extension/youtube/settings/icons/SettingsIconStyle.java
A     main       +426/-0  extensions/shared/src/main/java/app/morphe/extension/youtube/settings/icons/SettingsIcons.java
A     main       +147/-0  extensions/shared/src/main/java/app/morphe/extension/youtube/settings/preference/PlayerIconStyleListPreference.java
A     main       +215/-0  extensions/shared/src/main/java/app/morphe/extension/youtube/videoplayer/AppPlayerIconDrawable.java
A     main       +204/-0  extensions/shared/src/main/java/app/morphe/extension/youtube/videoplayer/PlayPauseIcons.java
A     main       +118/-0  extensions/shared/src/main/java/app/morphe/extension/youtube/videoplayer/PlayerButtonIcons.java
A     main       +133/-0  extensions/shared/src/main/java/app/morphe/extension/youtube/videoplayer/PlayerIcons.java
A     test       +619/-0  extensions/shared/src/test/java/app/morphe/extension/shared/patches/CustomBrandingLauncherTest.java
A     test       +122/-0  extensions/shared/src/test/java/app/morphe/extension/shared/patches/CustomBrandingSplashSelectionTest.java
A     test        +63/-0  extensions/shared/src/test/java/app/morphe/extension/shared/patches/CustomBrandingSplashSourceTest.java
A     test        +60/-0  extensions/shared/src/test/java/app/morphe/extension/shared/settings/preference/SplashIconListPreferenceTest.java
M     main        +50/-2  patches/src/main/kotlin/app/morphe/patches/music/layout/branding/CustomBrandingPatch.kt
M     main     +1828/-86  patches/src/main/kotlin/app/morphe/patches/music/layout/visual/VisualPreferencesIconsPatch.kt
M     main      +377/-68  patches/src/main/kotlin/app/morphe/patches/shared/layout/branding/CustomBrandingUtils.kt
M     main         +3/-3  patches/src/main/kotlin/app/morphe/patches/shared/layout/branding/NotificationIcon.kt
M     main        +42/-1  patches/src/main/kotlin/app/morphe/patches/youtube/layout/branding/CustomBrandingPatch.kt
M     main     +936/-253  patches/src/main/kotlin/app/morphe/patches/youtube/layout/visual/VisualPreferencesIconsPatch.kt
A     main       +137/-0  patches/src/main/kotlin/app/morphe/patches/youtube/layout/visual/YouTubeScreenIcons.kt
A     main       +123/-0  patches/src/main/kotlin/app/morphe/patches/youtube/layout/visual/YouTubeStockIcons.kt
A     main       +891/-0  patches/src/main/kotlin/app/morphe/patches/youtube/player/icons/PlayerIconStylePatch.kt
M     main       +39/-67  patches/src/main/kotlin/app/morphe/patches/youtube/utils/fix/preference/FixPreferenceIconPatch.kt
A     main           bin  patches/src/main/resources/music/branding/revanced/launcher/mipmap-hdpi/adaptiveproduct_youtube_music_background_color_108.png
A     main           bin  patches/src/main/resources/music/branding/revanced/launcher/mipmap-hdpi/adaptiveproduct_youtube_music_foreground_color_108.png
A     main           bin  patches/src/main/resources/music/branding/revanced/launcher/mipmap-hdpi/ic_launcher_release.png
A     main           bin  patches/src/main/resources/music/branding/revanced/launcher/mipmap-mdpi/adaptiveproduct_youtube_music_background_color_108.png
A     main           bin  patches/src/main/resources/music/branding/revanced/launcher/mipmap-mdpi/adaptiveproduct_youtube_music_foreground_color_108.png
A     main           bin  patches/src/main/resources/music/branding/revanced/launcher/mipmap-mdpi/ic_launcher_release.png
A     main           bin  patches/src/main/resources/music/branding/revanced/launcher/mipmap-xhdpi/adaptiveproduct_youtube_music_background_color_108.png
A     main           bin  patches/src/main/resources/music/branding/revanced/launcher/mipmap-xhdpi/adaptiveproduct_youtube_music_foreground_color_108.png
A     main           bin  patches/src/main/resources/music/branding/revanced/launcher/mipmap-xhdpi/ic_launcher_release.png
A     main           bin  patches/src/main/resources/music/branding/revanced/launcher/mipmap-xxhdpi/adaptiveproduct_youtube_music_background_color_108.png
A     main           bin  patches/src/main/resources/music/branding/revanced/launcher/mipmap-xxhdpi/adaptiveproduct_youtube_music_foreground_color_108.png
A     main           bin  patches/src/main/resources/music/branding/revanced/launcher/mipmap-xxhdpi/ic_launcher_release.png
A     main           bin  patches/src/main/resources/music/branding/revanced/launcher/mipmap-xxxhdpi/adaptiveproduct_youtube_music_background_color_108.png
A     main           bin  patches/src/main/resources/music/branding/revanced/launcher/mipmap-xxxhdpi/adaptiveproduct_youtube_music_foreground_color_108.png
A     main           bin  patches/src/main/resources/music/branding/revanced/launcher/mipmap-xxxhdpi/ic_launcher_release.png
A     main        +24/-0  patches/src/main/resources/music/branding/revanced/monochrome/drawable/ic_app_icons_themed_youtube_music.xml
A     main         +9/-0  patches/src/main/resources/music/settings/drawable/revanced_toolbar_settings_shortcut_icon.xml
A     main        +28/-0  patches/src/main/resources/music/visual/icons/bold/drawable/revanced_toolbar_settings_shortcut_icon_bold.xml
D     main           bin  patches/src/main/resources/music/visual/icons/drawable-xxhdpi/empty_icon.png
M     main         +1/-1  patches/src/main/resources/music/visual/icons/drawable/icon.xml
M     main         +1/-1  patches/src/main/resources/music/visual/icons/extension/drawable/revanced_settings_icon.xml
M     main         +1/-1  patches/src/main/resources/music/visual/icons/gear/drawable/revanced_settings_icon.xml
A     main         +2/-0  patches/src/main/resources/shared/custombranding/reseam/launcher/drawable/reseam_adaptive_background.xml
A     main        +15/-0  patches/src/main/resources/shared/custombranding/reseam/launcher/drawable/reseam_adaptive_foreground.xml
A     main           bin  patches/src/main/resources/shared/custombranding/reseam/launcher/mipmap-hdpi/reseam_launcher.png
A     main           bin  patches/src/main/resources/shared/custombranding/reseam/launcher/mipmap-mdpi/reseam_launcher.png
A     main           bin  patches/src/main/resources/shared/custombranding/reseam/launcher/mipmap-xhdpi/reseam_launcher.png
A     main           bin  patches/src/main/resources/shared/custombranding/reseam/launcher/mipmap-xxhdpi/reseam_launcher.png
A     main           bin  patches/src/main/resources/shared/custombranding/reseam/launcher/mipmap-xxxhdpi/reseam_launcher.png
A     main        +15/-0  patches/src/main/resources/shared/custombranding/reseam/monochrome/drawable/reseam_adaptive_monochrome.xml
A     main        +15/-0  patches/src/main/resources/shared/custombranding/reseam/notification/drawable/reseam_notification_icon.xml
A     main        +16/-0  patches/src/main/resources/shared/custombranding/reseam/settings/drawable/reseam_settings_icon.xml
A     main         +7/-0  patches/src/main/resources/youtube/branding/reseam/header/drawable/reseam_header_dark.xml
A     main         +7/-0  patches/src/main/resources/youtube/branding/reseam/header/drawable/reseam_header_light.xml
A     main         +7/-0  patches/src/main/resources/youtube/branding/reseam/header/drawable/reseam_header_ringo2_dark.xml
A     main         +7/-0  patches/src/main/resources/youtube/branding/reseam/header/drawable/reseam_header_ringo2_light.xml
A     main           bin  patches/src/main/resources/youtube/branding/revanced/launcher/mipmap-hdpi/adaptiveproduct_youtube_background_color_108.png
A     main           bin  patches/src/main/resources/youtube/branding/revanced/launcher/mipmap-hdpi/adaptiveproduct_youtube_foreground_color_108.png
A     main           bin  patches/src/main/resources/youtube/branding/revanced/launcher/mipmap-hdpi/ic_launcher.png
A     main           bin  patches/src/main/resources/youtube/branding/revanced/launcher/mipmap-mdpi/adaptiveproduct_youtube_background_color_108.png
A     main           bin  patches/src/main/resources/youtube/branding/revanced/launcher/mipmap-mdpi/adaptiveproduct_youtube_foreground_color_108.png
A     main           bin  patches/src/main/resources/youtube/branding/revanced/launcher/mipmap-mdpi/ic_launcher.png
A     main           bin  patches/src/main/resources/youtube/branding/revanced/launcher/mipmap-xhdpi/adaptiveproduct_youtube_background_color_108.png
A     main           bin  patches/src/main/resources/youtube/branding/revanced/launcher/mipmap-xhdpi/adaptiveproduct_youtube_foreground_color_108.png
A     main           bin  patches/src/main/resources/youtube/branding/revanced/launcher/mipmap-xhdpi/ic_launcher.png
A     main           bin  patches/src/main/resources/youtube/branding/revanced/launcher/mipmap-xxhdpi/adaptiveproduct_youtube_background_color_108.png
A     main           bin  patches/src/main/resources/youtube/branding/revanced/launcher/mipmap-xxhdpi/adaptiveproduct_youtube_foreground_color_108.png
A     main           bin  patches/src/main/resources/youtube/branding/revanced/launcher/mipmap-xxhdpi/ic_launcher.png
A     main           bin  patches/src/main/resources/youtube/branding/revanced/launcher/mipmap-xxxhdpi/adaptiveproduct_youtube_background_color_108.png
A     main           bin  patches/src/main/resources/youtube/branding/revanced/launcher/mipmap-xxxhdpi/adaptiveproduct_youtube_foreground_color_108.png
A     main           bin  patches/src/main/resources/youtube/branding/revanced/launcher/mipmap-xxxhdpi/ic_launcher.png
A     main        +24/-0  patches/src/main/resources/youtube/branding/revanced/monochrome/drawable/adaptive_monochrome_ic_youtube_launcher.xml
A     main        +28/-0  patches/src/main/resources/youtube/branding/squid_game/splash/drawable/avd_preview.xml
A     main        +29/-0  patches/src/main/resources/youtube/playericons/drawable/morphe_fullscreen_enter.xml
A     main        +37/-0  patches/src/main/resources/youtube/playericons/drawable/morphe_fullscreen_enter_fluent.xml
A     main        +82/-0  patches/src/main/resources/youtube/playericons/drawable/morphe_fullscreen_enter_ionicons.xml
A     main        +37/-0  patches/src/main/resources/youtube/playericons/drawable/morphe_fullscreen_enter_phosphor.xml
A     main        +41/-0  patches/src/main/resources/youtube/playericons/drawable/morphe_fullscreen_enter_phosphor_duotone.xml
A     main        +37/-0  patches/src/main/resources/youtube/playericons/drawable/morphe_fullscreen_enter_phosphor_fill.xml
A     main        +37/-0  patches/src/main/resources/youtube/playericons/drawable/morphe_fullscreen_enter_phosphor_light.xml
A     main        +29/-0  patches/src/main/resources/youtube/playericons/drawable/morphe_fullscreen_enter_sharp.xml
A     main        +29/-0  patches/src/main/resources/youtube/playericons/drawable/morphe_fullscreen_exit.xml
A     main        +37/-0  patches/src/main/resources/youtube/playericons/drawable/morphe_fullscreen_exit_fluent.xml
A     main        +82/-0  patches/src/main/resources/youtube/playericons/drawable/morphe_fullscreen_exit_ionicons.xml
A     main        +37/-0  patches/src/main/resources/youtube/playericons/drawable/morphe_fullscreen_exit_phosphor.xml
A     main        +41/-0  patches/src/main/resources/youtube/playericons/drawable/morphe_fullscreen_exit_phosphor_duotone.xml
A     main        +37/-0  patches/src/main/resources/youtube/playericons/drawable/morphe_fullscreen_exit_phosphor_fill.xml
A     main        +37/-0  patches/src/main/resources/youtube/playericons/drawable/morphe_fullscreen_exit_phosphor_light.xml
A     main        +29/-0  patches/src/main/resources/youtube/playericons/drawable/morphe_fullscreen_exit_sharp.xml
A     main        +37/-0  patches/src/main/resources/youtube/playericons/drawable/morphe_loop_video_button_off_fluent.xml
A     main        +64/-0  patches/src/main/resources/youtube/playericons/drawable/morphe_loop_video_button_off_ionicons.xml
A     main        +37/-0  patches/src/main/resources/youtube/playericons/drawable/morphe_loop_video_button_off_phosphor.xml
A     main        +41/-0  patches/src/main/resources/youtube/playericons/drawable/morphe_loop_video_button_off_phosphor_duotone.xml
A     main        +37/-0  patches/src/main/resources/youtube/playericons/drawable/morphe_loop_video_button_off_phosphor_fill.xml
A     main        +37/-0  patches/src/main/resources/youtube/playericons/drawable/morphe_loop_video_button_off_phosphor_light.xml
A     main        +29/-0  patches/src/main/resources/youtube/playericons/drawable/morphe_loop_video_button_off_sharp.xml
A     main        +37/-0  patches/src/main/resources/youtube/playericons/drawable/morphe_loop_video_button_on_fluent.xml
A     main        +64/-0  patches/src/main/resources/youtube/playericons/drawable/morphe_loop_video_button_on_ionicons.xml
A     main        +37/-0  patches/src/main/resources/youtube/playericons/drawable/morphe_loop_video_button_on_phosphor.xml
A     main        +41/-0  patches/src/main/resources/youtube/playericons/drawable/morphe_loop_video_button_on_phosphor_duotone.xml
A     main        +37/-0  patches/src/main/resources/youtube/playericons/drawable/morphe_loop_video_button_on_phosphor_fill.xml
A     main        +37/-0  patches/src/main/resources/youtube/playericons/drawable/morphe_loop_video_button_on_phosphor_light.xml
A     main        +29/-0  patches/src/main/resources/youtube/playericons/drawable/morphe_loop_video_button_on_sharp.xml
A     main        +37/-0  patches/src/main/resources/youtube/playericons/drawable/morphe_player_captions_off_fluent.xml
A     main        +17/-0  patches/src/main/resources/youtube/playericons/drawable/morphe_player_captions_off_ionicons.xml
A     main        +37/-0  patches/src/main/resources/youtube/playericons/drawable/morphe_player_captions_off_phosphor.xml
A     main        +41/-0  patches/src/main/resources/youtube/playericons/drawable/morphe_player_captions_off_phosphor_duotone.xml
A     main        +37/-0  patches/src/main/resources/youtube/playericons/drawable/morphe_player_captions_off_phosphor_fill.xml
A     main        +37/-0  patches/src/main/resources/youtube/playericons/drawable/morphe_player_captions_off_phosphor_light.xml
A     main        +29/-0  patches/src/main/resources/youtube/playericons/drawable/morphe_player_captions_off_sharp.xml
A     main        +37/-0  patches/src/main/resources/youtube/playericons/drawable/morphe_player_captions_on_fluent.xml
A     main        +15/-0  patches/src/main/resources/youtube/playericons/drawable/morphe_player_captions_on_ionicons.xml
A     main        +37/-0  patches/src/main/resources/youtube/playericons/drawable/morphe_player_captions_on_phosphor.xml
A     main        +37/-0  patches/src/main/resources/youtube/playericons/drawable/morphe_player_captions_on_phosphor_duotone.xml
A     main        +37/-0  patches/src/main/resources/youtube/playericons/drawable/morphe_player_captions_on_phosphor_fill.xml
A     main        +37/-0  patches/src/main/resources/youtube/playericons/drawable/morphe_player_captions_on_phosphor_light.xml
A     main        +29/-0  patches/src/main/resources/youtube/playericons/drawable/morphe_player_captions_on_sharp.xml
A     main        +37/-0  patches/src/main/resources/youtube/playericons/drawable/morphe_player_cast_fluent.xml
A     main        +20/-0  patches/src/main/resources/youtube/playericons/drawable/morphe_player_cast_ionicons.xml
A     main        +37/-0  patches/src/main/resources/youtube/playericons/drawable/morphe_player_cast_phosphor.xml
A     main        +41/-0  patches/src/main/resources/youtube/playericons/drawable/morphe_player_cast_phosphor_duotone.xml
A     main        +37/-0  patches/src/main/resources/youtube/playericons/drawable/morphe_player_cast_phosphor_fill.xml
A     main        +37/-0  patches/src/main/resources/youtube/playericons/drawable/morphe_player_cast_phosphor_light.xml
A     main        +29/-0  patches/src/main/resources/youtube/playericons/drawable/morphe_player_cast_sharp.xml
A     main        +37/-0  patches/src/main/resources/youtube/playericons/drawable/morphe_player_close_fluent.xml
A     main        +46/-0  patches/src/main/resources/youtube/playericons/drawable/morphe_player_close_ionicons.xml
A     main        +37/-0  patches/src/main/resources/youtube/playericons/drawable/morphe_player_close_phosphor.xml
A     main        +41/-0  patches/src/main/resources/youtube/playericons/drawable/morphe_player_close_phosphor_duotone.xml
A     main        +37/-0  patches/src/main/resources/youtube/playericons/drawable/morphe_player_close_phosphor_fill.xml
A     main        +37/-0  patches/src/main/resources/youtube/playericons/drawable/morphe_player_close_phosphor_light.xml
R068  main         +4/-4  patches/src/main/resources/downloads/drawable/morphe_music_downloaded_mark.xml -> patches/src/main/resources/youtube/playericons/drawable/morphe_player_close_sharp.xml
A     main        +37/-0  patches/src/main/resources/youtube/playericons/drawable/morphe_player_next_fluent.xml
A     main        +48/-0  patches/src/main/resources/youtube/playericons/drawable/morphe_player_next_ionicons.xml
A     main        +37/-0  patches/src/main/resources/youtube/playericons/drawable/morphe_player_next_phosphor.xml
A     main        +41/-0  patches/src/main/resources/youtube/playericons/drawable/morphe_player_next_phosphor_duotone.xml
A     main        +37/-0  patches/src/main/resources/youtube/playericons/drawable/morphe_player_next_phosphor_fill.xml
A     main        +37/-0  patches/src/main/resources/youtube/playericons/drawable/morphe_player_next_phosphor_light.xml
A     main        +29/-0  patches/src/main/resources/youtube/playericons/drawable/morphe_player_next_sharp.xml
A     main        +37/-0  patches/src/main/resources/youtube/playericons/drawable/morphe_player_pause_fluent.xml
A     main        +40/-0  patches/src/main/resources/youtube/playericons/drawable/morphe_player_pause_ionicons.xml
A     main        +37/-0  patches/src/main/resources/youtube/playericons/drawable/morphe_player_pause_phosphor.xml
A     main        +41/-0  patches/src/main/resources/youtube/playericons/drawable/morphe_player_pause_phosphor_duotone.xml
A     main        +37/-0  patches/src/main/resources/youtube/playericons/drawable/morphe_player_pause_phosphor_fill.xml
A     main        +37/-0  patches/src/main/resources/youtube/playericons/drawable/morphe_player_pause_phosphor_light.xml
A     main        +29/-0  patches/src/main/resources/youtube/playericons/drawable/morphe_player_pause_sharp.xml
A     main        +37/-0  patches/src/main/resources/youtube/playericons/drawable/morphe_player_play_fluent.xml
A     main        +41/-0  patches/src/main/resources/youtube/playericons/drawable/morphe_player_play_ionicons.xml
A     main        +37/-0  patches/src/main/resources/youtube/playericons/drawable/morphe_player_play_phosphor.xml
A     main        +41/-0  patches/src/main/resources/youtube/playericons/drawable/morphe_player_play_phosphor_duotone.xml
A     main        +37/-0  patches/src/main/resources/youtube/playericons/drawable/morphe_player_play_phosphor_fill.xml
A     main        +37/-0  patches/src/main/resources/youtube/playericons/drawable/morphe_player_play_phosphor_light.xml
A     main        +29/-0  patches/src/main/resources/youtube/playericons/drawable/morphe_player_play_sharp.xml
A     main        +37/-0  patches/src/main/resources/youtube/playericons/drawable/morphe_player_previous_fluent.xml
A     main        +48/-0  patches/src/main/resources/youtube/playericons/drawable/morphe_player_previous_ionicons.xml
A     main        +37/-0  patches/src/main/resources/youtube/playericons/drawable/morphe_player_previous_phosphor.xml
A     main        +41/-0  patches/src/main/resources/youtube/playericons/drawable/morphe_player_previous_phosphor_duotone.xml
A     main        +37/-0  patches/src/main/resources/youtube/playericons/drawable/morphe_player_previous_phosphor_fill.xml
A     main        +37/-0  patches/src/main/resources/youtube/playericons/drawable/morphe_player_previous_phosphor_light.xml
A     main        +29/-0  patches/src/main/resources/youtube/playericons/drawable/morphe_player_previous_sharp.xml
A     main        +37/-0  patches/src/main/resources/youtube/playericons/drawable/morphe_player_replay_fluent.xml
A     main        +51/-0  patches/src/main/resources/youtube/playericons/drawable/morphe_player_replay_ionicons.xml
A     main        +37/-0  patches/src/main/resources/youtube/playericons/drawable/morphe_player_replay_phosphor.xml
A     main        +41/-0  patches/src/main/resources/youtube/playericons/drawable/morphe_player_replay_phosphor_duotone.xml
A     main        +37/-0  patches/src/main/resources/youtube/playericons/drawable/morphe_player_replay_phosphor_fill.xml
A     main        +37/-0  patches/src/main/resources/youtube/playericons/drawable/morphe_player_replay_phosphor_light.xml
A     main        +29/-0  patches/src/main/resources/youtube/playericons/drawable/morphe_player_replay_sharp.xml
A     main        +37/-0  patches/src/main/resources/youtube/playericons/drawable/morphe_player_settings_fluent.xml
A     main        +40/-0  patches/src/main/resources/youtube/playericons/drawable/morphe_player_settings_ionicons.xml
A     main        +37/-0  patches/src/main/resources/youtube/playericons/drawable/morphe_player_settings_phosphor.xml
A     main        +41/-0  patches/src/main/resources/youtube/playericons/drawable/morphe_player_settings_phosphor_duotone.xml
A     main        +37/-0  patches/src/main/resources/youtube/playericons/drawable/morphe_player_settings_phosphor_fill.xml
A     main        +37/-0  patches/src/main/resources/youtube/playericons/drawable/morphe_player_settings_phosphor_light.xml
A     main        +29/-0  patches/src/main/resources/youtube/playericons/drawable/morphe_player_settings_sharp.xml
A     main        +37/-0  patches/src/main/resources/youtube/playericons/drawable/morphe_player_speed_fluent.xml
A     main        +73/-0  patches/src/main/resources/youtube/playericons/drawable/morphe_player_speed_ionicons.xml
A     main        +37/-0  patches/src/main/resources/youtube/playericons/drawable/morphe_player_speed_phosphor.xml
A     main        +41/-0  patches/src/main/resources/youtube/playericons/drawable/morphe_player_speed_phosphor_duotone.xml
A     main        +37/-0  patches/src/main/resources/youtube/playericons/drawable/morphe_player_speed_phosphor_fill.xml
A     main        +37/-0  patches/src/main/resources/youtube/playericons/drawable/morphe_player_speed_phosphor_light.xml
A     main        +29/-0  patches/src/main/resources/youtube/playericons/drawable/morphe_player_speed_sharp.xml
A     main        +37/-0  patches/src/main/resources/youtube/playericons/drawable/morphe_player_volume_muted_fluent.xml
A     main        +55/-0  patches/src/main/resources/youtube/playericons/drawable/morphe_player_volume_muted_ionicons.xml
A     main        +37/-0  patches/src/main/resources/youtube/playericons/drawable/morphe_player_volume_muted_phosphor.xml
A     main        +41/-0  patches/src/main/resources/youtube/playericons/drawable/morphe_player_volume_muted_phosphor_duotone.xml
A     main        +37/-0  patches/src/main/resources/youtube/playericons/drawable/morphe_player_volume_muted_phosphor_fill.xml
A     main        +37/-0  patches/src/main/resources/youtube/playericons/drawable/morphe_player_volume_muted_phosphor_light.xml
A     main        +29/-0  patches/src/main/resources/youtube/playericons/drawable/morphe_player_volume_muted_sharp.xml
A     main        +37/-0  patches/src/main/resources/youtube/playericons/drawable/morphe_player_volume_unmuted_fluent.xml
A     main        +58/-0  patches/src/main/resources/youtube/playericons/drawable/morphe_player_volume_unmuted_ionicons.xml
A     main        +37/-0  patches/src/main/resources/youtube/playericons/drawable/morphe_player_volume_unmuted_phosphor.xml
A     main        +41/-0  patches/src/main/resources/youtube/playericons/drawable/morphe_player_volume_unmuted_phosphor_duotone.xml
A     main        +37/-0  patches/src/main/resources/youtube/playericons/drawable/morphe_player_volume_unmuted_phosphor_fill.xml
A     main        +37/-0  patches/src/main/resources/youtube/playericons/drawable/morphe_player_volume_unmuted_phosphor_light.xml
A     main        +29/-0  patches/src/main/resources/youtube/playericons/drawable/morphe_player_volume_unmuted_sharp.xml
A     main        +30/-0  patches/src/main/resources/youtube/settings/drawable/morphe_settings_bisect.xml
A     main        +30/-0  patches/src/main/resources/youtube/settings/drawable/morphe_settings_copy_all.xml
A     main        +30/-0  patches/src/main/resources/youtube/settings/drawable/morphe_settings_deselect_all.xml
A     main        +30/-0  patches/src/main/resources/youtube/settings/drawable/morphe_settings_import_export.xml
A     main        +30/-0  patches/src/main/resources/youtube/settings/drawable/morphe_settings_select_all.xml
A     main        +25/-0  patches/src/main/resources/youtube/settings/drawable/revanced_offline_aspect.xml
A     main        +13/-0  patches/src/main/resources/youtube/settings/drawable/revanced_offline_audio_track.xml
M     main         +1/-1  patches/src/main/resources/youtube/settings/drawable/revanced_offline_back.xml
M     main         +1/-1  patches/src/main/resources/youtube/settings/drawable/revanced_offline_check.xml
M     main         +1/-1  patches/src/main/resources/youtube/settings/drawable/revanced_offline_close.xml
A     main        +14/-0  patches/src/main/resources/youtube/settings/drawable/revanced_offline_closed_captions.xml
M     main         +1/-1  patches/src/main/resources/youtube/settings/drawable/revanced_offline_next.xml
M     main         +1/-1  patches/src/main/resources/youtube/settings/drawable/revanced_offline_pause.xml
M     main         +1/-1  patches/src/main/resources/youtube/settings/drawable/revanced_offline_play.xml
M     main         +1/-1  patches/src/main/resources/youtube/settings/drawable/revanced_offline_previous.xml
M     main         +1/-1  patches/src/main/resources/youtube/settings/drawable/revanced_offline_rotate.xml
M     main         +4/-1  patches/src/main/resources/youtube/settings/drawable/revanced_offline_search.xml
M     main         +1/-1  patches/src/main/resources/youtube/settings/drawable/revanced_offline_sort.xml
M     main       +28/-19  patches/src/main/resources/youtube/settings/drawable/revanced_offline_speed.xml
A     main        +13/-0  patches/src/main/resources/youtube/settings/drawable/revanced_offline_voice_over.xml
D     main           bin  patches/src/main/resources/youtube/visual/icons/drawable-xxhdpi/empty_icon.png
```

</details>

<details><summary>SponsorBlock — 15 files</summary>

```text
A     main       +149/-0  extensions/shared/src/main/java/app/morphe/extension/youtube/patches/general/offline/OfflineSponsorBlock.java
M     main      +181/-48  extensions/shared/src/main/java/app/morphe/extension/youtube/sponsorblock/SegmentPlaybackController.java
D     main       +0/-210  extensions/shared/src/main/java/app/morphe/extension/youtube/sponsorblock/SponsorBlockOfflineStorage.java
M     main        +14/-0  extensions/shared/src/main/java/app/morphe/extension/youtube/sponsorblock/SponsorBlockSettings.java
M     main         +1/-8  extensions/shared/src/main/java/app/morphe/extension/youtube/sponsorblock/SponsorBlockUtils.java
M     main        +17/-1  extensions/shared/src/main/java/app/morphe/extension/youtube/sponsorblock/objects/SegmentCategoryPreference.java
M     main      +107/-70  extensions/shared/src/main/java/app/morphe/extension/youtube/sponsorblock/requests/SBRequester.java
A     main        +67/-0  extensions/shared/src/main/java/app/morphe/extension/youtube/sponsorblock/ui/NewSegmentAlignment.java
M     main         +3/-1  extensions/shared/src/main/java/app/morphe/extension/youtube/sponsorblock/ui/NewSegmentLayout.java
M     main      +101/-18  extensions/shared/src/main/java/app/morphe/extension/youtube/sponsorblock/ui/SponsorBlockPreferenceGroup.java
A     test       +433/-0  extensions/shared/src/test/java/app/morphe/extension/youtube/sponsorblock/SponsorBlockRevisitTest.java
A     test       +101/-0  extensions/shared/src/test/java/app/morphe/extension/youtube/sponsorblock/ui/NewSegmentAlignmentTest.java
M     main        +2/-28  patches/src/main/kotlin/app/morphe/patches/youtube/utils/sponsorblock/SponsorBlockPatch.kt
A     main        +12/-0  patches/src/main/resources/youtube/settings/drawable/revanced_offline_sponsorblock.xml
M     main        +13/-3  patches/src/main/resources/youtube/sponsorblock/shared/drawable/revanced_sb_skip_next.xml
```

</details>

<details><summary>YouTube misc., account, casting, privacy, notifications — 161 files</summary>

```text
A     main       +313/-0  extensions/shared/src/main/java/app/morphe/extension/youtube/patches/AddToQueuePatch.java
A     main      +1051/-0  extensions/shared/src/main/java/app/morphe/extension/youtube/patches/ChannelSearchPatch.java
M     main        +7/-10  extensions/shared/src/main/java/app/morphe/extension/youtube/patches/ClassicSubscriptionsLayoutPatch.java
M     main        +21/-2  extensions/shared/src/main/java/app/morphe/extension/youtube/patches/CommandRouterPatch.java
M     main       +27/-17  extensions/shared/src/main/java/app/morphe/extension/youtube/patches/CopyTextPatch.java
M     main        +28/-7  extensions/shared/src/main/java/app/morphe/extension/youtube/patches/CustomSeekbarThumbPatch.java
A     main        +44/-0  extensions/shared/src/main/java/app/morphe/extension/youtube/patches/DisableContinueWatchingPromptPatch.java
M     main         +5/-1  extensions/shared/src/main/java/app/morphe/extension/youtube/patches/DisablePlaylistAutoplayPatch.java
A     main       +100/-0  extensions/shared/src/main/java/app/morphe/extension/youtube/patches/ForceAnimationsPatch.java
M     main        +15/-0  extensions/shared/src/main/java/app/morphe/extension/youtube/patches/ForceOriginalAudioPatch.java
A     main       +168/-0  extensions/shared/src/main/java/app/morphe/extension/youtube/patches/ForceSystemFontPatch.java
A     main       +271/-0  extensions/shared/src/main/java/app/morphe/extension/youtube/patches/HideStatusBarPatch.java
A     main        +34/-0  extensions/shared/src/main/java/app/morphe/extension/youtube/patches/HideStatusBarPolicy.java
M     main         +3/-2  extensions/shared/src/main/java/app/morphe/extension/youtube/patches/LiveChatTranslatePatch.java
A     main       +122/-0  extensions/shared/src/main/java/app/morphe/extension/youtube/patches/LoadVideoPatch.java
A     main       +522/-0  extensions/shared/src/main/java/app/morphe/extension/youtube/patches/LocalQueuePatch.java
A     main       +143/-0  extensions/shared/src/main/java/app/morphe/extension/youtube/patches/MediaNotificationControlsPatch.java
M     main         +3/-6  extensions/shared/src/main/java/app/morphe/extension/youtube/patches/OpenSystemShareSheetPatch.java
M     main      +160/-51  extensions/shared/src/main/java/app/morphe/extension/youtube/patches/OverrideYouTubeMusicButtonsPatch.java
M     main        +28/-1  extensions/shared/src/main/java/app/morphe/extension/youtube/patches/PlaybackInFeedsPatch.java
M     main      +185/-94  extensions/shared/src/main/java/app/morphe/extension/youtube/patches/UngroupNotificationsPatch.java
M     main         +7/-6  extensions/shared/src/main/java/app/morphe/extension/youtube/patches/components/AdsFilter.java
M     main         +6/-4  extensions/shared/src/main/java/app/morphe/extension/youtube/patches/components/AiSListFilter.java
M     main        +93/-8  extensions/shared/src/main/java/app/morphe/extension/youtube/patches/components/CommentsFilter.java
M     main         +4/-4  extensions/shared/src/main/java/app/morphe/extension/youtube/patches/components/CustomFilter.java
M     main       +32/-10  extensions/shared/src/main/java/app/morphe/extension/youtube/patches/components/DescriptionsFilter.java
M     main         +9/-7  extensions/shared/src/main/java/app/morphe/extension/youtube/patches/components/ExploreMenuFilter.java
M     main        +35/-7  extensions/shared/src/main/java/app/morphe/extension/youtube/patches/components/LayoutComponentsFilter.java
M     main         +3/-3  extensions/shared/src/main/java/app/morphe/extension/youtube/patches/components/LayoutReloadObserverFilter.java
M     main         +4/-4  extensions/shared/src/main/java/app/morphe/extension/youtube/patches/components/QuickActionFilter.java
M     main         +5/-5  extensions/shared/src/main/java/app/morphe/extension/youtube/patches/components/ReturnYouTubeChannelNameFilterPatch.java
A     main       +277/-0  extensions/shared/src/main/java/app/morphe/extension/youtube/patches/components/VideoActionBarButtons.java
M     main         +3/-5  extensions/shared/src/main/java/app/morphe/extension/youtube/patches/general/ChangeFormFactorPatch.java
M     main       +37/-31  extensions/shared/src/main/java/app/morphe/extension/youtube/patches/general/GeneralPatch.java
A     main       +173/-0  extensions/shared/src/main/java/app/morphe/extension/youtube/patches/general/SystemNavigationBarAppearance.java
A     main       +686/-0  extensions/shared/src/main/java/app/morphe/extension/youtube/patches/ghostplay/GhostChannelManagerDialog.java
A     main       +564/-0  extensions/shared/src/main/java/app/morphe/extension/youtube/patches/ghostplay/GhostChannelSearchApi.java
A     main       +217/-0  extensions/shared/src/main/java/app/morphe/extension/youtube/patches/ghostplay/GhostChannelStore.java
A     main       +865/-0  extensions/shared/src/main/java/app/morphe/extension/youtube/patches/ghostplay/GhostHistoryDialog.java
A     main       +210/-0  extensions/shared/src/main/java/app/morphe/extension/youtube/patches/ghostplay/GhostHistoryStore.java
A     main        +85/-0  extensions/shared/src/main/java/app/morphe/extension/youtube/patches/ghostplay/GhostJsonFile.java
A     main       +311/-0  extensions/shared/src/main/java/app/morphe/extension/youtube/patches/ghostplay/GhostPlayPatch.java
A     main       +201/-0  extensions/shared/src/main/java/app/morphe/extension/youtube/patches/ghostplay/GhostPlayToolbarButton.java
A     main       +114/-0  extensions/shared/src/main/java/app/morphe/extension/youtube/patches/ghostplay/GhostPlaybackState.java
A     main       +142/-0  extensions/shared/src/main/java/app/morphe/extension/youtube/patches/ghostplay/GhostRequestHeaders.java
A     main       +195/-0  extensions/shared/src/main/java/app/morphe/extension/youtube/patches/ghostplay/GhostTheme.java
M     main     +304/-388  extensions/shared/src/main/java/app/morphe/extension/youtube/patches/notifications/InboxResponseFlattener.java
D     main       +0/-146  extensions/shared/src/main/java/app/morphe/extension/youtube/patches/notifications/InboxResponseLogger.java
M     main         +6/-6  extensions/shared/src/main/java/app/morphe/extension/youtube/patches/notifications/InboxVideos.java
M     main       +18/-27  extensions/shared/src/main/java/app/morphe/extension/youtube/patches/notifications/PlayedVideoTracker.java
M     main       +53/-44  extensions/shared/src/main/java/app/morphe/extension/youtube/patches/notifications/SeenEntities.java
M     main       +66/-60  extensions/shared/src/main/java/app/morphe/extension/youtube/patches/notifications/SeenVideos.java
M     main       +39/-46  extensions/shared/src/main/java/app/morphe/extension/youtube/patches/notifications/TimedVideoIds.java
M     main       +18/-14  extensions/shared/src/main/java/app/morphe/extension/youtube/patches/originaltitles/RestoreOriginalTitlesPatch.java
M     main      +58/-424  extensions/shared/src/main/java/app/morphe/extension/youtube/patches/theme/StatusBarPatch.java
M     main       +103/-5  extensions/shared/src/main/java/app/morphe/extension/youtube/patches/utils/CastButtonPatch.java
D     main        +0/-32  extensions/shared/src/main/java/app/morphe/extension/youtube/patches/utils/EntityKeys.java
M     main       +98/-90  extensions/shared/src/main/java/app/morphe/extension/youtube/patches/utils/FlyoutUtils.java
A     main       +948/-0  extensions/shared/src/main/java/app/morphe/extension/youtube/patches/utils/LocalQueueSheet.java
M     main       +33/-25  extensions/shared/src/main/java/app/morphe/extension/youtube/patches/utils/ProtoNode.java
M     main     +382/-493  extensions/shared/src/main/java/app/morphe/extension/youtube/patches/utils/ReturnYouTubeDislikePatch.java
A     main       +606/-0  extensions/shared/src/main/java/app/morphe/extension/youtube/patches/utils/requests/ChannelSearchRequest.java
M     main       +141/-1  extensions/shared/src/main/java/app/morphe/extension/youtube/patches/utils/requests/ChannelSearchRoutes.java
A     main       +194/-0  extensions/shared/src/main/java/app/morphe/extension/youtube/patches/utils/requests/ChannelSearchVideoDetailsRequest.java
A     main       +449/-0  extensions/shared/src/main/java/app/morphe/extension/youtube/patches/utils/requests/ChannelUploadsRequest.java
M     main        +7/-10  extensions/shared/src/main/java/app/morphe/extension/youtube/patches/utils/requests/CreatePlaylistRequest.kt
M     main         +3/-4  extensions/shared/src/main/java/app/morphe/extension/youtube/patches/utils/requests/EditPlaylistRequest.kt
M     main         +3/-4  extensions/shared/src/main/java/app/morphe/extension/youtube/patches/utils/requests/SavePlaylistRequest.kt
M     main       +18/-27  extensions/shared/src/main/java/app/morphe/extension/youtube/patches/video/CustomPlaybackSpeedPatch.java
A     main       +237/-0  extensions/shared/src/main/java/app/morphe/extension/youtube/returnyoutubedislike/DislikePill.java
M     main     +197/-224  extensions/shared/src/main/java/app/morphe/extension/youtube/returnyoutubedislike/ReturnYouTubeDislike.java
M     main       +19/-22  extensions/shared/src/main/java/app/morphe/extension/youtube/settings/preference/CustomSeekbarThumbPreference.java
M     main        +32/-5  extensions/shared/src/main/java/app/morphe/extension/youtube/shared/PipDismissHelper.java
M     main        +50/-0  extensions/shared/src/main/java/app/morphe/extension/youtube/shared/VideoInformation.java
M     main       +20/-45  extensions/shared/src/main/java/app/morphe/extension/youtube/utils/ExtendedUtils.java
M     main     +133/-253  extensions/shared/src/main/java/app/morphe/extension/youtube/utils/VideoUtils.java
M     main         +7/-0  extensions/shared/src/main/proto/app/morphe/extension/youtube/innertube/guide_response.proto
M     main         +4/-0  extensions/shared/src/main/proto/app/morphe/extension/youtube/innertube/icon.proto
A     test        +64/-0  extensions/shared/src/test/java/app/morphe/extension/youtube/patches/HideStatusBarPolicyTest.java
A     test       +118/-0  extensions/shared/src/test/java/app/morphe/extension/youtube/patches/OpenSystemShareSheetPatchTest.java
A     test       +175/-0  extensions/shared/src/test/java/app/morphe/extension/youtube/patches/UngroupNotificationsPatchTest.java
A     test       +238/-0  extensions/shared/src/test/java/app/morphe/extension/youtube/patches/YouTubeChromeTest.java
A     test       +212/-0  extensions/shared/src/test/java/app/morphe/extension/youtube/patches/components/VideoActionBarButtonsTest.java
A     test        +71/-0  extensions/shared/src/test/java/app/morphe/extension/youtube/patches/ghostplay/GhostPlaybackStateTest.java
A     test        +36/-0  extensions/shared/src/test/java/app/morphe/extension/youtube/patches/ghostplay/GhostRequestHeadersTest.java
A     test       +143/-0  extensions/shared/src/test/java/app/morphe/extension/youtube/patches/notifications/InboxProtoFixture.java
A     test       +216/-0  extensions/shared/src/test/java/app/morphe/extension/youtube/patches/notifications/InboxResponseFlattenerTest.java
A     test       +407/-0  extensions/shared/src/test/java/app/morphe/extension/youtube/patches/utils/WatchVoteLabelPlacementTest.java
A     test       +264/-0  extensions/shared/src/test/java/app/morphe/extension/youtube/patches/video/GearQualityPresetTest.java
A     test       +614/-0  extensions/shared/src/test/java/app/morphe/extension/youtube/patches/video/OverlayVideoQualityTest.java
A     test       +583/-0  extensions/shared/src/test/java/app/morphe/extension/youtube/returnyoutubedislike/AsyncVoteCountsTest.java
M     main        +58/-1  patches/src/main/kotlin/app/morphe/patches/youtube/general/audiotracks/AudioTracksPatch.kt
M     main        +14/-3  patches/src/main/kotlin/app/morphe/patches/youtube/general/components/Fingerprints.kt
M     main        +19/-8  patches/src/main/kotlin/app/morphe/patches/youtube/general/components/LayoutComponentsPatch.kt
M     main       +12/-12  patches/src/main/kotlin/app/morphe/patches/youtube/general/formfactor/ChangeFormFactorPatch.kt
M     main        +26/-5  patches/src/main/kotlin/app/morphe/patches/youtube/general/formfactor/Fingerprints.kt
M     main       +17/-11  patches/src/main/kotlin/app/morphe/patches/youtube/general/splashanimation/Fingerprints.kt
M     main         +6/-2  patches/src/main/kotlin/app/morphe/patches/youtube/general/splashanimation/SplashAnimationPatch.kt
A     main        +79/-0  patches/src/main/kotlin/app/morphe/patches/youtube/interaction/continuewatching/DisableContinueWatchingPromptPatch.kt
A     main       +115/-0  patches/src/main/kotlin/app/morphe/patches/youtube/interaction/continuewatching/Fingerprints.kt
M     main       +31/-19  patches/src/main/kotlin/app/morphe/patches/youtube/interaction/copytext/CopyTextPatch.kt
M     main         +1/-0  patches/src/main/kotlin/app/morphe/patches/youtube/interaction/copytext/Fingerprints.kt
M     main       +27/-14  patches/src/main/kotlin/app/morphe/patches/youtube/interaction/reload/Fingerprints.kt
M     main         +5/-2  patches/src/main/kotlin/app/morphe/patches/youtube/interaction/reload/ReloadVideoPatch.kt
A     main       +126/-0  patches/src/main/kotlin/app/morphe/patches/youtube/layout/animations/Fingerprints.kt
A     main       +223/-0  patches/src/main/kotlin/app/morphe/patches/youtube/layout/animations/ForceAnimationsPatch.kt
A     main       +307/-0  patches/src/main/kotlin/app/morphe/patches/youtube/layout/flyout/AddToQueuePatch.kt
A     main        +95/-0  patches/src/main/kotlin/app/morphe/patches/youtube/layout/flyout/Fingerprints.kt
A     main        +53/-0  patches/src/main/kotlin/app/morphe/patches/youtube/layout/font/Fingerprints.kt
A     main       +120/-0  patches/src/main/kotlin/app/morphe/patches/youtube/layout/font/ForceSystemFontPatch.kt
A     main        +37/-0  patches/src/main/kotlin/app/morphe/patches/youtube/layout/music/Fingerprints.kt
M     main        +15/-0  patches/src/main/kotlin/app/morphe/patches/youtube/layout/music/OverrideYouTubeMusicButtonsPatch.kt
M     main       +26/-48  patches/src/main/kotlin/app/morphe/patches/youtube/layout/notifications/Fingerprints.kt
M     main       +54/-35  patches/src/main/kotlin/app/morphe/patches/youtube/layout/notifications/UngroupNotificationsPatch.kt
M     main        +26/-0  patches/src/main/kotlin/app/morphe/patches/youtube/layout/shortcut/ShortcutPatch.kt
A     main        +52/-0  patches/src/main/kotlin/app/morphe/patches/youtube/layout/statusbar/HideStatusBarPatch.kt
M     main       +51/-27  patches/src/main/kotlin/app/morphe/patches/youtube/misc/backgroundplayback/BackgroundPlaybackPatch.kt
M     main       +95/-48  patches/src/main/kotlin/app/morphe/patches/youtube/misc/backgroundplayback/Fingerprints.kt
A     main        +91/-0  patches/src/main/kotlin/app/morphe/patches/youtube/misc/medianotification/Fingerprints.kt
A     main       +134/-0  patches/src/main/kotlin/app/morphe/patches/youtube/misc/medianotification/MediaNotificationControlsPatch.kt
A     main       +128/-0  patches/src/main/kotlin/app/morphe/patches/youtube/misc/privacy/ghostplay/Fingerprints.kt
A     main       +303/-0  patches/src/main/kotlin/app/morphe/patches/youtube/misc/privacy/ghostplay/GhostPlayPatch.kt
M     main        +69/-6  patches/src/main/kotlin/app/morphe/patches/youtube/shared/Fingerprints.kt
M     main      +340/-67  patches/src/main/kotlin/app/morphe/patches/youtube/utils/castbutton/CastButtonPatch.kt
M     main        +66/-0  patches/src/main/kotlin/app/morphe/patches/youtube/utils/castbutton/Fingerprints.kt
A     main        +25/-0  patches/src/main/kotlin/app/morphe/patches/youtube/utils/loadvideo/Fingerprints.kt
A     main       +132/-0  patches/src/main/kotlin/app/morphe/patches/youtube/utils/loadvideo/LoadVideoHookPatch.kt
M     main        +14/-1  patches/src/main/kotlin/app/morphe/patches/youtube/utils/pip/Fingerprints.kt
M     main         +6/-4  patches/src/main/kotlin/app/morphe/patches/youtube/utils/pip/PiPStateHookPatch.kt
M     main         +3/-2  patches/src/main/kotlin/app/morphe/patches/youtube/utils/playertype/LegacyPlayerStatePatch.kt
A     main       +117/-0  patches/src/main/kotlin/app/morphe/patches/youtube/utils/returnyoutubedislike/DislikePill.kt
M     main      +175/-62  patches/src/main/kotlin/app/morphe/patches/youtube/utils/returnyoutubedislike/ReturnYouTubeDislikePatch.kt
A     main        +64/-0  patches/src/main/kotlin/app/morphe/patches/youtube/video/audiofocus/Fingerprints.kt
M     main        +11/-3  patches/src/main/kotlin/app/morphe/patches/youtube/video/buffer/Fingerprints.kt
A     main        +66/-0  patches/src/main/kotlin/app/morphe/patches/youtube/video/delay/Fingerprints.kt
M     main        +46/-6  patches/src/main/kotlin/app/morphe/patches/youtube/video/information/Fingerprints.kt
M     main       +234/-9  patches/src/main/kotlin/app/morphe/patches/youtube/video/information/VideoInformationPatch.kt
M     main        +10/-6  patches/src/main/kotlin/app/morphe/patches/youtube/video/videoid/Fingerprints.kt
A     main        +75/-0  patches/src/main/resources/ghostplay/drawable/morphe_ghost_play_button_off.xml
A     main        +71/-0  patches/src/main/resources/ghostplay/drawable/morphe_ghost_play_button_off_bold.xml
A     main        +77/-0  patches/src/main/resources/ghostplay/drawable/morphe_ghost_play_button_on.xml
A     main        +77/-0  patches/src/main/resources/ghostplay/drawable/morphe_ghost_play_button_on_bold.xml
A     main        +15/-0  patches/src/main/resources/ghostplay/drawable/morphe_ghost_play_channels.xml
A     main        +18/-0  patches/src/main/resources/ghostplay/drawable/morphe_ghost_play_flyout.xml
A     main        +15/-0  patches/src/main/resources/ghostplay/drawable/morphe_ghost_play_power.xml
A     main        +15/-0  patches/src/main/resources/ghostplay/drawable/morphe_ghost_play_timer.xml
A     main        +70/-0  patches/src/main/resources/youtube/savetowatchlaterbutton/default/drawable/morphe_add_to_queue_button_fluent.xml
A     main       +103/-0  patches/src/main/resources/youtube/savetowatchlaterbutton/default/drawable/morphe_add_to_queue_button_ionicons.xml
A     main        +70/-0  patches/src/main/resources/youtube/savetowatchlaterbutton/default/drawable/morphe_add_to_queue_button_phosphor.xml
A     main        +74/-0  patches/src/main/resources/youtube/savetowatchlaterbutton/default/drawable/morphe_add_to_queue_button_phosphor_duotone.xml
A     main        +70/-0  patches/src/main/resources/youtube/savetowatchlaterbutton/default/drawable/morphe_add_to_queue_button_phosphor_fill.xml
A     main        +70/-0  patches/src/main/resources/youtube/savetowatchlaterbutton/default/drawable/morphe_add_to_queue_button_phosphor_light.xml
A     main        +62/-0  patches/src/main/resources/youtube/savetowatchlaterbutton/default/drawable/morphe_add_to_queue_button_sharp.xml
A     main        +70/-0  patches/src/main/resources/youtube/savetowatchlaterbutton/default/drawable/morphe_save_to_watch_later_button_fluent.xml
A     main        +80/-0  patches/src/main/resources/youtube/savetowatchlaterbutton/default/drawable/morphe_save_to_watch_later_button_ionicons.xml
A     main        +70/-0  patches/src/main/resources/youtube/savetowatchlaterbutton/default/drawable/morphe_save_to_watch_later_button_phosphor.xml
A     main        +74/-0  patches/src/main/resources/youtube/savetowatchlaterbutton/default/drawable/morphe_save_to_watch_later_button_phosphor_duotone.xml
A     main        +70/-0  patches/src/main/resources/youtube/savetowatchlaterbutton/default/drawable/morphe_save_to_watch_later_button_phosphor_fill.xml
A     main        +70/-0  patches/src/main/resources/youtube/savetowatchlaterbutton/default/drawable/morphe_save_to_watch_later_button_phosphor_light.xml
A     main        +62/-0  patches/src/main/resources/youtube/savetowatchlaterbutton/default/drawable/morphe_save_to_watch_later_button_sharp.xml
A     test       +122/-0  tests/youtube-chrome/CheckChromeBindings.java
```

</details>

<details><summary>Music chrome, navigation, account and filters — 58 files</summary>

```text
M     main         +9/-9  extensions/shared/src/main/java/app/morphe/extension/music/patches/actionbar/ActionBarPatch.java
M     main         +5/-0  extensions/shared/src/main/java/app/morphe/extension/music/patches/ads/MusicAdsPatch.java
A     main       +117/-0  extensions/shared/src/main/java/app/morphe/extension/music/patches/ads/PremiumMenuPromotionPatch.java
M     main         +8/-2  extensions/shared/src/main/java/app/morphe/extension/music/patches/components/ActionButtonsFilter.java
M     main       +54/-29  extensions/shared/src/main/java/app/morphe/extension/music/patches/components/LayoutComponentsFilter.java
A     main        +27/-0  extensions/shared/src/main/java/app/morphe/extension/music/patches/components/SpeedDialShelfFilter.java
M     main       +57/-79  extensions/shared/src/main/java/app/morphe/extension/music/patches/flyout/FlyoutPatch.java
M     main         +3/-1  extensions/shared/src/main/java/app/morphe/extension/music/patches/general/CairoSplashAnimationPatch.java
A     main        +34/-0  extensions/shared/src/main/java/app/morphe/extension/music/patches/general/ForcePortraitOrientationPatch.java
M     main        +6/-11  extensions/shared/src/main/java/app/morphe/extension/music/patches/general/GeneralPatch.java
A     main       +105/-0  extensions/shared/src/main/java/app/morphe/extension/music/patches/general/OverlayFilterPatch.java
M     main         +4/-6  extensions/shared/src/main/java/app/morphe/extension/music/patches/misc/AlbumMusicVideoPatch.java
A     main        +99/-0  extensions/shared/src/main/java/app/morphe/extension/music/patches/misc/AlbumSongMatcher.java
A     main        +46/-0  extensions/shared/src/main/java/app/morphe/extension/music/patches/misc/MediaNotificationControlsPatch.java
M     main        +76/-5  extensions/shared/src/main/java/app/morphe/extension/music/patches/misc/requests/MusicBrowseRequest.java
M     main      +17/-245  extensions/shared/src/main/java/app/morphe/extension/music/patches/misc/requests/PlaylistRequest.kt
M     main     +110/-104  extensions/shared/src/main/java/app/morphe/extension/music/patches/navigation/NavigationPatch.java
A     main       +208/-0  extensions/shared/src/main/java/app/morphe/extension/music/patches/navigation/SamplesTab.java
A     main       +168/-0  extensions/shared/src/main/java/app/morphe/extension/music/patches/navigation/SettingsTab.java
A     main        +85/-0  extensions/shared/src/main/java/app/morphe/extension/music/patches/navigation/ToolbarSamplesButton.java
M     main         +2/-2  extensions/shared/src/main/java/app/morphe/extension/music/utils/VideoUtils.java
A     test       +134/-0  extensions/shared/src/test/java/app/morphe/extension/music/patches/MusicNavigationFlyoutVisibilityTest.java
A     test       +183/-0  extensions/shared/src/test/java/app/morphe/extension/music/patches/ads/PremiumMenuPromotionPatchTest.java
A     test        +86/-0  extensions/shared/src/test/java/app/morphe/extension/music/patches/components/LayoutSearchSuggestionsTest.java
A     test       +172/-0  extensions/shared/src/test/java/app/morphe/extension/music/patches/general/OverlayFilterPatchTest.java
A     test        +88/-0  extensions/shared/src/test/java/app/morphe/extension/music/patches/misc/AlbumSongMatcherTest.java
A     test        +96/-0  extensions/shared/src/test/java/app/morphe/extension/music/patches/navigation/NavigationIconTypeTest.java
A     test       +351/-0  extensions/shared/src/test/java/app/morphe/extension/music/patches/navigation/SamplesTabTest.java
A     test       +240/-0  extensions/shared/src/test/java/app/morphe/extension/music/patches/navigation/SettingsTabTest.java
A     test       +117/-0  extensions/shared/src/test/java/app/morphe/extension/music/patches/navigation/ToolbarSamplesButtonTest.java
A     test        +50/-0  extensions/shared/src/test/java/app/morphe/extension/music/patches/utils/MusicThemePreviewColorTest.java
M     main        +6/-10  patches/src/main/kotlin/app/morphe/patches/music/account/components/AccountComponentsPatch.kt
M     main        +13/-6  patches/src/main/kotlin/app/morphe/patches/music/actionbar/components/ActionBarComponentsPatch.kt
M     main         +7/-0  patches/src/main/kotlin/app/morphe/patches/music/actionbar/components/Fingerprints.kt
M     main        +65/-9  patches/src/main/kotlin/app/morphe/patches/music/ads/general/AdsPatch.kt
M     main        +32/-3  patches/src/main/kotlin/app/morphe/patches/music/flyoutmenu/components/Fingerprints.kt
M     main      +100/-30  patches/src/main/kotlin/app/morphe/patches/music/flyoutmenu/components/FlyoutMenuComponentsPatch.kt
M     main        +16/-0  patches/src/main/kotlin/app/morphe/patches/music/general/components/Fingerprints.kt
M     main      +59/-210  patches/src/main/kotlin/app/morphe/patches/music/general/components/LayoutComponentsPatch.kt
M     main         +5/-1  patches/src/main/kotlin/app/morphe/patches/music/general/components/SearchSuggestionsFingerprints.kt
A     main       +189/-0  patches/src/main/kotlin/app/morphe/patches/music/general/components/SearchSuggestionsInstaller.kt
A     main        +49/-0  patches/src/main/kotlin/app/morphe/patches/music/general/orientation/ForcePortraitOrientationPatch.kt
M     main         +7/-0  patches/src/main/kotlin/app/morphe/patches/music/general/redirection/Fingerprints.kt
M     main         +2/-5  patches/src/main/kotlin/app/morphe/patches/music/general/splash/CairoSplashAnimationPatch.kt
M     main        +65/-9  patches/src/main/kotlin/app/morphe/patches/music/layout/overlayfilter/Fingerprints.kt
M     main      +121/-39  patches/src/main/kotlin/app/morphe/patches/music/layout/overlayfilter/OverlayFilterPatch.kt
M     main        +49/-8  patches/src/main/kotlin/app/morphe/patches/music/layout/playeroverlay/PlayerOverlayFilterPatch.kt
A     main        +71/-0  patches/src/main/kotlin/app/morphe/patches/music/misc/medianotification/MediaNotificationControlsPatch.kt
M     main      +15/-124  patches/src/main/kotlin/app/morphe/patches/music/navigation/components/Fingerprints.kt
M     main      +57/-224  patches/src/main/kotlin/app/morphe/patches/music/navigation/components/NavigationBarComponentsPatch.kt
A     main       +128/-0  patches/src/main/kotlin/app/morphe/patches/music/navigation/components/NavigationIconTypeInstaller.kt
A     main        +70/-0  patches/src/main/kotlin/app/morphe/patches/music/navigation/components/SamplesTabInstaller.kt
A     main       +133/-0  patches/src/main/kotlin/app/morphe/patches/music/navigation/components/SearchTabInstaller.kt
A     main       +101/-0  patches/src/main/kotlin/app/morphe/patches/music/navigation/components/ToolbarSamplesButtonInstaller.kt
M     main        +50/-1  patches/src/main/kotlin/app/morphe/patches/music/player/components/Fingerprints.kt
M     main       +71/-71  patches/src/main/kotlin/app/morphe/patches/music/player/components/PlayerComponentsPatch.kt
A     test        +66/-0  tests/music-overlay-filter/CheckDialogLifecycle.java
A     test        +64/-0  tests/music-premium-footer/run.py
```

</details>

<details><summary>Music playback variants, A/V switch, DRC and queues — 51 files</summary>

```text
A     main        +48/-0  extensions/shared/src/main/java/app/morphe/extension/music/patches/DisableAudioDuckingPatch.java
A     main       +144/-0  extensions/shared/src/main/java/app/morphe/extension/music/patches/MusicDrcSelection.java
A     main       +232/-0  extensions/shared/src/main/java/app/morphe/extension/music/patches/PlaylistTrackTapPatch.java
A     main       +248/-0  extensions/shared/src/main/java/app/morphe/extension/music/patches/album/PlayAlbumSongsPatch.java
A     main       +371/-0  extensions/shared/src/main/java/app/morphe/extension/music/patches/album/PlaylistRequest.java
A     main       +146/-0  extensions/shared/src/main/java/app/morphe/extension/music/patches/loop/RepeatControls.java
A     main        +71/-0  extensions/shared/src/main/java/app/morphe/extension/music/patches/loop/RepeatRange.java
A     main       +208/-0  extensions/shared/src/main/java/app/morphe/extension/music/patches/loop/RepeatSection.java
A     main       +245/-0  extensions/shared/src/main/java/app/morphe/extension/music/patches/manualqueue/ManualQueue.java
A     main        +57/-0  extensions/shared/src/main/java/app/morphe/extension/music/patches/manualqueue/ManualQueueOrder.java
A     main       +743/-0  extensions/shared/src/main/java/app/morphe/extension/music/patches/misc/AutoSongVersionPatch.java
A     main       +575/-0  extensions/shared/src/main/java/app/morphe/extension/music/patches/misc/EnableAudioVideoSwitchPatch.java
A     main       +222/-0  extensions/shared/src/main/java/app/morphe/extension/music/patches/misc/SongVideoChooser.java
A     main       +510/-0  extensions/shared/src/main/java/app/morphe/extension/music/patches/misc/SongVideoCounterpart.java
A     main       +106/-0  extensions/shared/src/main/java/app/morphe/extension/music/patches/misc/SongVideoPairs.java
M     main      +133/-23  extensions/shared/src/main/java/app/morphe/extension/music/patches/player/PlayerPatch.java
A     main        +36/-0  extensions/shared/src/main/java/app/morphe/extension/music/patches/player/WarmStartQueueGuard.java
A     main        +79/-0  extensions/shared/src/main/java/app/morphe/extension/music/patches/utils/MusicMediaSession.java
M     main       +120/-0  extensions/shared/src/main/java/app/morphe/extension/music/patches/video/PlaybackSpeedPatch.java
A     main        +60/-0  extensions/shared/src/main/java/app/morphe/extension/music/shared/TrackMetadataCleanup.java
A     test        +78/-0  extensions/shared/src/test/java/app/morphe/extension/music/patches/MusicDrcSelectionTest.java
A     test        +88/-0  extensions/shared/src/test/java/app/morphe/extension/music/patches/loop/RepeatRangeTest.java
A     test       +266/-0  extensions/shared/src/test/java/app/morphe/extension/music/patches/manualqueue/ManualQueueTest.java
A     test       +361/-0  extensions/shared/src/test/java/app/morphe/extension/music/patches/misc/SongVideoCounterpartTest.java
A     test        +84/-0  extensions/shared/src/test/java/app/morphe/extension/music/patches/misc/SongVideoPairsTest.java
A     test        +23/-0  extensions/shared/src/test/java/app/morphe/extension/music/patches/player/WarmStartQueueGuardTest.java
A     test        +55/-0  extensions/shared/src/test/java/app/morphe/extension/music/shared/TrackMetadataCleanupTest.java
M     main         +3/-0  patches/src/main/kotlin/app/morphe/patches/music/general/audiotracks/AudioTracksPatch.kt
A     main        +69/-0  patches/src/main/kotlin/app/morphe/patches/music/interaction/audioducking/DisableAudioDuckingPatch.kt
A     main        +42/-0  patches/src/main/kotlin/app/morphe/patches/music/interaction/audioducking/Fingerprints.kt
A     main       +192/-0  patches/src/main/kotlin/app/morphe/patches/music/interaction/loop/RepeatSectionPatch.kt
A     main       +271/-0  patches/src/main/kotlin/app/morphe/patches/music/interaction/manualqueue/ManualQueueNative.kt
A     main       +251/-0  patches/src/main/kotlin/app/morphe/patches/music/interaction/manualqueue/ManualQueuePatch.kt
A     main       +142/-0  patches/src/main/kotlin/app/morphe/patches/music/interaction/playlisttracktap/Fingerprints.kt
A     main       +242/-0  patches/src/main/kotlin/app/morphe/patches/music/interaction/playlisttracktap/PlaylistTrackTapPatch.kt
A     main        +25/-0  patches/src/main/kotlin/app/morphe/patches/music/misc/album/PlayAlbumSongsFingerprints.kt
A     main        +72/-0  patches/src/main/kotlin/app/morphe/patches/music/misc/album/PlayAlbumSongsPatch.kt
A     main        +71/-0  patches/src/main/kotlin/app/morphe/patches/music/misc/audio/EnableExclusiveAudioPlayback.kt
A     main       +109/-0  patches/src/main/kotlin/app/morphe/patches/music/misc/audio/Fingerprints.kt
A     main       +106/-0  patches/src/main/kotlin/app/morphe/patches/music/misc/audiovideoswitch/EnableAudioVideoSwitchPatch.kt
A     main        +43/-0  patches/src/main/kotlin/app/morphe/patches/music/misc/audiovideoswitch/Fingerprints.kt
A     main        +87/-0  patches/src/main/kotlin/app/morphe/patches/music/misc/audiovideoswitch/QueueSwitchAbi.kt
A     main       +176/-0  patches/src/main/kotlin/app/morphe/patches/music/misc/audiovideoswitch/QueueSwitchInstaller.kt
A     main       +292/-0  patches/src/main/kotlin/app/morphe/patches/music/player/components/WarmStartQueueGuardInstaller.kt
A     main        +46/-0  patches/src/main/kotlin/app/morphe/patches/music/utils/mediasession/MusicMediaSessionPatch.kt
M     main         +4/-5  patches/src/main/kotlin/app/morphe/patches/music/video/information/Fingerprints.kt
A     main       +189/-0  patches/src/main/kotlin/app/morphe/patches/music/video/playback/PlaybackSpeedPatch.kt
M     main        +26/-2  patches/src/main/kotlin/app/morphe/patches/music/video/playback/VideoPlaybackPatch.kt
M     main         +7/-0  patches/src/main/kotlin/app/morphe/patches/shared/drc/DrcAudioPatch.kt
A     main       +337/-0  patches/src/main/kotlin/app/morphe/patches/shared/drc/MusicDrcSelection.kt
A     test       +116/-0  tests/music-drc/native-9.40.51.js
```

</details>

<details><summary>YouTube feed, search, navigation and cards — 106 files</summary>

```text
D     main       +0/-208  extensions/shared/src/main/java/app/morphe/extension/youtube/patches/FeedCardLayoutPatch.java
M     main      +229/-52  extensions/shared/src/main/java/app/morphe/extension/youtube/patches/FeedVideoActionsPatch.java
M     main       +21/-30  extensions/shared/src/main/java/app/morphe/extension/youtube/patches/PlaylistPatch.java
M     main         +8/-3  extensions/shared/src/main/java/app/morphe/extension/youtube/patches/WideSearchBarPatch.java
M     main       +42/-43  extensions/shared/src/main/java/app/morphe/extension/youtube/patches/components/CommentsSearchFilter.java
M     main      +118/-48  extensions/shared/src/main/java/app/morphe/extension/youtube/patches/components/FeedComponentsFilter.java
M     main         +4/-4  extensions/shared/src/main/java/app/morphe/extension/youtube/patches/components/FeedVideoViewsFilter.java
M     main         +4/-3  extensions/shared/src/main/java/app/morphe/extension/youtube/patches/components/KeywordContentFilter.java
A     main      +1740/-0  extensions/shared/src/main/java/app/morphe/extension/youtube/patches/feed/FeedCardColorSampler.java
A     main       +104/-0  extensions/shared/src/main/java/app/morphe/extension/youtube/patches/feed/FeedCardFill.java
A     main      +3227/-0  extensions/shared/src/main/java/app/morphe/extension/youtube/patches/feed/FeedCardLayoutPatch.java
A     main        +82/-0  extensions/shared/src/main/java/app/morphe/extension/youtube/patches/feed/FeedCardMetrics.java
A     main       +402/-0  extensions/shared/src/main/java/app/morphe/extension/youtube/patches/feed/FeedCardSpacing.java
A     main       +548/-0  extensions/shared/src/main/java/app/morphe/extension/youtube/patches/feed/FeedEngagementCountsPatch.java
M     main       +10/-32  extensions/shared/src/main/java/app/morphe/extension/youtube/patches/feed/FeedPatch.java
A     main       +305/-0  extensions/shared/src/main/java/app/morphe/extension/youtube/patches/feed/FeedSubtitle.java
A     main      +1187/-0  extensions/shared/src/main/java/app/morphe/extension/youtube/patches/feed/FeedViewCountPatch.java
A     main       +536/-0  extensions/shared/src/main/java/app/morphe/extension/youtube/patches/feed/HomeFeedChannelNamesPatch.java
M     main         +0/-2  extensions/shared/src/main/java/app/morphe/extension/youtube/patches/general/ChangeStartPagePatch.java
A     main       +106/-0  extensions/shared/src/main/java/app/morphe/extension/youtube/patches/general/HomeToolbarNotifications.java
A     main        +34/-0  extensions/shared/src/main/java/app/morphe/extension/youtube/patches/general/NavigationBarRoom.java
M     main     +451/-236  extensions/shared/src/main/java/app/morphe/extension/youtube/patches/general/NavigationButtonsPatch.java
A     main        +96/-0  extensions/shared/src/main/java/app/morphe/extension/youtube/patches/general/ToolbarButton.java
A     main       +131/-0  extensions/shared/src/main/java/app/morphe/extension/youtube/patches/general/ToolbarButtonOrder.java
A     main       +284/-0  extensions/shared/src/main/java/app/morphe/extension/youtube/patches/general/ToolbarButtonOrderPatch.java
A     main        +19/-0  extensions/shared/src/main/java/app/morphe/extension/youtube/patches/queue/CastPlayQueuePatch.java
M     main        +55/-5  extensions/shared/src/main/java/app/morphe/extension/youtube/patches/queue/QueuePatch.java
A     main        +20/-0  extensions/shared/src/main/java/app/morphe/extension/youtube/patches/queue/QueuePrecedence.java
A     main       +271/-0  extensions/shared/src/main/java/app/morphe/extension/youtube/patches/queue/ThumbnailQueueButton.java
A     main       +418/-0  extensions/shared/src/main/java/app/morphe/extension/youtube/patches/queue/ThumbnailQueuePatch.java
R078  main      +159/-22  extensions/shared/src/main/java/app/morphe/extension/youtube/patches/utils/FeedVideoCards.java -> extensions/shared/src/main/java/app/morphe/extension/youtube/patches/utils/FeedVideoCardsPatch.java
M     main      +129/-82  extensions/shared/src/main/java/app/morphe/extension/youtube/patches/utils/PlaylistPatch.java
A     main        +69/-0  extensions/shared/src/main/java/app/morphe/extension/youtube/patches/utils/QueueRowFill.java
A     main        +90/-0  extensions/shared/src/main/java/app/morphe/extension/youtube/patches/utils/QueueThumbnails.java
A     main       +365/-0  extensions/shared/src/main/java/app/morphe/extension/youtube/patches/utils/WatchCountText.java
M     main       +37/-20  extensions/shared/src/main/java/app/morphe/extension/youtube/settings/preference/NavigationBarOrderPreference.java
A     main       +291/-0  extensions/shared/src/main/java/app/morphe/extension/youtube/settings/preference/ToolbarButtonOrderPreference.java
M     main       +53/-30  extensions/shared/src/main/java/app/morphe/extension/youtube/shared/NavigationBar.java
M     main       +64/-20  extensions/shared/src/main/proto/app/morphe/extension/youtube/innertube/feed_card_layout.proto
M     test       +14/-12  extensions/shared/src/test/java/app/morphe/extension/youtube/patches/PlaylistPatchTest.java
A     test       +172/-0  extensions/shared/src/test/java/app/morphe/extension/youtube/patches/WatchLaterBadgePlacementTest.java
A     test       +105/-0  extensions/shared/src/test/java/app/morphe/extension/youtube/patches/components/CommentsCarouselFilterTest.java
A     test       +169/-0  extensions/shared/src/test/java/app/morphe/extension/youtube/patches/components/CommentsSearchFilterTest.java
A     test       +151/-0  extensions/shared/src/test/java/app/morphe/extension/youtube/patches/components/CommunityPostsFilterTest.java
A     test       +196/-0  extensions/shared/src/test/java/app/morphe/extension/youtube/patches/components/PageHeaderButtonsFilterTest.java
A     test       +109/-0  extensions/shared/src/test/java/app/morphe/extension/youtube/patches/feed/FeedCardFillTest.java
A     test       +369/-0  extensions/shared/src/test/java/app/morphe/extension/youtube/patches/feed/FeedCardLayoutTest.java
A     test        +97/-0  extensions/shared/src/test/java/app/morphe/extension/youtube/patches/feed/FeedCardMetricsTest.java
A     test       +222/-0  extensions/shared/src/test/java/app/morphe/extension/youtube/patches/feed/FeedSubtitleTest.java
A     test       +423/-0  extensions/shared/src/test/java/app/morphe/extension/youtube/patches/feed/HomeFeedChannelNamesTest.java
A     test       +177/-0  extensions/shared/src/test/java/app/morphe/extension/youtube/patches/general/ChangeStartPageTest.java
A     test       +114/-0  extensions/shared/src/test/java/app/morphe/extension/youtube/patches/general/HomeToolbarNotificationsTest.java
A     test        +49/-0  extensions/shared/src/test/java/app/morphe/extension/youtube/patches/general/NavigationBarRoomTest.java
A     test       +180/-0  extensions/shared/src/test/java/app/morphe/extension/youtube/patches/general/NavigationButtonsOrderTest.java
A     test       +328/-0  extensions/shared/src/test/java/app/morphe/extension/youtube/patches/general/ToolbarButtonOrderPatchTest.java
A     test       +181/-0  extensions/shared/src/test/java/app/morphe/extension/youtube/patches/general/ToolbarButtonOrderTest.java
A     test        +72/-0  extensions/shared/src/test/java/app/morphe/extension/youtube/patches/queue/QueuePrecedenceTest.java
A     test       +187/-0  extensions/shared/src/test/java/app/morphe/extension/youtube/patches/queue/ThumbnailQueueAccessibilityTest.java
A     test       +211/-0  extensions/shared/src/test/java/app/morphe/extension/youtube/patches/queue/ThumbnailQueuePatchTest.java
A     test        +87/-0  extensions/shared/src/test/java/app/morphe/extension/youtube/patches/utils/QueueRowFillTest.java
A     test        +95/-0  extensions/shared/src/test/java/app/morphe/extension/youtube/settings/PlaylistSettingsMigrationTest.java
A     test       +159/-0  extensions/shared/src/test/java/app/morphe/extension/youtube/settings/preference/NavigationBarOrderPreferenceTest.java
A     test       +149/-0  extensions/shared/src/test/java/app/morphe/extension/youtube/settings/preference/ToolbarButtonOrderPreferenceTest.java
A     test        +78/-0  extensions/shared/src/test/java/app/morphe/extension/youtube/shared/NavigationIconMapTest.java
A     test        +34/-0  extensions/shared/src/test/java/app/morphe/extension/youtube/shared/NavigationSelectionWaitTest.java
A     main       +501/-0  patches/src/main/kotlin/app/morphe/patches/youtube/feed/cardlayout/FeedCardLayoutPatch.kt
A     main       +190/-0  patches/src/main/kotlin/app/morphe/patches/youtube/feed/cardlayout/Fingerprints.kt
A     main        +67/-0  patches/src/main/kotlin/app/morphe/patches/youtube/feed/channelnames/HomeFeedChannelNamesPatch.kt
M     main       +30/-11  patches/src/main/kotlin/app/morphe/patches/youtube/feed/components/FeedComponentsPatch.kt
M     main        +26/-4  patches/src/main/kotlin/app/morphe/patches/youtube/feed/components/Fingerprints.kt
M     main       +12/-16  patches/src/main/kotlin/app/morphe/patches/youtube/feed/flyoutmenu/FeedFlyoutMenuPatch.kt
M     main        +7/-20  patches/src/main/kotlin/app/morphe/patches/youtube/feed/flyoutmenu/Fingerprints.kt
A     main        +91/-0  patches/src/main/kotlin/app/morphe/patches/youtube/feed/viewcount/FeedViewCountPatch.kt
A     main        +36/-0  patches/src/main/kotlin/app/morphe/patches/youtube/feed/viewcount/Fingerprints.kt
M     main        +14/-1  patches/src/main/kotlin/app/morphe/patches/youtube/general/navigation/Fingerprints.kt
M     main     +261/-181  patches/src/main/kotlin/app/morphe/patches/youtube/general/navigation/NavigationBarComponentsPatch.kt
A     main       +128/-0  patches/src/main/kotlin/app/morphe/patches/youtube/general/navigation/NavigationFeatureFlagOverride.kt
M     main         +1/-0  patches/src/main/kotlin/app/morphe/patches/youtube/general/navigation/StatusBarLayoutFingerprints.kt
M     main         +1/-0  patches/src/main/kotlin/app/morphe/patches/youtube/general/navigation/TranslucentNavigationBarFeatureFlagsFingerprint.kt
M     main        +22/-0  patches/src/main/kotlin/app/morphe/patches/youtube/general/toolbar/Fingerprints.kt
A     main       +260/-0  patches/src/main/kotlin/app/morphe/patches/youtube/general/toolbar/HomeToolbarNotificationsPatch.kt
A     main        +72/-0  patches/src/main/kotlin/app/morphe/patches/youtube/general/toolbar/SearchAskPatch.kt
M     main        +97/-7  patches/src/main/kotlin/app/morphe/patches/youtube/general/toolbar/ToolBarComponentsPatch.kt
A     main       +211/-0  patches/src/main/kotlin/app/morphe/patches/youtube/interaction/channelsearch/ChannelSearchPatch.kt
A     main       +148/-0  patches/src/main/kotlin/app/morphe/patches/youtube/interaction/channelsearch/Fingerprints.kt
M     main      +100/-27  patches/src/main/kotlin/app/morphe/patches/youtube/interaction/feedactions/FeedVideoActionsPatch.kt
M     main         +2/-0  patches/src/main/kotlin/app/morphe/patches/youtube/interaction/playlist/Fingerprints.kt
M     main        +23/-1  patches/src/main/kotlin/app/morphe/patches/youtube/interaction/playlist/PlaylistPatch.kt
A     main        +62/-0  patches/src/main/kotlin/app/morphe/patches/youtube/interaction/queue/RestoreCastPlayQueuePatch.kt
M     main         +4/-0  patches/src/main/kotlin/app/morphe/patches/youtube/interaction/queue/UnlockQueuePatch.kt
M     main        +10/-0  patches/src/main/kotlin/app/morphe/patches/youtube/interaction/savetowatchlater/SaveToWatchLaterButtonPatch.kt
M     main         +1/-0  patches/src/main/kotlin/app/morphe/patches/youtube/interaction/searchcomments/Fingerprints.kt
M     main       +11/-17  patches/src/main/kotlin/app/morphe/patches/youtube/interaction/searchcomments/SearchCommentsPatch.kt
M     main        +3/-43  patches/src/main/kotlin/app/morphe/patches/youtube/layout/playlistautoplay/DisablePlaylistAutoplayPatch.kt
A     main        +71/-0  patches/src/main/kotlin/app/morphe/patches/youtube/layout/playlistautoplay/NavigationIntentHook.kt
M     main         +1/-8  patches/src/main/kotlin/app/morphe/patches/youtube/layout/widesearchbar/Fingerprints.kt
M     main       +14/-13  patches/src/main/kotlin/app/morphe/patches/youtube/layout/widesearchbar/WideSearchBarPatch.kt
M     main         +6/-4  patches/src/main/kotlin/app/morphe/patches/youtube/utils/feedcards/FeedVideoCardsHookPatch.kt
M     main        +18/-0  patches/src/main/kotlin/app/morphe/patches/youtube/utils/navigation/BrowseIdFingerprints.kt
M     main       +178/-2  patches/src/main/kotlin/app/morphe/patches/youtube/utils/navigation/BrowseIdHookPatch.kt
M     main         +6/-2  patches/src/main/kotlin/app/morphe/patches/youtube/utils/navigation/NavigationBarHookPatch.kt
M     main        +22/-8  patches/src/main/kotlin/app/morphe/patches/youtube/utils/navigation/NavigationIconMap.kt
M     main         +2/-2  patches/src/main/kotlin/app/morphe/patches/youtube/utils/playlist/PlaylistPatch.kt
A     main        +15/-0  patches/src/main/resources/youtube/channelsearch/drawable/morphe_channel_search_button.xml
A     test       +116/-0  patches/src/test/kotlin/app/morphe/patches/youtube/general/navigation/NavigationFeatureFlagOverrideTest.kt
A     test        +78/-0  patches/src/test/kotlin/app/morphe/patches/youtube/utils/navigation/NavigationIconMapTest.kt
```

</details>

<details><summary>YouTube player, quality, miniplayer, swipe, action bar — 246 files</summary>

```text
M     main       +60/-22  extensions/shared/src/main/java/app/morphe/extension/youtube/ambientlight/AmbientLightController.java
M     main       +56/-12  extensions/shared/src/main/java/app/morphe/extension/youtube/ambientlight/AmbientLightMath.java
M     main         +4/-0  extensions/shared/src/main/java/app/morphe/extension/youtube/ambientlight/LightSurface.java
M     main         +4/-0  extensions/shared/src/main/java/app/morphe/extension/youtube/ambientlight/LightView.java
M     main        +39/-8  extensions/shared/src/main/java/app/morphe/extension/youtube/ambientlight/SeeThroughPage.java
M     main     +270/-254  extensions/shared/src/main/java/app/morphe/extension/youtube/patches/FullscreenVideoScalePatch.java
D     main       +0/-795  extensions/shared/src/main/java/app/morphe/extension/youtube/patches/RestoreOldVideoActionBarPatch.java
M     main      +223/-90  extensions/shared/src/main/java/app/morphe/extension/youtube/patches/SeekbarThumbnailPreviewPatch.java
A     main       +122/-0  extensions/shared/src/main/java/app/morphe/extension/youtube/patches/VideoDelayPatch.java
A     main        +61/-0  extensions/shared/src/main/java/app/morphe/extension/youtube/patches/VideoDelayReceiver.java
M     main      +75/-228  extensions/shared/src/main/java/app/morphe/extension/youtube/patches/components/ActionButtonsFilter.java
M     main         +3/-3  extensions/shared/src/main/java/app/morphe/extension/youtube/patches/components/PlaybackSpeedMenuFilter.java
M     main         +5/-5  extensions/shared/src/main/java/app/morphe/extension/youtube/patches/components/PlayerComponentsFilter.java
M     main      +145/-70  extensions/shared/src/main/java/app/morphe/extension/youtube/patches/components/PlayerFlyoutMenuFilter.java
D     main        +0/-31  extensions/shared/src/main/java/app/morphe/extension/youtube/patches/components/VideoQualityMenuFilter.java
M     main       +46/-32  extensions/shared/src/main/java/app/morphe/extension/youtube/patches/overlaybutton/AlwaysRepeatButton.kt
M     main         +1/-0  extensions/shared/src/main/java/app/morphe/extension/youtube/patches/overlaybutton/MuteVolumeButton.kt
A     main       +235/-0  extensions/shared/src/main/java/app/morphe/extension/youtube/patches/overlaybutton/OverlayButtonsLayout.java
A     main       +259/-0  extensions/shared/src/main/java/app/morphe/extension/youtube/patches/overlaybutton/OverlayIconDrawable.java
M     main         +1/-0  extensions/shared/src/main/java/app/morphe/extension/youtube/patches/overlaybutton/PlaybackSpeedDialogButton.kt
A     main       +105/-0  extensions/shared/src/main/java/app/morphe/extension/youtube/patches/overlaybutton/VideoQualityDialogButton.kt
A     main       +106/-0  extensions/shared/src/main/java/app/morphe/extension/youtube/patches/overlaybutton/VideoQualityLabelButton.kt
A     main        +52/-0  extensions/shared/src/main/java/app/morphe/extension/youtube/patches/playback/PauseOnAudioInterruptPatch.java
D     main       +0/-222  extensions/shared/src/main/java/app/morphe/extension/youtube/patches/player/ActionButtonsPatch.java
A     main        +60/-0  extensions/shared/src/main/java/app/morphe/extension/youtube/patches/player/BufferedSeekbarPatch.java
A     main       +167/-0  extensions/shared/src/main/java/app/morphe/extension/youtube/patches/player/CenterPlaybackButtonPatch.java
A     main        +97/-0  extensions/shared/src/main/java/app/morphe/extension/youtube/patches/player/DefaultMiniplayerDismissGesture.java
A     main        +47/-0  extensions/shared/src/main/java/app/morphe/extension/youtube/patches/player/DoubleTapSeekPatch.java
A     main        +41/-0  extensions/shared/src/main/java/app/morphe/extension/youtube/patches/player/LegacyMiniplayerOverlayButton.java
M     main     +234/-481  extensions/shared/src/main/java/app/morphe/extension/youtube/patches/player/MinimalMiniplayerPatch.java
M     main       +82/-29  extensions/shared/src/main/java/app/morphe/extension/youtube/patches/player/MiniplayerPatch.java
M     main        +18/-2  extensions/shared/src/main/java/app/morphe/extension/youtube/patches/player/PlayerCastButtonPatch.java
M     main     +190/-103  extensions/shared/src/main/java/app/morphe/extension/youtube/patches/player/PlayerPatch.java
M     main        +55/-2  extensions/shared/src/main/java/app/morphe/extension/youtube/patches/player/SeekbarColorPatch.java
A     main        +33/-0  extensions/shared/src/main/java/app/morphe/extension/youtube/patches/player/VideoActionBarLayout.java
A     main       +580/-0  extensions/shared/src/main/java/app/morphe/extension/youtube/patches/player/VideoActionBarLayoutPatch.java
D     main       +0/-250  extensions/shared/src/main/java/app/morphe/extension/youtube/patches/player/requests/ActionButtonRequest.kt
M     main      +40/-110  extensions/shared/src/main/java/app/morphe/extension/youtube/patches/swipe/SwipeControlsPatch.java
M     main         +9/-7  extensions/shared/src/main/java/app/morphe/extension/youtube/patches/utils/AlwaysRepeatPatch.java
M     main     +247/-104  extensions/shared/src/main/java/app/morphe/extension/youtube/patches/utils/PlayerControlsPatch.java
M     main         +1/-3  extensions/shared/src/main/java/app/morphe/extension/youtube/patches/utils/PlayerTypeHookPatch.java
M     main      +296/-60  extensions/shared/src/main/java/app/morphe/extension/youtube/patches/video/AdvancedVideoQualityMenuPatch.java
M     main        +15/-3  extensions/shared/src/main/java/app/morphe/extension/youtube/patches/video/PlaybackSpeedPatch.java
A     main        +73/-0  extensions/shared/src/main/java/app/morphe/extension/youtube/patches/video/PlaybackSpeedValues.java
M     main      +232/-13  extensions/shared/src/main/java/app/morphe/extension/youtube/patches/video/VideoQualityPatch.java
M     main       +46/-18  extensions/shared/src/main/java/app/morphe/extension/youtube/shared/PlayerControlButton.kt
M     main       +42/-21  extensions/shared/src/main/java/app/morphe/extension/youtube/swipecontrols/SwipeControlsConfigurationProvider.kt
M     main      +171/-29  extensions/shared/src/main/java/app/morphe/extension/youtube/swipecontrols/SwipeControlsHostActivity.kt
M     main         +8/-1  extensions/shared/src/main/java/app/morphe/extension/youtube/swipecontrols/controller/AudioVolumeController.kt
M     main       +10/-10  extensions/shared/src/main/java/app/morphe/extension/youtube/swipecontrols/controller/ScreenBrightnessController.kt
M     main       +91/-28  extensions/shared/src/main/java/app/morphe/extension/youtube/swipecontrols/controller/SwipeZonesController.kt
M     main         +2/-0  extensions/shared/src/main/java/app/morphe/extension/youtube/swipecontrols/controller/VolumeKeysController.kt
M     main        +12/-4  extensions/shared/src/main/java/app/morphe/extension/youtube/swipecontrols/controller/gesture/ClassicSwipeController.kt
M     main       +54/-72  extensions/shared/src/main/java/app/morphe/extension/youtube/swipecontrols/controller/gesture/core/BaseGestureController.kt
M     main         +3/-0  extensions/shared/src/main/java/app/morphe/extension/youtube/swipecontrols/controller/gesture/core/GestureController.kt
M     main         +6/-2  extensions/shared/src/main/java/app/morphe/extension/youtube/swipecontrols/controller/gesture/core/SwipeDetector.kt
M     main       +29/-26  extensions/shared/src/main/java/app/morphe/extension/youtube/swipecontrols/controller/gesture/core/VolumeAndBrightnessScroller.kt
M     main         +1/-1  extensions/shared/src/main/java/app/morphe/extension/youtube/swipecontrols/misc/ScrollDistanceHelper.kt
M     main     +492/-697  extensions/shared/src/main/java/app/morphe/extension/youtube/swipecontrols/views/SwipeControlsOverlayLayout.kt
A     main       +251/-0  extensions/shared/src/main/java/app/morphe/extension/youtube/utils/PlaybackSpeedControls.java
M     main        +3/-10  extensions/shared/src/main/java/app/morphe/extension/youtube/videoplayer/FullscreenVideoScaleButton.java
A     main        +67/-0  extensions/shared/src/main/java/app/morphe/extension/youtube/videoplayer/GhostPlayButton.java
M     main         +3/-2  extensions/shared/src/main/java/app/morphe/extension/youtube/videoplayer/PictureinPictureButton.java
M     main       +23/-10  extensions/shared/src/main/java/app/morphe/extension/youtube/videoplayer/SaveToWatchLaterButton.java
A     main       +326/-0  extensions/shared/src/main/java/app/morphe/extension/youtube/videoplayer/VideoDelayDialogButton.java
M     test        +67/-7  extensions/shared/src/test/java/app/morphe/extension/youtube/ambientlight/AmbientLightMathTest.java
A     test       +171/-0  extensions/shared/src/test/java/app/morphe/extension/youtube/patches/BufferedSeekbarPatchTest.java
A     test       +145/-0  extensions/shared/src/test/java/app/morphe/extension/youtube/patches/FullscreenControlAlignmentTest.java
A     test       +168/-0  extensions/shared/src/test/java/app/morphe/extension/youtube/patches/FullscreenVideoScaleTest.java
A     test        +49/-0  extensions/shared/src/test/java/app/morphe/extension/youtube/patches/MusicButtonLinkTest.java
A     test       +231/-0  extensions/shared/src/test/java/app/morphe/extension/youtube/patches/SeekbarCustomizationTest.java
A     test       +293/-0  extensions/shared/src/test/java/app/morphe/extension/youtube/patches/SeekbarThumbnailPreviewTest.java
A     test       +100/-0  extensions/shared/src/test/java/app/morphe/extension/youtube/patches/components/PlayerFlyoutMenuFilterTest.java
A     test       +135/-0  extensions/shared/src/test/java/app/morphe/extension/youtube/patches/overlaybutton/OverlayIconDrawableTest.java
A     test        +54/-0  extensions/shared/src/test/java/app/morphe/extension/youtube/patches/playback/PauseOnAudioInterruptPatchTest.java
A     test       +373/-0  extensions/shared/src/test/java/app/morphe/extension/youtube/patches/player/CenterPlaybackButtonPatchTest.java
A     test        +80/-0  extensions/shared/src/test/java/app/morphe/extension/youtube/patches/player/MinimalMiniplayerMotionTest.java
A     test        +45/-0  extensions/shared/src/test/java/app/morphe/extension/youtube/patches/player/MinimalMiniplayerTickerTest.java
A     test       +225/-0  extensions/shared/src/test/java/app/morphe/extension/youtube/patches/player/PlaybackInteractionTest.java
A     test       +276/-0  extensions/shared/src/test/java/app/morphe/extension/youtube/patches/player/PlayerControlBackgroundOpacityTest.java
A     test       +123/-0  extensions/shared/src/test/java/app/morphe/extension/youtube/patches/player/TimestampClickListenerTest.java
A     test       +398/-0  extensions/shared/src/test/java/app/morphe/extension/youtube/patches/player/VideoActionBarLayoutPatchTest.java
A     test        +57/-0  extensions/shared/src/test/java/app/morphe/extension/youtube/patches/player/VideoActionBarLayoutTest.java
A     test       +298/-0  extensions/shared/src/test/java/app/morphe/extension/youtube/patches/video/AdvancedVideoQualityMenuPatchTest.java
A     test        +29/-0  extensions/shared/src/test/java/app/morphe/extension/youtube/patches/video/PlaybackSpeedValuesTest.java
A     test       +119/-0  extensions/shared/src/test/java/app/morphe/extension/youtube/settings/PlayerControlOpacityMigrationTest.java
A     test       +311/-0  extensions/shared/src/test/java/app/morphe/extension/youtube/swipecontrols/views/SwipeControlsOverlayLayoutTest.java
M     main         +5/-0  patches/src/main/kotlin/app/morphe/patches/youtube/interaction/pictureinpicture/PictureinPictureButtonPatch.kt
M     main      +120/-42  patches/src/main/kotlin/app/morphe/patches/youtube/layout/doubletaplength/DoubleTapLengthPatch.kt
M     main     +109/-152  patches/src/main/kotlin/app/morphe/patches/youtube/player/action/ActionButtonsPatch.kt
D     main        +0/-87  patches/src/main/kotlin/app/morphe/patches/youtube/player/action/VideoActionBarFingerprints.kt
M     main        +12/-9  patches/src/main/kotlin/app/morphe/patches/youtube/player/ambientmode/AmbientModeSwitchPatch.kt
M     main         +1/-2  patches/src/main/kotlin/app/morphe/patches/youtube/player/ambientmode/Fingerprints.kt
A     main       +131/-0  patches/src/main/kotlin/app/morphe/patches/youtube/player/buttons/CenterPlaybackButtonHooks.kt
M     main       +16/-13  patches/src/main/kotlin/app/morphe/patches/youtube/player/buttons/Fingerprints.kt
M     main      +103/-53  patches/src/main/kotlin/app/morphe/patches/youtube/player/buttons/PlayerButtonsPatch.kt
M     main        +27/-0  patches/src/main/kotlin/app/morphe/patches/youtube/player/comments/CommentsComponentPatch.kt
A     main        +36/-0  patches/src/main/kotlin/app/morphe/patches/youtube/player/comments/MoreCommentsIconFingerprint.kt
M     main        +13/-0  patches/src/main/kotlin/app/morphe/patches/youtube/player/components/DoubleTapChapterSkipFeatureFlagFingerprint.kt
M     main       +26/-33  patches/src/main/kotlin/app/morphe/patches/youtube/player/components/Fingerprints.kt
M     main       +51/-59  patches/src/main/kotlin/app/morphe/patches/youtube/player/components/PlayerComponentsPatch.kt
M     main        +14/-4  patches/src/main/kotlin/app/morphe/patches/youtube/player/descriptions/DescriptionComponentsPatch.kt
M     main        +17/-6  patches/src/main/kotlin/app/morphe/patches/youtube/player/flyoutmenu/hide/Fingerprints.kt
M     main        +22/-0  patches/src/main/kotlin/app/morphe/patches/youtube/player/flyoutmenu/hide/PlayerFlyoutMenuPatch.kt
M     main       +42/-10  patches/src/main/kotlin/app/morphe/patches/youtube/player/fullscreen/FullscreenVideoScalePatch.kt
A     main       +119/-0  patches/src/main/kotlin/app/morphe/patches/youtube/player/icons/Fingerprints.kt
M     main        +75/-1  patches/src/main/kotlin/app/morphe/patches/youtube/player/miniplayer/general/Fingerprints.kt
M     main      +247/-56  patches/src/main/kotlin/app/morphe/patches/youtube/player/miniplayer/general/MiniplayerPatch.kt
M     main         +4/-3  patches/src/main/kotlin/app/morphe/patches/youtube/player/overlaybuttons/LegacyOverlayButtonsPatch.kt
M     main     +178/-201  patches/src/main/kotlin/app/morphe/patches/youtube/player/overlaybuttons/OverlayButtonsPatch.kt
A     main       +511/-0  patches/src/main/kotlin/app/morphe/patches/youtube/player/seekbar/BufferedSeekbarInstaller.kt
M     main       +88/-29  patches/src/main/kotlin/app/morphe/patches/youtube/player/seekbar/Fingerprints.kt
A     main       +156/-0  patches/src/main/kotlin/app/morphe/patches/youtube/player/seekbar/PreciseSeekGestureInstaller.kt
M     main     +143/-103  patches/src/main/kotlin/app/morphe/patches/youtube/player/seekbar/SeekbarComponentsPatch.kt
M     main         +2/-0  patches/src/main/kotlin/app/morphe/patches/youtube/player/seekbar/TimeBarCompleteHiddenScrubFingerprint.kt
M     main        +5/-15  patches/src/main/kotlin/app/morphe/patches/youtube/swipe/controls/Fingerprints.kt
M     main       +23/-18  patches/src/main/kotlin/app/morphe/patches/youtube/swipe/controls/SwipeControlsPatch.kt
M     main         +5/-1  patches/src/main/kotlin/app/morphe/patches/youtube/utils/playercontrols/PlayerControlsPatch.kt
M     main        +36/-5  patches/src/main/kotlin/app/morphe/patches/youtube/utils/playertype/PlayerTypeHookPatch.kt
A     main       +223/-0  patches/src/main/kotlin/app/morphe/patches/youtube/video/audiofocus/PauseOnAudioInterruptPatch.kt
M     main        +16/-9  patches/src/main/kotlin/app/morphe/patches/youtube/video/buffer/PlaybackBufferPatch.kt
A     main       +140/-0  patches/src/main/kotlin/app/morphe/patches/youtube/video/delay/VideoDelayPatch.kt
M     main       +70/-75  patches/src/main/kotlin/app/morphe/patches/youtube/video/playback/Fingerprints.kt
A     main       +298/-0  patches/src/main/kotlin/app/morphe/patches/youtube/video/playback/OfflineWatchProgressiveExo.kt
A     main       +174/-0  patches/src/main/kotlin/app/morphe/patches/youtube/video/playback/OfflineWatchSurface.kt
A     main        +84/-0  patches/src/main/kotlin/app/morphe/patches/youtube/video/playback/SoftwarePlaybackSpeed.kt
M     main      +141/-62  patches/src/main/kotlin/app/morphe/patches/youtube/video/playback/VideoPlaybackPatch.kt
A     main        +16/-0  patches/src/main/resources/youtube/centerplayback/drawable/morphe_center_replay.xml
A     main        +10/-0  patches/src/main/resources/youtube/centerplayback/drawable/morphe_center_replay_selector.xml
M     main         +6/-6  patches/src/main/resources/youtube/overlaybuttons/shared/drawable/playlist_repeat_button.xml
M     main         +4/-4  patches/src/main/resources/youtube/overlaybuttons/shared/drawable/playlist_shuffle_button.xml
A     main        +66/-0  patches/src/main/resources/youtube/overlaybuttons/shared/drawable/revanced_fullscreen_video_scale_fit_fluent.xml
A     main        +87/-0  patches/src/main/resources/youtube/overlaybuttons/shared/drawable/revanced_fullscreen_video_scale_fit_ionicons.xml
A     main        +66/-0  patches/src/main/resources/youtube/overlaybuttons/shared/drawable/revanced_fullscreen_video_scale_fit_phosphor.xml
A     main        +70/-0  patches/src/main/resources/youtube/overlaybuttons/shared/drawable/revanced_fullscreen_video_scale_fit_phosphor_duotone.xml
A     main        +66/-0  patches/src/main/resources/youtube/overlaybuttons/shared/drawable/revanced_fullscreen_video_scale_fit_phosphor_fill.xml
A     main        +66/-0  patches/src/main/resources/youtube/overlaybuttons/shared/drawable/revanced_fullscreen_video_scale_fit_phosphor_light.xml
A     main        +58/-0  patches/src/main/resources/youtube/overlaybuttons/shared/drawable/revanced_fullscreen_video_scale_fit_sharp.xml
A     main        +66/-0  patches/src/main/resources/youtube/overlaybuttons/shared/drawable/revanced_fullscreen_video_scale_stretch_fluent.xml
A     main        +81/-0  patches/src/main/resources/youtube/overlaybuttons/shared/drawable/revanced_fullscreen_video_scale_stretch_ionicons.xml
A     main        +66/-0  patches/src/main/resources/youtube/overlaybuttons/shared/drawable/revanced_fullscreen_video_scale_stretch_phosphor.xml
A     main        +70/-0  patches/src/main/resources/youtube/overlaybuttons/shared/drawable/revanced_fullscreen_video_scale_stretch_phosphor_duotone.xml
A     main        +66/-0  patches/src/main/resources/youtube/overlaybuttons/shared/drawable/revanced_fullscreen_video_scale_stretch_phosphor_fill.xml
A     main        +66/-0  patches/src/main/resources/youtube/overlaybuttons/shared/drawable/revanced_fullscreen_video_scale_stretch_phosphor_light.xml
A     main        +58/-0  patches/src/main/resources/youtube/overlaybuttons/shared/drawable/revanced_fullscreen_video_scale_stretch_sharp.xml
A     main        +66/-0  patches/src/main/resources/youtube/overlaybuttons/shared/drawable/revanced_fullscreen_video_scale_zoom_fluent.xml
A     main        +87/-0  patches/src/main/resources/youtube/overlaybuttons/shared/drawable/revanced_fullscreen_video_scale_zoom_ionicons.xml
A     main        +66/-0  patches/src/main/resources/youtube/overlaybuttons/shared/drawable/revanced_fullscreen_video_scale_zoom_phosphor.xml
A     main        +70/-0  patches/src/main/resources/youtube/overlaybuttons/shared/drawable/revanced_fullscreen_video_scale_zoom_phosphor_duotone.xml
A     main        +66/-0  patches/src/main/resources/youtube/overlaybuttons/shared/drawable/revanced_fullscreen_video_scale_zoom_phosphor_fill.xml
A     main        +66/-0  patches/src/main/resources/youtube/overlaybuttons/shared/drawable/revanced_fullscreen_video_scale_zoom_phosphor_light.xml
A     main        +58/-0  patches/src/main/resources/youtube/overlaybuttons/shared/drawable/revanced_fullscreen_video_scale_zoom_sharp.xml
M     main         +2/-2  patches/src/main/resources/youtube/overlaybuttons/shared/drawable/revanced_mute_volume_button.xml
M     main         +3/-3  patches/src/main/resources/youtube/overlaybuttons/shared/drawable/revanced_repeat_button.xml
M     main        +13/-0  patches/src/main/resources/youtube/overlaybuttons/shared/host/layout/youtube_controls_bottom_ui_container.xml
A     main        +66/-0  patches/src/main/resources/youtube/pictureinpicturebutton/drawable/morphe_pip_button_fluent.xml
A     main        +55/-0  patches/src/main/resources/youtube/pictureinpicturebutton/drawable/morphe_pip_button_ionicons.xml
A     main        +66/-0  patches/src/main/resources/youtube/pictureinpicturebutton/drawable/morphe_pip_button_phosphor.xml
A     main        +70/-0  patches/src/main/resources/youtube/pictureinpicturebutton/drawable/morphe_pip_button_phosphor_duotone.xml
A     main        +66/-0  patches/src/main/resources/youtube/pictureinpicturebutton/drawable/morphe_pip_button_phosphor_fill.xml
A     main        +66/-0  patches/src/main/resources/youtube/pictureinpicturebutton/drawable/morphe_pip_button_phosphor_light.xml
A     main        +64/-0  patches/src/main/resources/youtube/pictureinpicturebutton/drawable/morphe_pip_button_sharp.xml
A     main        +60/-0  patches/src/main/resources/youtube/reloadbutton/default/drawable/morphe_reload_video_fluent.xml
A     main        +70/-0  patches/src/main/resources/youtube/reloadbutton/default/drawable/morphe_reload_video_ionicons.xml
A     main        +87/-0  patches/src/main/resources/youtube/reloadbutton/default/drawable/morphe_reload_video_phosphor.xml
A     main        +91/-0  patches/src/main/resources/youtube/reloadbutton/default/drawable/morphe_reload_video_phosphor_duotone.xml
A     main        +87/-0  patches/src/main/resources/youtube/reloadbutton/default/drawable/morphe_reload_video_phosphor_fill.xml
A     main        +87/-0  patches/src/main/resources/youtube/reloadbutton/default/drawable/morphe_reload_video_phosphor_light.xml
A     main        +52/-0  patches/src/main/resources/youtube/reloadbutton/default/drawable/morphe_reload_video_sharp.xml
A     main        +45/-0  patches/src/main/resources/youtube/swipecontrols/drawable/revanced_ic_sc_brightness_auto_fluent.xml
A     main        +98/-0  patches/src/main/resources/youtube/swipecontrols/drawable/revanced_ic_sc_brightness_auto_ionicons.xml
A     main        +45/-0  patches/src/main/resources/youtube/swipecontrols/drawable/revanced_ic_sc_brightness_auto_phosphor.xml
A     main        +49/-0  patches/src/main/resources/youtube/swipecontrols/drawable/revanced_ic_sc_brightness_auto_phosphor_duotone.xml
A     main        +45/-0  patches/src/main/resources/youtube/swipecontrols/drawable/revanced_ic_sc_brightness_auto_phosphor_fill.xml
A     main        +45/-0  patches/src/main/resources/youtube/swipecontrols/drawable/revanced_ic_sc_brightness_auto_phosphor_light.xml
A     main        +30/-0  patches/src/main/resources/youtube/swipecontrols/drawable/revanced_ic_sc_brightness_auto_sharp.xml
A     main        +38/-0  patches/src/main/resources/youtube/swipecontrols/drawable/revanced_ic_sc_brightness_full_fluent.xml
A     main        +98/-0  patches/src/main/resources/youtube/swipecontrols/drawable/revanced_ic_sc_brightness_full_ionicons.xml
A     main        +38/-0  patches/src/main/resources/youtube/swipecontrols/drawable/revanced_ic_sc_brightness_full_phosphor.xml
A     main        +42/-0  patches/src/main/resources/youtube/swipecontrols/drawable/revanced_ic_sc_brightness_full_phosphor_duotone.xml
A     main        +38/-0  patches/src/main/resources/youtube/swipecontrols/drawable/revanced_ic_sc_brightness_full_phosphor_fill.xml
A     main        +38/-0  patches/src/main/resources/youtube/swipecontrols/drawable/revanced_ic_sc_brightness_full_phosphor_light.xml
A     main        +30/-0  patches/src/main/resources/youtube/swipecontrols/drawable/revanced_ic_sc_brightness_full_sharp.xml
A     main        +38/-0  patches/src/main/resources/youtube/swipecontrols/drawable/revanced_ic_sc_brightness_high_fluent.xml
A     main        +98/-0  patches/src/main/resources/youtube/swipecontrols/drawable/revanced_ic_sc_brightness_high_ionicons.xml
A     main        +38/-0  patches/src/main/resources/youtube/swipecontrols/drawable/revanced_ic_sc_brightness_high_phosphor.xml
A     main        +42/-0  patches/src/main/resources/youtube/swipecontrols/drawable/revanced_ic_sc_brightness_high_phosphor_duotone.xml
A     main        +38/-0  patches/src/main/resources/youtube/swipecontrols/drawable/revanced_ic_sc_brightness_high_phosphor_fill.xml
A     main        +38/-0  patches/src/main/resources/youtube/swipecontrols/drawable/revanced_ic_sc_brightness_high_phosphor_light.xml
A     main        +30/-0  patches/src/main/resources/youtube/swipecontrols/drawable/revanced_ic_sc_brightness_high_sharp.xml
A     main        +38/-0  patches/src/main/resources/youtube/swipecontrols/drawable/revanced_ic_sc_brightness_low_fluent.xml
A     main        +98/-0  patches/src/main/resources/youtube/swipecontrols/drawable/revanced_ic_sc_brightness_low_ionicons.xml
A     main        +38/-0  patches/src/main/resources/youtube/swipecontrols/drawable/revanced_ic_sc_brightness_low_phosphor.xml
A     main        +42/-0  patches/src/main/resources/youtube/swipecontrols/drawable/revanced_ic_sc_brightness_low_phosphor_duotone.xml
A     main        +38/-0  patches/src/main/resources/youtube/swipecontrols/drawable/revanced_ic_sc_brightness_low_phosphor_fill.xml
A     main        +38/-0  patches/src/main/resources/youtube/swipecontrols/drawable/revanced_ic_sc_brightness_low_phosphor_light.xml
A     main        +30/-0  patches/src/main/resources/youtube/swipecontrols/drawable/revanced_ic_sc_brightness_low_sharp.xml
A     main        +38/-0  patches/src/main/resources/youtube/swipecontrols/drawable/revanced_ic_sc_brightness_medium_fluent.xml
A     main        +98/-0  patches/src/main/resources/youtube/swipecontrols/drawable/revanced_ic_sc_brightness_medium_ionicons.xml
A     main        +38/-0  patches/src/main/resources/youtube/swipecontrols/drawable/revanced_ic_sc_brightness_medium_phosphor.xml
A     main        +42/-0  patches/src/main/resources/youtube/swipecontrols/drawable/revanced_ic_sc_brightness_medium_phosphor_duotone.xml
A     main        +38/-0  patches/src/main/resources/youtube/swipecontrols/drawable/revanced_ic_sc_brightness_medium_phosphor_fill.xml
A     main        +38/-0  patches/src/main/resources/youtube/swipecontrols/drawable/revanced_ic_sc_brightness_medium_phosphor_light.xml
A     main        +30/-0  patches/src/main/resources/youtube/swipecontrols/drawable/revanced_ic_sc_brightness_medium_sharp.xml
A     main        +38/-0  patches/src/main/resources/youtube/swipecontrols/drawable/revanced_ic_sc_speed_fluent.xml
A     main        +79/-0  patches/src/main/resources/youtube/swipecontrols/drawable/revanced_ic_sc_speed_ionicons.xml
A     main        +38/-0  patches/src/main/resources/youtube/swipecontrols/drawable/revanced_ic_sc_speed_phosphor.xml
A     main        +42/-0  patches/src/main/resources/youtube/swipecontrols/drawable/revanced_ic_sc_speed_phosphor_duotone.xml
A     main        +38/-0  patches/src/main/resources/youtube/swipecontrols/drawable/revanced_ic_sc_speed_phosphor_fill.xml
A     main        +38/-0  patches/src/main/resources/youtube/swipecontrols/drawable/revanced_ic_sc_speed_phosphor_light.xml
A     main        +30/-0  patches/src/main/resources/youtube/swipecontrols/drawable/revanced_ic_sc_speed_sharp.xml
A     main        +38/-0  patches/src/main/resources/youtube/swipecontrols/drawable/revanced_ic_sc_volume_high_fluent.xml
A     main        +59/-0  patches/src/main/resources/youtube/swipecontrols/drawable/revanced_ic_sc_volume_high_ionicons.xml
A     main        +38/-0  patches/src/main/resources/youtube/swipecontrols/drawable/revanced_ic_sc_volume_high_phosphor.xml
A     main        +42/-0  patches/src/main/resources/youtube/swipecontrols/drawable/revanced_ic_sc_volume_high_phosphor_duotone.xml
A     main        +38/-0  patches/src/main/resources/youtube/swipecontrols/drawable/revanced_ic_sc_volume_high_phosphor_fill.xml
A     main        +38/-0  patches/src/main/resources/youtube/swipecontrols/drawable/revanced_ic_sc_volume_high_phosphor_light.xml
A     main        +30/-0  patches/src/main/resources/youtube/swipecontrols/drawable/revanced_ic_sc_volume_high_sharp.xml
A     main        +38/-0  patches/src/main/resources/youtube/swipecontrols/drawable/revanced_ic_sc_volume_low_fluent.xml
A     main        +41/-0  patches/src/main/resources/youtube/swipecontrols/drawable/revanced_ic_sc_volume_low_ionicons.xml
A     main        +38/-0  patches/src/main/resources/youtube/swipecontrols/drawable/revanced_ic_sc_volume_low_phosphor.xml
A     main        +42/-0  patches/src/main/resources/youtube/swipecontrols/drawable/revanced_ic_sc_volume_low_phosphor_duotone.xml
A     main        +38/-0  patches/src/main/resources/youtube/swipecontrols/drawable/revanced_ic_sc_volume_low_phosphor_fill.xml
A     main        +38/-0  patches/src/main/resources/youtube/swipecontrols/drawable/revanced_ic_sc_volume_low_phosphor_light.xml
A     main        +30/-0  patches/src/main/resources/youtube/swipecontrols/drawable/revanced_ic_sc_volume_low_sharp.xml
A     main        +38/-0  patches/src/main/resources/youtube/swipecontrols/drawable/revanced_ic_sc_volume_mute_fluent.xml
A     main        +57/-0  patches/src/main/resources/youtube/swipecontrols/drawable/revanced_ic_sc_volume_mute_ionicons.xml
A     main        +38/-0  patches/src/main/resources/youtube/swipecontrols/drawable/revanced_ic_sc_volume_mute_phosphor.xml
A     main        +42/-0  patches/src/main/resources/youtube/swipecontrols/drawable/revanced_ic_sc_volume_mute_phosphor_duotone.xml
A     main        +38/-0  patches/src/main/resources/youtube/swipecontrols/drawable/revanced_ic_sc_volume_mute_phosphor_fill.xml
A     main        +38/-0  patches/src/main/resources/youtube/swipecontrols/drawable/revanced_ic_sc_volume_mute_phosphor_light.xml
A     main        +30/-0  patches/src/main/resources/youtube/swipecontrols/drawable/revanced_ic_sc_volume_mute_sharp.xml
A     main        +38/-0  patches/src/main/resources/youtube/swipecontrols/drawable/revanced_ic_sc_volume_normal_fluent.xml
A     main        +47/-0  patches/src/main/resources/youtube/swipecontrols/drawable/revanced_ic_sc_volume_normal_ionicons.xml
A     main        +38/-0  patches/src/main/resources/youtube/swipecontrols/drawable/revanced_ic_sc_volume_normal_phosphor.xml
A     main        +42/-0  patches/src/main/resources/youtube/swipecontrols/drawable/revanced_ic_sc_volume_normal_phosphor_duotone.xml
A     main        +38/-0  patches/src/main/resources/youtube/swipecontrols/drawable/revanced_ic_sc_volume_normal_phosphor_fill.xml
A     main        +38/-0  patches/src/main/resources/youtube/swipecontrols/drawable/revanced_ic_sc_volume_normal_phosphor_light.xml
A     main        +30/-0  patches/src/main/resources/youtube/swipecontrols/drawable/revanced_ic_sc_volume_normal_sharp.xml
A     main        +64/-0  patches/src/main/resources/youtube/videodelaybutton/drawable/morphe_video_delay_button.xml
A     main        +64/-0  patches/src/main/resources/youtube/videodelaybutton/drawable/morphe_video_delay_button_bold.xml
A     main        +15/-0  patches/src/main/resources/youtube/videodelaybutton/host/layout/youtube_controls_layout.xml
A     test        +70/-0  patches/src/test/kotlin/app/morphe/patches/youtube/player/descriptions/RollingNumberSetTextTest.kt
A     test       +122/-0  tests/always-repeat/AlwaysRepeatPatchTest.java
A     test        +99/-0  tests/always-repeat/run.py
A     test        +91/-0  tests/audio-focus/CheckDuckRouting.java
```

</details>

<details><summary>YouTube Shorts — 104 files</summary>

```text
A     main        +70/-0  extensions/shared/src/main/java/app/morphe/extension/youtube/patches/SkipLiveShortsPatch.java
M     main       +67/-86  extensions/shared/src/main/java/app/morphe/extension/youtube/patches/components/ShortsButtonFilter.java
M     main         +7/-6  extensions/shared/src/main/java/app/morphe/extension/youtube/patches/components/ShortsCustomActionsFilter.java
M     main      +198/-28  extensions/shared/src/main/java/app/morphe/extension/youtube/patches/components/ShortsShelfFilter.java
M     main        +66/-8  extensions/shared/src/main/java/app/morphe/extension/youtube/patches/shorts/CustomActionsPatch.java
A     main       +210/-0  extensions/shared/src/main/java/app/morphe/extension/youtube/patches/shorts/ShortsAmbientLight.java
A     main       +718/-0  extensions/shared/src/main/java/app/morphe/extension/youtube/patches/shorts/ShortsAmbientView.java
A     main       +246/-0  extensions/shared/src/main/java/app/morphe/extension/youtube/patches/shorts/ShortsBakedBars.java
A     main        +74/-0  extensions/shared/src/main/java/app/morphe/extension/youtube/patches/shorts/ShortsDownloadTarget.java
M     main         +8/-0  extensions/shared/src/main/java/app/morphe/extension/youtube/patches/shorts/ShortsPatch.java
A     main       +339/-0  extensions/shared/src/main/java/app/morphe/extension/youtube/patches/shorts/ShortsPresentation.java
M     main        +12/-1  extensions/shared/src/main/java/app/morphe/extension/youtube/patches/shorts/ShortsRepeatStatePatch.java
A     main        +67/-0  extensions/shared/src/main/java/app/morphe/extension/youtube/patches/shorts/ShortsScrimView.java
A     main        +91/-0  extensions/shared/src/main/java/app/morphe/extension/youtube/patches/shorts/ShortsStatusBar.java
A     main       +421/-0  extensions/shared/src/main/java/app/morphe/extension/youtube/patches/shortsicons/ShortsIconDrawable.java
A     main        +93/-0  extensions/shared/src/main/java/app/morphe/extension/youtube/patches/shortsicons/ShortsIconShadow.java
A     main       +114/-0  extensions/shared/src/main/java/app/morphe/extension/youtube/patches/shortsicons/ShortsIcons.java
A     main       +111/-0  extensions/shared/src/main/java/app/morphe/extension/youtube/settings/preference/ShortsIconStyleListPreference.java
D     main       +0/-121  extensions/shared/src/main/java/app/morphe/extension/youtube/videoplayer/ShortsDownloadButton.java
A     test       +247/-0  extensions/shared/src/test/java/app/morphe/extension/youtube/patches/components/ShortsShelfFilterTest.java
A     test       +212/-0  extensions/shared/src/test/java/app/morphe/extension/youtube/patches/shorts/ShortsAmbientLightTest.java
A     test       +232/-0  extensions/shared/src/test/java/app/morphe/extension/youtube/patches/shorts/ShortsBakedBarsTest.java
A     test        +97/-0  extensions/shared/src/test/java/app/morphe/extension/youtube/patches/shorts/ShortsDownloadTargetTest.java
A     test       +109/-0  extensions/shared/src/test/java/app/morphe/extension/youtube/patches/shorts/ShortsPresentationTest.java
A     test        +35/-0  extensions/shared/src/test/java/app/morphe/extension/youtube/patches/shorts/ShortsRepeatStatePatchTest.java
A     test       +118/-0  extensions/shared/src/test/java/app/morphe/extension/youtube/patches/shorts/ShortsScrimViewTest.java
D     main       +0/-275  patches/src/main/kotlin/app/morphe/patches/youtube/layout/actionbuttons/ShortsActionButtonsPatch.kt
M     main      +192/-14  patches/src/main/kotlin/app/morphe/patches/youtube/layout/dimming/ShortsDimmingPatch.kt
A     main       +342/-0  patches/src/main/kotlin/app/morphe/patches/youtube/layout/shortsicons/ShortsIconStylePatch.kt
A     main       +260/-0  patches/src/main/kotlin/app/morphe/patches/youtube/player/icons/ShortsClearScreenIconPatch.kt
M     main        +24/-6  patches/src/main/kotlin/app/morphe/patches/youtube/shorts/components/ShortsAutoplayFingerprints.kt
M     main      +112/-33  patches/src/main/kotlin/app/morphe/patches/youtube/shorts/components/ShortsComponentPatch.kt
A     main       +243/-0  patches/src/main/kotlin/app/morphe/patches/youtube/shorts/components/ShortsDownloadTargetHook.kt
M     main         +4/-0  patches/src/main/kotlin/app/morphe/patches/youtube/shorts/components/ShortsNavigationBarModeFingerprint.kt
A     main        +27/-0  patches/src/main/kotlin/app/morphe/patches/youtube/shorts/skiplive/Fingerprints.kt
A     main       +230/-0  patches/src/main/kotlin/app/morphe/patches/youtube/shorts/skiplive/SkipLiveShortsPatch.kt
M     main         +2/-0  patches/src/main/kotlin/app/morphe/patches/youtube/video/playback/ShortsHoldSpeedFingerprint.kt
A     main        +37/-0  patches/src/main/resources/youtube/shortsicons/drawable/morphe_shorts_comment_fluent.xml
A     main        +50/-0  patches/src/main/resources/youtube/shortsicons/drawable/morphe_shorts_comment_ionicons.xml
A     main        +37/-0  patches/src/main/resources/youtube/shortsicons/drawable/morphe_shorts_comment_phosphor.xml
A     main        +41/-0  patches/src/main/resources/youtube/shortsicons/drawable/morphe_shorts_comment_phosphor_duotone.xml
A     main        +37/-0  patches/src/main/resources/youtube/shortsicons/drawable/morphe_shorts_comment_phosphor_light.xml
A     main        +29/-0  patches/src/main/resources/youtube/shortsicons/drawable/morphe_shorts_comment_sharp.xml
A     main        +37/-0  patches/src/main/resources/youtube/shortsicons/drawable/morphe_shorts_dislike_fill_fluent.xml
A     main        +47/-0  patches/src/main/resources/youtube/shortsicons/drawable/morphe_shorts_dislike_fill_ionicons.xml
A     main        +37/-0  patches/src/main/resources/youtube/shortsicons/drawable/morphe_shorts_dislike_fill_phosphor.xml
A     main        +37/-0  patches/src/main/resources/youtube/shortsicons/drawable/morphe_shorts_dislike_fill_phosphor_duotone.xml
A     main        +37/-0  patches/src/main/resources/youtube/shortsicons/drawable/morphe_shorts_dislike_fill_phosphor_light.xml
A     main        +29/-0  patches/src/main/resources/youtube/shortsicons/drawable/morphe_shorts_dislike_fill_sharp.xml
A     main        +37/-0  patches/src/main/resources/youtube/shortsicons/drawable/morphe_shorts_dislike_fluent.xml
A     main        +68/-0  patches/src/main/resources/youtube/shortsicons/drawable/morphe_shorts_dislike_ionicons.xml
A     main        +37/-0  patches/src/main/resources/youtube/shortsicons/drawable/morphe_shorts_dislike_phosphor.xml
A     main        +41/-0  patches/src/main/resources/youtube/shortsicons/drawable/morphe_shorts_dislike_phosphor_duotone.xml
A     main        +37/-0  patches/src/main/resources/youtube/shortsicons/drawable/morphe_shorts_dislike_phosphor_light.xml
A     main        +29/-0  patches/src/main/resources/youtube/shortsicons/drawable/morphe_shorts_dislike_sharp.xml
A     main        +37/-0  patches/src/main/resources/youtube/shortsicons/drawable/morphe_shorts_heart_fill_fluent.xml
A     main        +37/-0  patches/src/main/resources/youtube/shortsicons/drawable/morphe_shorts_heart_fill_ionicons.xml
A     main        +37/-0  patches/src/main/resources/youtube/shortsicons/drawable/morphe_shorts_heart_fill_phosphor.xml
A     main        +37/-0  patches/src/main/resources/youtube/shortsicons/drawable/morphe_shorts_heart_fill_phosphor_duotone.xml
A     main        +37/-0  patches/src/main/resources/youtube/shortsicons/drawable/morphe_shorts_heart_fill_phosphor_light.xml
A     main        +29/-0  patches/src/main/resources/youtube/shortsicons/drawable/morphe_shorts_heart_fill_sharp.xml
A     main        +37/-0  patches/src/main/resources/youtube/shortsicons/drawable/morphe_shorts_heart_fluent.xml
A     main        +40/-0  patches/src/main/resources/youtube/shortsicons/drawable/morphe_shorts_heart_ionicons.xml
A     main        +37/-0  patches/src/main/resources/youtube/shortsicons/drawable/morphe_shorts_heart_phosphor.xml
A     main        +41/-0  patches/src/main/resources/youtube/shortsicons/drawable/morphe_shorts_heart_phosphor_duotone.xml
A     main        +37/-0  patches/src/main/resources/youtube/shortsicons/drawable/morphe_shorts_heart_phosphor_light.xml
A     main        +29/-0  patches/src/main/resources/youtube/shortsicons/drawable/morphe_shorts_heart_sharp.xml
A     main        +37/-0  patches/src/main/resources/youtube/shortsicons/drawable/morphe_shorts_like_fill_fluent.xml
A     main        +47/-0  patches/src/main/resources/youtube/shortsicons/drawable/morphe_shorts_like_fill_ionicons.xml
A     main        +37/-0  patches/src/main/resources/youtube/shortsicons/drawable/morphe_shorts_like_fill_phosphor.xml
A     main        +37/-0  patches/src/main/resources/youtube/shortsicons/drawable/morphe_shorts_like_fill_phosphor_duotone.xml
A     main        +37/-0  patches/src/main/resources/youtube/shortsicons/drawable/morphe_shorts_like_fill_phosphor_light.xml
A     main        +29/-0  patches/src/main/resources/youtube/shortsicons/drawable/morphe_shorts_like_fill_sharp.xml
A     main        +37/-0  patches/src/main/resources/youtube/shortsicons/drawable/morphe_shorts_like_fluent.xml
A     main        +68/-0  patches/src/main/resources/youtube/shortsicons/drawable/morphe_shorts_like_ionicons.xml
A     main        +37/-0  patches/src/main/resources/youtube/shortsicons/drawable/morphe_shorts_like_phosphor.xml
A     main        +41/-0  patches/src/main/resources/youtube/shortsicons/drawable/morphe_shorts_like_phosphor_duotone.xml
A     main        +37/-0  patches/src/main/resources/youtube/shortsicons/drawable/morphe_shorts_like_phosphor_light.xml
A     main        +29/-0  patches/src/main/resources/youtube/shortsicons/drawable/morphe_shorts_like_sharp.xml
A     main        +37/-0  patches/src/main/resources/youtube/shortsicons/drawable/morphe_shorts_remix_fluent.xml
A     main        +52/-0  patches/src/main/resources/youtube/shortsicons/drawable/morphe_shorts_remix_ionicons.xml
A     main        +37/-0  patches/src/main/resources/youtube/shortsicons/drawable/morphe_shorts_remix_phosphor.xml
A     main        +41/-0  patches/src/main/resources/youtube/shortsicons/drawable/morphe_shorts_remix_phosphor_duotone.xml
A     main        +37/-0  patches/src/main/resources/youtube/shortsicons/drawable/morphe_shorts_remix_phosphor_light.xml
A     main        +29/-0  patches/src/main/resources/youtube/shortsicons/drawable/morphe_shorts_remix_sharp.xml
A     main        +37/-0  patches/src/main/resources/youtube/shortsicons/drawable/morphe_shorts_save_fill_fluent.xml
A     main        +37/-0  patches/src/main/resources/youtube/shortsicons/drawable/morphe_shorts_save_fill_ionicons.xml
A     main        +37/-0  patches/src/main/resources/youtube/shortsicons/drawable/morphe_shorts_save_fill_phosphor.xml
A     main        +37/-0  patches/src/main/resources/youtube/shortsicons/drawable/morphe_shorts_save_fill_phosphor_duotone.xml
A     main        +37/-0  patches/src/main/resources/youtube/shortsicons/drawable/morphe_shorts_save_fill_phosphor_light.xml
A     main        +29/-0  patches/src/main/resources/youtube/shortsicons/drawable/morphe_shorts_save_fill_sharp.xml
A     main        +37/-0  patches/src/main/resources/youtube/shortsicons/drawable/morphe_shorts_save_fluent.xml
A     main        +40/-0  patches/src/main/resources/youtube/shortsicons/drawable/morphe_shorts_save_ionicons.xml
A     main        +37/-0  patches/src/main/resources/youtube/shortsicons/drawable/morphe_shorts_save_phosphor.xml
A     main        +41/-0  patches/src/main/resources/youtube/shortsicons/drawable/morphe_shorts_save_phosphor_duotone.xml
A     main        +37/-0  patches/src/main/resources/youtube/shortsicons/drawable/morphe_shorts_save_phosphor_light.xml
A     main        +29/-0  patches/src/main/resources/youtube/shortsicons/drawable/morphe_shorts_save_sharp.xml
A     main        +37/-0  patches/src/main/resources/youtube/shortsicons/drawable/morphe_shorts_share_fluent.xml
A     main        +40/-0  patches/src/main/resources/youtube/shortsicons/drawable/morphe_shorts_share_ionicons.xml
A     main        +37/-0  patches/src/main/resources/youtube/shortsicons/drawable/morphe_shorts_share_phosphor.xml
A     main        +41/-0  patches/src/main/resources/youtube/shortsicons/drawable/morphe_shorts_share_phosphor_duotone.xml
A     main        +37/-0  patches/src/main/resources/youtube/shortsicons/drawable/morphe_shorts_share_phosphor_light.xml
A     main        +33/-0  patches/src/main/resources/youtube/shortsicons/drawable/morphe_shorts_share_sharp.xml
A     test        +42/-0  patches/src/test/kotlin/app/morphe/patches/youtube/shorts/components/ShortsDownloadTargetHookTest.kt
```

</details>

<details><summary>YouTube captions, Voice-over Translation and Gemini — 6 files</summary>

```text
M     main         +2/-0  extensions/shared/src/main/java/app/morphe/extension/youtube/utils/GeminiGrounding.java
M     main         +8/-6  extensions/shared/src/main/java/app/morphe/extension/youtube/utils/GeminiManager.java
M     main         +4/-2  extensions/shared/src/main/java/app/morphe/extension/youtube/utils/GeminiMathView.java
M     main        +16/-5  extensions/shared/src/main/java/app/morphe/extension/youtube/utils/GeminiUtils.java
A     test       +175/-0  extensions/shared/src/test/java/app/morphe/extension/youtube/utils/GeminiGroundingTest.java
M     main         +5/-3  patches/src/main/kotlin/app/morphe/patches/youtube/general/autocaptions/Fingerprints.kt
```

</details>

<details><summary>Glass menus, theme, translucency and appearance — 80 files</summary>

```text
A     main        +25/-0  extensions/music-legacy-theme/build.gradle.kts
A     main         +7/-0  extensions/music-legacy-theme/src/main/AndroidManifest.xml
A     main       +602/-0  extensions/music-legacy-theme/src/main/java/app/morphe/extension/music/legacy/LegacyThemeBridge.java
A     test       +457/-0  extensions/music-legacy-theme/src/test/java/app/morphe/extension/music/legacy/LegacyThemeBridgeTest.java
A     test           bin  extensions/music-legacy-theme/src/test/resources/theme-update-804.pb
D     main       +0/-181  extensions/shared/src/main/java/app/morphe/extension/music/patches/ChangeMiniplayerColorPatch.java
A     main        +96/-0  extensions/shared/src/main/java/app/morphe/extension/music/patches/MusicChromeColors.java
A     main        +59/-0  extensions/shared/src/main/java/app/morphe/extension/music/patches/MusicGlassFloatingButtonInsets.java
M     main     +248/-148  extensions/shared/src/main/java/app/morphe/extension/music/patches/MusicGlassMiniplayer.java
M     main      +322/-75  extensions/shared/src/main/java/app/morphe/extension/music/patches/MusicGlassNavigationBar.java
A     main        +55/-0  extensions/shared/src/main/java/app/morphe/extension/music/patches/player/MusicPlayerLightLike.java
A     main       +685/-0  extensions/shared/src/main/java/app/morphe/extension/music/patches/player/MusicPlayerLightTheme.java
M     main       +75/-14  extensions/shared/src/main/java/app/morphe/extension/music/patches/utils/DrawableColorPatch.java
A     main       +272/-0  extensions/shared/src/main/java/app/morphe/extension/music/patches/utils/MusicLightDetailHeader.java
A     main        +25/-0  extensions/shared/src/main/java/app/morphe/extension/music/patches/utils/MusicLightShareGlyphs.java
A     main       +496/-0  extensions/shared/src/main/java/app/morphe/extension/music/patches/utils/MusicLightTheme.java
A     main        +99/-0  extensions/shared/src/main/java/app/morphe/extension/music/patches/utils/MusicLightWordmark.java
M     main       +11/-10  extensions/shared/src/main/java/app/morphe/extension/music/settings/preference/MusicGlassMiniplayerPreference.java
M     main       +11/-15  extensions/shared/src/main/java/app/morphe/extension/music/settings/preference/MusicGlassNavigationBarPreference.java
A     main       +785/-0  extensions/shared/src/main/java/app/morphe/extension/shared/patches/glassmenus/BlurRegion.java
A     main       +318/-0  extensions/shared/src/main/java/app/morphe/extension/shared/patches/glassmenus/GlassMenusPatch.java
A     main       +306/-0  extensions/shared/src/main/java/app/morphe/extension/shared/patches/glassmenus/GlassPanelDrawable.java
A     main      +1166/-0  extensions/shared/src/main/java/app/morphe/extension/shared/patches/glassmenus/GlassSurface.java
A     main        +60/-0  extensions/shared/src/main/java/app/morphe/extension/shared/patches/glassmenus/GlassVideoRate.java
A     main       +188/-0  extensions/shared/src/main/java/app/morphe/extension/shared/patches/glassmenus/GlassVideoTone.java
A     main       +102/-0  extensions/shared/src/main/java/app/morphe/extension/shared/patches/glassmenus/LithoFills.java
A     main       +143/-0  extensions/shared/src/main/java/app/morphe/extension/shared/patches/glassmenus/PlayerVideo.java
A     main        +79/-0  extensions/shared/src/main/java/app/morphe/extension/shared/patches/glassmenus/SnapshotHold.java
A     main        +74/-0  extensions/shared/src/main/java/app/morphe/extension/shared/patches/glassmenus/SolidColors.java
M     main       +24/-46  extensions/shared/src/main/java/app/morphe/extension/shared/settings/preference/GlassNavigationBarSizePreference.java
A     main       +147/-0  extensions/shared/src/main/java/app/morphe/extension/shared/settings/preference/ThemeColorListPreference.java
M     main       +25/-15  extensions/shared/src/main/java/app/morphe/extension/shared/ui/glass/GlassBackdrop.java
M     main       +72/-75  extensions/shared/src/main/java/app/morphe/extension/shared/ui/glass/GlassCapsuleDrawable.java
A     main        +61/-0  extensions/shared/src/main/java/app/morphe/extension/shared/ui/glass/GlassCapsuleGeometry.java
M     main      +71/-118  extensions/shared/src/main/java/app/morphe/extension/shared/ui/glass/GlassNavigationBarLayout.java
M     main     +206/-575  extensions/shared/src/main/java/app/morphe/extension/youtube/patches/general/GlassNavigationBar.java
A     main        +17/-0  extensions/shared/src/main/java/app/morphe/extension/youtube/patches/general/GlassNavigationBarSizeValues.java
A     main       +342/-0  extensions/shared/src/main/java/app/morphe/extension/youtube/patches/general/SnackBarDrawable.java
M     main      +109/-17  extensions/shared/src/main/java/app/morphe/extension/youtube/patches/general/SnackBarPatch.java
A     main       +346/-0  extensions/shared/src/main/java/app/morphe/extension/youtube/patches/player/GlassMinimalMiniplayer.java
M     main       +14/-10  extensions/shared/src/main/java/app/morphe/extension/youtube/patches/spans/SnackBarFilter.java
M     main       +66/-10  extensions/shared/src/main/java/app/morphe/extension/youtube/patches/theme/ThemePatch.java
M     main       +45/-45  extensions/shared/src/main/java/app/morphe/extension/youtube/settings/preference/GlassNavigationBarPreference.java
M     main        +10/-0  extensions/shared/src/main/java/app/morphe/extension/youtube/utils/ThemeUtils.java
A     test       +287/-0  extensions/shared/src/test/java/app/morphe/extension/music/patches/MusicGlassFloatingButtonInsetsTest.java
A     test        +68/-0  extensions/shared/src/test/java/app/morphe/extension/music/patches/player/MusicPlayerLightThemeScrimTest.java
A     test       +659/-0  extensions/shared/src/test/java/app/morphe/extension/music/patches/utils/MusicLightThemeElementsTest.java
A     test       +374/-0  extensions/shared/src/test/java/app/morphe/extension/shared/patches/glassmenus/GlassMenuRenderingTest.java
A     test        +73/-0  extensions/shared/src/test/java/app/morphe/extension/shared/patches/glassmenus/GlassVideoRateTest.java
A     test       +233/-0  extensions/shared/src/test/java/app/morphe/extension/shared/patches/glassmenus/GlassVideoToneTest.java
A     test       +112/-0  extensions/shared/src/test/java/app/morphe/extension/shared/patches/glassmenus/SnapshotHoldTest.java
A     test       +118/-0  extensions/shared/src/test/java/app/morphe/extension/shared/settings/preference/ThemeColorListPreferenceTest.java
A     test       +102/-0  extensions/shared/src/test/java/app/morphe/extension/youtube/patches/general/GlassNavigationBarLayoutTest.java
A     test        +37/-0  extensions/shared/src/test/java/app/morphe/extension/youtube/patches/general/GlassNavigationBarSizeValuesTest.java
A     test       +414/-0  extensions/shared/src/test/java/app/morphe/extension/youtube/patches/general/SnackBarDrawableTest.java
A     test       +141/-0  extensions/shared/src/test/java/app/morphe/extension/youtube/patches/player/GlassMinimalMiniplayerTest.java
A     test       +145/-0  extensions/shared/src/test/java/app/morphe/extension/youtube/patches/theme/ThemePaletteTest.java
A     main        +81/-0  patches/src/main/kotlin/app/morphe/patches/music/general/spoofappversion/LegacyBrowseThemePatch.kt
A     main        +68/-0  patches/src/main/kotlin/app/morphe/patches/music/layout/glassmenus/GlassMenusPatch.kt
M     main       +177/-6  patches/src/main/kotlin/app/morphe/patches/music/layout/theme/DarkThemePatch.kt
A     main       +213/-0  patches/src/main/kotlin/app/morphe/patches/music/layout/theme/MusicLightCommentComposer.kt
A     main        +61/-0  patches/src/main/kotlin/app/morphe/patches/music/layout/theme/MusicLightElementsFill.kt
A     main       +137/-0  patches/src/main/kotlin/app/morphe/patches/music/layout/theme/MusicLightElementsIcons.kt
A     main       +134/-0  patches/src/main/kotlin/app/morphe/patches/music/layout/theme/MusicLightElementsPatch.kt
A     main       +115/-0  patches/src/main/kotlin/app/morphe/patches/music/layout/theme/MusicLightThemeHome.kt
A     main       +330/-0  patches/src/main/kotlin/app/morphe/patches/music/layout/theme/MusicLightThemeNativeChrome.kt
A     main       +508/-0  patches/src/main/kotlin/app/morphe/patches/music/layout/theme/MusicLightThemeResources.kt
A     main        +40/-0  patches/src/main/kotlin/app/morphe/patches/music/layout/theme/MusicLightWordmarkPatch.kt
A     main       +183/-0  patches/src/main/kotlin/app/morphe/patches/music/navigation/components/GlassMusicPatch.kt
A     main       +125/-0  patches/src/main/kotlin/app/morphe/patches/music/navigation/components/MusicLightBarHooks.kt
D     main        +0/-69  patches/src/main/kotlin/app/morphe/patches/music/player/components/MiniplayerColorFingerprints.kt
A     main       +105/-0  patches/src/main/kotlin/app/morphe/patches/music/player/components/MusicPlayerLightLikeHook.kt
A     main       +379/-0  patches/src/main/kotlin/app/morphe/patches/music/player/components/MusicPlayerLightThemePatch.kt
M     main       +50/-15  patches/src/main/kotlin/app/morphe/patches/shared/drawable/DrawableColorHookPatch.kt
A     main       +132/-0  patches/src/main/kotlin/app/morphe/patches/shared/layout/glassmenus/GlassMenusPatch.kt
M     main        +19/-0  patches/src/main/kotlin/app/morphe/patches/youtube/general/snackbar/Fingerprints.kt
M     main      +60/-125  patches/src/main/kotlin/app/morphe/patches/youtube/general/snackbar/SnackBarComponentsPatch.kt
A     main       +199/-0  patches/src/main/kotlin/app/morphe/patches/youtube/layout/glassmenus/GlassMenusPatch.kt
M     main      +143/-15  patches/src/main/kotlin/app/morphe/patches/youtube/layout/theme/ThemePatch.kt
A     test        +44/-0  patches/src/test/kotlin/app/morphe/patches/youtube/layout/theme/ThemeColorResolutionTest.kt
```

</details>

<details><summary>Music Discord Rich Presence — 24 files</summary>

```text
A     main       +128/-0  extensions/shared/src/main/java/app/morphe/extension/music/patches/discordrpc/DiscordApi.java
A     main       +378/-0  extensions/shared/src/main/java/app/morphe/extension/music/patches/discordrpc/DiscordAppClient.java
A     main       +151/-0  extensions/shared/src/main/java/app/morphe/extension/music/patches/discordrpc/DiscordAppIpc.java
A     main        +42/-0  extensions/shared/src/main/java/app/morphe/extension/music/patches/discordrpc/DiscordApplication.java
A     main       +285/-0  extensions/shared/src/main/java/app/morphe/extension/music/patches/discordrpc/DiscordAuth.java
A     main       +424/-0  extensions/shared/src/main/java/app/morphe/extension/music/patches/discordrpc/DiscordGateway.java
A     main       +167/-0  extensions/shared/src/main/java/app/morphe/extension/music/patches/discordrpc/DiscordLoginActivity.java
A     main        +54/-0  extensions/shared/src/main/java/app/morphe/extension/music/patches/discordrpc/DiscordLoginRedirectActivity.java
A     main       +148/-0  extensions/shared/src/main/java/app/morphe/extension/music/patches/discordrpc/DiscordPresence.java
A     main       +582/-0  extensions/shared/src/main/java/app/morphe/extension/music/patches/discordrpc/DiscordRpcManager.java
A     main       +183/-0  extensions/shared/src/main/java/app/morphe/extension/music/patches/discordrpc/DiscordRpcPatch.java
A     main        +43/-0  extensions/shared/src/main/java/app/morphe/extension/music/patches/discordrpc/DiscordTrack.java
A     main       +349/-0  extensions/shared/src/main/java/app/morphe/extension/music/patches/discordrpc/DiscordWebSocket.java
A     main        +43/-0  extensions/shared/src/main/java/app/morphe/extension/music/patches/discordrpc/PresenceOptions.java
A     main        +45/-0  extensions/shared/src/main/java/app/morphe/extension/music/patches/discordrpc/PresenceSchedule.java
A     main        +37/-0  extensions/shared/src/main/java/app/morphe/extension/music/patches/discordrpc/PresenceTransport.java
A     main       +102/-0  extensions/shared/src/main/java/app/morphe/extension/music/patches/discordrpc/TrackArtwork.java
A     main       +130/-0  extensions/shared/src/main/java/app/morphe/extension/music/settings/preference/DiscordAccountPreference.java
A     test        +54/-0  extensions/shared/src/test/java/app/morphe/extension/music/patches/discordrpc/DiscordAuthTest.java
A     test       +203/-0  extensions/shared/src/test/java/app/morphe/extension/music/patches/discordrpc/DiscordPresenceTest.java
A     test        +49/-0  extensions/shared/src/test/java/app/morphe/extension/music/patches/discordrpc/PresenceOptionsTest.java
A     test        +68/-0  extensions/shared/src/test/java/app/morphe/extension/music/patches/discordrpc/PresenceScheduleTest.java
A     test        +44/-0  extensions/shared/src/test/java/app/morphe/extension/music/patches/discordrpc/PresenceTransportTest.java
A     main       +233/-0  patches/src/main/kotlin/app/morphe/patches/music/interaction/discordrpc/DiscordRpcPatch.kt
```

</details>

<details><summary>Music Jam and scrobbling — 42 files</summary>

```text
A     main       +193/-0  extensions/shared/src/main/java/app/morphe/extension/music/patches/jam/JamArtwork.java
A     main       +168/-0  extensions/shared/src/main/java/app/morphe/extension/music/patches/jam/JamBar.java
A     main       +388/-0  extensions/shared/src/main/java/app/morphe/extension/music/patches/jam/JamBridgeService.java
A     main       +565/-0  extensions/shared/src/main/java/app/morphe/extension/music/patches/jam/JamClock.java
A     main        +27/-0  extensions/shared/src/main/java/app/morphe/extension/music/patches/jam/JamCompanionPackagePreference.java
A     main        +74/-0  extensions/shared/src/main/java/app/morphe/extension/music/patches/jam/JamCompletion.java
A     main        +42/-0  extensions/shared/src/main/java/app/morphe/extension/music/patches/jam/JamDownloadPreference.java
A     main        +94/-0  extensions/shared/src/main/java/app/morphe/extension/music/patches/jam/JamMenu.java
A     main        +93/-0  extensions/shared/src/main/java/app/morphe/extension/music/patches/jam/JamMetadata.java
A     main       +362/-0  extensions/shared/src/main/java/app/morphe/extension/music/patches/jam/JamMirror.java
A     main        +79/-0  extensions/shared/src/main/java/app/morphe/extension/music/patches/jam/JamPalette.java
A     main       +294/-0  extensions/shared/src/main/java/app/morphe/extension/music/patches/jam/JamPanel.java
A     main       +373/-0  extensions/shared/src/main/java/app/morphe/extension/music/patches/jam/JamPlayback.java
A     main        +59/-0  extensions/shared/src/main/java/app/morphe/extension/music/patches/jam/JamPlayerState.java
A     main        +27/-0  extensions/shared/src/main/java/app/morphe/extension/music/patches/jam/JamProbePreference.java
A     main        +38/-0  extensions/shared/src/main/java/app/morphe/extension/music/patches/jam/JamTime.java
A     main       +896/-0  extensions/shared/src/main/java/app/morphe/extension/music/patches/jam/JamUI.java
A     main        +57/-0  extensions/shared/src/main/java/app/morphe/extension/music/patches/jam/NativeQueueList.java
A     main       +206/-0  extensions/shared/src/main/java/app/morphe/extension/music/patches/jam/QueueCommand.java
A     main       +123/-0  extensions/shared/src/main/java/app/morphe/extension/music/patches/jam/QueueModel.java
A     main       +250/-0  extensions/shared/src/main/java/app/morphe/extension/music/patches/jam/YouTubeMusicBridge.java
A     main        +86/-0  extensions/shared/src/main/java/app/morphe/extension/music/patches/jam/ipc/BridgeProtocol.java
A     main       +145/-0  extensions/shared/src/main/java/app/morphe/extension/music/patches/jam/ipc/IJamBridge.java
A     main       +145/-0  extensions/shared/src/main/java/app/morphe/extension/music/patches/jam/ipc/IJamCompanion.java
A     main       +144/-0  extensions/shared/src/main/java/app/morphe/extension/music/patches/jam/ipc/QueueEdits.java
A     main        +43/-0  extensions/shared/src/main/java/app/morphe/extension/music/patches/jam/ipc/Trust.java
A     main       +493/-0  extensions/shared/src/main/java/app/morphe/extension/music/patches/scrobbling/ScrobbleManager.java
A     main        +53/-0  extensions/shared/src/main/java/app/morphe/extension/music/patches/scrobbling/ScrobblePatch.java
A     main       +383/-0  extensions/shared/src/main/java/app/morphe/extension/music/patches/scrobbling/lastfm/LastFM.java
A     main       +186/-0  extensions/shared/src/main/java/app/morphe/extension/music/patches/scrobbling/listenbrainz/ListenBrainz.java
A     main       +226/-0  extensions/shared/src/main/java/app/morphe/extension/music/settings/preference/LastFMTokenPreference.java
A     main       +258/-0  extensions/shared/src/main/java/app/morphe/extension/music/settings/preference/ListenBrainzTokenPreference.java
A     main       +879/-0  patches/src/main/kotlin/app/morphe/patches/music/interaction/jam/Fingerprints.kt
A     main       +766/-0  patches/src/main/kotlin/app/morphe/patches/music/interaction/jam/JamABI.kt
A     main       +162/-0  patches/src/main/kotlin/app/morphe/patches/music/interaction/jam/JamBridge.kt
A     main       +563/-0  patches/src/main/kotlin/app/morphe/patches/music/interaction/jam/JamBridgeInstaller.kt
A     main       +182/-0  patches/src/main/kotlin/app/morphe/patches/music/interaction/jam/JamPatch.kt
A     main       +530/-0  patches/src/main/kotlin/app/morphe/patches/music/interaction/jam/JamUIABI.kt
A     main       +641/-0  patches/src/main/kotlin/app/morphe/patches/music/interaction/jam/JamUIInstaller.kt
A     main        +97/-0  patches/src/main/kotlin/app/morphe/patches/music/interaction/scrobbling/Fingerprints.kt
A     main       +279/-0  patches/src/main/kotlin/app/morphe/patches/music/interaction/scrobbling/ScrobblingPatch.kt
A     test       +114/-0  patches/src/test/java/app/morphe/patches/music/interaction/jam/JamQueueCommandTest.java
```

</details>

<details><summary>Music Smart Shuffle — 32 files</summary>

```text
A     main       +109/-0  extensions/shared/src/main/java/app/morphe/extension/music/patches/smartshuffle/SmartShuffleAuto.java
A     main        +24/-0  extensions/shared/src/main/java/app/morphe/extension/music/patches/smartshuffle/SmartShuffleAutoSubtitle.java
A     main       +358/-0  extensions/shared/src/main/java/app/morphe/extension/music/patches/smartshuffle/SmartShuffleKeep.java
A     main       +155/-0  extensions/shared/src/main/java/app/morphe/extension/music/patches/smartshuffle/SmartShuffleKeepDiagnostics.java
A     main       +627/-0  extensions/shared/src/main/java/app/morphe/extension/music/patches/smartshuffle/SmartShuffleManager.java
A     main       +496/-0  extensions/shared/src/main/java/app/morphe/extension/music/patches/smartshuffle/SmartShuffleNative.java
A     main       +135/-0  extensions/shared/src/main/java/app/morphe/extension/music/patches/smartshuffle/SmartShufflePolicy.java
A     main       +300/-0  extensions/shared/src/main/java/app/morphe/extension/music/patches/smartshuffle/SmartShuffleResponse.java
A     main       +269/-0  extensions/shared/src/main/java/app/morphe/extension/music/patches/smartshuffle/SmartShuffleSource.java
A     main        +33/-0  extensions/shared/src/main/java/app/morphe/extension/music/patches/smartshuffle/SmartShuffleStart.java
A     main       +129/-0  extensions/shared/src/main/java/app/morphe/extension/music/patches/smartshuffle/SmartShuffleTrigger.java
A     main       +314/-0  extensions/shared/src/main/java/app/morphe/extension/music/patches/smartshuffle/SmartShuffleUi.java
A     test        +96/-0  extensions/shared/src/test/java/app/morphe/extension/music/patches/smartshuffle/SmartShuffleAutoSubtitleTest.java
A     test       +108/-0  extensions/shared/src/test/java/app/morphe/extension/music/patches/smartshuffle/SmartShuffleHandoverTest.java
A     test        +23/-0  extensions/shared/src/test/java/app/morphe/extension/music/patches/smartshuffle/SmartShuffleHeaderTouchTest.java
A     test       +595/-0  extensions/shared/src/test/java/app/morphe/extension/music/patches/smartshuffle/SmartShuffleKeepTest.java
A     test       +204/-0  extensions/shared/src/test/java/app/morphe/extension/music/patches/smartshuffle/SmartShuffleManagerTest.java
A     test       +238/-0  extensions/shared/src/test/java/app/morphe/extension/music/patches/smartshuffle/SmartShuffleNativeTest.java
A     test       +156/-0  extensions/shared/src/test/java/app/morphe/extension/music/patches/smartshuffle/SmartShufflePolicyTest.java
A     test       +428/-0  extensions/shared/src/test/java/app/morphe/extension/music/patches/smartshuffle/SmartShuffleSourceTest.java
A     test        +55/-0  extensions/shared/src/test/java/app/morphe/extension/music/patches/smartshuffle/SmartShuffleStartTest.java
A     test       +129/-0  extensions/shared/src/test/java/app/morphe/extension/music/patches/smartshuffle/SmartShuffleTriggerTest.java
A     main       +228/-0  patches/src/main/kotlin/app/morphe/patches/music/interaction/smartshuffle/SmartShuffleActivityDispatcher.kt
A     main       +134/-0  patches/src/main/kotlin/app/morphe/patches/music/interaction/smartshuffle/SmartShuffleAutoInstaller.kt
A     main       +162/-0  patches/src/main/kotlin/app/morphe/patches/music/interaction/smartshuffle/SmartShuffleKeepInstaller.kt
A     main       +265/-0  patches/src/main/kotlin/app/morphe/patches/music/interaction/smartshuffle/SmartShuffleNativeInstaller.kt
A     main        +62/-0  patches/src/main/kotlin/app/morphe/patches/music/interaction/smartshuffle/SmartShufflePatch.kt
A     main       +152/-0  patches/src/main/kotlin/app/morphe/patches/music/interaction/smartshuffle/SmartShuffleUiInstaller.kt
A     test       +374/-0  patches/src/test/kotlin/app/morphe/patches/music/interaction/smartshuffle/SmartShuffleActivityDispatcherTest.kt
A     test       +121/-0  patches/src/test/kotlin/app/morphe/patches/music/interaction/smartshuffle/SmartShuffleHookTest.kt
A     test       +189/-0  patches/src/test/kotlin/app/morphe/patches/music/interaction/smartshuffle/SmartShuffleKeepHookTest.kt
A     test       +137/-0  patches/src/test/kotlin/app/morphe/patches/music/interaction/smartshuffle/SmartShuffleNativeHookTest.kt
```

</details>

<details><summary>Music lyrics — 48 files</summary>

```text
M     main        +21/-5  extensions/shared/src/main/java/app/morphe/extension/music/patches/lyrics/AiProviders.java
M     main        +16/-2  extensions/shared/src/main/java/app/morphe/extension/music/patches/lyrics/DeviceLyricsTab.java
A     main       +150/-0  extensions/shared/src/main/java/app/morphe/extension/music/patches/lyrics/LyricsButtonPatch.java
M     main         +2/-1  extensions/shared/src/main/java/app/morphe/extension/music/patches/lyrics/LyricsCache.java
M     main       +78/-34  extensions/shared/src/main/java/app/morphe/extension/music/patches/lyrics/LyricsManager.java
M     main      +154/-56  extensions/shared/src/main/java/app/morphe/extension/music/patches/lyrics/LyricsPanelInstaller.java
M     main      +116/-14  extensions/shared/src/main/java/app/morphe/extension/music/patches/lyrics/LyricsPresentation.java
M     main       +53/-10  extensions/shared/src/main/java/app/morphe/extension/music/patches/lyrics/LyricsRomanizer.java
M     main        +70/-5  extensions/shared/src/main/java/app/morphe/extension/music/patches/lyrics/LyricsTranslator.java
M     main      +141/-37  extensions/shared/src/main/java/app/morphe/extension/music/patches/lyrics/OpenAIClient.java
M     main        +10/-0  extensions/shared/src/main/java/app/morphe/extension/music/patches/lyrics/SectionDetector.java
M     main         +3/-4  extensions/shared/src/main/java/app/morphe/extension/music/patches/lyrics/requests/LocalLyricsFetcher.java
M     main       +42/-11  extensions/shared/src/main/java/app/morphe/extension/music/patches/lyrics/requests/QQProvider.java
M     main      +103/-10  extensions/shared/src/main/java/app/morphe/extension/music/patches/lyrics/requests/TtmlParser.java
M     main         +1/-0  extensions/shared/src/main/java/app/morphe/extension/music/patches/lyrics/requests/YTMusicProvider.java
A     main      +1604/-0  extensions/shared/src/main/java/app/morphe/extension/music/patches/lyrics/romanizers/JapaneseMoraSplitter.java
M     main        +15/-1  extensions/shared/src/main/java/app/morphe/extension/music/patches/lyrics/romanizers/LocalRomanizer.java
M     main        +36/-4  extensions/shared/src/main/java/app/morphe/extension/music/patches/lyrics/ui/LyricsColors.java
A     main        +63/-0  extensions/shared/src/main/java/app/morphe/extension/music/patches/lyrics/ui/LyricsEchoTiming.java
M     main       +23/-15  extensions/shared/src/main/java/app/morphe/extension/music/patches/lyrics/ui/LyricsGlyphMaskCache.java
M     main       +87/-35  extensions/shared/src/main/java/app/morphe/extension/music/patches/lyrics/ui/LyricsLineView.java
M     main      +225/-27  extensions/shared/src/main/java/app/morphe/extension/music/patches/lyrics/ui/LyricsPanelView.java
M     main        +54/-6  extensions/shared/src/main/java/app/morphe/extension/music/patches/lyrics/ui/LyricsReadingCalc.java
M     main         +3/-2  extensions/shared/src/main/java/app/morphe/extension/music/patches/lyrics/ui/LyricsSearchDialog.java
M     main         +1/-4  extensions/shared/src/main/java/app/morphe/extension/music/patches/lyrics/ui/LyricsSectionTags.java
M     main       +51/-16  extensions/shared/src/main/java/app/morphe/extension/music/patches/lyrics/ui/LyricsViewSupport.java
A     main       +332/-0  extensions/shared/src/main/java/app/morphe/extension/music/patches/lyrics/ui/PlayerLiveLyricsView.java
M     main      +106/-32  extensions/shared/src/main/java/app/morphe/extension/music/patches/lyrics/ui/WordAnimationUtils.java
M     main      +108/-29  extensions/shared/src/main/java/app/morphe/extension/music/patches/lyrics/ui/WordSweepAnimator.java
M     main       +50/-23  extensions/shared/src/main/java/app/morphe/extension/music/settings/preference/LyricsProviderConfigDialog.java
M     test        +68/-0  extensions/shared/src/test/java/app/morphe/extension/music/patches/lyrics/LyricsManagerPauseSyncTest.java
M     test        +67/-1  extensions/shared/src/test/java/app/morphe/extension/music/patches/lyrics/LyricsRomanizerTest.java
M     test        +29/-4  extensions/shared/src/test/java/app/morphe/extension/music/patches/lyrics/LyricsTestEnv.java
M     test        +48/-0  extensions/shared/src/test/java/app/morphe/extension/music/patches/lyrics/LyricsTranslatorTest.java
M     test        +26/-0  extensions/shared/src/test/java/app/morphe/extension/music/patches/lyrics/OpenAIClientTest.java
A     test       +162/-0  extensions/shared/src/test/java/app/morphe/extension/music/patches/lyrics/PlayerLiveLyricsFrameTest.java
M     test        +29/-0  extensions/shared/src/test/java/app/morphe/extension/music/patches/lyrics/SectionDetectorTest.java
A     test        +44/-0  extensions/shared/src/test/java/app/morphe/extension/music/patches/lyrics/requests/LocalLyricsSyncedTest.java
A     test        +90/-0  extensions/shared/src/test/java/app/morphe/extension/music/patches/lyrics/requests/QQProviderTest.java
M     test       +105/-0  extensions/shared/src/test/java/app/morphe/extension/music/patches/lyrics/requests/TTMLParserTest.java
M     test        +12/-0  extensions/shared/src/test/java/app/morphe/extension/music/patches/lyrics/romanizers/LocalRomanizerTest.java
A     test        +61/-0  extensions/shared/src/test/java/app/morphe/extension/music/patches/lyrics/ui/LyricsEchoTimingTest.java
M     test        +50/-0  extensions/shared/src/test/java/app/morphe/extension/music/patches/lyrics/ui/LyricsReadingCalcTest.java
A     test       +325/-0  extensions/shared/src/test/java/app/morphe/extension/music/patches/lyrics/ui/LyricsTranslationRenderingTest.java
M     test        +25/-0  extensions/shared/src/test/java/app/morphe/extension/music/patches/lyrics/ui/LyricsViewSupportTest.java
M     test        +94/-2  extensions/shared/src/test/java/app/morphe/extension/music/patches/lyrics/ui/WordAnimationUtilsTest.java
M     main        +16/-0  patches/src/main/kotlin/app/morphe/patches/music/layout/lyrics/Fingerprints.kt
M     main      +108/-12  patches/src/main/kotlin/app/morphe/patches/music/layout/lyrics/LyricsPatch.kt
```

</details>

<details><summary>Music crossfade and playback fades — 36 files</summary>

```text
M     main    +714/-2789  extensions/shared/src/main/java/app/morphe/extension/music/patches/CrossfadeManager.java
A     main       +105/-0  extensions/shared/src/main/java/app/morphe/extension/music/patches/CrossfadeTrace.java
A     main       +263/-0  extensions/shared/src/main/java/app/morphe/extension/music/patches/FadeManager.java
A     main        +32/-0  extensions/shared/src/main/java/app/morphe/extension/music/patches/FadePlayer.java
A     main       +452/-0  extensions/shared/src/main/java/app/morphe/extension/music/patches/crossfade/CrossfadeEngine.java
A     main       +122/-0  extensions/shared/src/main/java/app/morphe/extension/music/patches/crossfade/FadeIntent.java
A     main        +98/-0  extensions/shared/src/main/java/app/morphe/extension/music/patches/crossfade/FadeShape.java
A     main        +74/-0  extensions/shared/src/main/java/app/morphe/extension/music/patches/crossfade/ModeSwitchRequest.java
A     main        +14/-0  extensions/shared/src/main/java/app/morphe/extension/music/patches/crossfade/PcmAudioProcessorAdapter.java
A     main       +576/-0  extensions/shared/src/main/java/app/morphe/extension/music/patches/crossfade/PcmFadeBridge.java
A     main       +399/-0  extensions/shared/src/main/java/app/morphe/extension/music/patches/crossfade/PcmGainProcessor.java
A     main       +443/-0  extensions/shared/src/main/java/app/morphe/extension/music/patches/crossfade/PlaybackFades.java
A     main        +67/-0  extensions/shared/src/main/java/app/morphe/extension/music/patches/crossfade/QueueAdvanceBridge.java
A     main       +219/-0  extensions/shared/src/main/java/app/morphe/extension/music/patches/crossfade/TrackFader.java
M     main        +0/-13  extensions/shared/src/main/java/app/morphe/extension/music/settings/preference/CrossfadeCurvePreference.java
D     main        +0/-55  extensions/shared/src/main/java/app/morphe/extension/music/settings/preference/CrossfadeEnabledPreference.java
A     test       +778/-0  extensions/shared/src/test/java/app/morphe/extension/music/patches/crossfade/CrossfadeEngineTest.java
A     test       +122/-0  extensions/shared/src/test/java/app/morphe/extension/music/patches/crossfade/FadeIntentTest.java
A     test        +91/-0  extensions/shared/src/test/java/app/morphe/extension/music/patches/crossfade/FadeShapeTest.java
A     test       +134/-0  extensions/shared/src/test/java/app/morphe/extension/music/patches/crossfade/ModeSwitchRequestTest.java
A     test       +486/-0  extensions/shared/src/test/java/app/morphe/extension/music/patches/crossfade/PcmFadeBridgeTest.java
A     test       +949/-0  extensions/shared/src/test/java/app/morphe/extension/music/patches/crossfade/PcmGainProcessorTest.java
A     test       +163/-0  extensions/shared/src/test/java/app/morphe/extension/music/patches/crossfade/QueueAdvanceBridgeTest.java
A     test       +382/-0  extensions/shared/src/test/java/app/morphe/extension/music/patches/crossfade/TrackFaderTest.java
M     main    +633/-2127  patches/src/main/kotlin/app/morphe/patches/music/interaction/crossfade/CrossfadePatch.kt
D     main       +0/-162  patches/src/main/kotlin/app/morphe/patches/music/interaction/crossfade/Fingerprints.kt
A     main       +639/-0  patches/src/main/kotlin/app/morphe/patches/music/interaction/crossfade/NativeCrossfadeBoundary.kt
A     main       +432/-0  patches/src/main/kotlin/app/morphe/patches/music/interaction/crossfade/PcmAudioFingerprints.kt
A     main       +366/-0  patches/src/main/kotlin/app/morphe/patches/music/interaction/crossfade/PcmAudioPatch.kt
A     main       +238/-0  patches/src/main/kotlin/app/morphe/patches/music/interaction/crossfade/PlaybackFadeHooks.kt
A     main       +262/-0  patches/src/main/kotlin/app/morphe/patches/music/interaction/fade/FadePatch.kt
A     test        +67/-0  patches/src/test/kotlin/app/morphe/patches/music/interaction/crossfade/MiniplayerDismissalHookTest.kt
A     test        +76/-0  patches/src/test/kotlin/app/morphe/patches/music/interaction/crossfade/ModeSwitchHookTest.kt
A     test        +73/-0  patches/src/test/kotlin/app/morphe/patches/music/interaction/crossfade/NativeBoundaryDiscoveryTest.kt
A     test       +158/-0  patches/src/test/kotlin/app/morphe/patches/music/interaction/crossfade/PcmSinkReferenceTest.kt
A     test       +162/-0  patches/src/test/kotlin/app/morphe/patches/music/interaction/crossfade/QueueAdvanceHookTest.kt
```

</details>

<details><summary>Music downloads, stream cache and offline Library — 319 files</summary>

```text
M     main         +4/-0  extensions/shared/src/main/java/app/morphe/extension/music/patches/DeviceFilesSearchPatch.java
D     main       +0/-397  extensions/shared/src/main/java/app/morphe/extension/music/patches/DownloadsPatch.java
D     main       +0/-122  extensions/shared/src/main/java/app/morphe/extension/music/patches/components/DownloadedMarkFilter.java
D     main       +0/-150  extensions/shared/src/main/java/app/morphe/extension/music/patches/components/PlaylistPageFilter.java
D     main       +0/-119  extensions/shared/src/main/java/app/morphe/extension/music/patches/components/SongMenuFilter.java
A     main       +146/-0  extensions/shared/src/main/java/app/morphe/extension/music/patches/downloads/AlbumFileTracks.java
A     main       +116/-0  extensions/shared/src/main/java/app/morphe/extension/music/patches/downloads/AlbumOpening.java
A     main       +122/-0  extensions/shared/src/main/java/app/morphe/extension/music/patches/downloads/AlbumOpeningLogic.java
A     main        +73/-0  extensions/shared/src/main/java/app/morphe/extension/music/patches/downloads/AlbumPageGuard.java
A     main       +130/-0  extensions/shared/src/main/java/app/morphe/extension/music/patches/downloads/AlbumPageResolver.java
A     main       +103/-0  extensions/shared/src/main/java/app/morphe/extension/music/patches/downloads/AlbumPlayingRow.java
A     main        +69/-0  extensions/shared/src/main/java/app/morphe/extension/music/patches/downloads/AlbumRowCheck.java
A     main        +89/-0  extensions/shared/src/main/java/app/morphe/extension/music/patches/downloads/AlbumTrackNumbers.java
A     main       +421/-0  extensions/shared/src/main/java/app/morphe/extension/music/patches/downloads/AudioFirst.java
A     main       +370/-0  extensions/shared/src/main/java/app/morphe/extension/music/patches/downloads/AudioFirstLogic.java
A     main        +24/-0  extensions/shared/src/main/java/app/morphe/extension/music/patches/downloads/AudioLookup.java
M     main        +27/-5  extensions/shared/src/main/java/app/morphe/extension/music/patches/downloads/AudioTagger.java
A     main        +40/-0  extensions/shared/src/main/java/app/morphe/extension/music/patches/downloads/CoalescedRunner.java
A     main       +326/-0  extensions/shared/src/main/java/app/morphe/extension/music/patches/downloads/CommandRewrite.java
A     main        +94/-0  extensions/shared/src/main/java/app/morphe/extension/music/patches/downloads/CopyOwnership.java
A     main        +84/-0  extensions/shared/src/main/java/app/morphe/extension/music/patches/downloads/DownloadCandidates.java
A     main       +108/-0  extensions/shared/src/main/java/app/morphe/extension/music/patches/downloads/DownloadFormats.java
A     main       +383/-0  extensions/shared/src/main/java/app/morphe/extension/music/patches/downloads/DownloadKeepAlive.java
A     main        +17/-0  extensions/shared/src/main/java/app/morphe/extension/music/patches/downloads/DownloadMethod.java
A     main        +40/-0  extensions/shared/src/main/java/app/morphe/extension/music/patches/downloads/DownloadMethodMigration.java
A     main        +75/-0  extensions/shared/src/main/java/app/morphe/extension/music/patches/downloads/DownloadMode.java
A     main       +251/-0  extensions/shared/src/main/java/app/morphe/extension/music/patches/downloads/DownloadNetwork.java
A     main        +11/-0  extensions/shared/src/main/java/app/morphe/extension/music/patches/downloads/DownloadQuality.java
A     main        +89/-0  extensions/shared/src/main/java/app/morphe/extension/music/patches/downloads/DownloadRemoval.java
A     main        +87/-0  extensions/shared/src/main/java/app/morphe/extension/music/patches/downloads/DownloadRetryPlan.java
A     main        +62/-0  extensions/shared/src/main/java/app/morphe/extension/music/patches/downloads/DownloadedAlbumLog.java
A     main       +752/-0  extensions/shared/src/main/java/app/morphe/extension/music/patches/downloads/DownloadedAlbumRows.java
A     main       +102/-0  extensions/shared/src/main/java/app/morphe/extension/music/patches/downloads/DownloadedCheck.java
A     main       +327/-0  extensions/shared/src/main/java/app/morphe/extension/music/patches/downloads/DownloadedHeaders.java
D     main        +0/-82  extensions/shared/src/main/java/app/morphe/extension/music/patches/downloads/DownloadedMark.java
A     main       +542/-0  extensions/shared/src/main/java/app/morphe/extension/music/patches/downloads/DownloadedMarkers.java
A     main        +65/-0  extensions/shared/src/main/java/app/morphe/extension/music/patches/downloads/DownloadedModels.java
A     main       +270/-0  extensions/shared/src/main/java/app/morphe/extension/music/patches/downloads/DownloadedRegistry.java
A     main        +55/-0  extensions/shared/src/main/java/app/morphe/extension/music/patches/downloads/DownloadedRowLog.java
A     main       +326/-0  extensions/shared/src/main/java/app/morphe/extension/music/patches/downloads/DownloadsPage.java
A     main       +454/-0  extensions/shared/src/main/java/app/morphe/extension/music/patches/downloads/DownloadsPageLogic.java
A     main        +78/-0  extensions/shared/src/main/java/app/morphe/extension/music/patches/downloads/ElementRowLayout.java
A     main        +51/-0  extensions/shared/src/main/java/app/morphe/extension/music/patches/downloads/ExhaustedPlayback.java
A     main        +72/-0  extensions/shared/src/main/java/app/morphe/extension/music/patches/downloads/HeaderDownloadState.java
A     main        +62/-0  extensions/shared/src/main/java/app/morphe/extension/music/patches/downloads/HeaderPlaylistId.java
A     main       +106/-0  extensions/shared/src/main/java/app/morphe/extension/music/patches/downloads/HeaderRemoveIcon.java
A     main        +75/-0  extensions/shared/src/main/java/app/morphe/extension/music/patches/downloads/KnownAlbumTracks.java
A     main       +115/-0  extensions/shared/src/main/java/app/morphe/extension/music/patches/downloads/LibraryCardChecks.java
A     main       +449/-0  extensions/shared/src/main/java/app/morphe/extension/music/patches/downloads/LibraryLanding.java
A     main       +405/-0  extensions/shared/src/main/java/app/morphe/extension/music/patches/downloads/LibraryLandingLogic.java
A     main        +96/-0  extensions/shared/src/main/java/app/morphe/extension/music/patches/downloads/LibraryPageScope.java
A     main        +59/-0  extensions/shared/src/main/java/app/morphe/extension/music/patches/downloads/LibraryPlaylistId.java
A     main       +149/-0  extensions/shared/src/main/java/app/morphe/extension/music/patches/downloads/LibraryRestore.java
A     main       +109/-0  extensions/shared/src/main/java/app/morphe/extension/music/patches/downloads/LibraryRestoreLogic.java
A     main       +117/-0  extensions/shared/src/main/java/app/morphe/extension/music/patches/downloads/LiveTemplate.java
A     main        +42/-0  extensions/shared/src/main/java/app/morphe/extension/music/patches/downloads/LiveTemplateLogic.java
M     main     +502/-115  extensions/shared/src/main/java/app/morphe/extension/music/patches/downloads/LocalDownloadManager.java
A     main       +113/-0  extensions/shared/src/main/java/app/morphe/extension/music/patches/downloads/MusicDeviceExport.java
M     main        +48/-5  extensions/shared/src/main/java/app/morphe/extension/music/patches/downloads/NativeAudioStore.java
D     main        +0/-99  extensions/shared/src/main/java/app/morphe/extension/music/patches/downloads/NativeDownloadStatus.java
M     main       +64/-33  extensions/shared/src/main/java/app/morphe/extension/music/patches/downloads/NativeDownloads.java
M     main       +110/-2  extensions/shared/src/main/java/app/morphe/extension/music/patches/downloads/NativePlaylistStore.java
A     main        +68/-0  extensions/shared/src/main/java/app/morphe/extension/music/patches/downloads/NoConnectionSheet.java
A     main       +323/-0  extensions/shared/src/main/java/app/morphe/extension/music/patches/downloads/NoPlaylistDialog.java
A     main       +251/-0  extensions/shared/src/main/java/app/morphe/extension/music/patches/downloads/OfflineBackfill.java
A     main       +102/-0  extensions/shared/src/main/java/app/morphe/extension/music/patches/downloads/OfflineBackfillLogic.java
A     main       +427/-0  extensions/shared/src/main/java/app/morphe/extension/music/patches/downloads/OfflineBrowsePages.java
A     main       +267/-0  extensions/shared/src/main/java/app/morphe/extension/music/patches/downloads/OfflineBrowsePagesLogic.java
A     main       +300/-0  extensions/shared/src/main/java/app/morphe/extension/music/patches/downloads/OfflineCopyFiles.java
A     main        +78/-0  extensions/shared/src/main/java/app/morphe/extension/music/patches/downloads/OfflineCopyMetadata.java
A     main       +579/-0  extensions/shared/src/main/java/app/morphe/extension/music/patches/downloads/OfflineCopyStore.java
A     main       +105/-0  extensions/shared/src/main/java/app/morphe/extension/music/patches/downloads/OfflineLibraryLogic.java
A     main       +103/-0  extensions/shared/src/main/java/app/morphe/extension/music/patches/downloads/OfflinePlaybackArtwork.java
A     main        +91/-0  extensions/shared/src/main/java/app/morphe/extension/music/patches/downloads/OfflinePlayerActions.java
A     main       +101/-0  extensions/shared/src/main/java/app/morphe/extension/music/patches/downloads/OfflinePlayerMenu.java
A     main       +210/-0  extensions/shared/src/main/java/app/morphe/extension/music/patches/downloads/OfflinePlaylistArtwork.java
A     main       +162/-0  extensions/shared/src/main/java/app/morphe/extension/music/patches/downloads/OfflinePlaylistCoverFiles.java
A     main       +693/-0  extensions/shared/src/main/java/app/morphe/extension/music/patches/downloads/OfflineQueueActions.java
A     main        +94/-0  extensions/shared/src/main/java/app/morphe/extension/music/patches/downloads/OfflineQueueCommand.java
A     main      +1804/-0  extensions/shared/src/main/java/app/morphe/extension/music/patches/downloads/OfflineReplay.java
A     main       +314/-0  extensions/shared/src/main/java/app/morphe/extension/music/patches/downloads/OfflineReplayHooks.java
A     main       +959/-0  extensions/shared/src/main/java/app/morphe/extension/music/patches/downloads/OfflineReplayLogic.java
A     main        +88/-0  extensions/shared/src/main/java/app/morphe/extension/music/patches/downloads/OfflineReplayResponse.java
A     main       +202/-0  extensions/shared/src/main/java/app/morphe/extension/music/patches/downloads/OfflineResponseTrim.java
A     main       +358/-0  extensions/shared/src/main/java/app/morphe/extension/music/patches/downloads/OfflineSourceStore.java
A     main       +145/-0  extensions/shared/src/main/java/app/morphe/extension/music/patches/downloads/OfflineStreamBrowse.java
A     main        +59/-0  extensions/shared/src/main/java/app/morphe/extension/music/patches/downloads/OfflineWatchCommand.java
A     main       +488/-0  extensions/shared/src/main/java/app/morphe/extension/music/patches/downloads/OfflineWatchMetadata.java
A     main       +315/-0  extensions/shared/src/main/java/app/morphe/extension/music/patches/downloads/OfflineWatchNext.java
A     main        +51/-0  extensions/shared/src/main/java/app/morphe/extension/music/patches/downloads/OnesieFallback.java
A     main        +27/-0  extensions/shared/src/main/java/app/morphe/extension/music/patches/downloads/OnesieFallbackLogic.java
A     main        +65/-0  extensions/shared/src/main/java/app/morphe/extension/music/patches/downloads/OnlineQueueCommand.java
A     main        +91/-0  extensions/shared/src/main/java/app/morphe/extension/music/patches/downloads/OnlineVideoHybrid.java
A     main       +131/-0  extensions/shared/src/main/java/app/morphe/extension/music/patches/downloads/OnlineVideoHybridLogic.java
A     main        +40/-0  extensions/shared/src/main/java/app/morphe/extension/music/patches/downloads/OnlineWatchCommand.java
A     main        +43/-0  extensions/shared/src/main/java/app/morphe/extension/music/patches/downloads/PageGeneration.java
A     main        +96/-0  extensions/shared/src/main/java/app/morphe/extension/music/patches/downloads/PageHosts.java
A     main        +92/-0  extensions/shared/src/main/java/app/morphe/extension/music/patches/downloads/PendingPlaybackRequests.java
A     main       +187/-0  extensions/shared/src/main/java/app/morphe/extension/music/patches/downloads/PillAvailability.java
A     main        +60/-0  extensions/shared/src/main/java/app/morphe/extension/music/patches/downloads/PillAvailabilityLogic.java
A     main        +48/-0  extensions/shared/src/main/java/app/morphe/extension/music/patches/downloads/PillPosition.java
A     main       +133/-0  extensions/shared/src/main/java/app/morphe/extension/music/patches/downloads/PillVideoSwitch.java
A     main       +123/-0  extensions/shared/src/main/java/app/morphe/extension/music/patches/downloads/PillVideoSwitchLogic.java
A     main        +27/-0  extensions/shared/src/main/java/app/morphe/extension/music/patches/downloads/PlaybackConnectionLoss.java
A     main       +214/-0  extensions/shared/src/main/java/app/morphe/extension/music/patches/downloads/PlaybackConnectivity.java
A     main        +37/-0  extensions/shared/src/main/java/app/morphe/extension/music/patches/downloads/PlaybackRequestIdentity.java
A     main       +312/-0  extensions/shared/src/main/java/app/morphe/extension/music/patches/downloads/PlaybackSourceInspector.java
A     main       +102/-0  extensions/shared/src/main/java/app/morphe/extension/music/patches/downloads/PlaybackSourceInspectorDialog.java
A     main        +57/-0  extensions/shared/src/main/java/app/morphe/extension/music/patches/downloads/PlaybackStreamState.java
A     main      +1457/-0  extensions/shared/src/main/java/app/morphe/extension/music/patches/downloads/PlayerFallback.java
A     main       +168/-0  extensions/shared/src/main/java/app/morphe/extension/music/patches/downloads/PlayerFallbackFuture.java
A     main        +97/-0  extensions/shared/src/main/java/app/morphe/extension/music/patches/downloads/PlayerFallbackLogic.java
A     main        +18/-0  extensions/shared/src/main/java/app/morphe/extension/music/patches/downloads/PlayerStreamFailure.java
A     main       +239/-0  extensions/shared/src/main/java/app/morphe/extension/music/patches/downloads/PlayerStreamRace.java
A     main       +363/-0  extensions/shared/src/main/java/app/morphe/extension/music/patches/downloads/PlaylistArtworkWire.java
M     main     +508/-185  extensions/shared/src/main/java/app/morphe/extension/music/patches/downloads/PlaylistDownloads.java
A     main       +126/-0  extensions/shared/src/main/java/app/morphe/extension/music/patches/downloads/PlaylistHeaderProgress.java
A     main       +246/-0  extensions/shared/src/main/java/app/morphe/extension/music/patches/downloads/PlaylistPage.java
A     main       +185/-0  extensions/shared/src/main/java/app/morphe/extension/music/patches/downloads/PlaylistPause.java
A     main       +715/-0  extensions/shared/src/main/java/app/morphe/extension/music/patches/downloads/PlaylistSync.java
A     main       +660/-0  extensions/shared/src/main/java/app/morphe/extension/music/patches/downloads/PlaylistSyncPage.java
A     main        +45/-0  extensions/shared/src/main/java/app/morphe/extension/music/patches/downloads/PlaylistSyncPlan.java
A     main        +91/-0  extensions/shared/src/main/java/app/morphe/extension/music/patches/downloads/PlaylistText.java
A     main       +125/-0  extensions/shared/src/main/java/app/morphe/extension/music/patches/downloads/PlaylistTransfer.java
A     main       +241/-0  extensions/shared/src/main/java/app/morphe/extension/music/patches/downloads/PlaylistWireTree.java
A     main        +74/-0  extensions/shared/src/main/java/app/morphe/extension/music/patches/downloads/ProtoWriter.java
A     main       +689/-0  extensions/shared/src/main/java/app/morphe/extension/music/patches/downloads/QueueAddTail.java
A     main       +696/-0  extensions/shared/src/main/java/app/morphe/extension/music/patches/downloads/QueueItems.java
A     main        +35/-0  extensions/shared/src/main/java/app/morphe/extension/music/patches/downloads/QueueLogBudget.java
A     main       +437/-0  extensions/shared/src/main/java/app/morphe/extension/music/patches/downloads/RawAudioFiles.java
A     main       +181/-0  extensions/shared/src/main/java/app/morphe/extension/music/patches/downloads/RawAudioStore.java
A     main       +349/-0  extensions/shared/src/main/java/app/morphe/extension/music/patches/downloads/ReconnectSurfaces.java
A     main       +341/-0  extensions/shared/src/main/java/app/morphe/extension/music/patches/downloads/ReconnectSurfacesLogic.java
A     main       +139/-0  extensions/shared/src/main/java/app/morphe/extension/music/patches/downloads/ReplayFuture.java
A     main        +71/-0  extensions/shared/src/main/java/app/morphe/extension/music/patches/downloads/ResponseFields.java
A     main        +52/-0  extensions/shared/src/main/java/app/morphe/extension/music/patches/downloads/RowEndCheck.java
A     main       +126/-0  extensions/shared/src/main/java/app/morphe/extension/music/patches/downloads/RowEndIndicators.java
A     main        +55/-0  extensions/shared/src/main/java/app/morphe/extension/music/patches/downloads/RowEndSlots.java
A     main        +31/-0  extensions/shared/src/main/java/app/morphe/extension/music/patches/downloads/SongDownloadRoute.java
A     main       +118/-0  extensions/shared/src/main/java/app/morphe/extension/music/patches/downloads/SongIdLookup.java
A     main       +179/-0  extensions/shared/src/main/java/app/morphe/extension/music/patches/downloads/SongIdResolver.java
A     main       +140/-0  extensions/shared/src/main/java/app/morphe/extension/music/patches/downloads/SourceHeader.java
A     main       +285/-0  extensions/shared/src/main/java/app/morphe/extension/music/patches/downloads/StreamDownloads.java
A     main       +321/-0  extensions/shared/src/main/java/app/morphe/extension/music/patches/downloads/StreamSwap.java
A     main        +84/-0  extensions/shared/src/main/java/app/morphe/extension/music/patches/downloads/StreamSwapDataSource.java
A     main       +163/-0  extensions/shared/src/main/java/app/morphe/extension/music/patches/downloads/StreamSwapLogic.java
A     main       +218/-0  extensions/shared/src/main/java/app/morphe/extension/music/patches/downloads/StreamSwapSources.java
A     main       +198/-0  extensions/shared/src/main/java/app/morphe/extension/music/patches/downloads/TapCommand.java
M     main       +20/-11  extensions/shared/src/main/java/app/morphe/extension/music/patches/downloads/TrackMetadata.java
A     main       +269/-0  extensions/shared/src/main/java/app/morphe/extension/music/patches/downloads/UpstreamProbe.java
A     main       +217/-0  extensions/shared/src/main/java/app/morphe/extension/music/patches/downloads/UpstreamVerdict.java
A     main        +90/-0  extensions/shared/src/main/java/app/morphe/extension/music/patches/downloads/VideoCopyAnswer.java
A     main       +378/-0  extensions/shared/src/main/java/app/morphe/extension/music/patches/downloads/VideoCopyDownloader.java
A     main       +543/-0  extensions/shared/src/main/java/app/morphe/extension/music/patches/downloads/VideoCopyFiles.java
A     main       +384/-0  extensions/shared/src/main/java/app/morphe/extension/music/patches/downloads/VideoCopyLogic.java
A     main       +239/-0  extensions/shared/src/main/java/app/morphe/extension/music/patches/downloads/VideoCopyStore.java
A     main       +138/-0  extensions/shared/src/main/java/app/morphe/extension/music/patches/downloads/VideoDecoderProbe.java
A     main        +29/-0  extensions/shared/src/main/java/app/morphe/extension/music/patches/downloads/VideoDecoders.java
A     main        +27/-0  extensions/shared/src/main/java/app/morphe/extension/music/patches/downloads/VideoDownloadQuality.java
A     main       +192/-0  extensions/shared/src/main/java/app/morphe/extension/music/patches/downloads/VideoFormats.java
A     main       +249/-0  extensions/shared/src/main/java/app/morphe/extension/music/patches/downloads/VideoPairingLogic.java
A     main       +258/-0  extensions/shared/src/main/java/app/morphe/extension/music/patches/downloads/WatchQueueLogic.java
A     main       +148/-0  extensions/shared/src/main/java/app/morphe/extension/music/patches/flyout/FlyoutDownloadEntry.java
A     main        +99/-0  extensions/shared/src/main/java/app/morphe/extension/music/patches/flyout/FlyoutDownloadItem.java
A     main       +242/-0  extensions/shared/src/main/java/app/morphe/extension/music/patches/flyout/FlyoutMenuScan.java
M     main        +14/-3  extensions/shared/src/main/java/app/morphe/extension/music/patches/flyout/ProtoMessage.java
A     main       +237/-0  extensions/shared/src/main/java/app/morphe/extension/music/patches/flyout/SongMenus.java
A     main       +126/-0  extensions/shared/src/main/java/app/morphe/extension/music/settings/preference/DownloadMethodPreference.java
A     main        +82/-0  extensions/shared/src/main/java/app/morphe/extension/music/settings/preference/OpenDownloadsPreference.java
A     main        +31/-0  extensions/shared/src/main/java/app/morphe/extension/music/settings/preference/PlaybackSourceInspectorPreference.java
A     main       +132/-0  extensions/shared/src/main/java/app/morphe/extension/music/settings/preference/StreamDownloadsPreference.java
A     test       +113/-0  extensions/shared/src/test/java/app/morphe/extension/music/patches/DeviceFilesSearchPatchTest.java
A     test       +139/-0  extensions/shared/src/test/java/app/morphe/extension/music/patches/downloads/AlbumOpeningLogicTest.java
A     test        +72/-0  extensions/shared/src/test/java/app/morphe/extension/music/patches/downloads/AlbumPageGuardTest.java
A     test       +206/-0  extensions/shared/src/test/java/app/morphe/extension/music/patches/downloads/AlbumPageIdentityTest.java
A     test       +155/-0  extensions/shared/src/test/java/app/morphe/extension/music/patches/downloads/AlbumPageResolverTest.java
A     test       +133/-0  extensions/shared/src/test/java/app/morphe/extension/music/patches/downloads/AlbumPlayingRowTest.java
A     test        +86/-0  extensions/shared/src/test/java/app/morphe/extension/music/patches/downloads/AlbumTrackNumbersTest.java
A     test       +452/-0  extensions/shared/src/test/java/app/morphe/extension/music/patches/downloads/AudioFirstLogicTest.java
A     test        +28/-0  extensions/shared/src/test/java/app/morphe/extension/music/patches/downloads/AudioLookupTest.java
A     test        +47/-0  extensions/shared/src/test/java/app/morphe/extension/music/patches/downloads/CoalescedRunnerTest.java
A     test        +80/-0  extensions/shared/src/test/java/app/morphe/extension/music/patches/downloads/ColdPlaylistExportTest.java
A     test       +402/-0  extensions/shared/src/test/java/app/morphe/extension/music/patches/downloads/CommandRewriteTest.java
A     test       +107/-0  extensions/shared/src/test/java/app/morphe/extension/music/patches/downloads/CopyOwnershipTest.java
A     test        +64/-0  extensions/shared/src/test/java/app/morphe/extension/music/patches/downloads/DeviceFileNotificationTest.java
A     test       +235/-0  extensions/shared/src/test/java/app/morphe/extension/music/patches/downloads/DeviceFileTagsTest.java
A     test       +328/-0  extensions/shared/src/test/java/app/morphe/extension/music/patches/downloads/DownloadCandidatesTest.java
A     test       +130/-0  extensions/shared/src/test/java/app/morphe/extension/music/patches/downloads/DownloadFormatsTest.java
A     test        +90/-0  extensions/shared/src/test/java/app/morphe/extension/music/patches/downloads/DownloadMethodMigrationTest.java
A     test        +74/-0  extensions/shared/src/test/java/app/morphe/extension/music/patches/downloads/DownloadModeTest.java
A     test       +148/-0  extensions/shared/src/test/java/app/morphe/extension/music/patches/downloads/DownloadRetryPlanTest.java
A     test        +48/-0  extensions/shared/src/test/java/app/morphe/extension/music/patches/downloads/DownloadedCheckTest.java
A     test        +30/-0  extensions/shared/src/test/java/app/morphe/extension/music/patches/downloads/DownloadedHeadersTest.java
A     test        +87/-0  extensions/shared/src/test/java/app/morphe/extension/music/patches/downloads/DownloadedModelsTest.java
A     test       +403/-0  extensions/shared/src/test/java/app/morphe/extension/music/patches/downloads/DownloadedRegistryTest.java
A     test       +412/-0  extensions/shared/src/test/java/app/morphe/extension/music/patches/downloads/DownloadsPageLogicTest.java
A     test        +76/-0  extensions/shared/src/test/java/app/morphe/extension/music/patches/downloads/ElementRowLayoutTest.java
A     test       +191/-0  extensions/shared/src/test/java/app/morphe/extension/music/patches/downloads/ExhaustedPlaybackTest.java
A     test       +106/-0  extensions/shared/src/test/java/app/morphe/extension/music/patches/downloads/HeaderDownloadStateTest.java
A     test        +84/-0  extensions/shared/src/test/java/app/morphe/extension/music/patches/downloads/HeaderPlaylistIdTest.java
A     test        +36/-0  extensions/shared/src/test/java/app/morphe/extension/music/patches/downloads/HeaderRemoveIconTest.java
A     test       +426/-0  extensions/shared/src/test/java/app/morphe/extension/music/patches/downloads/LibraryLandingLogicTest.java
A     test        +78/-0  extensions/shared/src/test/java/app/morphe/extension/music/patches/downloads/LibraryPlaylistIdTest.java
A     test       +111/-0  extensions/shared/src/test/java/app/morphe/extension/music/patches/downloads/LibraryRestoreLogicTest.java
A     test        +48/-0  extensions/shared/src/test/java/app/morphe/extension/music/patches/downloads/LiveTemplateLogicTest.java
A     test        +52/-0  extensions/shared/src/test/java/app/morphe/extension/music/patches/downloads/MusicEnglishStrings.java
A     test        +96/-0  extensions/shared/src/test/java/app/morphe/extension/music/patches/downloads/OfflineBackfillLogicTest.java
A     test       +191/-0  extensions/shared/src/test/java/app/morphe/extension/music/patches/downloads/OfflineBrowsePagesLogicTest.java
A     test       +211/-0  extensions/shared/src/test/java/app/morphe/extension/music/patches/downloads/OfflineCopyFilesTest.java
A     test        +90/-0  extensions/shared/src/test/java/app/morphe/extension/music/patches/downloads/OfflineCopyMetadataTest.java
A     test       +104/-0  extensions/shared/src/test/java/app/morphe/extension/music/patches/downloads/OfflineLibraryLogicTest.java
A     test       +151/-0  extensions/shared/src/test/java/app/morphe/extension/music/patches/downloads/OfflinePlayerMenuTest.java
A     test       +112/-0  extensions/shared/src/test/java/app/morphe/extension/music/patches/downloads/OfflinePlaylistArtworkTest.java
A     test       +507/-0  extensions/shared/src/test/java/app/morphe/extension/music/patches/downloads/OfflineQueueActionsTest.java
A     test        +58/-0  extensions/shared/src/test/java/app/morphe/extension/music/patches/downloads/OfflineQueueCommandTest.java
A     test       +797/-0  extensions/shared/src/test/java/app/morphe/extension/music/patches/downloads/OfflineReplayLogicTest.java
A     test       +164/-0  extensions/shared/src/test/java/app/morphe/extension/music/patches/downloads/OfflineReplayResponseTest.java
A     test       +308/-0  extensions/shared/src/test/java/app/morphe/extension/music/patches/downloads/OfflineResponseTrimTest.java
A     test       +210/-0  extensions/shared/src/test/java/app/morphe/extension/music/patches/downloads/OfflineSourceStoreTest.java
A     test       +349/-0  extensions/shared/src/test/java/app/morphe/extension/music/patches/downloads/OfflineWatchCommandTest.java
A     test       +571/-0  extensions/shared/src/test/java/app/morphe/extension/music/patches/downloads/OfflineWatchMetadataTest.java
A     test       +374/-0  extensions/shared/src/test/java/app/morphe/extension/music/patches/downloads/OfflineWatchNextTest.java
A     test       +155/-0  extensions/shared/src/test/java/app/morphe/extension/music/patches/downloads/OnesieFallbackLogicTest.java
A     test        +53/-0  extensions/shared/src/test/java/app/morphe/extension/music/patches/downloads/OnlineQueueCommandTest.java
A     test       +143/-0  extensions/shared/src/test/java/app/morphe/extension/music/patches/downloads/OnlineVideoHybridLogicTest.java
A     test        +74/-0  extensions/shared/src/test/java/app/morphe/extension/music/patches/downloads/OnlineWatchCommandTest.java
A     test        +50/-0  extensions/shared/src/test/java/app/morphe/extension/music/patches/downloads/PageGenerationTest.java
A     test       +105/-0  extensions/shared/src/test/java/app/morphe/extension/music/patches/downloads/PageHostsTest.java
A     test       +201/-0  extensions/shared/src/test/java/app/morphe/extension/music/patches/downloads/PendingPlaybackRequestsTest.java
A     test        +74/-0  extensions/shared/src/test/java/app/morphe/extension/music/patches/downloads/PillAvailabilityLogicTest.java
A     test        +54/-0  extensions/shared/src/test/java/app/morphe/extension/music/patches/downloads/PillPositionTest.java
A     test       +133/-0  extensions/shared/src/test/java/app/morphe/extension/music/patches/downloads/PillVideoSwitchLogicTest.java
A     test        +73/-0  extensions/shared/src/test/java/app/morphe/extension/music/patches/downloads/PlaybackRequestIdentityTest.java
A     test       +292/-0  extensions/shared/src/test/java/app/morphe/extension/music/patches/downloads/PlaybackSourceInspectorTest.java
A     test        +88/-0  extensions/shared/src/test/java/app/morphe/extension/music/patches/downloads/PlaybackStreamStateTest.java
A     test       +193/-0  extensions/shared/src/test/java/app/morphe/extension/music/patches/downloads/PlayerFallbackFutureTest.java
A     test       +131/-0  extensions/shared/src/test/java/app/morphe/extension/music/patches/downloads/PlayerFallbackLogicTest.java
A     test       +160/-0  extensions/shared/src/test/java/app/morphe/extension/music/patches/downloads/PlayerStreamRaceTest.java
A     test       +183/-0  extensions/shared/src/test/java/app/morphe/extension/music/patches/downloads/PlaylistArtworkWireTest.java
A     test       +185/-0  extensions/shared/src/test/java/app/morphe/extension/music/patches/downloads/PlaylistPageTest.java
A     test       +338/-0  extensions/shared/src/test/java/app/morphe/extension/music/patches/downloads/PlaylistSyncTest.java
A     test       +103/-0  extensions/shared/src/test/java/app/morphe/extension/music/patches/downloads/PlaylistTextTest.java
A     test       +203/-0  extensions/shared/src/test/java/app/morphe/extension/music/patches/downloads/PlaylistTransferTest.java
A     test       +131/-0  extensions/shared/src/test/java/app/morphe/extension/music/patches/downloads/PlaylistWireTreeTest.java
A     test        +87/-0  extensions/shared/src/test/java/app/morphe/extension/music/patches/downloads/ProtoFields.java
A     test       +619/-0  extensions/shared/src/test/java/app/morphe/extension/music/patches/downloads/QueueAddTailTest.java
A     test        +40/-0  extensions/shared/src/test/java/app/morphe/extension/music/patches/downloads/QueueLogBudgetTest.java
A     test       +473/-0  extensions/shared/src/test/java/app/morphe/extension/music/patches/downloads/RawAudioFilesTest.java
A     test        +61/-0  extensions/shared/src/test/java/app/morphe/extension/music/patches/downloads/RawAudioStoreTest.java
A     test       +242/-0  extensions/shared/src/test/java/app/morphe/extension/music/patches/downloads/ReconnectSurfacesLogicTest.java
A     test       +239/-0  extensions/shared/src/test/java/app/morphe/extension/music/patches/downloads/ReconnectSurfacesTest.java
A     test        +60/-0  extensions/shared/src/test/java/app/morphe/extension/music/patches/downloads/ReplayFutureTest.java
A     test        +56/-0  extensions/shared/src/test/java/app/morphe/extension/music/patches/downloads/ResponseFieldsTest.java
A     test        +50/-0  extensions/shared/src/test/java/app/morphe/extension/music/patches/downloads/RowEndSlotsTest.java
A     test       +129/-0  extensions/shared/src/test/java/app/morphe/extension/music/patches/downloads/SongIdResolverTest.java
A     test       +150/-0  extensions/shared/src/test/java/app/morphe/extension/music/patches/downloads/StreamDownloadsTest.java
A     test       +260/-0  extensions/shared/src/test/java/app/morphe/extension/music/patches/downloads/StreamSwapLogicTest.java
A     test       +149/-0  extensions/shared/src/test/java/app/morphe/extension/music/patches/downloads/StreamSwapProtoTest.java
A     test       +197/-0  extensions/shared/src/test/java/app/morphe/extension/music/patches/downloads/StreamSwapSourcesTest.java
A     test       +126/-0  extensions/shared/src/test/java/app/morphe/extension/music/patches/downloads/TapCommandTest.java
A     test       +195/-0  extensions/shared/src/test/java/app/morphe/extension/music/patches/downloads/UncachedPendingPlaybackTest.java
A     test       +356/-0  extensions/shared/src/test/java/app/morphe/extension/music/patches/downloads/UpstreamVerdictTest.java
A     test       +136/-0  extensions/shared/src/test/java/app/morphe/extension/music/patches/downloads/VideoCopyAnswerTest.java
A     test       +393/-0  extensions/shared/src/test/java/app/morphe/extension/music/patches/downloads/VideoCopyFilesTest.java
A     test       +458/-0  extensions/shared/src/test/java/app/morphe/extension/music/patches/downloads/VideoCopyLogicTest.java
A     test       +218/-0  extensions/shared/src/test/java/app/morphe/extension/music/patches/downloads/VideoPairingLogicTest.java
A     test       +183/-0  extensions/shared/src/test/java/app/morphe/extension/music/patches/downloads/WatchQueueLogicTest.java
A     test       +349/-0  extensions/shared/src/test/java/app/morphe/extension/music/patches/flyout/FlyoutMenuScanTest.java
A     test           bin  extensions/shared/src/test/resources/albumheader/public-album-8.12.54-header.pb
A     test           bin  extensions/shared/src/test/resources/albumheader/public-album-8.28.54-header.pb
A     test           bin  extensions/shared/src/test/resources/albumheader/public-album-8.30.54-header.pb
A     test           bin  extensions/shared/src/test/resources/albumheader/public-album-9.15.51-header.pb
A     test           bin  extensions/shared/src/test/resources/albumheader/public-album-9.40.51-header.pb
A     test           bin  extensions/shared/src/test/resources/albumheader/public-album-9.45.51-header.pb
A     test       +394/-0  extensions/shared/src/test/resources/albumresolve/playlist-response.json
A     main       +124/-0  patches/src/main/kotlin/app/morphe/patches/music/flyoutmenu/components/FlyoutDownloadItemInstaller.kt
A     main       +840/-0  patches/src/main/kotlin/app/morphe/patches/music/interaction/downloads/AudioFirstInstaller.kt
A     main        +82/-0  patches/src/main/kotlin/app/morphe/patches/music/interaction/downloads/DeviceLibraryInstaller.kt
A     main        +27/-0  patches/src/main/kotlin/app/morphe/patches/music/interaction/downloads/DownloadKeepAliveFingerprints.kt
A     main       +127/-0  patches/src/main/kotlin/app/morphe/patches/music/interaction/downloads/DownloadKeepAliveInstaller.kt
A     main       +193/-0  patches/src/main/kotlin/app/morphe/patches/music/interaction/downloads/DownloadedMarkersInstaller.kt
A     main       +168/-0  patches/src/main/kotlin/app/morphe/patches/music/interaction/downloads/DownloadsPageRefreshInstaller.kt
M     main      +143/-67  patches/src/main/kotlin/app/morphe/patches/music/interaction/downloads/DownloadsPatch.kt
M     main        +0/-58  patches/src/main/kotlin/app/morphe/patches/music/interaction/downloads/Fingerprints.kt
A     main      +1158/-0  patches/src/main/kotlin/app/morphe/patches/music/interaction/downloads/LibraryLandingInstaller.kt
A     main       +276/-0  patches/src/main/kotlin/app/morphe/patches/music/interaction/downloads/LibraryRestoreInstaller.kt
D     main       +0/-283  patches/src/main/kotlin/app/morphe/patches/music/interaction/downloads/NativeDownloadsPatch.kt
D     main       +0/-139  patches/src/main/kotlin/app/morphe/patches/music/interaction/downloads/NativeFingerprints.kt
A     main       +102/-0  patches/src/main/kotlin/app/morphe/patches/music/interaction/downloads/NativeQueueBatch.kt
A     main       +614/-0  patches/src/main/kotlin/app/morphe/patches/music/interaction/downloads/NavigationFallbackInstaller.kt
A     main       +412/-0  patches/src/main/kotlin/app/morphe/patches/music/interaction/downloads/OfflinePlayerActionsInstaller.kt
A     main       +736/-0  patches/src/main/kotlin/app/morphe/patches/music/interaction/downloads/OfflineQueueActionsInstaller.kt
A     main      +1326/-0  patches/src/main/kotlin/app/morphe/patches/music/interaction/downloads/OfflineReplayInstaller.kt
A     main        +66/-0  patches/src/main/kotlin/app/morphe/patches/music/interaction/downloads/OnesieFallbackInstaller.kt
A     main       +114/-0  patches/src/main/kotlin/app/morphe/patches/music/interaction/downloads/OnesieReaderInstaller.kt
A     main       +304/-0  patches/src/main/kotlin/app/morphe/patches/music/interaction/downloads/OnesieTransportInstaller.kt
A     main       +129/-0  patches/src/main/kotlin/app/morphe/patches/music/interaction/downloads/PlayRecoveryInstaller.kt
A     main       +105/-0  patches/src/main/kotlin/app/morphe/patches/music/interaction/downloads/PlaybackRequestIdentityInstaller.kt
A     main       +431/-0  patches/src/main/kotlin/app/morphe/patches/music/interaction/downloads/PlaybackSourceInspectorInstaller.kt
A     main        +97/-0  patches/src/main/kotlin/app/morphe/patches/music/interaction/downloads/PlaybackSourceInspectorSettings.kt
A     main       +178/-0  patches/src/main/kotlin/app/morphe/patches/music/interaction/downloads/PlayerFallbackInstaller.kt
A     main       +130/-0  patches/src/main/kotlin/app/morphe/patches/music/interaction/downloads/PlayerStreamRaceInstaller.kt
A     main       +287/-0  patches/src/main/kotlin/app/morphe/patches/music/interaction/downloads/PlayerTransportInstaller.kt
A     main       +308/-0  patches/src/main/kotlin/app/morphe/patches/music/interaction/downloads/PureSongMenuLookup.kt
A     main       +263/-0  patches/src/main/kotlin/app/morphe/patches/music/interaction/downloads/QueueAddTailInstaller.kt
A     main       +270/-0  patches/src/main/kotlin/app/morphe/patches/music/interaction/downloads/ReconnectSurfacesInstaller.kt
A     main       +130/-0  patches/src/main/kotlin/app/morphe/patches/music/interaction/downloads/RegisterLiveness.kt
A     main       +166/-0  patches/src/main/kotlin/app/morphe/patches/music/interaction/downloads/SavedPlaylistModelInstaller.kt
A     main       +610/-0  patches/src/main/kotlin/app/morphe/patches/music/interaction/downloads/SavedPlaylistShuffleInstaller.kt
A     main       +279/-0  patches/src/main/kotlin/app/morphe/patches/music/interaction/downloads/SongMenuInstaller.kt
A     main       +116/-0  patches/src/main/kotlin/app/morphe/patches/music/interaction/downloads/SongMenuPresentation.kt
A     main        +89/-0  patches/src/main/kotlin/app/morphe/patches/music/interaction/downloads/StreamSwapFingerprints.kt
A     main        +74/-0  patches/src/main/kotlin/app/morphe/patches/music/interaction/downloads/StreamSwapGuardInstaller.kt
A     main       +462/-0  patches/src/main/kotlin/app/morphe/patches/music/interaction/downloads/StreamSwapInstaller.kt
A     main       +232/-0  patches/src/main/kotlin/app/morphe/patches/music/interaction/downloads/StreamSwapLocalSourceInstaller.kt
A     main       +649/-0  patches/src/main/kotlin/app/morphe/patches/music/interaction/downloads/WatchMetadataInstaller.kt
M     main        +20/-4  patches/src/main/kotlin/app/morphe/patches/music/utils/gms/DeviceFilesSearchFix.kt
A     test       +179/-0  patches/src/test/kotlin/app/morphe/patches/music/interaction/downloads/RegisterLivenessTest.kt
A     test       +103/-0  patches/src/test/kotlin/app/morphe/patches/music/interaction/downloads/SavedPlayerFactoryTest.kt
```

</details>

<details><summary>YouTube downloader, offline player and export — 106 files</summary>

```text
A     main       +190/-0  extensions/offline-player/build.gradle.kts
A     main         +7/-0  extensions/offline-player/src/main/AndroidManifest.xml
A     main       +170/-0  extensions/offline-player/src/main/java/app/morphe/extension/youtube/patches/general/offline/OfflinePcmPlayer.java
A     test        +85/-0  extensions/offline-player/src/test/java/app/morphe/extension/youtube/patches/general/offline/OfflinePcmRateTest.java
A     main       +382/-0  extensions/shared/src/main/java/app/morphe/extension/shared/downloads/PortableExport.java
A     main       +312/-0  extensions/shared/src/main/java/app/morphe/extension/shared/downloads/PortableExportDialog.java
D     main       +0/-501  extensions/shared/src/main/java/app/morphe/extension/shared/patches/BaseInAppDownloadsPatch.java
D     main       +0/-873  extensions/shared/src/main/java/app/morphe/extension/youtube/patches/InAppDownloadsPatch.java
M     main       +15/-13  extensions/shared/src/main/java/app/morphe/extension/youtube/patches/PostImageDownloadPatch.java
M     main      +113/-54  extensions/shared/src/main/java/app/morphe/extension/youtube/patches/general/DownloadActionsPatch.java
A     main       +114/-0  extensions/shared/src/main/java/app/morphe/extension/youtube/patches/general/ExternalDownloaderQuickMenu.java
M     main        +13/-2  extensions/shared/src/main/java/app/morphe/extension/youtube/patches/general/offline/Mp4Merger.java
A     main        +78/-0  extensions/shared/src/main/java/app/morphe/extension/youtube/patches/general/offline/OfflineBatchSubtitles.java
A     main       +110/-0  extensions/shared/src/main/java/app/morphe/extension/youtube/patches/general/offline/OfflineCaptionChoices.java
A     main        +92/-0  extensions/shared/src/main/java/app/morphe/extension/youtube/patches/general/offline/OfflineCaptionTranslationSession.java
A     main       +366/-0  extensions/shared/src/main/java/app/morphe/extension/youtube/patches/general/offline/OfflineCaptions.java
A     main       +175/-0  extensions/shared/src/main/java/app/morphe/extension/youtube/patches/general/offline/OfflineCodecs.java
A     main        +94/-0  extensions/shared/src/main/java/app/morphe/extension/youtube/patches/general/offline/OfflineCueFile.java
A     main       +313/-0  extensions/shared/src/main/java/app/morphe/extension/youtube/patches/general/offline/OfflineDownloadTransfer.java
M     main    +1146/-351  extensions/shared/src/main/java/app/morphe/extension/youtube/patches/general/offline/OfflineDownloader.java
A     main       +112/-0  extensions/shared/src/main/java/app/morphe/extension/youtube/patches/general/offline/OfflineExportPlaylists.java
A     main       +103/-0  extensions/shared/src/main/java/app/morphe/extension/youtube/patches/general/offline/OfflineFileNames.java
M     main     +377/-125  extensions/shared/src/main/java/app/morphe/extension/youtube/patches/general/offline/OfflineFormats.java
A     main        +97/-0  extensions/shared/src/main/java/app/morphe/extension/youtube/patches/general/offline/OfflineFullscreenSwipe.kt
A     main       +326/-0  extensions/shared/src/main/java/app/morphe/extension/youtube/patches/general/offline/OfflineHls.java
A     main        +66/-0  extensions/shared/src/main/java/app/morphe/extension/youtube/patches/general/offline/OfflineHlsIdentity.java
M     main       +24/-11  extensions/shared/src/main/java/app/morphe/extension/youtube/patches/general/offline/OfflineIndex.java
M     main     +422/-106  extensions/shared/src/main/java/app/morphe/extension/youtube/patches/general/offline/OfflineLibraryScreen.java
M     main      +150/-34  extensions/shared/src/main/java/app/morphe/extension/youtube/patches/general/offline/OfflineMediaStore.java
M     main       +62/-22  extensions/shared/src/main/java/app/morphe/extension/youtube/patches/general/offline/OfflineNotifications.java
A     main       +160/-0  extensions/shared/src/main/java/app/morphe/extension/youtube/patches/general/offline/OfflineOptions.java
A     main        +28/-0  extensions/shared/src/main/java/app/morphe/extension/youtube/patches/general/offline/OfflinePickerLayout.java
M     main      +388/-80  extensions/shared/src/main/java/app/morphe/extension/youtube/patches/general/offline/OfflinePickerSheet.java
A     main        +34/-0  extensions/shared/src/main/java/app/morphe/extension/youtube/patches/general/offline/OfflinePlaybackEngine.java
A     main        +61/-0  extensions/shared/src/main/java/app/morphe/extension/youtube/patches/general/offline/OfflinePlaybackOptions.java
M     main     +366/-117  extensions/shared/src/main/java/app/morphe/extension/youtube/patches/general/offline/OfflinePlayer.java
M     main      +457/-66  extensions/shared/src/main/java/app/morphe/extension/youtube/patches/general/offline/OfflinePlayerScreen.java
A     main       +223/-0  extensions/shared/src/main/java/app/morphe/extension/youtube/patches/general/offline/OfflinePlaylist.java
A     main        +63/-0  extensions/shared/src/main/java/app/morphe/extension/youtube/patches/general/offline/OfflinePlaylistDuration.java
A     main       +290/-0  extensions/shared/src/main/java/app/morphe/extension/youtube/patches/general/offline/OfflinePlaylistPicker.java
A     main        +95/-0  extensions/shared/src/main/java/app/morphe/extension/youtube/patches/general/offline/OfflinePlaylistSelection.java
M     main      +159/-16  extensions/shared/src/main/java/app/morphe/extension/youtube/patches/general/offline/OfflineScreens.java
A     main        +80/-0  extensions/shared/src/main/java/app/morphe/extension/youtube/patches/general/offline/OfflineSeekbarProgress.java
M     main        +12/-2  extensions/shared/src/main/java/app/morphe/extension/youtube/patches/general/offline/OfflineServiceHooks.java
A     main       +111/-0  extensions/shared/src/main/java/app/morphe/extension/youtube/patches/general/offline/OfflineSponsorSegments.java
A     main       +189/-0  extensions/shared/src/main/java/app/morphe/extension/youtube/patches/general/offline/OfflineStreamHttp.java
A     main       +468/-0  extensions/shared/src/main/java/app/morphe/extension/youtube/patches/general/offline/OfflineStreamSource.java
A     main       +201/-0  extensions/shared/src/main/java/app/morphe/extension/youtube/patches/general/offline/OfflineSubtitle.java
A     main       +461/-0  extensions/shared/src/main/java/app/morphe/extension/youtube/patches/general/offline/OfflineSubtitleOverlay.java
A     main       +131/-0  extensions/shared/src/main/java/app/morphe/extension/youtube/patches/general/offline/OfflineSubtitlePicker.java
A     main       +133/-0  extensions/shared/src/main/java/app/morphe/extension/youtube/patches/general/offline/OfflineSubtitleStyle.java
A     main       +235/-0  extensions/shared/src/main/java/app/morphe/extension/youtube/patches/general/offline/OfflineSwipeControls.kt
A     main       +161/-0  extensions/shared/src/main/java/app/morphe/extension/youtube/patches/general/offline/OfflineThumbnails.java
A     main       +314/-0  extensions/shared/src/main/java/app/morphe/extension/youtube/patches/general/offline/OfflineTransferControl.java
M     main       +128/-4  extensions/shared/src/main/java/app/morphe/extension/youtube/patches/general/offline/OfflineUi.java
M     main        +67/-4  extensions/shared/src/main/java/app/morphe/extension/youtube/patches/general/offline/OfflineVideo.java
A     main       +319/-0  extensions/shared/src/main/java/app/morphe/extension/youtube/patches/general/offline/OfflineVoiceOver.java
A     main        +50/-0  extensions/shared/src/main/java/app/morphe/extension/youtube/patches/general/offline/OfflineWatchProbe.java
A     main       +112/-0  extensions/shared/src/main/java/app/morphe/extension/youtube/patches/general/offline/OfflineWatchSurfaceCallback.java
M     main        +16/-0  extensions/shared/src/main/java/app/morphe/extension/youtube/patches/overlaybutton/ExternalDownloadButton.kt
M     main         +4/-0  extensions/shared/src/main/java/app/morphe/extension/youtube/settings/preference/ExternalDownloaderPlaylistPreference.java
M     main         +4/-0  extensions/shared/src/main/java/app/morphe/extension/youtube/settings/preference/ExternalDownloaderVideoLongPressPreference.java
M     main         +4/-0  extensions/shared/src/main/java/app/morphe/extension/youtube/settings/preference/ExternalDownloaderVideoPreference.java
D     main       +0/-253  extensions/shared/src/main/proto/app/morphe/extension/shared/innertube/offline.proto
D     main        +0/-33  extensions/shared/src/main/proto/app/morphe/extension/shared/innertube/saved_video.proto
A     test       +367/-0  extensions/shared/src/test/java/app/morphe/extension/shared/downloads/PortableExportTest.java
A     test       +165/-0  extensions/shared/src/test/java/app/morphe/extension/youtube/patches/general/offline/OfflineAudioTracksTest.java
A     test        +85/-0  extensions/shared/src/test/java/app/morphe/extension/youtube/patches/general/offline/OfflineBatchSubtitlesTest.java
A     test       +125/-0  extensions/shared/src/test/java/app/morphe/extension/youtube/patches/general/offline/OfflineCaptionChoicesTest.java
A     test       +117/-0  extensions/shared/src/test/java/app/morphe/extension/youtube/patches/general/offline/OfflineCaptionTouchTest.java
A     test        +61/-0  extensions/shared/src/test/java/app/morphe/extension/youtube/patches/general/offline/OfflineCueFileTest.java
A     test       +223/-0  extensions/shared/src/test/java/app/morphe/extension/youtube/patches/general/offline/OfflineDownloadArtworkTest.java
A     test       +552/-0  extensions/shared/src/test/java/app/morphe/extension/youtube/patches/general/offline/OfflineDownloadTransferTest.java
A     test        +99/-0  extensions/shared/src/test/java/app/morphe/extension/youtube/patches/general/offline/OfflineFileNamesTest.java
A     test       +204/-0  extensions/shared/src/test/java/app/morphe/extension/youtube/patches/general/offline/OfflineFullscreenSwipeTest.java
A     test        +73/-0  extensions/shared/src/test/java/app/morphe/extension/youtube/patches/general/offline/OfflineHlsIdentityTest.java
A     test        +47/-0  extensions/shared/src/test/java/app/morphe/extension/youtube/patches/general/offline/OfflinePickerLayoutTest.java
A     test       +138/-0  extensions/shared/src/test/java/app/morphe/extension/youtube/patches/general/offline/OfflinePlaybackOptionsTest.java
A     test        +45/-0  extensions/shared/src/test/java/app/morphe/extension/youtube/patches/general/offline/OfflinePlaylistDurationTest.java
A     test        +85/-0  extensions/shared/src/test/java/app/morphe/extension/youtube/patches/general/offline/OfflinePlaylistSelectionTest.java
A     test        +94/-0  extensions/shared/src/test/java/app/morphe/extension/youtube/patches/general/offline/OfflinePlaylistTest.java
A     test       +123/-0  extensions/shared/src/test/java/app/morphe/extension/youtube/patches/general/offline/OfflineSponsorSegmentsTest.java
A     test       +320/-0  extensions/shared/src/test/java/app/morphe/extension/youtube/patches/general/offline/OfflineStreamHttpTest.java
A     test       +162/-0  extensions/shared/src/test/java/app/morphe/extension/youtube/patches/general/offline/OfflineSubtitleStyleTest.java
A     test       +184/-0  extensions/shared/src/test/java/app/morphe/extension/youtube/patches/general/offline/OfflineSubtitleTest.java
A     test        +60/-0  extensions/shared/src/test/java/app/morphe/extension/youtube/patches/general/offline/OfflineVoiceOverTest.java
A     test        +61/-0  extensions/shared/src/test/java/app/morphe/extension/youtube/patches/general/offline/OfflineWatchProbeTest.java
A     test        +95/-0  extensions/shared/src/test/java/app/morphe/extension/youtube/patches/general/offline/OfflineWatchProgressiveRouteTest.java
A     test       +187/-0  extensions/shared/src/test/java/app/morphe/extension/youtube/patches/general/offline/OfflineWatchSurfaceCallbackTest.java
A     main        +15/-0  patches/src/main/kotlin/app/morphe/patches/shared/misc/portableexport/PortableExportResources.kt
M     main     +124/-168  patches/src/main/kotlin/app/morphe/patches/youtube/general/downloads/DownloadActionsPatch.kt
M     main         +8/-0  patches/src/main/kotlin/app/morphe/patches/youtube/general/downloads/Fingerprints.kt
A     main       +239/-0  patches/src/main/kotlin/app/morphe/patches/youtube/general/downloads/VideoFlyoutMenuHookPatch.kt
D     main       +0/-617  patches/src/main/kotlin/app/morphe/patches/youtube/general/downloads/native/Fingerprints.kt
D     main       +0/-581  patches/src/main/kotlin/app/morphe/patches/youtube/general/downloads/native/NativeDownloadsPatch.kt
D     main       +0/-289  patches/src/main/kotlin/app/morphe/patches/youtube/general/downloads/native/OfflineDownloadResume.kt
A     main        +37/-0  patches/src/main/resources/shared/portableexport/values/strings.xml
A     main        +37/-0  patches/src/main/resources/youtube/playericons/drawable/morphe_player_download_fluent.xml
A     main        +52/-0  patches/src/main/resources/youtube/playericons/drawable/morphe_player_download_ionicons.xml
A     main        +37/-0  patches/src/main/resources/youtube/playericons/drawable/morphe_player_download_phosphor.xml
A     main        +41/-0  patches/src/main/resources/youtube/playericons/drawable/morphe_player_download_phosphor_duotone.xml
A     main        +37/-0  patches/src/main/resources/youtube/playericons/drawable/morphe_player_download_phosphor_fill.xml
A     main        +37/-0  patches/src/main/resources/youtube/playericons/drawable/morphe_player_download_phosphor_light.xml
A     main        +29/-0  patches/src/main/resources/youtube/playericons/drawable/morphe_player_download_sharp.xml
A     main        +13/-0  patches/src/main/resources/youtube/settings/drawable/revanced_offline_download.xml
A     test        +31/-0  tests/portable-export/README.md
```

</details>

<details><summary>Music Android Auto and offline Auto surfaces — 51 files</summary>

```text
A     main       +536/-0  extensions/shared/src/main/java/app/morphe/extension/music/patches/androidauto/AndroidAutoBrowseResponseParser.java
A     main       +415/-0  extensions/shared/src/main/java/app/morphe/extension/music/patches/androidauto/AndroidAutoDownloadsArtwork.java
A     main       +117/-0  extensions/shared/src/main/java/app/morphe/extension/music/patches/androidauto/AndroidAutoDownloadsArtworkData.java
A     main       +138/-0  extensions/shared/src/main/java/app/morphe/extension/music/patches/androidauto/AndroidAutoDownloadsData.java
A     main       +215/-0  extensions/shared/src/main/java/app/morphe/extension/music/patches/androidauto/AndroidAutoDownloadsFolder.java
A     main      +1933/-0  extensions/shared/src/main/java/app/morphe/extension/music/patches/androidauto/AndroidAutoPatch.java
A     main        +45/-0  extensions/shared/src/main/java/app/morphe/extension/music/patches/androidauto/AndroidAutoPlaylistAccount.java
A     main       +119/-0  extensions/shared/src/main/java/app/morphe/extension/music/patches/androidauto/AndroidAutoPlaylistCatalog.java
A     main       +175/-0  extensions/shared/src/main/java/app/morphe/extension/music/patches/androidauto/AndroidAutoPlaylistChildren.java
A     main       +312/-0  extensions/shared/src/main/java/app/morphe/extension/music/patches/androidauto/AndroidAutoPlaylistFolder.java
A     main        +98/-0  extensions/shared/src/main/java/app/morphe/extension/music/patches/androidauto/AndroidAutoPlaylistTrackStore.java
A     main       +107/-0  extensions/shared/src/main/java/app/morphe/extension/music/patches/androidauto/AndroidAutoPlaylists.java
A     main       +272/-0  extensions/shared/src/main/java/app/morphe/extension/music/patches/androidauto/AndroidAutoSearchPatch.java
A     main       +285/-0  extensions/shared/src/main/java/app/morphe/extension/music/patches/androidauto/AndroidAutoSearchResponseParser.java
A     main       +229/-0  extensions/shared/src/main/java/app/morphe/extension/music/patches/androidauto/AndroidAutoSettingsTab.java
A     main        +88/-0  extensions/shared/src/main/java/app/morphe/extension/music/patches/androidauto/AndroidAutoStreamArtwork.java
A     main        +93/-0  extensions/shared/src/main/java/app/morphe/extension/music/patches/androidauto/AndroidAutoStreamArtworkData.java
A     main        +57/-0  extensions/shared/src/main/java/app/morphe/extension/music/patches/androidauto/AndroidAutoStreamPlayback.java
A     main        +46/-0  extensions/shared/src/main/java/app/morphe/extension/music/patches/androidauto/AndroidAutoTabType.java
A     main        +64/-0  extensions/shared/src/main/java/app/morphe/extension/music/patches/androidauto/AndroidAutoTrackPages.java
R062  main        +56/-4  extensions/shared/src/main/java/app/morphe/extension/music/patches/ProtoMessage.java -> extensions/shared/src/main/java/app/morphe/extension/music/patches/androidauto/ProtoMessage.java
A     main       +354/-0  extensions/shared/src/main/java/app/morphe/extension/music/patches/downloads/AndroidAutoQueue.java
A     test        +92/-0  extensions/shared/src/test/java/app/morphe/extension/music/patches/androidauto/AndroidAutoDownloadsArtworkDataTest.java
A     test       +109/-0  extensions/shared/src/test/java/app/morphe/extension/music/patches/androidauto/AndroidAutoDownloadsDataTest.java
A     test       +105/-0  extensions/shared/src/test/java/app/morphe/extension/music/patches/androidauto/AndroidAutoPlaylistCatalogTest.java
A     test       +208/-0  extensions/shared/src/test/java/app/morphe/extension/music/patches/androidauto/AndroidAutoPlaylistChildrenTest.java
A     test       +208/-0  extensions/shared/src/test/java/app/morphe/extension/music/patches/androidauto/AndroidAutoPlaylistParserTest.java
A     test        +74/-0  extensions/shared/src/test/java/app/morphe/extension/music/patches/androidauto/AndroidAutoPlaylistTrackStoreTest.java
A     test       +102/-0  extensions/shared/src/test/java/app/morphe/extension/music/patches/androidauto/AndroidAutoPlaylistsTest.java
A     test       +102/-0  extensions/shared/src/test/java/app/morphe/extension/music/patches/androidauto/AndroidAutoSelectedTabTest.java
A     test        +91/-0  extensions/shared/src/test/java/app/morphe/extension/music/patches/androidauto/AndroidAutoStreamArtworkDataTest.java
A     test       +138/-0  extensions/shared/src/test/java/app/morphe/extension/music/patches/androidauto/AndroidAutoStreamPlaybackTest.java
A     test        +72/-0  extensions/shared/src/test/java/app/morphe/extension/music/patches/androidauto/AndroidAutoTabTypeTest.java
A     test       +106/-0  extensions/shared/src/test/java/app/morphe/extension/music/patches/androidauto/AndroidAutoTrackPagesTest.java
A     test        +69/-0  extensions/shared/src/test/java/app/morphe/extension/music/patches/downloads/AndroidAutoQueueTest.java
A     test           bin  extensions/shared/src/test/resources/androidauto/related-playlists-continuation-9.45.51.pb
A     main        +29/-0  extensions/shared/stub/src/main/java/android/support/v4/media/MediaBrowserCompat.java
A     main        +20/-0  extensions/shared/stub/src/main/java/android/support/v4/media/MediaDescriptionCompat.java
A     main         +7/-0  extensions/shared/stub/src/main/java/androidx/car/app/IOnDoneCallback.java
A     main         +6/-0  extensions/shared/stub/src/main/java/androidx/car/app/model/CarText.java
A     main        +10/-0  extensions/shared/stub/src/main/java/androidx/car/app/model/IOnCheckedChangeListener.java
A     main        +11/-0  extensions/shared/stub/src/main/java/androidx/car/app/model/ItemList.java
A     main         +9/-0  extensions/shared/stub/src/main/java/androidx/car/app/model/ListTemplate.java
A     main        +19/-0  extensions/shared/stub/src/main/java/androidx/car/app/model/Row.java
A     main         +9/-0  extensions/shared/stub/src/main/java/androidx/car/app/model/Toggle.java
A     main      +1346/-0  patches/src/main/kotlin/app/morphe/patches/music/misc/androidauto/AndroidAutoPatch.kt
A     main       +198/-0  patches/src/main/kotlin/app/morphe/patches/music/misc/androidauto/AndroidAutoSearchPatch.kt
A     main       +165/-0  patches/src/main/kotlin/app/morphe/patches/music/misc/androidauto/AndroidAutoSettingsTab.kt
A     main       +207/-0  patches/src/main/kotlin/app/morphe/patches/music/misc/androidauto/AutoQueueInstaller.kt
A     main       +663/-0  patches/src/main/kotlin/app/morphe/patches/music/misc/androidauto/Fingerprints.kt
A     main        +40/-0  patches/src/main/kotlin/app/morphe/patches/music/misc/androidauto/PlaylistAccount.kt
```

</details>

