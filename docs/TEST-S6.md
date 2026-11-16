# S6 one-phone checklist — practice table and the new game screens

Needs **one** Android phone (13 or newer) with the test build (0.4.0-practice).
About 20 minutes. Nothing here has been run on a real phone. The agent has
seen the rows marked *(seen)* on the emulator; the rest it has not seen at all.

Install: steps in docs/TEST-S1.md, "Install on each phone" (one phone is enough).

How the practice table works: every player is on this phone. The bar of names
at the top chooses whose screen you are looking at, and you act as that
player. It cannot show whether real phones connect — that is docs/TEST-S5.md.

## A. Opening it
| # | Do this | Expect |
|---|---|---|
| A1 | Start screen: find **Practice table (test builds only)**. Set Players to 4, tap **Open a practice table**. | *(seen)* A lobby with you and Player 2–4, all Ready. A bar at the top with four names; yours is marked ●. No permission question. |
| A2 | Tap **Player 3** in the bar, then your own name. | *(seen)* Player 3's lobby (no join code, no Start button), then yours again. |

## B. CLEAN Defuse (pick it, Easy, **Start game**)
| # | Do this | Expect |
|---|---|---|
| B1 | Look at the top of the screen and scroll. | *(seen)* Clock, "Mistakes ○○", your lamp and serial part stay put while the panel and rules scroll. |
| B2 | Visit each player. | *(seen)* Wires, switches and symbols panels; each player's rules are for *other* players' panels. Clocks agree to the second. |
| B3 | Solve one panel properly: read its rules on the other players' screens (the rules card says whose they are), then cut, set or press. | Panel says "solved ✓"; "1 of 4 panels solved" on every screen. |
| B4 | Make a mistake on purpose. | "Mistakes ✕○" on every screen, and who made it. |
| B5 | Solve every panel. | **Final step: turn the keys in order** on every screen, each with a different key and one fact. Turning them in order gives "Device defused!", and **Play again** is the first thing on the host's screen. |
| B6 | Play again; this time make three mistakes. | "One mistake too many". |
| B7 | Play again on Hard and wait. | In the last 30 seconds the clock turns red; at 0:00 "Time ran out". |
| B8 | Mid-mission: switch **Colour labels on this phone** on. | Colour names appear by every wire and light and by your lamp. Nothing else changes. Do the names fit, especially under the switches? |
| B9 | Open a table with 6 players, start Defuse, play slowly. | Each panel's rules are split over two players. Somewhere between a fifth and half-way through the clock, one player gets "Your lamp has started FLASHING" and every switches answer changes. |

## C. Crazy Eights
| # | Do this | Expect |
|---|---|---|
| C1 | Start it (2–5 players). | *(seen)* The card to beat and "Your turn…" stay at the top. Cards you can play have a coloured outline; the others are faded. |
| C2 | Play through, switching to whoever's turn it is. | *(seen for one card)* The played card becomes the card to beat; the ▶ marker moves. |
| C3 | Play an 8. | A box asks for the suit and says how many of each you hold. Afterwards "Suit to follow" shows at the top. |
| C4 | When nothing fits. | *(seen)* A **Draw a card** button above your cards. |
| C5 | Finish a game. | "You win!" / "[name] wins!" at the top; **Play again** first on the host's screen. |

## D. Liar's Dice
| # | Do this | Expect |
|---|---|---|
| D1 | Start it. | *(seen)* Your dice drawn with pips; a bid box with a count and six faces to tap. Is it obvious which face is chosen? |
| D2 | Bid, switch to the next player, **Call liar**. | *(seen)* "Last round" shows everyone's dice with the bid's face bright and the rest faded; the count is right. |
| D3 | Play until someone is out, then to a winner. | The player with no dice shows "out"; a winner line at the top. |

## E. Things going wrong
| # | Do this | Expect |
|---|---|---|
| E1 | Mid-game, view Player 2 and tap **Disconnect**. | *(seen)* Player 2's screen: "The connection to the game was lost." Your screen: "Game paused" with **Carry on without Player 2**. In Defuse the clock stops. |
| E2 | On Player 2's screen: **Find the game again**, tap the game, **Join**. | Player 2 is back with the same cards, dice or panel; the pause notice goes. |
| E3 | Disconnect again, then on your screen **Carry on without Player 2**. | The game goes on without them (with two players it ends). |
| E4 | Press the phone's Back button. | "Close the practice table?" |

## F. How it looks and feels (the point of this checklist)
- Switch the phone to **light theme** and look at each game. Anything
  unreadable — white wire, white lamp, yellow on white?
- Set the phone's **font size to largest**. Anything cut off or overlapping?
- Is anything too small to tap, or easy to tap by accident (Cut, Lock in)?
- Does the status strip take too much of the screen?
- Defuse: are the rules easy to read aloud? Which ones made you stop and think
  about the wording rather than the puzzle?
- What looks unfinished or ugly? Say it plainly.

## Results
*(none yet)*
