# Continue here

**State on 2026-11-15:** baseline approved (D-022). Slices S0–S2, S4 and S5 are
built and committed locally (no remote): networking, lobby, Crazy Eights,
Liar's Dice and **CLEAN Defuse**. The owner authorized S4–S5 ahead of S3
(D-034) and asked the agent to make the design choices and record them
(D-035–D-037, PRODUCT Q-16). **S3 (finished look) and anything later are not
authorized.** Decisions: D-001…D-037.

Defuse was built on branch `claude/clean-defuse-game-4728e2` in a worktree;
it is not merged into `main` yet.

## What the app does now (version 0.3.0-defuse, wire protocol 5)
- Start screen, hosting, joining, lobby: as before. The host's last game and
  difficulty are remembered.
- Three games in the picker: Crazy Eights (2–5), Liar's Dice (2–8), CLEAN
  Defuse (2–8). Defuse adds a Difficulty row (Easy / Normal / Hard) and a
  per-phone "Colour labels on this phone" switch.
- Defuse: every phone gets one panel (wires, switches or symbols) and rule
  lines for other players' panels; a shared clock and two shared mistakes; a
  final step where everyone turns a key in order; a results screen; Play again
  deals a new mission. It changes with table size (lamps and a split serial
  code from 3 players; split rules and a flashing-lamp surprise from 5). Full
  description: PRODUCT "Defuse as built".
- A disconnected player pauses any game (and stops the Defuse clock); they get
  the same seat, panel and rules back. The host can carry on without them.
- Screens are deliberately plain.

## Code map
- `app/src/main/java/dev/clean/play/game/` — `Game.kt` (what a game plugs in),
  `CrazyEights.kt`, `LiarsDice.kt`, `Defuse.kt` (generator, rules, views; the
  rule sentences are made by `Line.text`). Pure rules, no Android code.
- `.../session/` — `HostSession`, `ClientSession`, `Protocol.kt`.
- `.../net/Transport.kt` — the boundary; `.../net/NearbyTransport.kt` — the only Nearby code.
- `.../PlayViewModel.kt` (also drives the host's game clock), `.../ui/App.kt`
  (shell, lobby, shared game frame), `.../ui/GameScreens.kt` (one screen per game).
- `app/src/test/` — `FakeNetwork`, `LobbyTest`, `CodecTest`, `GameSessionTest`,
  `DefuseSessionTest`, `CrazyEightsTest`, `LiarsDiceTest`, `DefuseTest`, `Bots`
  (test players that only look at phones' views; `Bots.DefuseTable` solves a
  mission by pooling what every phone was sent).

## Shared code changed for Defuse (D-036)
A game may offer one lobby setting; a game may have a clock, kept by the host
and stopped while paused; every phone is re-sent its own view when a player
drops or returns. Crazy Eights and Liar's Dice ignore all three.

## Verified
- 2026-11-15, in the worktree: `.\gradlew.bat :app:testDebugUnitTest
  :app:assembleDebug :app:lintDebug` passed — 86 unit tests, 0 failures; lint
  no issues. (The worktree has no `local.properties`; set
  `$env:ANDROID_HOME = "$env:LOCALAPPDATA\Android\Sdk"` first.)
- Defuse rule tests, for every player count 2–8 × Easy/Normal/Hard × 40 seeds:
  every mission is solved without a mistake using only what the phones are
  sent, also when the surprise arrives before or during play; no phone holds a
  rule for its own panel and each rule is on exactly one phone; the same panel
  has several different answers under different rules (so it cannot be solved
  alone); the scaling for 2, 3–4 and 5–8 players is what D-035 says; clock
  running out; third mistake for each panel kind; nonsense moves refused;
  removing players at any point (down to two) leaves a mission that is still
  won; views survive encoding; rule sentences match what the rules do.
- Defuse through the simulated network (2, 4 and 8 phones): difficulty reaches
  every phone; a whole mission, result, Play again with a different mission;
  nothing a phone should not hold is ever sent to it; the host's clock ends the
  mission on every phone; a dropped player stops the clock and gets the same
  view back; the host carries on without a player (3–8 phones) and the rest
  win; the older games ignore the clock. All 55 earlier tests still pass.
- Emulator (Android 17), this build: app starts, hosting starts, the lobby
  shows the join code, all three games, and — with Defuse picked — the
  Difficulty row and the colour-labels switch; the last-picked game was
  remembered after a restart.
- Built app has no INTERNET and no location permission (manifest unchanged).

## Not verified
- **The Defuse screen has never been seen running, by anyone.** It compiles and
  lint is clean; that is all. A game needs two devices and there is one
  emulator. Expect layout and wording problems on first use.
- **Whether Defuse is fun, fair or the right length.** Tests prove a mission
  *can* be solved; nobody has played one.
- Anything above two players on real phones: lamps, serial code, split rules,
  the surprise, carrying on after removing one of several, and whether a big
  table really shouts (R-012). Simulated phones only.
- Clock agreement between real phones, and what happens to the clock when the
  host's screen locks (TEST-S5 B2, E4).
- Symbols are text characters (★ ♥ ☾ ⚓ ♛ …); some phones may draw one as an
  empty box or as a colour emoji.
- On the emulator, tapping the Difficulty buttons and the colour-labels switch
  was not confirmed. Twice the emulator showed "CLEAN Play isn't responding"
  about ten seconds after **Host a game**, while Google Nearby was starting to
  advertise and before Defuse was touched; the app was idle again afterwards.
  The emulator was overloaded (load 8) and this is most likely its slowness,
  but 0.2.0 was not re-run for comparison. Watch for a freeze after Host on
  real phones.
- Still open from before: TEST-S1 leftovers, TEST-S2 (never run).

## Needs the owner
1. Reinstall on both phones and run docs/TEST-S5.md (then TEST-S2 and the
   TEST-S1 leftovers if not yet done).
2. Review the agent's Defuse choices: D-035 (puzzles, numbers), D-036 (shared
   code), D-037 (what is saved, the "colour labels" name). Keep, change or drop.
3. Decide whether to merge the branch into `main`.
4. Decide on S3 (finished look), and on a borrowed-phones night for 3+ players.

## Notes for whoever works next
- Nearby library is pinned to 19.3.0 on purpose (D-024).
- Security: rejoin keys private (D-027), join code (D-028, D-029). Open gap: a
  nearby attacker could impersonate a host and learn the code. Add Nearby's
  matching-digits check before any release.
- The emulator on this PC is shared with other CLEAN projects and is very slow
  (two minutes to draw an app; taps can be lost). Screenshots
  (`adb exec-out screencap -p`) work. The owner's phones may also be attached
  to adb: always pass `-s emulator-…` and never install on the phones.
- Defuse tuning lives in a few places in `Defuse.kt`: `Defuse.seconds`,
  `MAX_MISTAKES`, the sizes in `DefuseState.init` and `makeLines`, and the
  20–45% window for the surprise.
- Ideas left out of Defuse on purpose: two players pressing at the same
  moment, numbers read off another panel, more than one surprise, sound.
- The lobby's "test message" link and the Ping messages are leftovers from S1.
- R-011's on-screen simulated-players mode is not built; it would be the
  cheapest way to see a game screen without two phones.

## Next action
Wait for the owner's phone results (TEST-S5) and review. Fix what they find.
