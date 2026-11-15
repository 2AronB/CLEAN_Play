# CLEAN Play — decisions

Statuses: **Owner direction** (stated by the owner in the 2026-11-15 ideation
notes; part of a draft baseline that is not yet approved as a whole),
**Proposed** (recommendation, undecided), **Approved** (explicit owner approval, quoted).

| ID | Date | Decision | Status | Notes / alternatives |
|---|---|---|---|---|
| D-001 | 2026-11-15 | Free; no ads, subscriptions, accounts, tracking or artificial gameplay limits. | Owner direction | CLEAN family rule. |
| D-002 | 2026-11-15 | Fully local multiplayer between phones; no server, cloud service or internet requirement. | Owner direction | Transport undecided (PRODUCT Q-2). |
| D-003 | 2026-11-15 | One app with a shared framework (lobby, identities, phases, messaging, timers, scoring, results); games plug in. | Owner direction | Alternative: separate app per game — rejected by the modular principle. |
| D-004 | 2026-11-15 | Game rules and authoritative state are separate from UI. | Owner direction | |
| D-005 | 2026-11-15 | Build the shell first, then a small Defuse vertical slice; a simple card game second. | Proposed | From the ideation notes' recommendation; owner to confirm. |
| D-006 | 2026-11-15 | A simulated multi-player debug mode on one machine precedes real networking. | Owner direction | "Acceptable" for early development. |
| D-007 | 2026-11-15 | Do not build Heist yet; keep the architecture compatible with it. | Owner direction | |
| D-008 | 2026-11-15 | Host device is authoritative; other devices send intents and receive only their own view. | Proposed | Alternative: peer-to-peer shared state — more complex, leaks secrets. |
| D-009 | 2026-11-15 | Project is in discovery; no application code authorized. | Current state | Per the starter kit process. |
| D-010 | 2026-11-15 | Android only for now; no iPhone support. | Owner decision | Owner: the Apple developer fee ($100/year) is "a bit too steep for free games". "For now" — may be revisited; do not add cross-platform machinery in anticipation. |
| D-011 | 2026-11-15 | Stack: Kotlin + Jetpack Compose, as in the other CLEAN apps. | Proposed | Follows from D-010. |
| D-012 | 2026-11-15 | Local transport: plan around Nearby Connections (star, host in the middle). | Owner decision | Owner chose "Nearby Connections" over same-Wi-Fi sockets. This sets the direction only: the library and its permissions are not yet approved — exact list (verified against Google's docs 2026-11-15) is in PLAN and awaits approval. |
| D-013 | 2026-11-15 | Distribution target: Google Play. | Owner decision | Build with Play requirements in mind (permission justifications, data-safety form, privacy policy, target SDK). Does not authorize publishing or any release step. |
| D-014 | 2026-11-15 | Defuse supports 2 players (one operator, one instruction-holder) up to 8. | Owner decision | Owner: "Yes, support two". |
| D-015 | 2026-11-15 | Defuse first-mission details (panel types, timer, mistakes, difficulty): see PRODUCT "Defuse design". | Proposed | Owner asked to change only the roles (D-016); the rest is not yet explicitly approved. |
| D-016 | 2026-11-15 | Defuse roles: everyone operates — each phone has one panel plus the rules for another player's panel; no single operator. | Owner decision | Owner chose "Everyone operates" over one operator, scaling operators, or advisors sharing all rules. Replaces operator rotation with a reshuffle each game. |
| D-017 | 2026-11-15 | Defuse group scaling: split rules, cross-panel facts, device-wide facts, joint actions and surprises, added as player count rises. | Owner decision ("Yes, adopt it") | Thresholds per player count are starting points to tune in playtesting. Answers owner requirement R-012 ("not just a 4x of the 2 person game… chaotic shouting"). See PRODUCT "Defuse design". |
| D-018 | 2026-11-15 | Build order: networking first, then shell, then Defuse. Supersedes D-005's order. | Owner decision | Owner: "All of the game relies on the networking." An in-memory fake transport is still kept for automated tests. |
| D-019 | 2026-11-15 | Colour is used freely in puzzles; an optional per-phone colourblind mode adds labels/patterns. Replaces "nothing by colour alone for everyone". | Owner suggestion, adopted in the draft | Both modes must present the same puzzle and the same colour names. |
| D-020 | 2026-11-15 | Minimum Android version 13, to avoid location permission entirely. | Owner decision ("Stick with your requirements") | Alternative: support older phones and ask for location there. |
| D-021 | 2026-11-15 | Keep Nearby Connections despite Google's own Play-services usage analytics, and disclose it plainly in the app and store listing. | Owner decision ("Keep and disclose") | Alternative considered: same-Wi-Fi only (no Google library, but needs a shared network and the internet permission). Re-check for a developer-side opt-out when the library is added. |
| D-022 | 2026-11-15 | Baseline in docs/PRODUCT.md dated 2026-11-15 approved. | Approved — owner: "Approve baseline" | Also settles the previously proposed items: Kotlin + Compose (D-011), Defuse details (D-015), and the Q-5–Q-8 defaults (disconnects, library row, saved data, text/themes). Does not authorize implementation, dependencies or permissions. |
| D-023 | 2026-11-15 | Implementation of slices S0 and S1 authorized. | Approved — owner: "S0 and S1 are approved." | Covers what was presented with the request: standard Android build tooling (Gradle, Kotlin, Jetpack Compose), a local Git repository (no remote, no push), the Google Play services Nearby library, and the Bluetooth / nearby-devices / local-network permissions listed in PLAN. Does not cover S2 onward, camera, internet, location, or publishing. |
| D-024 | 2026-11-15 | Nearby library pinned to `play-services-nearby:19.3.0`, not the newest 19.5.1. | Agent choice within D-023 | 19.5.x needs Kotlin 2.4 (project uses the same Kotlin as CLEAN Stretch); 19.4.0 needs an extra build library (core library desugaring), which is not approved. Revisit at the next toolchain upgrade. |
| D-025 | 2026-11-15 | Added `ACCESS_WIFI_STATE` and `CHANGE_WIFI_STATE` to the manifest. | **Needs owner confirmation** | Not in the list approved under D-023: Google's page says they are for Android 12 and older, but on the Android 17 emulator Nearby refused to start hosting without them (errors 8032, 8033). No prompt, no internet access; they let Nearby read and switch the phone's Wi-Fi radio for a direct link (the emulator's Wi-Fi turned itself on while hosting). Without them S1 does not work. To undo: delete the two lines in AndroidManifest.xml. |
| D-026 | 2026-11-15 | The Nearby library itself adds `ACCESS_NETWORK_STATE` (lets it see whether a network exists; no prompt, no internet access). | Noted — comes with the approved library | The built app still has no `INTERNET` permission (R-013 holds; checked in the merged manifest). |

Approved dependencies and permissions: see D-023; D-025 awaits confirmation. Nothing else is approved.
