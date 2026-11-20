# Continue here

**State on 2026-11-16:** baseline approved (D-022). Slices S0–S2 and S4–S6 are
built: networking, lobby, Crazy Eights, Liar's Dice, CLEAN Defuse, and a
one-phone **practice table** (D-038). Start screen, lobby and the three game
screens were reworked to the owner's design preferences
(`..\DESIGN-PREFERENCES.md`, D-040). **The rest of S3 and anything later are
not authorized.** Decisions: D-001…D-040.

Everything is merged into `main` (fast-forward, 2026-11-16). Standing rule
from the owner: when a branch holds only the agent's own edits and all tests
pass, merge it into `main` without asking (never push).

## What the app does now (version 0.5.0-look, wire protocol 5)
- Colours: one calm palette for the start screen and lobby; each game has its
  own (Crazy Eights green, Liar's Dice terracotta, Defuse steel blue), in
  light and dark, following the phone's theme.
- Every screen is a body that scrolls and a bottom bar that does not: Host /
  Join, Ready / Start, Draw, Bid / Call liar, Lock in, Play again stay put.
- Start screen: name, the three games as tiles (tap for rules), Host and Join.
  Lobby: join code, players with a ready tick, game tiles to pick from.
  The host's last game and difficulty are remembered.
- **Practice table (test builds only):** a card on the start screen seats 2–8
  players on this phone. A row of names at the top switches whose screen is
  shown; you act as that player. "Disconnect" drops the shown player so pause,
  rejoin and "Carry on without" can be tried. No radio, no permissions.
- Three games: Crazy Eights (2–5), Liar's Dice (2–8), CLEAN Defuse (2–8, with
  Difficulty and a per-phone colour-labels switch). See PRODUCT.
- A game screen: a one-line bar (name, **? Rules**, **⋮** with End game /
  Leave / Colour labels); pinned under it the thing everyone looks at (draw
  pile and card to beat; the bid; Defuse's clock, mistakes, lamp, serial
  part); then the player's own pieces; buttons at the bottom. Rules are not
  written on the screen any more: they are behind **? Rules**.
- A disconnected player pauses any game (and stops the Defuse clock); they get
  the same seat and view back. The host can carry on without them.

## Code map
- `app/src/main/java/dev/clean/play/game/` — `Game.kt`, `CrazyEights.kt`,
  `LiarsDice.kt`, `Defuse.kt`. Pure rules, no Android code.
- `.../session/` — `HostSession`, `ClientSession`, `Protocol.kt`,
  `PracticeTable.kt` (a host plus simulated players on one phone).
- `.../net/Transport.kt` — the boundary; `NearbyTransport.kt` — the only Nearby
  code; `LocalNetwork.kt` — in-memory, for the practice table and the tests.
- `.../PlayViewModel.kt` (which seat is shown; the host's game clock),
  `.../ui/Theme.kt` (palettes), `.../ui/App.kt` (start screen, lobby, seat
  switcher, shared game frame), `.../ui/GameScreens.kt` (per game: status,
  body, buttons, rules text).
- `app/src/test/` — `LobbyTest`, `CodecTest`, `GameSessionTest`,
  `DefuseSessionTest`, `PracticeTableTest`, `CrazyEightsTest`, `LiarsDiceTest`,
  `DefuseTest`, `Bots`.

## Verified
- 2026-11-16, in the worktree, after the rework: `.\gradlew.bat
  :app:testDebugUnitTest :app:assembleDebug :app:lintDebug` passed — 91 unit
  tests, 0 failures; lint no issues. (The worktree has no `local.properties`;
  set `$env:ANDROID_HOME = "$env:LOCALAPPDATA\Android\Sdk"` first.) No rule,
  session or network code changed, so the tests say nothing new about the
  screens.
- **Seen on the emulator (Pixel 8, Android 17) through the practice table,
  four players, light theme:** start screen (also with the keyboard up: Host
  and Join stay visible); lobby with each game picked, difficulty, colour
  labels switch; Crazy Eights — table, hand, a card played, another seat's
  turn, the ⋮ menu, End game back to the lobby; Liar's Dice — opening bid, a
  bid, Call liar, the reveal card; Defuse — switches, wires and symbols
  panels, rules cards, clock, lamp and serial part. **Dark theme:** Defuse
  (switches) and the lobby only.
- Built app has no INTERNET and no location permission (manifest unchanged).

## Not verified
- **Anything on real phones for this build**, and any game with two real
  people. TEST-S6, TEST-S5, TEST-S2 and the TEST-S1 leftovers have not been run.
- Not seen after the rework: the start screen and the two card/dice games in
  dark theme; **? Rules** and "How to read these" opened; the suit chooser
  and the named-suit badge; "Draw a card" / "Keep it"; a win in any game and
  the Play again / Back to lobby bar; a Defuse mistake, the flashing lamp,
  the final key step, the result card; colour labels on; the pause card;
  Join a game (Finding) screen; large font sizes; a small screen; 5–8
  players; the folded reveal line in Liar's Dice.
- The last small code tidy (how the card lift and lever slide are drawn, to
  clear two lint warnings) was built and tested but not looked at again.
- Whether the owner likes the colours and layout. They are the agent's
  reading of the design preferences, not approved choices.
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
   test builds only), D-039 (new symbol set), D-040 (colours, layout, what
   moved behind **? Rules** and **⋮**).
4. Agree or change the order in docs/PLAN.md "Next steps".

## Notes for whoever works next
- Nearby library is pinned to 19.3.0 on purpose (D-024).
- Security: rejoin keys private (D-027), join code (D-028, D-029). Open gap: a
  nearby attacker could impersonate a host and learn the code. Add Nearby's
  matching-digits check before any release.
- The practice table must stay out of release builds unless the owner decides
  otherwise (it is shown only when the app is debuggable).
- Look: read `..\DESIGN-PREFERENCES.md` first. Palettes are the `Mood`s in
  `ui/Theme.kt`; cards and dice keep their paper colour in both themes.
- Emulator: shared with other CLEAN projects and slow. After `adb install -r`
  the screen can stay black until the app is started a second time. Screenshots (`adb exec-out screencap -p`) work; taps are
  by coordinates. The owner's phones may also be attached to adb: always pass
  `-s emulator-…` and never install on the phones.
- Defuse tuning lives in `Defuse.kt`: `Defuse.seconds`, `MAX_MISTAKES`, the
  sizes in `DefuseState.init` and `makeLines`, the 20–45% surprise window.
- Ideas left out of Defuse on purpose: two players pressing at the same
  moment, numbers read off another panel, more than one surprise, sound.
- The lobby's "test message" link and the Ping messages are leftovers from S1.

## Proposed 2026-11-20: browser players (W1)
Owner wants only the host to need the app, so iPhones can play. Proposal and
prototype plan in docs/PLAN.md "Proposal: players join from a web browser".
Waiting on the owner: approve the `INTERNET` permission (reverses R-013) and
relax D-010 for browser players. Nothing built yet.

## Next action
Owner runs docs/TEST-S6.md (it now covers the reworked screens) and says what
they think of the look; fix what they find. After that the proposed order is
in docs/PLAN.md "Next steps": two-phone checks, Defuse for real people (S7),
the rest of the finished look (S3), safe to hand to strangers (S8), a
borrowed-phones night. None of it is authorized yet.
