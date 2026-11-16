# Continue here

**State on 2026-11-16:** baseline approved (D-022). Slices S0–S2 and S4–S6 are
built: networking, lobby, Crazy Eights, Liar's Dice, CLEAN Defuse, and a
one-phone **practice table** (D-038). The three game screens had a first
playability and look pass (D-039). **S3 (finished look) and anything later are
not authorized.** Decisions: D-001…D-039.

Everything is merged into `main` (fast-forward, 2026-11-16). Standing rule
from the owner: when a branch holds only the agent's own edits and all tests
pass, merge it into `main` without asking (never push).

## What the app does now (version 0.4.0-practice, wire protocol 5)
- Start screen, hosting, joining, lobby: as before. The host's last game and
  difficulty are remembered.
- **Practice table (test builds only):** a card on the start screen seats 2–8
  players on this phone. A row of names at the top switches whose screen is
  shown; you act as that player. "Disconnect" drops the shown player so pause,
  rejoin and "Carry on without" can be tried. No radio, no permissions.
- Three games: Crazy Eights (2–5), Liar's Dice (2–8), CLEAN Defuse (2–8, with
  Difficulty and a per-phone colour-labels switch). See PRODUCT.
- Every game screen has a status strip that stays put (whose turn; the card or
  bid to beat; Defuse's clock, mistakes, lamp and serial part) and a body that
  scrolls. Cards, dice, wires, levers and symbol tiles are drawn.
- A disconnected player pauses any game (and stops the Defuse clock); they get
  the same seat and view back. The host can carry on without them.
- Start screen and lobby are still deliberately plain.

## Code map
- `app/src/main/java/dev/clean/play/game/` — `Game.kt`, `CrazyEights.kt`,
  `LiarsDice.kt`, `Defuse.kt`. Pure rules, no Android code.
- `.../session/` — `HostSession`, `ClientSession`, `Protocol.kt`,
  `PracticeTable.kt` (a host plus simulated players on one phone).
- `.../net/Transport.kt` — the boundary; `NearbyTransport.kt` — the only Nearby
  code; `LocalNetwork.kt` — in-memory, for the practice table and the tests.
- `.../PlayViewModel.kt` (which seat is shown; the host's game clock),
  `.../ui/App.kt` (shell, lobby, seat switcher, shared game frame),
  `.../ui/GameScreens.kt` (a status strip and a body per game).
- `app/src/test/` — `LobbyTest`, `CodecTest`, `GameSessionTest`,
  `DefuseSessionTest`, `PracticeTableTest`, `CrazyEightsTest`, `LiarsDiceTest`,
  `DefuseTest`, `Bots`.

## Verified
- 2026-11-16, in the worktree: `.\gradlew.bat :app:testDebugUnitTest
  :app:assembleDebug :app:lintDebug` passed — 91 unit tests, 0 failures; lint
  no issues. (The worktree has no `local.properties`; set
  `$env:ANDROID_HOME = "$env:LOCALAPPDATA\Android\Sdk"` first.)
- Rule and session tests: as listed in PLAN; Defuse is solved from what phones
  are sent for 2–8 players x 3 difficulties x 40 seeds. New: the practice table
  seats 2–8, each seat gets only its own view, a whole Defuse mission plays
  from it, and a seat can be dropped and brought back.
- **Seen on the emulator (Android 17) through the practice table, four
  players, dark theme:** lobby; Defuse — all three panel kinds, rules, pinned
  clock counting down, lamp and serial part; Crazy Eights — hands, playable
  cards outlined, a card played, the "draw a card" state; Liar's Dice — dice,
  bid picker, a bid, "Call liar", the reveal; Disconnect — the host's "Game
  paused / Carry on without"; End game back to the lobby with players ready.
- Built app has no INTERNET and no location permission (manifest unchanged).

## Not verified
- **Anything on real phones for this build**, and any game with two real
  people. TEST-S5, TEST-S2 and the TEST-S1 leftovers have not been run.
- On the emulator I did **not** see: a finished Defuse mission (results card,
  final key step), a mistake being marked, the flashing-lamp surprise, colour
  labels switched on, a Crazy Eights win or the suit chooser, the light theme,
  large font sizes, a small screen, or 5–8 players. Tests cover the rules for
  these, not how they look.
- The last two small changes (wording "called liar on you"; a stronger
  highlight on the chosen die) were built and tested but not looked at.
- Whether Defuse is fun, fair or the right length.
- Clock agreement between real phones; what the clock does when the host's
  screen locks.
- "CLEAN Play isn't responding" appeared twice on 2026-11-15 about ten seconds
  after **Host a game** on the overloaded emulator (while Nearby started). Not
  seen with the practice table, which does not use Nearby. Watch for a freeze
  after Host on real phones.

## Needs the owner
1. One phone, about 20 minutes: docs/TEST-S6.md (practice table, every game).
2. Then the two-phone checklists: docs/TEST-S5.md, docs/TEST-S2.md.
3. Review the agent's choices: D-035–D-037 (Defuse), D-038 (practice table,
   test builds only), D-039 (screen changes, new symbol set).
4. Agree or change the order in docs/PLAN.md "Next steps".

## Notes for whoever works next
- Nearby library is pinned to 19.3.0 on purpose (D-024).
- Security: rejoin keys private (D-027), join code (D-028, D-029). Open gap: a
  nearby attacker could impersonate a host and learn the code. Add Nearby's
  matching-digits check before any release.
- The practice table must stay out of release builds unless the owner decides
  otherwise (it is shown only when the app is debuggable).
- Emulator: shared with other CLEAN projects and slow. On 2026-11-16 its
  Android system was crash-looping and installs failed until `adb reboot`
  (no data cleared). Screenshots (`adb exec-out screencap -p`) work; taps are
  by coordinates. The owner's phones may also be attached to adb: always pass
  `-s emulator-…` and never install on the phones.
- Defuse tuning lives in `Defuse.kt`: `Defuse.seconds`, `MAX_MISTAKES`, the
  sizes in `DefuseState.init` and `makeLines`, the 20–45% surprise window.
- Ideas left out of Defuse on purpose: two players pressing at the same
  moment, numbers read off another panel, more than one surprise, sound.
- The lobby's "test message" link and the Ping messages are leftovers from S1.

## Next action
Owner runs docs/TEST-S6.md and reports; fix what they find. After that the
proposed order is in docs/PLAN.md "Next steps": two-phone checks, Defuse for
real people (S7), finished look (S3), safe to hand to strangers (S8), a
borrowed-phones night. None of it is authorized yet.
