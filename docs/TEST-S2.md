# S2 phone checklist — Crazy Eights and Liar's Dice

Only the owner can do this: it needs two real Android phones (13 or newer).
Nothing here has been run yet. The game screens have been checked by automated
tests only — no one has seen them on a device, so layout problems are likely
and worth writing down.

**One phone first:** the practice table on the start screen of a test build
(D-038) lets you try sections A, B and most of C on a single phone. The cards
and dice were redrawn in D-039, so a few descriptions below ("greyed out") now
read "faded", and playable cards have a coloured outline.

**Before you start:** reinstall on both phones (steps in docs/TEST-S1.md,
"Install on each phone"). This build (0.2.0-games) and older builds refuse to
play together.

Set-up for every section: phone 1 hosts, phone 2 joins with the code, phone 2
turns on **I'm ready**.

## A. Crazy Eights
| # | Do this | Expect |
|---|---|---|
| A1 | Phone 1: under **Game**, Crazy Eights is selected. Look at phone 2. | Phone 2 shows "Crazy Eights (2–5 players)". **Start game** on phone 1 is greyed out until phone 2 is ready, with a line saying why. |
| A2 | Phone 1: tap **Start game**. | Both phones show the same top card. Each shows 7 cards under "Your cards". The two hands are different. Phone 1 is "playing now". |
| A3 | On the phone whose turn it is, look at the cards. | Only cards matching the top card's suit or number (and any 8) can be tapped; the rest are greyed out. On the other phone every card is greyed out. |
| A4 | Play a matching card. | Both phones show it as the top card, the card count drops by one, and the turn moves. |
| A5 | Play an 8 when you get one. | A box asks for the suit. After choosing, both phones show "Suit to follow". |
| A6 | When a phone has nothing to play. | A **Draw a card** button appears. After drawing, either the turn passes, or you are told what you drew and can play it or **Keep it and end my turn**. |
| A7 | Play until someone wins. | Winner's phone: "You win!". Other phone: "[name] wins!". Phone 1 has **Play again** and **Back to lobby**. |
| A8 | Phone 1: **Play again**. | A new deal on both phones straight away. |
| A9 | Phone 1: **⋮** (top right) > **End game for everyone** mid-game. | Both phones return to the lobby with both players still listed. |

## B. Liar's Dice
| # | Do this | Expect |
|---|---|---|
| B1 | Phone 1: choose **Liar's Dice**, phone 2 ready, **Start game**. | Each phone shows five dice of its own. Neither shows the other's dice. "10 dice on the table in total." |
| B2 | Phone 1 (first turn): use − and + to set a bid, tap **Bid**. | Phone 2 shows the bid and gets the turn. There is no "Call liar" button on the very first turn of a round. |
| B3 | Phone 2: try to set a lower bid. | The Bid button is greyed out with a line explaining why. |
| B4 | Phone 2: **Call liar**. | Both phones show a "Last round" box: who called, how many there really were, who lost a die, and both players' dice. Check the count against the dice shown. A new round starts; the loser goes first with one die fewer. |
| B5 | Keep playing until one player has no dice. | "You win!" / "[name] wins!", and the host gets Play again / Back to lobby. |

## C. Things going wrong mid-game
| # | Do this | Expect |
|---|---|---|
| C1 | Mid-game, phone 2: **⋮** (top right) > **Leave game**, Leave. | Phone 1 shows "Game paused — waiting for [name] to rejoin" and cannot play a card. |
| C2 | Phone 2: **Join a game**, tap the host, no code needed (or the old one is filled in). | Phone 2 is back in the game with the same cards; the pause notice goes away. |
| C3 | Mid-game, lock phone 2's screen for a minute, then unlock. | Either nothing happened, or the game paused and phone 2 can rejoin as in C2. Write down which. |
| C4 | Mid-game with phone 2 disconnected, phone 1: **Carry on without [name]**. | With two players the game ends and phone 1 returns to the lobby alone with a new join code. |
| C5 | Mid-game, phone 1: **⋮** > **Close game**, confirm. | Phone 2 shows "The connection to the game was lost." |
| C6 | Start a game, then put both phones in airplane mode with Bluetooth on (as in TEST-S1 section B) and play a few turns. | Play carries on normally. |

## D. How it looks (notes for the next slice)
- Any text cut off, overlapping, or too small to read? Any card or die symbol
  that shows as an empty box?
- With many cards in hand, can you reach them all (the page scrolls)?
- Are the suits easy to tell apart? Is it clear at a glance whose turn it is?
- Anything confusing in the wording?

## Not possible with two phones
Three or more players (turn order, a player being out in Liar's Dice, carrying
on after removing one of three). These are covered by automated tests only.

## Results
*(none yet)*
