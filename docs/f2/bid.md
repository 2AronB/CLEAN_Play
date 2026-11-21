# F2 — Bid (id `bid`, 2–10 players, page-only)

Branch `claude/f2-bid`. Built 2026-11-21 from the brief in `docs/f2/BRIEF.md`.

## Rules as built
- Everyone holds cards 1 to 13. A prize deck of 13 cards (1 to 13) is shuffled with the
  game's seeded randomness; one prize is turned up each round. The deck order is never
  sent to any phone, only the current prize.
- Everyone picks one card from their hand in secret (`B:7`). A bid can be changed until
  the last bid is in; the moment it is, every bid is shown.
- The highest bid that nobody else matched wins the prize plus anything carried over,
  and scores that many points. No unmatched bid: the whole pot carries over to the next
  round.
- Cards bid are gone, win or lose. After the reveal everyone taps **Next round** (`N`)
  to move on (as in Vote), so the table can talk about it first.
- After 13 rounds the highest score wins; a tie is shared. A pot still carried over at
  the end is lost (the final screen says how much).
- A player leaving: their seat, score and remaining cards leave the game. If everyone
  left had already bid (or tapped Next), the round goes on at once. Fewer than 2 players
  ends the game (`remove` returns false).

## What each phone sees
Its own hand and its own bid; the current prize and any carried value; who has bid (not
what); every player's score and cards left; after the reveal, every bid and the winner.
View: 14 fields joined by `;` (`BidView` in `game/Bid.kt`).

## Choices made
- **The game object is `BidGame`, not `Bid`**: Liar's Dice already has a class named
  `Bid` in the same package. The file is still `game/Bid.kt`; state, view and phase are
  `BidState`, `BidView`, `BidPhase`.
- **CSS clash, worked around in my section only**: the page gives `<body>` the game id as
  its class, and Liar's Dice already styles `.bid` (44 px bold, flex) for its bid line.
  With id `bid` the whole page turned huge. `body.bid { display: block; font-size: 17px; … }`
  undoes it. Cleaner long-term fix for the coordinator: scope the Liar's Dice rule
  (e.g. `.status .bid`), or give game bodies a prefix like `game-<id>`.
- Accent colours (not in the prompt's palette) are the same amber every other game uses.
- Badge: a card shape in the game's container colour with a red outline and "13".
- No content list (none needed).

## Checks run (2026-11-21)
- `.\gradlew.bat :app:testDebugUnitTest :app:assembleDebug :app:lintDebug` passed:
  139 unit tests, 0 failures (14 new in `BidTest`); lint 0 errors, 2 warnings (the
  existing "newer Gradle / dependency versions" ones). Run twice, the second time after
  the CSS fix below, with the same result.
- `BidTest` covers: deal and first view, the seeded prize deck (all 13 values), bids
  hidden until all are in (another player's view is byte-for-byte unchanged when someone
  changes their bid), bad moves refused, highest unmatched bid wins, carry-over growing
  over two rounds and then won, used cards removed, Next from everyone, the end of the
  game (final carry lost, ties shared), a player leaving while bidding and during the
  reveal, views printable ASCII under 2000 characters through a full 10-player game.
- Page: served the page from this computer, fed sample `s.view` strings to `render()` in
  the browser pane at phone size. Seen: bidding (no bid; a bid picked, raised and
  highlighted; ticks for who has bid; "+ carried over"), a reveal won (matched bids
  crossed out), a reveal where every bid matched, the final screen with a tie and a lost
  carry, a paused game (cards disabled), dark and light theme. Tapping a card sent
  `M|B:9`, Next sent `M|N`.

## Not verified
- On the emulator or a real phone, with the host playing through the app's page, the
  lobby tile and badge, or the **? Rules** dialog. The coordinator does the emulator
  check at integration.
- Whether it is fun with many players: with 8–10 people, high cards will often be
  matched and prizes carry over a lot.

## For the owner
- With many players (say 7+), many bids will match and prizes will carry over a lot.
  As built, matched bids simply can't win (the traditional rule). Worth trying once
  before deciding whether big groups need a change.
