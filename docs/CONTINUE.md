# Continue here

**State on 2026-11-15:** baseline approved (D-022). Slices S0–S2 are built and
committed locally (branch main, no remote): networking, lobby, Crazy Eights and
a second small game, Liar's Dice. The owner authorized S2 and "another small
game of your choice" and was away while it was built, so several choices are
the agent's and await review (D-032, D-033, PRODUCT Q-15). **S3 onward is not
authorized.** Decisions: D-001…D-033.

## What the app does now (version 0.2.0-games, wire protocol 4)
- Start screen: name field (remembered), Host a game, Join a game, privacy note (R-013).
- Host: lobby advertised over Google Nearby Connections, 4-digit join code with
  "New code". Join: pick a nearby game, type the code.
- Lobby: player list, ready switch, the host's game picker (Crazy Eights 2–5
  players, Liar's Dice 2–8), Start game (enabled when every other player is
  ready, with the reason shown when it is not).
- In a game: each phone gets only its own cards or dice plus public facts.
  The host checks every move. A disconnected player pauses the game and gets
  their seat and hand back on rejoining; the host can carry on without them or
  end the game. Nobody new can join mid-game. After a game: Play again or Back
  to lobby (host).
- Screens are deliberately plain.

## Code map
- `app/src/main/java/dev/clean/play/game/` — `Game.kt` (what a game plugs in),
  `CrazyEights.kt`, `LiarsDice.kt`. Pure rules, no Android code.
- `.../session/` — lobby and game table (`HostSession`, `ClientSession`) and the
  wire format (`Protocol.kt`). No Android code.
- `.../net/Transport.kt` — the boundary; `.../net/NearbyTransport.kt` — the only Nearby code.
- `.../PlayViewModel.kt`, `.../ui/App.kt` (shell, lobby, shared game frame),
  `.../ui/GameScreens.kt` (one screen per game).
- `app/src/test/` — `FakeNetwork`, `LobbyTest`, `CodecTest`, `GameSessionTest`
  (whole games between simulated phones), `CrazyEightsTest`, `LiarsDiceTest`,
  `Bots` (test players that only look at a phone's view).

## Verified
- 2026-11-15: `.\gradlew.bat :app:testDebugUnitTest :app:assembleDebug :app:lintDebug`
  passed — 55 unit tests, 0 failures; lint no issues. The tests cover: deals
  for every player count, illegal moves refused, eights, drawing, the draw pile
  refilling, every seeded game finishing (Crazy Eights 2–5 players, Liar's Dice
  2–8), no phone being sent another player's cards or unrevealed dice, pause
  and rejoin, removal mid-game, joining refused mid-game, play again.
- Emulator (Android 17), this build: app starts, hosting starts, the lobby
  shows the join code, both games in the picker and a disabled Start button
  with "Crazy Eights needs at least 2 players."
- Built app has no INTERNET and no location permission (manifest unchanged in S2).
- Owner's two phones, S1 build before the join code: see docs/TEST-S1.md.

## Not verified
- **No game screen has ever been seen running.** A game needs two devices and
  there is one emulator. Expect layout and wording problems on first use.
- Any game on real phones (docs/TEST-S2.md, not yet run).
- Real phones on the current build: join code (TEST-S1 section E), C1–C5, D2.
- Three or more real phones.
- The Crazy Eights ending where nobody can play and nothing can be drawn is
  implemented but no seeded test game reaches it.

## Needs the owner
1. Reinstall on both phones and run docs/TEST-S2.md (and the leftover TEST-S1 items).
2. Review the agent's choices: D-032 (lobby/pause behaviour, small Crazy Eights
   rules), D-033 (Liar's Dice; no wild ones). Keep, change or drop.
3. Decide on S3 (finished look).

## Notes for whoever works next
- Nearby library is pinned to 19.3.0 on purpose (D-024).
- Security: rejoin keys private (D-027), join code (D-028, D-029). Open gap: a
  nearby attacker could impersonate a host and learn the code. Both games now
  hold secret information (hands, dice), so add Nearby's matching-digits check
  before any release.
- The emulator on this PC is shared with other CLEAN projects' test runs and
  can take two minutes to draw an app. `uiautomator dump` failed there on
  2026-11-15; screenshots (`adb exec-out screencap -p`) worked.
- The lobby's "test message" link and the Ping messages are leftovers from S1,
  kept so TEST-S1 can still be run; remove them in S3.
- R-011's on-screen simulated-players mode is not built (tests use the fake).
- Defuse will need things the two card/dice games do not: a timer and several
  players acting at once. Do not add them before S4.

## Next action
Wait for the owner's phone results and review. Fix what they find before S3.
