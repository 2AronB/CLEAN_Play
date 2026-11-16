# S4–S5 phone checklist — CLEAN Defuse

Only the owner can do this: it needs two real Android phones (13 or newer).
Nothing here has been run on phones. The Defuse screen has been seen on the
emulator through the practice table (D-038), never on a real phone.

**Try it on one phone first.** On the start screen of a test build, **Practice
table** seats 2–8 players on one phone; the row of names at the top switches
whose screen you are looking at. Sections B, C, D and most of E can be tried
that way (use **Disconnect** for E1–E2), and so can the 3–8 player features
listed at the end. Two phones are still needed to know that phones connect,
that their clocks agree, and what it is like to play with another person.

**Before you start:** reinstall on both phones (steps in docs/TEST-S1.md,
"Install on each phone"). This build (0.3.0-defuse, wire version 5) and older
builds refuse to play together.

Set-up for every section: phone 1 hosts, phone 2 joins with the code, phone 2
turns on **I'm ready**. Phone 1 picks **CLEAN Defuse** under **Game**.

How a two-player mission works, so you know what to expect: each phone shows
one panel (two of wires / switches / symbols) and the rules for the *other*
phone's panel. You describe your panel out loud; the other player reads their
rules and tells you what to do. When both panels are solved, each phone gets a
key and you turn the two keys in the right order.

## A. Lobby
| # | Do this | Expect |
|---|---|---|
| A1 | Phone 1: pick CLEAN Defuse. | A **Difficulty** row appears: Easy, Normal ✓, Hard. Phone 2 shows "CLEAN Defuse (2–8 players)" and "Difficulty: Normal". |
| A2 | Phone 1: tap **Hard**, then **Easy**. | Phone 2's difficulty line follows each tap. |
| A3 | Both phones: find **Colour labels on this phone**. | A switch on each phone. Changing it on one phone changes nothing on the other. |
| A4 | Phone 1: close the game, host again. | Defuse and the difficulty you last picked are already selected. |

## B. One mission (use Easy first)
| # | Do this | Expect |
|---|---|---|
| B1 | Phone 1: **Start game**. | Both phones show a clock starting at 6:00 (Easy) and counting down together, "Mistakes ○○", **Your panel**, and **Rules you hold for other players**. The clock and mistakes stay at the top while the rest scrolls. The two panels are different kinds. Neither phone shows rules for its own panel. |
| B2 | Compare the two clocks for a minute. | They stay within about a second of each other. |
| B3 | Wires panel: the other player reads rule 1; cut that wire. | The wire shows a gap and its button says "Cut ✓". No mistake is marked. Both phones say who did what. |
| B4 | Wires panel: on purpose, cut a wire the rules do not ask for. | "Mistakes ✕○" on **both** phones, and "[name] made a mistake." The wire is not cut. |
| B5 | Switches panel: flip switches freely. | No mistakes for flipping. The other phone does not see your switches. |
| B6 | Switches panel: set what the rules say, tap **Lock the switches in**. | "Your panel: Switches — solved ✓". The list at the bottom shows it solved on both phones. |
| B7 | Symbols panel (if you get one): press the symbols in the order the rules give. | Each pressed symbol is numbered and ticked. Any symbol shown as an empty box, or in colour? Write it down. |
| B8 | Solve both panels. | Both phones show **Final step: turn the keys in order**, each with a different key name and one fact about the order. |
| B9 | Turn the keys in the right order. | "Device defused!", the time left and mistakes used, on both phones. Phone 1 has **Play again** and **Back to lobby**. |
| B10 | Phone 1: **Play again**. | A new mission at once: different panels, different rules, a full clock. |

## C. Losing
| # | Do this | Expect |
|---|---|---|
| C1 | Start on Hard and make three mistakes on purpose. | After the third: "One mistake too many" on both phones, nothing can be pressed, Play again is offered. |
| C2 | Start on Hard (4:00) and let the clock run out. | "Time ran out" on both phones at the same moment, give or take a second. |
| C3 | In the final step, turn the wrong key first. | A mistake, and "Keys turned" goes back to 0. |

## D. Colour labels
| # | Do this | Expect |
|---|---|---|
| D1 | Mid-mission, tap **⋮** (top right) > **Colour labels: off** to switch them on. | Each wire and light on that phone gets its colour's name next to it. Nothing else changes: same wires, same order, same clock. The other phone is unchanged. |
| D2 | Check the names against the rules on the other phone. | The rules use exactly the same colour names (red, blue, yellow, green, white, purple). |
| D3 | With labels off: can you tell every colour apart, in light and dark theme? White on a light background? | Write down any pair that is hard to tell apart. |

## E. Things going wrong mid-mission
| # | Do this | Expect |
|---|---|---|
| E1 | Mid-mission, phone 2: **⋮** > **Leave game**, Leave. | Phone 1 shows "Game paused", its clock stops, and nothing can be pressed. |
| E2 | Wait 30 seconds, then phone 2: **Join a game**, tap the host. | Phone 2 is back with the same panel, the same rules and the same progress. Both clocks restart from where they stopped — the 30 seconds were not lost. |
| E3 | Mid-mission, lock phone 2's screen for a minute, then unlock. | Either nothing happened, or it paused and phone 2 can rejoin as in E2. Write down which. |
| E4 | Mid-mission, lock **phone 1's** (the host's) screen for 20 seconds, then unlock. | Write down what the clocks did. The host keeps the clock, so this matters. |
| E5 | Mid-mission with phone 2 disconnected, phone 1: **Carry on without [name]**. | With two players the mission ends and phone 1 returns to the lobby alone with a new join code. |
| E6 | Mid-mission, phone 1: **⋮** > **Close game**, confirm. | Phone 2 shows "The connection to the game was lost." |
| E7 | Play a Crazy Eights and a Liar's Dice round (TEST-S2 A2–A7, B1–B5 in short). | Both still work exactly as before. |

## F. How it plays (your judgement — this is what tuning needs)
- Was it fun? Too easy, too hard, too long, too short at each difficulty?
- Were any rules confusing to read aloud or easy to misread? Which ones?
- Is anything cut off or too small? Does the page scroll far enough to reach
  the rules while watching the clock?
- Is it clear what to do in the first ten seconds without being told?

## Not possible with two phones
Everything that makes bigger groups different can be tried on one phone with
the practice table and is covered by automated tests, but has never run on
several real phones:
- **3–4 players:** each phone's lamp, the serial code held in three pieces,
  rules that ask about another player's lamp or the serial code, all three
  panel kinds at once, rules going round the table instead of in pairs.
- **5–8 players:** one panel's rules split across two or three phones; the
  lamp that starts flashing part-way through and changes a switches answer.
- **Any size above two:** carrying on after removing one of several players,
  and whether real phones stay connected with that many.
- Whether a big table really produces "chaotic shouting", and whether the time
  limits are right. Only a real group can tell.

## Results
*(none yet)*
