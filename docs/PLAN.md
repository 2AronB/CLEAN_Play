# CLEAN Play — plan

Status on 2026-11-16: slices S0–S2 and S4–S6 are built and merged into `main`.
**Nothing further is authorized.** "Next steps" below is a proposal; each
slice needs the owner's go-ahead.

## How the app is put together
- **Stack:** Android 13+, Kotlin + Jetpack Compose (D-010, D-011, D-020).
- **Layers:**
  1. **Game core** (`game/`) — pure rules per game: `GameType` deals a game from
     a seed; `GameState` applies a move or refuses it and produces each player's
     private view. Moves and views are short text. A game may offer one lobby
     setting and may have a clock (D-036). Built: `CrazyEights.kt`,
     `LiarsDice.kt`, `Defuse.kt`.
  2. **Session** (`session/`) — lobby and game table: players, ready, join code,
     rejoin, starting a game, carrying moves to the host and each player's own
     view back, pause on a drop, play again. The host holds the one true state
     (D-008). `PracticeTable.kt` runs a host and simulated players on one phone.
  3. **Transport** (`net/Transport.kt`) — "send bytes to host / to a player".
     Real: `NearbyTransport.kt` (Google Nearby Connections, D-012). In-memory:
     `LocalNetwork.kt`, used by the tests and the practice table.
  4. **Screens** (`ui/`, `PlayViewModel.kt`) — show only what the session gives
     them. `ui/App.kt` is the shell; `ui/GameScreens.kt` has, per game, a status
     strip that stays put and a body that scrolls.
- **Adding a game:** one rules file in `game/`; a status, a body, its buttons
  and its rules text in `ui/GameScreens.kt`; a palette in `ui/Theme.kt`; one
  line in `Games.all`; three lines in the game frame in `ui/App.kt`. Lobby and network code do not change.
- **Secrets:** a phone is only ever sent what its player may see. Rejoin keys
  never leave the host (D-027). New phones need the host's join code (D-028).

## What is built
| Slice | Content | Checked by |
|---|---|---|
| S0–S1 | Project, networking, lobby, join code | Tests; owner's phones (docs/TEST-S1.md, part run) |
| S2 | Crazy Eights, Liar's Dice | Tests; emulator via practice table; phones not yet (docs/TEST-S2.md) |
| S4–S5 | CLEAN Defuse rules and screens (D-034–D-037) | Tests (every mission solvable, 2–8 players); emulator via practice table; phones not yet (docs/TEST-S5.md) |
| S6 | Practice table, test builds only (D-038); first pass at how the three games look and play (D-039) | Tests; emulator; one phone not yet (docs/TEST-S6.md) |
| S3 | Finished look. Built (D-040): colours per game, start screen with a game library, lobby, the three game screens. **Not built, not authorized:** "Coming later" row, in-app theme choices, removing the S1 test message | Tests; emulator via practice table (light theme, 4 players; dark for Defuse and the lobby); phones not yet |

Library and permissions (unchanged since S1): `play-services-nearby:19.3.0`
(pinned, D-024); `BLUETOOTH_ADVERTISE`, `BLUETOOTH_CONNECT`, `BLUETOOTH_SCAN`,
`NEARBY_WIFI_DEVICES` (one runtime prompt), `ACCESS_LOCAL_NETWORK`,
`ACCESS_WIFI_STATE`, `CHANGE_WIFI_STATE` (D-025), and `ACCESS_NETWORK_STATE`
added by the library (D-026). No `INTERNET`, no location.

What Google's docs say about Nearby Connections (read 2026-11-15): fully
offline; encrypted; messages up to about 32k delivered in order; no stated
limit on connected devices; searching can break live connections, so the app
stops searching once joined; Play services collects its own usage analytics,
which each phone's owner can switch off (disclosed in the app, D-021). The
docs list the two Wi-Fi state permissions as Android 12 and older only, but
Nearby 19.3.0 refused to start without them.

