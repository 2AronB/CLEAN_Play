# CLEAN Play — engineering instructions

## Entry point
Read docs/CONTINUE.md, then the relevant requirement in docs/PRODUCT.md.
Read docs/PLAN.md for how the app is built and the next slices, docs/DECISIONS.md
for lasting choices. Read only files needed for the task.
Current phase: implementation. Baseline approved 2026-11-15 (D-022); slices
S0–S2 and S4–S6 are authorized (D-023, D-031, D-034, D-038) and built:
networking, Crazy Eights, Liar's Dice (D-033), CLEAN Defuse (D-035) and a
one-phone practice table (D-038, removed by D-047); game screens had a first
playability and look pass (D-039), then all screens were reworked to the
owner's design preferences in `..\DESIGN-PREFERENCES.md` (D-040); read that
file and docs/LOOK.md (the look, and what a game needs to be accepted, D-057)
before changing how anything looks. W1 (D-041) is built: players join
from a web browser on the local network. Since D-047 that is the only way in:
one phone hosts in the app, everyone else (and the host, on the page inside
the app) plays every game in the browser; app-to-app joining and Nearby are gone.
The owner's checklist docs/TEST-W1.md is outstanding (TEST-S1/S2/S5/S6 tested
app joining and the practice table, which no longer exist). Proposed next steps
are in docs/PLAN.md. What is left of S3 (finished look) and anything later
are not authorized.

## Product contract
- Purpose/user: a free collection of in-person multiplayer games for 2–8 people
  in one room, where each phone is a necessary part of play (secret information,
  specialized controls, simultaneous choices, asymmetric views) rather than a
  substitute for cards or a board.
- First-release success: a group opens the app, one
  hosts, the others join without accounts or internet, and they play one complete
  CLEAN Defuse mission (every phone has its own panel plus another player's
  rules, D-016), then see results and replay.
- Scope/non-goals: docs/PRODUCT.md (baseline approved 2026-11-15). Built games:
  Crazy Eights, Liar's Dice, and page-only Defuse (D-045), Impostor, Vote,
  Telephone, Charades, Bluff and Bid (D-043, D-044), and Heist's first
  version H1 (D-046), Herd and Categories (D-049), Hearts (C1, D-050) and Crew (R1a, D-051). Do not build any other game without the owner asking.
- Privacy/connectivity/accounts: no ads, tracking, analytics, accounts,
  subscriptions, paywalls or artificial gameplay limits. No server, cloud service
  or internet requirement; devices talk to each other directly and locally.
  Joining is by nearby discovery plus the host's join code (D-028).
- Distribution: eventual Google Play release (D-013); keep permissions minimal
  and justifiable. Publishing itself is not authorized.
- Platform/design/accessibility: Android app only (D-010); players without
  the app use the page the host phone serves (D-041), nothing else
  cross-platform. Local transport: the host phone's own web server on the
  room's Wi-Fi or its own local-only hotspot (D-041, D-047; Nearby dropped).
  The game library and lobby must look finished even with
  one playable game; unbuilt games are clearly labeled or hidden.
- Data that must be preserved: the player's name and last-used settings only
  (approved with the baseline). In-progress games are session-only; no history or stats.

## Architecture rules (owner direction)
- Shared framework first-class: lobby, player identities, game phases, messaging,
  timers, scoring and result screens are reused by every game.
- Keep game rules and authoritative state separate from UI. Rules must be
  testable without a screen or a network.
- Each player device receives only what that player may see. Never send another
  player's secret information to a device and merely hide it in the UI.
- Networking is built first (D-018) and sits behind a transport boundary, with
  an in-memory fake so rules and lobby logic can be tested without phones.
- New games plug in without rebuilding the shell. Do not build infrastructure for
  games that have not been tested; no matchmaking or cloud sync.

## Working agreements
The owner is learning app development. Use plain language, give concise
explanations and exact manual steps. Ask at most three focused questions per
round. Distinguish owner requirements, recommendations, assumptions, approvals
and verified behavior. Inspect existing files before editing. Make one complete
small slice at a time; preserve working behavior and user changes. Do not
implement the backlog merely because it is documented.
Proceed with routine choices within authorized scope. Resolve consequential
ambiguity before dependent implementation. Document material requirement changes
and affected data/workflows/tests; keep approval distinct from implementation.

