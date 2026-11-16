# S6 one-phone checklist — practice table and the reworked screens

Needs **one** Android phone (13 or newer) with the test build (0.5.0-look).
About 20 minutes. Nothing here has been run on a real phone. The agent has
seen the rows marked *(seen)* on the emulator; the rest it has not seen at all.

Install: steps in docs/TEST-S1.md, "Install on each phone" (one phone is enough).

How the practice table works: every player is on this phone. The bar of names
at the top chooses whose screen you are looking at, and you act as that
player. It cannot show whether real phones connect — that is docs/TEST-S5.md.

## A. Opening it
| # | Do this | Expect |
|---|---|---|
| A1 | Start screen: scroll to **Practice table**. Set Players to 4, tap **Open a practice table**. | *(seen)* A lobby with you and Player 2–4, all Ready. A bar at the top with four names; yours is marked ●. No permission question. |
| A2 | Tap **Player 3** in the bar, then your own name. | *(seen)* Player 3's lobby (no join code, no Start button), then yours again. |

## B. CLEAN Defuse (pick it, Easy, **Start game**)
| # | Do this | Expect |
|---|---|---|
| B1 | Look at the top of the screen and scroll. | *(seen)* Clock, "Mistakes ○○", your lamp and serial part stay put while the panel and rules scroll. |
| B2 | Visit each player. | *(seen)* Wires, switches and symbols panels; each player's rules are for *other* players' panels. Clocks agree to the second. |
| B2a | Tap **? Rules** at the top, then **How to read these** under a rules card. | *(seen: the links; not opened)* Short rules in a box; the fine print for that kind of panel unfolds. Is anything you needed missing from the screen now? |
| B3 | Solve one panel properly: read its rules on the other players' screens (the rules card says whose they are), then cut, set or press. | Panel says "solved ✓"; "1 of 4 panels solved" on every screen. |
| B4 | Make a mistake on purpose. | "Mistakes ✕○" on every screen, and who made it. |
| B5 | Solve every panel. | **Final step: turn the keys in order** on every screen, each with a different key and one fact. Turning them in order gives "Device defused!", and **Back to lobby** / **Play again** sit at the bottom of the host's screen. |
| B6 | Play again; this time make three mistakes. | "One mistake too many". |
| B7 | Play again on Hard and wait. | In the last 30 seconds the clock turns red; at 0:00 "Time ran out". |
| B8 | Mid-mission: **⋮** (top right) > **Colour labels: off**. | Colour names appear by every wire and light and by your lamp. Nothing else changes. Do the names fit, especially under the switches? |
| B9 | Open a table with 6 players, start Defuse, play slowly. | Each panel's rules are split over two players. Somewhere between a fifth and half-way through the clock, one player gets "Your lamp is FLASHING. Tell the table." and every switches answer changes. |

## C. Crazy Eights
| # | Do this | Expect |
|---|---|---|
| C1 | Start it (2–5 players). | *(seen)* The draw pile, the card to beat and "Your turn" stay at the top; your hand sits at the bottom. Cards you can play stand a little higher with a coloured outline; the others are faded. |
| C2 | Play through, switching to whoever's turn it is. | *(seen for one card)* The played card becomes the card to beat; the ▶ marker moves. |
| C3 | Play an 8. | A box with four suit tiles says how many of each you hold. Afterwards the named suit shows beside the card to beat. |
| C4 | When nothing fits. | A **Draw a card** button at the bottom; tapping the draw pile does the same. |
| C5 | Finish a game. | "You win!" / "[name] wins!" at the top; **Back to lobby** / **Play again** at the bottom of the host's screen. |

## D. Liar's Dice
| # | Do this | Expect |
|---|---|---|
| D1 | Start it. | *(seen)* Your dice drawn with pips; at the bottom a count, six faces to tap and a **Bid** button. Is it obvious which face is chosen? |
| D2 | Bid, switch to the next player, **Call liar**. | *(seen)* A coloured card says what was bid, how many there were and who loses a die, with everyone's dice (the bid's face bright, the rest faded). After the next bid it folds to one line; tap it to open it again *(fold not seen)*. |
| D3 | Play until someone is out, then to a winner. | The player with no dice shows "out"; a winner line at the top. |

## E. Things going wrong
| # | Do this | Expect |
|---|---|---|
| E1 | Mid-game, view Player 2 and tap **Disconnect**. | *(seen)* Player 2's screen: "The connection to the game was lost." Your screen: "Game paused" with **Carry on without Player 2**. In Defuse the clock stops. |
| E2 | On Player 2's screen: **Find the game again**, tap the game, **Join**. | Player 2 is back with the same cards, dice or panel; the pause notice goes. |
| E3 | Disconnect again, then on your screen **Carry on without Player 2**. | The game goes on without them (with two players it ends). |
| E4 | Press the phone's Back button. | "Close the practice table?" |

## F. How it looks and feels (the point of this checklist)
- Look at each game in **light and dark theme**. Anything unreadable — white
  wire, white lamp, yellow on white? Do the three games' colours suit them?
- Set the phone's **font size to largest**. Anything cut off or overlapping?
- Is anything too small to tap, or easy to tap by accident (Cut, Lock in)?
- Does the top of each game take too much of the screen? Is anything you
  wanted on screen now hidden behind **? Rules** or **⋮**?
- Defuse: are the rules easy to read aloud? Which ones made you stop and think
  about the wording rather than the puzzle?
- What looks unfinished or ugly? Say it plainly.

## Results
*(none yet)*
