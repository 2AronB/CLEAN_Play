# CLEAN Play — plan

Status on 2026-11-16: S0, S1, S2, S4, S5 and S6 are built (D-023, D-031,
D-034, D-038), plus a second small game, Liar's Dice (D-033), and a first pass
at how the three game screens look and play (D-039). **S3 and anything later
are not authorized.**

## How the app is put together
- **Stack:** Android 13+, Kotlin + Jetpack Compose (D-010, D-011, D-020).
- **Layers** (built so far in bold):
  1. **Game core** (`game/`) — pure rules per game: `GameType` deals a game from
     a seed; `GameState` applies a move or refuses it, and produces each
     player's private view. Moves and views are short text. No screen or
     network code. Built: `CrazyEights.kt`, `LiarsDice.kt`, `Defuse.kt`. A game
     may also offer one lobby setting and have a clock (D-036).
  2. **Session** (`session/`) — the lobby and the game table: players, ready,
     join code, rejoin, picking and starting a game, carrying moves to the host
     and each player's own view back, pause on a drop, play again. The host
     holds the one true state (D-008).
  3. **Transport** (`net/Transport.kt`) — "send bytes to host / to a player".
     Real version: `net/NearbyTransport.kt` (Google Nearby Connections, star
     layout, D-012). In-memory version: `net/LocalNetwork.kt`, used by the tests
     and by the practice table (`session/PracticeTable.kt`, D-038).
  4. **Screens** (`ui/`, `PlayViewModel.kt`) — plain for now; they only show
     what the session gives them. `ui/GameScreens.kt` has one screen per game.
- **Adding a game:** one rules file in `game/`, one screen, one line in
  `Games.all`. Liar's Dice was added this way without touching lobby or
  network code. Defuse needed three small shared additions (D-036): a lobby
  setting, a clock, and re-sending views when a player drops or returns.
- **Secrets:** a phone is only ever sent what its player may see. Rejoin keys
  never leave the host (D-027). New phones need the host's join code (D-028).

## What shipped in S0–S1
- Library: `play-services-nearby:19.3.0` (pinned, D-024).
- Permissions in the built app: `BLUETOOTH_ADVERTISE`, `BLUETOOTH_CONNECT`,
  `BLUETOOTH_SCAN`, `NEARBY_WIFI_DEVICES` (one runtime prompt),
  `ACCESS_LOCAL_NETWORK`, `ACCESS_WIFI_STATE`, `CHANGE_WIFI_STATE` (D-025), and
  `ACCESS_NETWORK_STATE` added by the library (D-026). No `INTERNET`, no location.
- What Google's docs say about Nearby Connections (read 2026-11-15,
  developers.google.com/nearby/connections): fully offline; encrypted; messages
  up to about 32k delivered in order; **no stated limit on connected devices**;
  searching for games can break live connections, so stop searching once joined
  (the app does); Google Play services collects its own usage analytics, which
  each phone's owner can switch off (disclosed in the app, D-021).
- Where the docs were wrong for us: they list the two Wi-Fi state permissions
  as Android 12 and older only, but Nearby 19.3.0 refused to start without them.
- Acceptance: see docs/TEST-S1.md for what passed on real phones and what is
  still to run.

## Risks and unknowns
| Risk | Why it matters | How to settle |
|---|---|---|
| More than 2 real phones | Owner has 2 phones. 3–8 players, and Defuse's group features (R-012), cannot be confirmed on hardware. Google states no device limit. | Automated tests cover 8 simulated phones. Plan a borrowed-phones test night before claiming more than 2 works; report it as unverified until then. |
| Phone sleeps / walks away mid-game | Could stall or end a game for everyone. | Built: a dropped player pauses the game and can rejoin; the host can carry on without them; host leaving ends it. Covered by automated tests; on real phones TEST-S1 C3–C4 and TEST-S2 section C are still to run. |
| Host impersonation | Join code is typed into whichever phone answers to the host's name (D-028). | Add Nearby's matching-digits check before a game with secret information ships. |
| Google Play review (D-013) | Nearby permissions need a stated reason and a data-safety declaration; policies change. | Check current policy before a release; reuse the checklist in CLEAN Stretch docs/PLAY_RELEASE.md. |
| Over-building the framework | Few games exist to shape it. | Three games share it now. Defuse added only a lobby setting and a clock (D-036). |
| Defuse is untested by people | Every mission is proven solvable by tests, but nobody has played one or seen the screen. Fun, wording, time limits and "chaotic shouting" (R-012) are guesses. | Owner's two-phone checklist (docs/TEST-S5.md), then a playtest with the largest group available. |
| Old Nearby library | Pinned to 19.3.0 because newer ones need newer build tools (D-024). | Revisit when Kotlin/Android build tools are next upgraded across the CLEAN apps. |