No dependencies, SDKs, permissions, services or network functionality without
explicit approval. Approved so far (D-023): standard Android build tooling,
the nearby-Wi-Fi-devices and local-network permissions, the two Wi-Fi state
permissions (D-025) and ACCESS_NETWORK_STATE (D-026, D-047), and
INTERNET, used only to serve the app's own page on the local network (D-041),
and the two foreground-service permissions that keep a hosting phone reachable (D-042),
and VIBRATE for the host's game cues (D-054).
Never contact anything outside the room; never add location. Propose anything new in docs/PLAN.md with reasons first.
Do not rewrite large areas for preference or hide failures to get a green check.
When parallel work is authorized, give each agent a bounded task, explicit file
ownership, shared input contract and observable closure. Keep shared state/build
changes and integration owned by one coordinator; report checks actually run.
Do not change global or personal settings. A local Git repository exists
(branch main); its remote `origin` is the public GitHub repo 2AronB/CLEAN_Play (first push 2026-11-27). Push only when the owner asks, and keep personal details (names, home addresses, account names) out of tracked files.
Merging (owner, 2026-11-16): when a branch holds only the agent's own edits
and all tests pass, merge it into main without asking.

## Implementation and data rules
- Stack: Kotlin + Jetpack Compose (D-011, approved with the baseline); minimum
  Android 13 (D-020). Versions will live in build files.
- State ownership: the host device holds the authoritative game state; other
  devices send moves and receive only their own view (D-008).
- A phone's rejoin key never leaves the host; other phones see public seat ids
  only (D-027). Changing the wire format means bumping PROTOCOL_VERSION.
- Enforce rule validation below the UI, on the authoritative side.
- A game is one file in `game/` implementing `GameType`/`GameState` (rules, the
  per-player view, moves as short text), one screen in `ui/GameScreens.kt` (status, body, buttons, rules text), a
  palette in `ui/Theme.kt`, and one line in `Games.all`. Lobby and network code must not need to change.
  A game may offer one lobby setting and may have a clock (D-036).
  New games are page-only (D-043): `webOnly = true`, no Compose screen; their screen
  is a section of `app/src/main/assets/web/index.html`, and the host plays them
  through that page inside the app (`ui/HostPage.kt`). Lobbies take up to 12.
  A new game is accepted only when it passes the checklist in docs/LOOK.md
  (palette, pictures of its pieces, motion that shows other players' moves, D-057).
- Randomness (missions, roles) must be seedable so games can be reproduced in tests.
- A player dropping or rejoining must not corrupt or silently end a game:
  a dropped player pauses it and can rejoin; the host leaving ends it (D-022).
- Never clear user data, uninstall or reset storage as a shortcut.
- No secrets or private exports in source control. No remote publication implied.

## Verification
- Build, automated tests, lint, from the project root:
  `$env:JAVA_HOME = 'C:\Program Files\Android\Android Studio\jbr'` then
  `.\gradlew.bat :app:testDebugUnitTest :app:assembleDebug :app:lintDebug`
- Session and game code talk only to the interfaces in `net/Transport.kt`.
  Every player comes in through `net/WebTransport.kt` (page:
  `app/src/main/assets/web/index.html`). Lobby logic and whole games are
  tested through the in-memory `net/LocalNetwork.kt`.
- To see the real page with several players on this computer, run the
  `tools/ServeForBrowser` test with `CLEAN_SERVE` set (instructions in that file)
  and open one browser tab per player; an emulator shows the host's app.
  Real-phone results come only from the owner (docs/TEST-W1.md).
- Commit locally; push to `origin` (public) only when the owner asks.
- `game/FuzzTest.kt` plays every game and whole sessions with random players and
  checks crashes, stale or leaked views and secret choices; a new game needs a
  `Spec` there. `app/src/test/js/page-check.mjs` draws its saved views with the
  real page in Node (instructions in the file).
- Rule/generator tests, real UI navigation, multi-device connection checks and
  human playtesting are separate; report each separately.
- Device tests run on emulators or devices the owner designates, never by
  clearing data on a personal phone.
Commands remain unverified until actually executed. Do not invent results.
For documentation-only changes check consistency/links rather than rebuilding.

## Handoff
Update docs/CONTINUE.md after each completed slice or session: date, behavior,
exact checks and results, data/dependency impact, outstanding manual acceptance
and next step. Keep it short; archive history rather than appending
conflicting "latest" notes. Update affected requirements and decisions.
Source library: the `development` folder beside this project (`..\development`).
