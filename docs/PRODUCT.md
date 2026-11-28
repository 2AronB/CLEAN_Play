# CLEAN Play — product baseline

**Status:** baseline dated 2026-11-15, **approved by the owner** ("Approve
baseline", D-022). Approval covers scope and rules, not code, dependencies or
permissions. Changes since approval are marked with their decision number.
Changed after approval: Crazy Eights is the first game, ahead of Defuse (D-030, approved);
Crazy Eights and a second small game, Liar's Dice, are built (D-031–D-033);
CLEAN Defuse is built (D-034–D-037); all screens were reworked to the owner's design preferences (D-040).
Labels: *Owner* = stated by the owner; *Proposed* = recommendation awaiting a decision.

## Purpose
A free, privacy-first collection of multiplayer games built around what phones
can do. Phones should enable the gameplay, not just replace cards or a board:
each device provides secret information, specialized controls, simultaneous
decisions and asymmetric perspectives. (*Owner*)

## Principles (*Owner*)
- **Free:** no advertisements, subscriptions or artificial gameplay restrictions.
- **Offline-first:** local multiplayer over Bluetooth or Wi-Fi, no internet, no server.
- **No accounts:** join a host's game by nearby discovery or QR code.
- **One copy of the app is enough** (*Owner*, D-041, D-043, changed 2026-11-20):
  only the host needs CLEAN Play. Everyone else scans the host's QR code and
  plays in their phone's browser, iPhones included. New games are built for the
  browser only. Defuse moved to the browser too (D-045, 2026-11-27): the host
  plays it inside the app, everyone else scans the code. Crazy Eights and Liar's
  Dice can still be joined from the app; whether that stays is still open.
- **2–8 players:** each game states its own supported counts.
- **Modular:** games share player management, lobby, networking, timers, scoring and UI.
- **Expandable:** new games are added without rebuilding the app.
- **Polished and quick to start.**

## Success example (*Proposed*)
Four friends at a table open CLEAN Play. One taps Defuse and hosts; the other
three join by scanning a QR code, enter names and mark ready. The host starts.
Each phone shows one panel of the device (wires, switches or symbols) plus the
rules for someone else's panel. They talk it through and defuse it
with seconds left, see a shared result screen and tap Play again.

## First-release requirements
| ID | Requirement | Source |
|---|---|---|
| R-001 | Game library/home screen: each game's description and supported player counts. Unbuilt games are clearly labeled as future concepts or hidden (Q-6). | Owner |
| R-002 | Create a game or join one, with no account. | Owner |
| R-003 | Host lobby: player names, ready status, game settings. | Owner |
| R-004 | Each player has their own screen that can show private information. A device only receives what its player may see. | Owner |
| R-005 | Shared game phases, timers, results and replay, reusable across games. | Owner |
| R-006 | Consistent visual language across the shell and all games. | Owner |
| R-007 | CLEAN Defuse: one complete playable cooperative mission for 2–8 players. Every player operates one panel of a fictional device (switches, symbols, wires…) and holds the rules for another player's panel; they must communicate to solve every panel before time runs out. (Revised 2026-11-15 from "one operator", D-016.) | Owner |
| R-008 | Defuse missions are generated from a small set of reusable puzzle mechanics, so games vary. Clear interactions and real cooperation over elaborate visuals or complex rules. | Owner |
| R-012 | Defuse in larger groups is qualitatively different from the 2-player game: information and actions are interdependent across the whole table, not in isolated pairs. | Owner |
| R-013 | The app collects nothing and contacts nothing outside the room. (Changed 2026-11-20, D-041: it now has the `INTERNET` permission, used only to serve its own page to browser players on the local network.) An in-app note (and later the store listing) states that local connections use Google Play services, which follows the phone's own "Usage & diagnostics" setting (D-021). (Changed 2026-11-27, D-047: Nearby and Google Play services are no longer used; the note now says the page is served only to phones on the same Wi-Fi.) | Owner |
| R-009 | Game rules and authoritative state are separate from UI; a second game can reuse lobby, identities, phases, messaging, timers and results. | Owner |
| R-010 | Devices play together locally with no account, server or internet. | Owner |
| R-011 | A simulated multiplayer/debug mode shows several player views on one development machine. Acceptable as the first way to play before R-010 exists. **Built (D-038):** the practice table on the start screen of test builds — 2–8 players on one phone with a seat switcher. | Owner |

## Defuse design (roles decided by owner, D-016; other details proposed, D-015)
- **Players:** 2–8 (*Owner*, D-014).
- **Everyone operates** (*Owner*, D-016): there is no single operator. Each
  phone shows one panel of the device plus the rules for a *different* player's
  panel. Everyone both acts and advises.
- **Original design:** same genre as other talk-it-through defusal games, but
  its own puzzles, rules and look — no copying of an existing game's modules or manual.
- **What the phones add:** nobody can solve their own panel alone — the rules
  for it are on someone else's phone, and they hold the rules someone else
  needs. With 2 players each holds the other's rules; with more, rules are dealt
  round the table so pairs overlap and several conversations run at once.
- **Mission:** one device with one panel per player (2–8 panels), a shared
  timer (about 5 minutes; exact time per player count tuned in playtesting) and
  2 shared mistakes allowed (the third ends the mission). Win = every panel
  solved in time. A player who finishes keeps advising.
- **Starter panel types (3):**
  1. *Wires* — several coloured/patterned wires; rules decide which to cut.
  2. *Switches* — a row of switches and indicator lights; rules give the target setting.
  3. *Symbols* — a grid of symbols to press in an order the advisors can work out.
  Each is generated from a seed, so the device and the matching rules change every game.
- **Bigger groups must play differently, not just bigger** (*Owner*, R-012):
  a large game must not be several 2-player games side by side; it should
  produce chaotic shouting across the whole table. Ways to get that, switched
  on as the player count rises (adopted by the owner, D-017):
  1. *Split rules* — a panel's rules are cut into fragments held by two or
     three different players, so the solver has to collect them.
  2. *Cross-panel facts* — rules depend on what is on other people's panels
     ("if anyone has a flashing light…", "use the number on the panel with the
     striped wire"), so players must call out to the whole table.
  3. *Device-wide facts* — a serial code or similar is spread in pieces across
     phones and several rules need it.
  4. *Joint actions* — a final step everyone does together: switches thrown in
     an order nobody holds completely, or two players pressing at the same moment.
  5. *Surprises* — mid-mission events (a light starts flashing on one panel and
     changes a rule on another).
  Starting scaling (tune in playtesting): 2 players = each holds the other's rules, plus a joint
  final step; 3–4 = add cross-panel and device-wide facts; 5–8 = add split
  rules and surprises. The timer does not grow in proportion to players.
- **Dealing:** panels and who-holds-whose-rules are shuffled every game,
  including on "Play again".
- **Colour:** puzzles use colour freely. A per-phone **colourblind mode**
  (*Owner* suggestion, D-019) adds labels/patterns on that phone only. Rule for
  the generator: both modes show the same puzzle with the same colour names, so
  a mission is never easier, harder or unsolvable because of the mode.
- **Settings in the lobby:** difficulty (Easy/Normal/Hard changes timer and
  rule complexity) only.

## Defuse as built (S4–S5; agent's choices under D-034, recorded in D-035 — owner has not played it)
- **Panels.** *Wires:* 4–6 coloured wires; the rules name 2–3 wires to cut, in
  order ("If the panel has exactly 2 red wires, cut the first blue wire.
  Otherwise cut wire 4."). *Switches:* 4–6 switches, each under a coloured
  light; rules say which light colours mean up or down, then later rules
  override single switches; flip freely, then lock in. *Symbols:* 6 or 9
  symbols (plain shapes such as star, triangle, moon, flag — D-039); the rules
  say which never to press and give clues ("press the moon some time before
  the star") that allow exactly one order for the rest.
- **Mistakes.** A wrong cut, a wrong symbol, locking in a wrong setting, or a
  key out of order. Two are forgiven; the third ends the mission. Progress on a
  panel is kept after a mistake.
- **Final step (every size).** When all panels are solved each phone shows a key
  with a code name and one fact ("HERON is turned straight after LYNX"). Nobody
  holds the fact about their own key. Keys must be turned in order.
- **By table size.** 2: each phone holds all of the other's rules; rules only
  ask about the panel itself. 3–4: rules go round the table (A holds B's, B
  holds C's…); every phone has a lamp colour and the device has a serial code
  held in three pieces; every panel has at least one rule about someone else's
  lamp, "anyone's" lamp, or the serial code. 5–6: each panel's rules are split
  between two phones; 7–8: between three. From 5 up, one lamp starts flashing
  20–45% of the way through the clock, and every switches panel has a rule that
  depends on it.
- **Clock.** Easy 6:00, Normal 5:00, Hard 4:00, plus 15 seconds per player
  above four. It stops while a player is disconnected.
- **A removed player** takes their panel with them. The rules and serial piece
  they held move to other phones; rules about their lamp keep the answer they
  had and say so plainly.
- **What each phone is sent:** its own panel and lamp, the rule lines and serial
  piece it holds, the clock, the mistake count, which kind of panel each player
  has and whether it is solved, and — in the final step — its own key and one
  fact. Never its own rules, another panel, or another phone's rule lines.
- **Colour labels** (the colourblind mode, D-019): a switch on each phone that
  writes the colour's name beside every wire and light. The rules always use
  those same names. The host never learns the setting.
- **Not built from the D-017 list:** two players pressing at the same moment;
  numbers read off another panel. One surprise only.

## Build order
Approved order was networking, shell, Defuse, then a card game (D-018, D-022).
The owner changed it twice: an easy known game first (D-030), then Defuse and
a practice table ahead of the finished look (D-034, D-038). As built:
networking → Crazy Eights and Liar's Dice → Defuse → practice table and a
first pass at the game screens → start screen, lobby and game screens reworked
to the owner's design preferences (D-040). Current plan and next steps: docs/PLAN.md.

## Crazy Eights (first game, D-030; built in S2 with the recommended rules, D-031)
A traditional card game, so the rules are already settled and nobody has to
design anything. It exercises exactly what every later game needs: a private
hand on each phone, turns, shared table state, and rejoining mid-game.

Requirement **R-014** (*Owner*, D-030): Crazy Eights is playable from the lobby to a
winner and back, with each phone showing only its own hand.

Rules as built (the plain version, no extras):
- One standard 52-card deck. Each player is dealt 5 cards (7 with two players).
  One card is turned face up to start the pile; if it is an eight, another is turned.
- On your turn, play one card that matches the top card's suit or rank. An
  eight can be played on anything, and you then name the suit to follow.
- If you cannot play, draw one card. If that card can be played you may play
  it or keep it; otherwise your turn ends. You may not draw while you hold a
  card you could play (D-032).
- When the draw pile runs out, the pile under the top card is shuffled to
  make a new one.
- First player to run out of cards wins. One round, then "Play again". No
  points, no special cards other than eights. In the rare case that nobody can
  play and there is nothing left to draw, the fewest cards wins (D-032).
- 2–8 players (2–5 until D-047; five cards each from three players up).
- What each phone is sent: its own hand, the top card and current suit, whose
  turn it is, and how many cards each other player and the draw pile hold.
  Never anyone else's cards.

Q-13 was settled by the owner: "Use your recommended rules" — draw one card;
2–5 players with one deck (D-031).

## Liar's Dice (second game, agent's choice under D-033 — owner has not reviewed it)
Requirement **R-015** (*Agent choice*, D-033): Liar's Dice is playable from the
lobby to a winner and back, with each phone showing only its own dice.
- 2–8 players. Everyone starts with the same number of dice and rolls in
  secret: the host picks Dice each in the lobby (Auto = 5 for 2–3 players, 4 for
  4–5, 3 for 6–8; or 3, 4, 5), D-048.
- Take turns bidding how many dice of one face there are on the whole table
  ("at least four 3s"). Each bid must be higher: more dice, or the same number
  of a higher face.
- Instead of bidding you may call "Liar". All dice are shown. If the bid was
  true the caller loses a die; if not, the bidder does. The loser starts the
  next round. No wild ones.
- A player with no dice is out and watches. Last player with dice wins.
- What each phone is sent: its own dice, how many dice everyone has, the bid,
  and — only after a call — the dice that round revealed.

## Crew (R1a, D-051; rules and choices in docs/PLAN.md R1)
Requirement **R-017** (*Owner*, D-051): Crew for 2–8 players is playable from
the lobby through three legs to a result and back, in real time, with each
phone sent only its own stations' details.
- Everyone sees the same meters; each player runs one or more stations whose
  controls each help one meter and cost another.
- Sonar alone hears patrols; the chart (Navigator, or Sonar at 4–6) alone
  shows where the safe depth goes and the narrows.
- Lose all the Air or Hull, or be heard three times, and the trip fails.
- The host picks Easy, Normal or Hard. Stations are dealt at random each trip.

## Hearts (C1, D-050; rules and choices in docs/PLAN.md C1)
Requirement **R-016** (*Owner*, D-050): Hearts for 3–8 players is playable from
the lobby to a winner and back, with each phone showing only its own hand and
the cards passed to it.
- Everyone first names who sits on their left, so passing and turns follow the
  real table. Play again keeps the seats.
- Traditional rules: pass 3 (2 at 7–8 players) left, right, across, hold; 2♣
  leads; follow suit; no points on the first trick; hearts not led until
  broken; hearts 1, Q♠ 13; shooting the moon gives everyone else 26.
- Low cards are taken out at 3 and 5–8 players so the deck deals evenly.
- The host picks **Play to** 25, 50, 75 or 100; lowest total wins, ties share.

## How every game behaves in the lobby (D-032, agent's choices)
- The host picks the game and starts it when every other player is ready.
- If a player disconnects the game pauses on every phone until they rejoin;
  the host may carry on without them. Nobody new can join mid-game.
- After a game the host chooses Play again or Back to lobby.

## Non-goals for the first release
- Any game beyond those built (AGENTS lists them) without the owner asking.
- Matchmaking, cloud sync, online play, accounts, leaderboards.
- A large Defuse content library or elaborate visuals.
- Infrastructure for games that have not been tested.

## Game ideas (backlog — not authorized)
| Game | Core mechanic |
|---|---|
| Charades | Timed word guessing |
| Trivia | Solo/team questions and scoring |
| Impostor | Hidden-word social deduction |
| Draw | Collaborative drawing and guessing |
| Vote | Anonymous answers and voting |
| Cards | Traditional card games with private hands |
| Bluff | Convincing false answers to trivia questions |
| Defuse | Cooperative bomb-defusal puzzles with distributed instructions |
| Telephone | Drawing and guessing chains |
| Crew | Cooperative distributed control stations, in real time: a submarine crew, 2–8 players (built, R1a in PLAN, D-051) |
| Signal | Asymmetric information and collaborative decoding |
| Heist | Cooperative infiltration with a possible undercover cop |
| Sabotage | Cooperative spacecraft operation with hidden sabotage |
| Deep | Submarine operation with possible betrayal: Crew's submarine plus a possible mole (proposal R1b in PLAN, not approved) |
| Network | Distributed cybersecurity defense with an insider threat |
| Case | Cooperative investigation with a hidden guilty participant |
| Hearts | Traditional trick-taking with private hands, 3–8 players (built, C1 in PLAN, D-050) |
| Treaty | Short negotiation game: private messages, secret orders revealed together (D-049) |
| Herd | Match the room's most common answer (built, D-049) |
| Categories | One letter, six categories, a clock; unique answers score (built, D-049) |

Strongest long-term direction: cooperative games with asymmetric information
and possible hidden adversaries. (*Owner*)

### Flagship concept: CLEAN Heist (first version H1 built, D-046)
- Players take operational crew roles; more roles appear as player count grows.
- One random player may secretly be an undercover officer — or there may be none.
  The officer has a real crew job plus a hidden police objective, and can
  undermine the mission through actions that look like mistakes, or just stay hidden.
- After each round players may vote to eliminate a suspect. Eliminating an
  innocent loses immediately (an essential capability is gone).
- After a successful heist the crew decides whether an officer exists and who.
  Missing a real officer loses; accusing an innocent loses.
- Replayability from procedural systems (equipment, configurations, security
  behavior, information distribution, complications), not handcrafted puzzles.
- Evidence comes from real player actions and simulated failures; roles observe
  different parts of an incident, so accident vs. sabotage is possible but not
  trivial to tell apart.
- The cooperative mission must be fun even when there is no officer.

H1 (D-046, rules in docs/PLAN.md "Proposal: CLEAN Heist") is the smallest
playable version: three stages of talk-it-through tasks, heat, an officer in
about two games out of three who needs 2 or 3 failed tasks as evidence, arrest
votes after each stage and a final vote. Procedural equipment and security,
more complications and two officers wait for real playtests.

## Settled answers (history in docs/DECISIONS.md)
| Topic | Answer | Decision |
|---|---|---|
| Platforms | Host: Android app. Other players: any phone's browser on the same Wi-Fi or the host's own network (every game but Defuse) | D-010, D-041, D-043 |
| Minimum Android | 13, so the app never asks for location | D-020 |
| Distribution | Google Play | D-013 |
| Local connection | Host phone's own web server, players in the browser (was Nearby, D-012) | D-041, D-047 |
| Google's Nearby analytics | Keep Nearby; disclose in the app and store listing | D-021 |
| Joining | 4-digit join code on the host's phone; host can reset it; removing a player changes it | D-028, D-029 |
| Player drops | Game pauses and they can rejoin; host leaving ends the game | D-022 |
| Unbuilt games | The playable game(s), plus a "Coming later" row of a few concepts; the rest hidden | D-022 |
| Saved data | Player name and last-used settings only; no history or stats | D-022 |
| Accessibility | Optional per-phone colourblind mode; system font size; light and dark | D-019, D-022 |
| Defuse | 2–8 players, everyone operates, group scaling; details in "Defuse design" | D-014–D-017 |

## Open questions
- **Q-14 Polish before or after the first game.** Done in that order: games first, polish next (PLAN S3).
- **Q-16 Review the agent's Defuse choices** (D-035–D-037) after playing it:
  puzzles, numbers, wording, and the two D-017 ideas left out.
- **Q-15 Review the agent's choices.** D-032 (lobby and pause behaviour, small
  Crazy Eights rules) and D-033 (Liar's Dice as the second game, no wild ones)
  were made while the owner was away. Keep, change or drop?
- **Test phones.** The owner has two Android phones (one on Android 16, both
  13+). Anything above two players is unverified on real hardware until more
  phones can be borrowed.
