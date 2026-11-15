# CLEAN Play — product baseline

**Status:** draft dated 2026-11-15, built from the owner's ideation summary and
the discovery decisions D-001…D-021. All open questions are answered or have a
proposed default. **Approved by the owner on 2026-11-15 ("Approve baseline")**,
including the items still marked *Proposed* below (D-022). Approval of the
baseline does not authorize code, dependencies or permissions.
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

## First-release requirements (provisional)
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
| R-013 | The app requests no internet permission and collects nothing. An in-app note (and later the store listing) states that local connections use Google Play services, which follows the phone's own "Usage & diagnostics" setting (D-021). | Owner |
| R-009 | Game rules and authoritative state are separate from UI; a second game can reuse lobby, identities, phases, messaging, timers and results. | Owner |
| R-010 | Devices play together locally with no account, server or internet. | Owner |
| R-011 | A simulated multiplayer/debug mode shows several player views on one development machine. Acceptable as the first way to play before R-010 exists. | Owner |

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

## Proposed order (*Proposed* in the ideation notes; owner to confirm)
Revised by the owner 2026-11-15 (D-018): networking first — "All of the game
relies on the networking."
1. Local multiplayer — real phones find each other, join a lobby and stay in sync.
2. App shell and lobby — design system, game selection, finished look.
3. Defuse — one cooperative mission on real phones.
4. Second game (a simple card game such as Crazy Eights) — proves the shared
   framework: hidden hands, turns, shared state, reconnects.

## Non-goals for the first release
- Heist and every game other than Defuse.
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
| Crew | Cooperative distributed control stations |
| Signal | Asymmetric information and collaborative decoding |
| Heist | Cooperative infiltration with a possible undercover cop |
| Sabotage | Cooperative spacecraft operation with hidden sabotage |
| Deep | Submarine operation with possible betrayal |
| Network | Distributed cybersecurity defense with an insider threat |
| Case | Cooperative investigation with a hidden guilty participant |

Strongest long-term direction: cooperative games with asymmetric information
and possible hidden adversaries. (*Owner*)

### Flagship concept: CLEAN Heist (do not build yet)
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

Implication for today's architecture: keep an action log and per-role views
possible, but build nothing for Heist now.

## Open questions
- **Q-1 Platforms.** RESOLVED 2026-11-15: Android only for now (DECISIONS D-010).
- **Q-2 Local transport.** RESOLVED 2026-11-15: Nearby Connections (D-012).
  Facts checked against Google's docs 2026-11-15 (PLAN). Still to do: get the
  library/permissions approved and test on real phones, including 8 devices.
- **Q-3 Distribution.** RESOLVED 2026-11-15: Google Play (D-013).
- **Q-4 Defuse details.** Player count (D-014) and roles (D-016) resolved. Panel
  types, timer, mistakes and difficulty are proposed in "Defuse design" (D-015).
- **Q-5 Interruptions.** *Proposed default:* if a player drops, the game pauses
  and they can rejoin; if the host leaves, the game ends for everyone. Only
  matters from slice S4; confirm before then.
- **Q-6 Unbuilt games in the library.** *Proposed default:* Defuse is playable;
  a short "Coming later" row shows a few concepts (Cards, Impostor, Heist),
  clearly not tappable to play. The rest stay hidden.
- **Q-7 Saved data.** *Proposed default:* only the player's name and last-used
  settings are kept on the device. No history or stats in the first release.
- **Q-8 Accessibility.** Colourblind mode as an optional per-phone setting
  (D-019). *Proposed default:* text follows the system font size; light and dark themes.
- **Q-9 Test phones.** Owner has two Android phones (2026-11-15; Android
  versions not yet known). Two-player play can be verified; 3–8 players stays
  unverified until more phones are borrowed for a test session.
- **Q-10 Minimum Android version.** RESOLVED 2026-11-15: Android 13 (D-020), so
  the app never asks for location permission. Both owner phones are 13+ (one on 16).
- **Q-11 Google's Nearby analytics.** Google's docs say usage analytics are
  collected by the Play services Nearby SDK, with a per-user opt-out in the
  phone's Google settings. No developer-side off switch was found in the pages
  read. RESOLVED 2026-11-15: keep Nearby and disclose (D-021, R-013).