## Next steps (proposed 2026-11-16 — none authorized)
In order. Steps 1–3 need the owner, not code.

1. **Owner: one phone, one sitting — docs/TEST-S6.md.** Install the test
   build, open the practice table, play each game once. This is the cheapest
   check there is and covers what the agent could not see on the emulator
   (a finished Defuse mission, mistakes, the surprise, colour labels, light
   theme, large text).
2. **Fix round.** Whatever step 1 turns up. Small, no new slice needed if it
   is wording, layout or tuning numbers.
3. **Owner: two phones — docs/TEST-S5.md, then TEST-S2 and the TEST-S1
   leftovers.** Only what one phone cannot show: phones find each other, clocks
   agree, drop and rejoin over the air, the possible freeze after "Host a game".
4. **S7 — Defuse for real people** *(proposed)*. After the owner has played it:
   tune clock and difficulty from what happened; a short "how to play" card
   before the first mission and per panel; vibration on a mistake and in the
   last 30 seconds (needs the VIBRATE permission — a new permission, so it
   needs approval, or leave it out); the two ideas left out of D-017 if the
   game needs them. Verification: rule tests stay green; practice table; a
   playtest.
5. **S3 — Finished look, the rest** *(not authorized)*. The screens were
   reworked on 2026-11-16 (D-040). Left: the owner's reaction to them first;
   then a "Coming later" row (R-001), theme or palette choices if wanted,
   large text and small screens checked properly, and removing the S1 "test
   message" leftovers.
6. **S8 — Safe to hand to strangers** *(proposed)*. Nearby's matching-digits
   check so a nearby phone cannot pose as the host (open since D-028); a
   release build with the practice table hidden; re-check Google Play policy
   and the data-safety answers (D-013). Publishing itself stays a separate
   decision.
7. **Borrowed-phones night.** Three or more real phones, Defuse at the largest
   group available. The only way to settle R-012 ("chaotic shouting") and
   whether Nearby holds 5–8 phones.

Why this order: steps 1–3 cost the owner an hour and may change everything
after them. Tuning Defuse (S7) before polishing (S3) avoids polishing screens
that then change. Hardening (S8) matters only once someone outside the room
might install it.

Decisions the owner will be asked for along the way: whether the practice
table should ever be visible to players; VIBRATE or no vibration; whether
Liar's Dice stays (D-033); whether to keep Crazy Eights' no-draw-when-you-can-
play rule (D-032).

## Risks and unknowns
| Risk | Why it matters | How to settle |
|---|---|---|
| Defuse is untested by people | Every mission is proven solvable, but fun, wording, time limits and R-012 are guesses. | Steps 1, 4 and 7. |
| More than 2 real phones | Owner has 2 phones. 3–8 players work on simulated phones only. Google states no device limit. | Step 7; report as unverified until then. |
| Phone sleeps / walks away mid-game | Could stall or end a game for everyone; the host phone also keeps the Defuse clock. | Built: pause, rejoin, carry on. On real phones: TEST-S1 C3–C4, TEST-S2 C, TEST-S5 E. |
| Possible freeze after "Host a game" | "Isn't responding" appeared twice on an overloaded emulator while Nearby started. | Watch for it in step 3; if real, move Nearby start-up off the main thread. |
| Host impersonation | The join code is typed into whichever phone answers to the host's name (D-028). | S8. |
| Practice table leaks into a release | Playing every seat yourself spoils the games. | It is shown only in debuggable builds; S8 adds a release build and checks it. |
| Google Play review (D-013) | Nearby permissions need a stated reason and a data-safety declaration; policies change. | S8; reuse CLEAN Stretch docs/PLAY_RELEASE.md. |
| Old Nearby library | Pinned to 19.3.0 because newer ones need newer build tools (D-024). | Revisit at the next toolchain upgrade across the CLEAN apps. |

Heist and the rest of the backlog are not planned.