## Next slices (S2, S4, S5 done; S3 not authorized)
The owner suggested (2026-11-15) starting with "a very easy game with already
determined rules" instead of designing and building Defuse at the same time.
Approved: **Crazy Eights first, Defuse second.** The earlier plan
already had a simple card game as the second game (to prove hidden hands,
turns, shared state and reconnects); this swaps the order.

Why it helps: with known rules, every problem found is a framework problem
(starting a game, private views, turns, drops, results), not a game-design
problem. Defuse then arrives on a proven base and its design can be judged on
its own. Cost: the first playable thing is not the app's distinctive idea.

| Slice | Content | Requirements | Verification |
|---|---|---|---|
| S2 ✔ built | **Crazy Eights, playable on two phones, plain screens.** Host starts the game from the lobby when everyone is ready. Rules engine with a seeded shuffle. Each phone sees only its own hand. Turns, drawing, eights choosing a suit, win screen, play again. Dropped player pauses the game and can rejoin; host can remove them to continue. | R-004, R-005, R-009, R-010, new R-014 | Rule tests (legal/illegal moves, eights, empty stock, win, every seat count); a test that no phone is ever sent another hand; whole games played through the fake network; owner's two-phone checklist. |
| S3 | **Finished look.** Design system, game library screen (Crazy Eights playable, "Coming later" row), polished lobby and card table, light/dark, system font size. | R-001–R-003, R-006 | Build/lint; emulator screenshots; owner's look-and-feel review. |
| S4 ✔ built | **Defuse rules.** Mission generator, three panel types, per-player views, group scaling (D-017), timer, mistakes. | R-007, R-008, R-012 | Seeded tests: every mission solvable at 2–8 players, nobody can solve alone, no secret reaches the wrong phone. |
| S5 ✔ built | **Defuse screens** on real phones: play, results, replay, colourblind mode. | R-004–R-008, D-019 | Two-phone checklist (docs/TEST-S5.md, not yet run); playtest at the largest group available. |

S2 design notes (so the slice starts from decisions, not a blank page):
- *What a game plugs in:* a setup function (players, seed, settings → state), an
  apply-move function (state, player, move → new state or "not allowed"), a
  view function (state, player → what that phone may see), and an "is it over"
  check. The session carries moves to the host and views back.
- *New messages:* start game, a player's move, a player's view, game over,
  back to lobby. Wire version goes up; old builds are refused as now.
- *During a game:* the host keeps advertising so a dropped player can find it
  again; new phones are refused until the game ends.
- *No new dependencies or permissions are expected for S2 or S3.*

S2 as built: wire version 4; messages for a move, a player's own view, and
"back to lobby"; the lobby message also carries the picked game. Automated
checks are in place; the two-phone checklist is docs/TEST-S2.md (not yet run).
Things S3 should pick up: the game screens have only been exercised by tests,
never seen on a device; card and dice layouts on small screens and large font
sizes; a rules/help text per game.

| S6 ✔ built | **Practice table.** Every player on one phone with a seat switcher; test builds only. | R-011 | Tests for the table itself; emulator: all three games started and played from it. |

S6 as built (D-038, D-039): the start screen of a test build has a "Practice
table" card. Each game screen is now two parts — a status strip that stays put
and a body that scrolls. What S3 still has to do: design system, game library
screen, start screen and lobby, light theme check, large font sizes.

S4–S5 as built: wire version 5; `game/Defuse.kt` holds the generator, the
rules, and each phone's view; rules travel as short codes and each phone turns
them into sentences, so tests can solve a mission from exactly what phones are
sent. Still open for Defuse: no sound or vibration; never played by people.

Heist and the rest of the backlog are not planned.
