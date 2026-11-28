# CLEAN Play — plan

Status on 2026-11-21: slices S0–S2, S4–S6, W1 (browser players, D-041),
F1 (browser first: Impostor, Vote, Telephone, D-043) and F2 (Charades, Bluff,
Bid, D-044) are built and merged into `main`. Only the host needs the app. **Nothing further is authorized.** "Next steps" below is a proposal; each
slice needs the owner's go-ahead.

## How the app is put together
- **Stack:** Android 13+, Kotlin + Jetpack Compose (D-010, D-011, D-020).
- **Layers:**
  1. **Game core** (`game/`) — pure rules per game: `GameType` deals a game from
     a seed; `GameState` applies a move or refuses it and produces each player's
     private view. Moves and views are short text. A game may offer one lobby
     setting and may have a clock (D-036). Built: `CrazyEights.kt`,
     `LiarsDice.kt`, `Defuse.kt`.
  2. **Session** (`session/`) — lobby and game table: players, ready, join code,
     rejoin, starting a game, carrying moves to the host and each player's own
     view back, pause on a drop, play again. The host holds the one true state
     (D-008). `PracticeTable.kt` runs a host and simulated players on one phone.
  3. **Transport** (`net/Transport.kt`) — "send bytes to host / to a player".
     Real: `NearbyTransport.kt` (Google Nearby Connections, D-012). In-memory:
     `LocalNetwork.kt`, used by the tests and the practice table.
  4. **Screens** (`ui/`, `PlayViewModel.kt`) — show only what the session gives
     them. `ui/App.kt` is the shell; `ui/GameScreens.kt` has, per game, a status
     strip that stays put and a body that scrolls.
- **Adding a game:** one rules file in `game/`; a status, a body, its buttons
  and its rules text in `ui/GameScreens.kt`; a palette in `ui/Theme.kt`; one
  line in `Games.all`; three lines in the game frame in `ui/App.kt`. Lobby and network code do not change.
- **Secrets:** a phone is only ever sent what its player may see. Rejoin keys
  never leave the host (D-027). New phones need the host's join code (D-028).

## What is built
| Slice | Content | Checked by |
|---|---|---|
| S0–S1 | Project, networking, lobby, join code | Tests; owner's phones (docs/TEST-S1.md, part run) |
| S2 | Crazy Eights, Liar's Dice | Tests; emulator via practice table; phones not yet (docs/TEST-S2.md) |
| S4–S5 | CLEAN Defuse rules and screens (D-034–D-037) | Tests (every mission solvable, 2–8 players); emulator via practice table; phones not yet (docs/TEST-S5.md) |
| S6 | Practice table, test builds only (D-038); first pass at how the three games look and play (D-039) | Tests; emulator; one phone not yet (docs/TEST-S6.md) |
| W1 | Players without the app join from a web browser: the host serves its own page on the local network, QR code in the lobby, optional local-only hotspot (D-041). Liar's Dice only in the browser. | Tests (web server over real sockets, QR codes read back and decoded by OpenCV); emulator host + this computer's browser through a forwarded port; iPhone not yet (docs/TEST-W1.md) |
| D1 | CLEAN Defuse in the browser, page-only (D-045): page section, rule sentences sent by the host, protocol 7. App screen removed. | Tests (a whole mission won by three browser seats over real sockets; sentences match the rules' wording); emulator host + two browser tabs; phones not yet (docs/TEST-W1.md D) |
| S3 | Finished look. Built (D-040): colours per game, start screen with a game library, lobby, the three game screens. **Not built, not authorized:** "Coming later" row, in-app theme choices, removing the S1 test message | Tests; emulator via practice table (light theme, 4 players; dark for Defuse and the lobby); phones not yet |

Library and permissions (unchanged since S1): `play-services-nearby:19.3.0`
(pinned, D-024); `BLUETOOTH_ADVERTISE`, `BLUETOOTH_CONNECT`, `BLUETOOTH_SCAN`,
`NEARBY_WIFI_DEVICES` (one runtime prompt), `ACCESS_LOCAL_NETWORK`,
`ACCESS_WIFI_STATE`, `CHANGE_WIFI_STATE` (D-025), and `ACCESS_NETWORK_STATE`
added by the library (D-026). `INTERNET` since W1 (D-041), only to serve the
page on the local network. `FOREGROUND_SERVICE` and
`FOREGROUND_SERVICE_CONNECTED_DEVICE` since D-042, so a hosting phone stays
reachable in the background. No location.

What Google's docs say about Nearby Connections (read 2026-11-15): fully
offline; encrypted; messages up to about 32k delivered in order; no stated
limit on connected devices; searching can break live connections, so the app
stops searching once joined; Play services collects its own usage analytics,
which each phone's owner can switch off (disclosed in the app, D-021). The
docs list the two Wi-Fi state permissions as Android 12 and older only, but
Nearby 19.3.0 refused to start without them.

## Next steps (proposed 2026-11-16 — none authorized)
In order. Steps 1–3 need the owner, not code.

1. **Owner: one phone, one sitting — docs/TEST-S6.md.** Install the test
   build, open the practice table, play each game once. This is the cheapest
   check there is and covers what the agent could not see on the emulator
   (a finished Defuse mission, mistakes, the surprise, colour labels, light
   theme, large text).
2. **Fix round.** Whatever step 1 turns up. Small, no new slice needed if it
   is wording, layout or tuning numbers.
3. **Owner: two phones — docs/TEST-S5.md, then TEST-S2 and the TEST-S1
   leftovers.** Only what one phone cannot show: phones find each other, clocks
   agree, drop and rejoin over the air, the possible freeze after "Host a game".
4. **S7 — Defuse for real people** *(proposed)*. After the owner has played it:
   tune clock and difficulty from what happened; a short "how to play" card
   before the first mission and per panel; vibration on a mistake and in the
   last 30 seconds (needs the VIBRATE permission — a new permission, so it
   needs approval, or leave it out); the two ideas left out of D-017 if the
   game needs them. Verification: rule tests stay green; practice table; a
   playtest.
5. **S3 — Finished look, the rest** *(not authorized)*. The screens were
   reworked on 2026-11-16 (D-040). Left: the owner's reaction to them first;
   then a "Coming later" row (R-001), theme or palette choices if wanted,
   large text and small screens checked properly, and removing the S1 "test
   message" leftovers.
6. **S8 — Safe to hand to strangers** *(proposed)*. Nearby's matching-digits
   check so a nearby phone cannot pose as the host (open since D-028); a
   release build with the practice table hidden; re-check Google Play policy
   and the data-safety answers (D-013). Publishing itself stays a separate
   decision.
7. **Borrowed-phones night.** Three or more real phones, Defuse at the largest
   group available. The only way to settle R-012 ("chaotic shouting") and
   whether Nearby holds 5–8 phones.

Why this order: steps 1–3 cost the owner an hour and may change everything
after them. Tuning Defuse (S7) before polishing (S3) avoids polishing screens
that then change. Hardening (S8) matters only once someone outside the room
might install it.

Added 2026-11-20: **W1 — players join from a web browser** was approved and
built (D-041); see below. Its owner check is docs/TEST-W1.md (one Android
phone, one iPhone). It has worked (2026-11-20). F1, "family night, browser first", below, was
approved and built (D-043), then F2 (D-044).

Decisions the owner will be asked for along the way: whether the practice
table should ever be visible to players; VIBRATE or no vibration; whether
Liar's Dice stays (D-033); whether to keep Crazy Eights' no-draw-when-you-can-
play rule (D-032).

## Players join from a web browser (W1 — approved and built 2026-11-20, D-041)
As built: `net/WebTransport.kt` (web server, WebSocket, the combined
transport), `net/LocalHotspot.kt`, `ui/QrCode.kt`, `ui/BrowserJoin.kt` (lobby
card), the page in `app/src/main/assets/web/index.html`. Prototype steps 1–4
below are done; step 5 is docs/TEST-W1.md. Learned on the emulator: making the
hotspot switched the host's own Wi-Fi off; phones that cannot do both will do
the same. The original proposal follows.


**Owner's reason (2026-11-20):** "a big hiccup to people using this will be
finding a room with 6 androids and no iphones. Only needing one install would
help usability a lot."

**Idea.** The host's Android phone, besides Nearby, serves a small web page on
the local network. Other players scan a QR code on the host's screen and play
in Safari or Chrome. This works for iPhones and for Android phones without the
app. Only the host installs anything. Nothing touches the internet.

**Why it fits what is built.** The host already holds the true state, sends
each seat only its own view, and takes moves as short text (`session/Protocol.kt`).
A browser seat would be one more kind of connection behind `HostTransport`
(`net/Transport.kt`), speaking the same messages over a WebSocket. Lobby, join
code, rejoin, pause and the game rules stay as they are. The host runs Nearby and
the web server side by side, so app players and browser players can share a table.

**Two ways onto the same network**, both offered on the host's screen:
1. *Same Wi-Fi.* QR code with the page's address (for example
   `http://192.168.1.23:8080`). Works on most home Wi-Fi. Fails on networks
   that stop devices seeing each other (hotels, cafés, many guest networks).
2. *The host phone's own network.* Android's "local-only hotspot" makes a
   private Wi-Fi network without internet. First QR code joins it (iPhone
   cameras read Wi-Fi QR codes), second opens the page. Works anywhere, uses no
   mobile data. Uses the already-approved `NEARBY_WIFI_DEVICES` and
   `CHANGE_WIFI_STATE`; no location.

**What it needs approved.**
- **The `INTERNET` permission.** Android needs it for *any* network socket,
  even one that only talks to phones in the room. Reverses R-013's "requests no
  internet permission". The app would still contact nothing outside the room,
  and the page would load nothing from outside (no web fonts, no scripts from
  elsewhere). It is granted at install with no prompt; ordinary Android has no
  switch to refuse it.
- **Changing D-010** ("Android only, no cross-platform machinery") to allow a
  browser player. No iPhone app, no Apple developer fee.
- **No new library.** The web server and WebSocket would be written with
  Java's built-in network classes (a few hundred lines). The page is plain
  HTML and JavaScript stored inside the app.

**If the internet permission is blocked anyway** (some phones and firewall
apps can switch off an app's network access): the web server fails to start,
the host's screen says "Browser players unavailable on this phone", and
everything else works as today. Nearby runs inside Google Play services, so it
does not depend on this app's permission. The prototype must show this.

**Costs and limits.**
- Each game's screen is written twice: Compose for the app, HTML for the
  browser. Rules are not. Liar's Dice is cheapest, then Crazy Eights; Defuse
  most work.
- Only an Android phone with the app can host. An iPhone hosting needs an iOS
  app.
- Browser traffic on shared Wi-Fi is not encrypted (Nearby's is). Someone on the
  same Wi-Fi with the right tools could read another player's hand. On the
  host's own hotspot only people with its password are on the network.
- Plain `http://` pages cannot keep the screen awake or vibrate on iPhone. A
  locked iPhone drops its connection; the existing pause and rejoin handle
  that, and the page remembers its rejoin key in the browser.

**Prototype first (W1), then decide.** Smallest test that settles it:
1. Add `INTERNET`; a web transport behind `HostTransport`; the host lobby shows
   a QR code (drawn by our own code, no library) and the address in words.
2. A browser page for the lobby (name, join code, ready) and Liar's Dice only.
3. Local-only hotspot as the second option, with its Wi-Fi QR code.
4. Tests: the web transport through the same lobby and game tests as Nearby
   and the in-memory network; the codec unchanged.
5. Owner checks (needs one Android and one iPhone): home Wi-Fi, then the
   host's hotspot; drop and rejoin by locking the iPhone; an app player and a
   browser player at one table.
If it works and the owner wants it: Crazy Eights and Defuse pages, then a
decision on whether the Play listing's wording changes (D-013, D-021).

Not settled yet, to learn from the prototype: whether iPhones keep a Wi-Fi
connection that has no internet without nagging; whether Nearby and the
local-only hotspot can run on the host phone at the same time.

## Proposal: family night, browser first (F1 — approved 2026-11-20, D-043)

**Owner's ask (2026-11-20):** "a few simple games that we could build so I
can test this with extended family", and: "I think we should move exclusively
to one person hosts and the rest are in the browser?"

### Browser first or browser only: recommendation
Recommend **browser first now, decide on browser only after the family
night.** Concretely: the host has the app and everyone else is told to scan
the code; new games are built for the browser only; **Join a game** stays for
the three games that already have app screens, but gets no new work.

Why browser first: one install, iPhones included, and W1 has now worked on an
Android (Galaxy S24), an old iPhone 6s and the host phone's own network.

Why not remove app joining yet:
- Browser joining has been tried once, by the owner. Extended family brings
  many phones, guest Wi-Fi and older browsers. Nearby is the fallback when a
  room's Wi-Fi blocks phones from seeing each other.
- Android guests on Android 17 may need to allow Chrome's Nearby devices
  permission first (seen on the S24). That is a step per guest.
- Shared Wi-Fi traffic is not encrypted; Nearby's is. Fine among family; worth
  knowing.

What browser only would gain later: the Nearby library could go, and with it
Google Play services' usage reporting (D-021) and the Bluetooth permissions.
The app would get simpler and the Play listing easier to explain. Worth
deciding with the family night's results in hand.

### The host's own screen
Each game today has two screens: Compose for app phones, HTML for browsers.
For new games, recommend the host also plays **through the same page**,
shown inside the app with Android's built-in WebView (part of Android, not a
new library). Then a new game is its rules (Kotlin, tested as now) plus one
page. The lobby, join code card and QR codes stay in Compose. Trade-off: the
page has to follow the design preferences (`..\DESIGN-PREFERENCES.md`)
itself, and app players on **Join a game** could not play these new games
(the lobby already blocks a game a seat cannot show). Alternative: keep two
screens per game, about double the screen work.

### Games (all in PRODUCT's backlog list; original rules text and content)
Ordered by effort. Each needs phones for something hidden or simultaneous.
1. **Crazy Eights in the browser.** Rules exist; only the page is new. Gives
   the family a familiar card game. 2–5 players.
2. **Impostor** (backlog "Impostor"). Everyone's phone shows the same secret
   word, except one player's, which says "You're the impostor" and the word's
   category. In turn, each says one word about the secret out loud; two rounds;
   then everyone votes on their phone at the same moment. Caught impostor gets
   one guess at the word to steal the win. 3–12 players, ~5 minutes a round.
   Needs a word list we write (family-friendly, ~300 words in ~15
   categories).
3. **Vote** (backlog "Vote"). A prompt appears ("Who would survive longest on
   a desert island?"); everyone secretly picks a player; the host's screen
   reveals the tally. A second round type: a number question ("How many
   cousins are in this room?"), closest guess scores. Points over ten
   prompts. 3–12 players. Needs ~150 prompts we write.
4. **Telephone** (backlog "Telephone"). Everyone writes a short phrase; it
   passes to the next phone, who draws it; the next describes the drawing;
   and so on round the table. At the end, each chain is shown step by step on
   the host's screen. 4–12 players. Needs drawing with a finger in the
   browser: the most new work of the four, and the funniest to watch.

Not proposed for this round: Defuse in the browser (largest page, timing-
sensitive; better once the family night shows browsers hold up), trivia and
charades (need large question/word banks to stay fresh).

### Changes to shared code these need
- **More than 8 players** for Impostor, Vote and Telephone: a per-game limit
  instead of the fixed `MAX_PLAYERS = 8`, up to 12. Lobby message changes, so
  `PROTOCOL_VERSION` goes up and app players need the new build.
- **A host screen everyone can glance at** for reveals (Vote tallies,
  Telephone chains): the host's own view, no new screen type.
- **Word and prompt lists** stored inside the app as plain text; nothing
  downloaded. Owner reviews them before the family night.
- No new permission, library or service. WebView is built into Android.

### Suggested order
F1a: host plays through the page (WebView) + Crazy Eights page. F1b:
per-game player limit + Impostor. F1c: Vote. F1d: Telephone. Each ends with
tests and an emulator check, with the browser pane standing in for guests;
the family night is the real test.

### Decisions needed from the owner
1. Browser first now (keep **Join a game** for existing games), or browser
   only now?
2. Host plays through the page in the app (WebView), or two screens per game?
3. Which games, in what order (default: the four above, in that order)?

## Risks and unknowns
| Risk | Why it matters | How to settle |
|---|---|---|
| Defuse is untested by people | Every mission is proven solvable, but fun, wording, time limits and R-012 are guesses. | Steps 1, 4 and 7. |
| More than 2 real phones | Owner has 2 phones. 3–8 players work on simulated phones only. Google states no device limit. | Step 7; report as unverified until then. |
| Phone sleeps / walks away mid-game | Could stall or end a game for everyone; the host phone also keeps the Defuse clock. | Built: pause, rejoin, carry on. On real phones: TEST-S1 C3–C4, TEST-S2 C, TEST-S5 E. |
| Possible freeze after "Host a game" | "Isn't responding" appeared twice on an overloaded emulator while Nearby started. | Watch for it in step 3; if real, move Nearby start-up off the main thread. |
| Host impersonation | The join code is typed into whichever phone answers to the host's name (D-028). | S8. |
| Practice table leaks into a release | Playing every seat yourself spoils the games. | It is shown only in debuggable builds; S8 adds a release build and checks it. |
| Google Play review (D-013) | Nearby permissions need a stated reason and a data-safety declaration; policies change. | S8; reuse CLEAN Stretch docs/PLAY_RELEASE.md. |
| A VPN on the host phone (W1) | Android blocks other phones from reaching an app that a VPN covers; browser players cannot join. Seen on the owner's phone with Tailscale. | The lobby warns; the host pauses the VPN or excludes CLEAN Play. Nothing the app itself can change. |
| Old Nearby library | Pinned to 19.3.0 because newer ones need newer build tools (D-024). | Revisit at the next toolchain upgrade across the CLEAN apps. |

## Owner's next direction (2026-11-27, not yet proposed or approved)
Browser play held up on real phones (two Androids, two newer iPhones, Liar's
Dice; see docs/TEST-W1.md). The owner plans to work next on:
- **CLEAN Defuse in the browser** (earlier left out as the largest, most
  timing-sensitive page). Would make every game playable with one copy of the
  app. Proposed below as D1.
- **A traitor game**: hidden-traitor play. The owner asked for it to be
  CLEAN Heist; proposed below as H1.
The agent writes a proposal for each here before building.

## Proposal: CLEAN Defuse in the browser (D1 — approved and built 2026-11-27, D-045)

**As built (differs from the proposal):** the owner chose page-only ("All games
should have one host and the rest scan the QR code to join"), so Defuse's app
screen was removed and app players can no longer be dealt into it; the
practice table cannot play it either (it has no browsers). Symbols in rule
sentences travel as "{#2605}" codes, because game data on the wire is plain
ASCII. Colour labels are a link on the panel, not in the bar, so the host's
page has it too.

**Goal.** A Defuse mission with only the host's copy of the app: every other
player defuses from the browser page, iPhones included. Success: the owner's
group plays a whole mission (panels, mistakes, the flashing lamp at 5+, the
key step, result, Play again) with at least two browser players, on the
host's hotspot and on home Wi-Fi.

**What stays the same.** The rules in `game/Defuse.kt`: same missions, same
moves (`C2`, `T1`, `L`, `Pc`, `K`), same per-player view. Each browser phone
is still sent only its own panel, its own lamp, its serial pieces and the rule
lines it holds, never anyone else's (architecture rule; D-008). The host
phone keeps the one clock (D-036). Lobby, joining, pause and rejoin need no
change.

**What changes.**
1. **The page gets a Defuse section** in `app/src/main/assets/web/index.html`,
   built like the app screen (D-040): pinned at the top the clock, mistakes
   (two allowed), this phone's lamp (flashing when it does) and serial pieces;
   then this phone's panel — wires to tap and cut, switches to flip plus
   **Lock in**, or the symbol grid; then the trays of rules this phone holds
   for other panels, with "solved ✓" as panels finish; then the key step and
   the result card. Steel-blue palette from `ui/Theme.kt`, light and dark,
   and the same plain symbol glyphs (D-039). Rules behind **? Rules**.
2. **Rule sentences come from the host, not from page code.** Today each phone
   turns the coded rule lines into sentences in Kotlin (`Line.text`).
   Recommended: the host adds the finished sentence next to each coded line in
   the view, with a marker where a player's name goes (the page writes "your"
   or the name). The wording then lives in one place and the existing tests
   still solve missions from the codes (the reason sentences were not sent
   alone, D-035). Costs: a slightly longer view and **wire protocol 7**, so
   every app phone needs the new build. Alternative: write the wording again
   in the page's JavaScript (no protocol change, but two copies of the wording
   to keep in step, and the page's copy has no automated test).
3. **The page counts the clock down itself** from the time left in each view
   and when that view arrived, as the app does (D-036). Every view the host
   sends resets it, so a page cannot drift by more than the gap between
   messages; a pause or a dropped player stops it everywhere.
4. **Colour labels** (D-019, D-037): a switch on the page's game bar, next to
   **? Rules**, adds the colour name under every wire and light. Saved in that browser
   only, like the name; never sent to the host.
5. **Defuse added to the games the page can draw** (`WEB_GAMES`), so the host
   may start it with browser players in. Defuse stays in the app too (not
   page-only), so app players and browser players can share a mission, and
   the host keeps playing it on the app screen.

**Recommendation on the app screen.** Keep it for now. Making Defuse page-only
(like the F1/F2 games, D-043) would mean one screen to maintain instead of two,
but it would throw away a finished, tested screen before anyone has played
either. Decide after the owner's playtest.

**Not in this proposal.** Tuning the clock, difficulty or rules (that is S7,
after people have played); vibration (no `VIBRATE` permission, and plain
`http://` pages cannot vibrate on iPhone anyway); sound; any new dependency,
permission or network use.

**Known limits.**
- An iPhone's screen may lock mid-mission (a plain `http://` page cannot keep
  it awake). That drops the player: the mission pauses and they rejoin the same
  panel (D-022). The page will say "Set Auto-Lock to 5 minutes or more" before
  the mission starts.
- Browser traffic on shared Wi-Fi is not encrypted (see W1). A determined
  player on the same Wi-Fi could read another phone's rules. The host's
  hotspot avoids strangers but not players at the table.
- Small or old phones (iPhone 6s): Hard has 9 symbols and 6 wires; the panel
  must still fit without sideways scrolling at 320 px wide.

**Work, in order.** (a) Sentences in the view, protocol 7, tests; (b) page
section: panel, top strip, rule trays, key step, result; (c) clock and pause on
the page; (d) colour labels; (e) Defuse in `WEB_GAMES`.

**How it will be checked.**
- Automated: existing Defuse tests stay green; new tests that the view's
  sentences match `Line.text`, and that a whole mission can be won through
  the web server over real sockets with one or two browser seats (as
  `WebTransportTest` does for Liar's Dice).
- Emulator: host in the app plus two or three browser guests in this computer's
  browser: each panel kind, a mistake, a solved panel, the flashing lamp
  (5+ players via the practice table plus guests), the key step, win and lose,
  pause and rejoin by reloading a tab, light and dark, 320 px width.
- Owner: a new section in docs/TEST-W1.md — one real mission with browser
  players on real phones. Until then, "works on phones" stays unverified.

**Size.** Similar to Crazy Eights in the browser (F1a) plus the small view
change: one slice. Nothing here needs the owner's playtest first, but
playing the app version once (docs/TEST-S6.md) before or alongside would
show what to tune.

**Owner's decisions needed.**
1. Go ahead with D1 as written?
2. Rule sentences from the host (recommended, protocol 7) or written again in
   the page?
3. Keep Defuse's app screen (recommended for now) or make Defuse page-only?

The rest of the backlog is not planned.

## Proposal: CLEAN Heist, first version (H1 — approved and built 2026-11-27, D-046)

**Owner's ask (2026-11-27):** develop "the bank robber game with the idea of a
possible police informant", which is PRODUCT's flagship concept "CLEAN Heist".
D-007 ("do not build Heist yet") would be replaced by the approval of this.

**Aim of H1:** the smallest Heist that is fun with or without an officer,
playable with one copy of the app (page-only, D-043). The flagship ideas
that need much more (procedural equipment and security, many kinds of
complications) wait until a group has played H1.

### How a game goes (recommended rules)
3–10 players (owner), about 10–15 minutes. Host's one lobby setting: Easy / Normal /
Hard.
1. **Roles.** Everyone gets a crew job (Driver, Lookout, Hacker, Safecracker,
   Muscle, Inside Man, Electrician, Forger, Tunneller, Planner; the first N
   for N players). In about **two games out of three**, one random player is
   also secretly the **undercover officer**; otherwise there is none. Owner:
   common enough that the crew knows it is possible, rare enough that they
   are unsure whether to accuse anyone at all. Every phone shows the same
   "hold to see your role" card, so neighbours cannot tell.
2. **Three stages:** Get in, The vault, Get away. In each stage every player
   has one small task on their panel (for example the Safecracker turns a dial
   to one of six numbers, the Lookout picks a hallway). The rule for the
   right answer is on **another player's phone**, as in Defuse, and often
   depends on something only the task's owner can see ("If their dial shows
   a red mark, choose the highest even number"). So the crew must talk.
3. **Heat.** A wrong answer, or a task not done when the stage clock runs out
   (Normal: 90 s), adds 1 heat. In some stages the game also adds a **system
   fault** (a camera reboots, a guard changes route): +1 heat that is
   nobody's fault. Calling a vote also adds 1 heat (step 5). At the heat
   limit the police arrive and the heist fails. Normal: 4 plus half the
   players, rounded up (3–4 players: 6, 6: 7, 8: 8, 10: 9); Easy one more,
   Hard one fewer.
4. **The officer's job** (owner: "Collect evidence by making the heist
   sloppy"). Their role card says how many **failed tasks** the police need
   as evidence: **2 or 3**, picked at random each game; everyone knows it is
   2 or 3, only the officer knows which. A failed task counts if the officer
   set it or read its rule (honest slips count too). They sabotage by reading
   a rule out wrong or setting their own task wrong — both look like honest
   slips under time pressure. Playing straight cannot win: no evidence, no
   case. Sinking the heist outright also wins, but piles up evidence against
   them.
5. **Debrief after every stage** (owner): one screen. It lists what added
   heat, e.g. "Vault dial — Sam's task, rule read by Alex". A system fault
   shows as "cause unknown" on every phone except **one random player's**,
   which says it was a fault; that player may tell the truth or, if they are
   the officer, not. Two buttons: **Continue** and **Call a vote**. When
   everyone has pressed Continue, the next stage starts. If anyone presses
   Call a vote (shown with the caller's name), the vote costs 1 heat — the
   crew stood around arguing — and everyone picks at once. The first option
   is **"I trust my team"**, then each player. More than half on one player
   arrests them (2 of 3 at three players); otherwise nothing happens. One
   vote per debrief; arrests are not limited per game.
6. **After an arrest** the arrested player is out (their phone says so, and
   they no longer vote). The game does **not** say whether they were the
   officer. The next stage starts the same way in both cases, with their
   tasks marked "covered by the crew":
   - **Officer arrested** (owner): the crew carries on and the rest is almost
     trivial. Covered tasks always come out right, no more system faults,
     the remaining tasks have fewer choices, and the officer's evidence stops
     counting up.
   - **Innocent arrested** (owner: "from impossible to more difficult"): the
     next stage needed their skill. Covered tasks often fail (about half the
     time), each adding heat shown as "cause unknown". The crew can still
     scrape through, so getting away does not prove the arrest was right.
7. **Final vote, always** (owner), after the getaway. Everyone still in
   picks a player (arrested ones included) or **"There was no officer"**.
   The most votes decide; a tie counts as "no officer".
8. **Who wins.**
   | How it ended | Officer in the game | No officer |
   |---|---|---|
   | Heat limit: police arrive | Officer wins | Everyone loses |
   | Got away, final pick names the officer | Crew wins | — |
   | Got away, "no officer" picked | Officer wins with enough evidence, otherwise crew wins | Crew wins |
   | Got away, final pick names an innocent | Everyone loses, the officer too unless they had enough evidence (then officer wins) | Everyone loses |

   Losing to a wrong final pick gets its own line, e.g. "Sam was clean. Sam
   took a deal after the getaway and named the whole crew." (wording to be
   written; a few variants picked at random).
9. **Results** show everything: who the officer was (or that there was none),
   their evidence count, every task, who read which rule, the right answer
   next to what was set, which heat was a system fault, and whether each
   arrest was right. Then Play again.

Why these choices: the heist is a timed talk-it-through puzzle, so it is fun
with no officer; the evidence goal means the officer must act, and every
sabotage puts their name on a debrief line; honest slips and system faults
give them cover; a vote costs heat, so the crew cannot vote after every slip;
a wrong arrest hurts but does not decide the game, and the final vote always
comes, so mistrust lasts to the end.

### What each phone gets (R-004)
- Your own job, task and the rules you hold for someone else.
- Only your own role. The officer's identity and evidence target are never
  sent to any other phone before Results; neither is whether there is an
  officer, nor whether an arrested player was the officer.
- The fault message only on the one phone chosen to see it.
- Heat, the stage clock, debrief lines, who called a vote and vote counts are
  the same for all.

### Building it
- `game/Heist.kt` (rules, seeded) plus a word and rule list, a Heist section
  in `app/src/main/assets/web/index.html`, a palette, and one line in
  `Games.all`. Uses the existing clock and one-setting support (D-036) and the
  12-player lobby (D-043). No lobby, network or wire change; protocol stays 7 (set by D1).
  No new permission, library or service.
- Officers are held as a list (empty or one for now), so a second officer for
  large groups can be tried later as rules, not a rewrite.
- A player who drops pauses the game as usual. If the host removes a player,
  the game ends with no winner (their job's rules cannot be moved fairly).
- Tests: every seeded game is solvable with honest play; no phone's view
  names the officer before Results; the same seed gives the same game;
  evidence counting; vote cost and majority; both arrest outcomes (the two
  look the same on every phone when the next stage starts; after a wrong
  arrest the crew can still get away sometimes); every row of the table in
  step 8.
- Check on the emulator through the practice table and the browser pane.
  Whether it is fun is only known from a real table of people.
- Rules text, job names and task wording are original; no other game's
  roles, text or art are copied.

### Not in H1 (later, if H1 plays well)
More task kinds and procedural security; a second officer for large groups;
other police objectives; jobs that only exist at higher player counts doing
different things; a play-by-play log screen; the wrongly accused player's own
choice at the end (see decisions).

### Owner's answers so far (2026-11-27)
- Officer less common than four in five: now about two in three.
- 3–10 players.
- Officer's goal: evidence from 2 or 3 failed tasks, "Collect evidence by
  making the heist sloppy".
- Debrief every stage with Continue / Call a vote; a vote costs heat; "I
  trust my team" first; arrests not limited.
- Arresting the officer: carry on, nearly trivial. Arresting an innocent: the
  next stage is much harder, not impossible.
- The final vote always happens.
- One officer in H1; officers kept as a list so two can be tried later.
- Defuse in the browser is being worked on in another thread, so it does not
  wait on Heist.

### As built (2026-11-27, build 0.10.0-heist)
Built as written above, with these details settled while building:
- A short **briefing** screen first: role card ("tap to see your role"), how
  it goes, and Ready. The clock starts when everyone is ready.
- After the officer is arrested the remaining rules have **one condition**
  (instead of fewer choices): six settings still show, so the panel looks the
  same.
- An arrested innocent's covered task fails half the time **in every
  remaining stage**, not only the next one.
- Calling a vote is not allowed with fewer than three left in the crew (every
  task needs someone else to read its rule).
- Results also list "Other heat": system faults, missed skills of arrested
  players, votes called.
- **Heat limit raised after simulation** (owner, 2026-11-27: "Raise the heat
  and resimulate"). Bots that play somewhat like people (mistakes grow with
  rule length, skill and crowd; each player remembers what they saw
  themselves; the cop sabotages at most once a stage, lies low when suspected
  and goes for the kill near the limit) played 400 games per size, Normal:

  | Heat limit | Cop wins when there is one | Crew wins with no cop |
  |---|---|---|
  | flat 5 (+1 at 7+), as first built | 53–82% (mostly by heat) | 46–93% (heat losses up to 52% at 10 players) |
  | **4 + half the players (chosen)** | **31–52%** | **79–95%** |
  | 5 + half the players | 18–33% | 84–97% |

  Bots are not people: the first real games decide whether to move it again.


## Proposal: Hearts (C1 — approved and built 2026-11-27, D-050)

**Owner's ask (2026-11-27):** a Hearts proposal for 3–8 players, shooting the
moon in, played to a points total with the total as a lobby setting (lower
means shorter). PRODUCT's backlog category "Cards" (traditional card games
with private hands). Traditional game, so the rules are settled; the rules
text on our page is written in our own words.

Why phones help: your hand is private; the pass is chosen by everyone at
once and nobody sees what is coming until it arrives; the phone enforces
follow-suit and "hearts not broken", and keeps score, so nobody needs paper.

### The standard four-player game
- 52 cards, 13 each. Lowest score wins.
- **Pass** 3 cards before each round, in a fixed cycle: **left, right,
  across, hold** (no pass), then again from left.
- The holder of the **2♣** leads it to the first trick. Follow suit if you
  can; otherwise play anything. Highest card of the led suit wins the trick
  and leads the next. No trumps.
- **First trick:** no hearts and no Q♠ unless your hand has nothing else.
- **Hearts are not led** until a heart has been played on an earlier trick
  ("broken"), unless you hold only hearts. The Q♠ does not break hearts.
- **Points:** each heart 1, the Q♠ 13 (26 a round).
- **Shooting the moon:** take all 13 hearts and the Q♠ and everyone else
  gets 26 instead of you getting 26.
- The game ends after the round in which someone reaches the target.
  Lowest total wins; a tie for lowest shares the win.

### Changes for 3 and 5–8 players (the usual one-deck way)
Take out just enough low cards that the deck deals evenly. Never take out
hearts, the Q♠ or the 2♣, so a round is still worth 26 and the 2♣ still
leads.

| Players | Cards out | Each holds | Pass cycle | Cards passed |
|---|---|---|---|---|
| 3 | 2♦ | 17 | left, right, hold | 3 |
| 4 | none | 13 | left, right, across, hold | 3 |
| 5 | 2♦ 2♠ | 10 | left, right, hold | 3 |
| 6 | 2♦ 2♠ 3♦ 3♠ | 8 | left, right, across, hold | 3 |
| 7 | 2♦ 2♠ 3♦ | 7 | left, right, hold | 2 |
| 8 | 2♦ 2♠ 3♦ 3♠ | 6 | left, right, across, hold | 2 |

- "Across" only exists with an even number of players (the person straight
  opposite), so odd tables cycle left, right, hold.
- Recommended: pass 2 instead of 3 at 7–8, where hands are only 7 or 6
  cards (passing half your hand takes the skill out of it). Agent's choice;
  easy to change.
- The phone says which cards were taken out ("2♦ and 2♠ are out this game").
- Big tables are more luck and more points per hand for whoever gets
  unlucky, which suits a family table. Alternative not recommended: two decks
  at 6–8 (two Q♠s, ties between identical cards, 104 cards) — more rules to
  explain for little gain.

### Seats: who is on your left
Pass directions only make sense if the phone knows the real seating. Turn
order today is the lobby's join order, which rarely matches the table.
- Before the first deal, every phone asks **"Who is sitting on your left?"**
  with the other players' names. Everyone answers at once. One answer each is
  enough: if each person names their left neighbour, everyone's right
  neighbour follows.
- When the answers make one circle, the phone shows it ("Going round: Sam →
  Alex → Jo → …") and the deal starts. If they do not (two people named the
  same person, or the answers make two small circles), it says which answers
  clash ("Alex and Jo both said Sam") and asks just those players again.
- **Play again** keeps the seats; a **Change seats** button on the results
  screen asks again.
- This is a step inside Hearts, so lobby and network code do not change. If
  it works well, other turn-based games could use it later (not proposed now).

### The setting and how long it takes
Lobby setting **Play to: 25, 50, 75, 100** (100 default; 25 added by the owner), saved as a last-used
setting like the others. A round puts 26 points on the table, so lower
targets mean fewer rounds. Rough guess, to be checked with bot games before
it ships: at four players a round takes 3–5 minutes and 100 points about
8–12 rounds (30–50 minutes); 50 about half that.

### What each phone shows (R-004)
- Your own hand only, sorted by suit; cards you cannot legally play are
  dimmed ("follow ♦" / "hearts not broken yet" / "no points on the first
  trick").
- Pass: choose cards, Pass button, then "waiting for 3 more". The cards you
  receive are sent only to you, after everyone has passed.
- The trick in the middle, with each card next to the name of who played it,
  placed left / across / right as the seats say; whose turn it is; the last
  trick (tap to see it again); how many cards each player holds.
- This round's points taken by each player, and the running totals.
  Recommended for a casual table (everyone saw the cards fall anyway).
- Round end: each player's points this round, a "shot the moon!" line when it
  happens, totals, and Next round (everyone taps, like Bid).
- Never another player's hand or passed cards.

### Building it
- `game/Hearts.kt` (rules, seeded deal), reusing the card and suit types from
  Crazy Eights; a Hearts section in `app/src/main/assets/web/index.html`
  (reusing the Crazy Eights card drawing); a palette; one line in
  `Games.all`; rules text. Uses the one-setting support (D-036). No lobby,
  network or wire change; protocol stays 7. No new permission, library or
  service.
- A dropped player pauses the game as usual. If the host removes a player,
  the game ends showing the totals so far (their cards cannot be dealt
  fairly to others mid-round).
- Tests: deck size and cards out for 3–8; every hand the same size; pass
  cycle per table size; follow suit; first-trick and hearts-broken rules,
  including the "nothing else to play" exceptions; trick winner; 26 points a
  round; moon; game end and shared wins; seat answers that make one circle,
  two circles or a clash; no phone's view holds another hand or another
  player's passed cards; same seed, same game.
- Bot games (random legal play) at 3–8 players for each target, to replace
  the time guess above with numbers.
- Check on the emulator and with several browser tabs (`tools/ServeForBrowser`).
  Whether it is fun is only known at a real table.

### Not in C1
Two-deck Hearts; jack of diamonds (−10) and other house rules; choosing to
take −26 when shooting the moon; a seat step for the other games; bots to
fill empty seats.

### Owner's answers so far (2026-11-27)
- 3–8 players; shooting the moon in; play to points, the target a setting
  (100 seems reasonable).
- Owner asked whether players can pick who is on their left and right:
  proposed above as one "who is on your left" question.

- (Later the same day) Seat question: good. Pass 2 at 7–8: good. Targets:
  add 25 for short games. "Approved to build."

### As built (2026-11-27, build 0.13.0-hearts)
Built as written above, with these details settled while building:
- `game/Hearts.kt`, `HeartsTest`, a Hearts section in the page, a wine-red
  palette, a Q♥ badge. No lobby, network or wire change.
- The finished trick stays on the table, faded, with the winner's name
  highlighted, until the next lead; the cards someone passed you are listed
  until the first trick is done.
- The pass can be changed until everyone has passed (like Bid).
- Bot games (random legal play, 40 per size and target) to replace the time
  guess. Average rounds per game:

  | Players | to 25 | to 50 | to 75 | to 100 |
  |---|---|---|---|---|
  | 3 | 2.4 | 4.6 | 6.6 | 9.4 |
  | 4 | 2.5 | 5.3 | 8.3 | 11.3 |
  | 5 | 2.8 | 5.8 | 9.6 | 13.8 |
  | 6 | 2.9 | 6.2 | 10.5 | 14.2 |
  | 7 | 2.9 | 7.1 | 11.4 | 17.2 |
  | 8 | 2.7 | 7.2 | 12.4 | 16.8 |

  At about 4 seconds a card plus a pass and score screen each round, that is
  roughly 10 minutes to 25, 20–25 to 50 and 45–65 to 100. Random bots spread
  points more evenly than people do, so real games may end a little sooner.


## Proposal: CLEAN Crew (R1 — proposed 2026-11-27, not approved)

**Owner's ask (2026-11-27):** a proposal for Crew, PRODUCT's backlog idea
"Cooperative distributed control stations", because the real-time play
seems fun. Chosen as the backlog game least like the ones already built:
every built game is either turn by turn, or a timed puzzle that is talked
through and then answered (Defuse, Heist). Crew is about reacting **while
things happen**.

**Aim of R1:** the smallest Crew that is fun in its first five minutes,
page-only (D-043), cooperative, with no traitor (Heist already covers
that; a traitor version could come later, see "Not in R1").

Why phones are needed: every phone is a different control station. The
controls you need are often on someone else's phone, and what you need to
see is often on someone else's screen, so the room has to talk constantly.
Paper or one shared screen cannot do that.

### The setting (recommended; easy to change)
**Backstage crew of a live show.** The players run the stage during a
performance: lights, curtain, sound, scenery ropes, props, the follow spot.
The show runs whether you are ready or not, and the audience notices.
Why this setting: it is family-friendly, everyone understands "the show must
go on", the controls are easy to picture (a dimmer, a rope, a bell), and it
does not overlap Heist (a robbery), Sabotage (a spacecraft) or Deep (a
submarine) in the backlog. Show names, cue wording and station names are
written for this game.

Alternative if the owner prefers: an airship crossing a storm (same rules,
different words).

### How a game goes (recommended rules)
2–8 players, about 6–8 minutes. Host's one lobby setting: **Easy / Normal /
Hard** (how fast cues come and how long you have for each).

1. **Stations.** Each phone gets one station with 4–6 controls, all
   different from every other phone's: for example **Lights** (two dimmers,
   a colour switch), **Fly rail** (three ropes, each Up / Half / Down),
   **Sound** (a bell, a thunder button, a volume dial), **Props** (a trap
   door lever, a fog button you must hold), **Curtain** (open / close,
   speed), **Follow spot** (a slider that aims the spot). Fewer players means
   more controls per phone; 2 players get two stations' worth each.
2. **A show is three acts** of about 90 seconds each (Normal). A short
   "places, everyone" screen comes first: each player sees their station,
   can try every control, and taps Ready. The clock starts when everyone is
   ready.
3. **Cues.** During an act, a cue appears on **one player's phone** with a
   short countdown bar (Normal: 8 seconds), for example "Fly rail: rope 2
   to Half" or "Thunder, now!". The control is almost always on **someone
   else's** station. The player who sees it calls it out; whoever has that
   control does it. A cue done in time is a hit; a wrong control or the
   wrong setting, or time running out, is a miss. Each phone holds at most
   two cues at once; new ones keep coming whatever happens.
4. **Three kinds of cue**, so it is not just "shout and tap":
   - **Plain:** set one control. Most cues.
   - **Together:** two controls on two different phones within one second of
     each other ("Curtain closes **as** the lights go to zero"). Someone has
     to count "3, 2, 1, go".
   - **Follow the actor:** for 10–15 seconds the **Follow spot** player keeps
     the spot on an actor who moves about the stage. Only **another player's**
     phone shows where the actor is (the Stage view). That player talks the
     spot in ("left… more… stop"). It is scored on how much of the time the
     spot was on the actor.
5. **The audience meter** is shared and shown on every phone. Hits raise
   it, misses lower it, and a slow leak lowers it when nothing is happening.
   If it reaches zero, the curtain comes down early and the show is lost.
   Finish all three acts and the show is a success, rated 1–3 stars by
   where the meter ends.
6. **Between acts** (about 10 seconds): the act's hits and misses, which
   cue was missed most, and Next act (everyone taps, or it goes on
   automatically). Each act is faster than the one before. In act 2 or 3 one
   **surprise** changes the stations: for example two players' Sound and
   Lights controls swap places ("the stagehands mixed up the boards"), so
   everyone has to re-learn who has what.
7. **Results:** stars, every act's hits and misses, the longest run of hits,
   and a light-hearted review line picked at random ("The thunder came a
   little late, but the curtain call was perfect."). Then Play again with a
   new show (different cues and a different station deal).

Why these choices: the cue that is never on your own phone forces talking;
"together" cues and the follow spot add two kinds of teamwork that no
current game has (counting together, guiding someone continuously); the
shared meter makes it everyone's game; three short acts with a break keep it
from becoming tiring and give a moment to laugh about the mistakes.

### What each phone gets (R-004)
- Your own station's controls and their current settings, the cues showing
  on your phone, and the shared meter, act and clock.
- The Stage view (where the actor is) only on the phone chosen to guide the
  follow spot, and only during that cue.
- Nothing about other phones' cues or controls. There is little to cheat
  with in a cooperative game, but the architecture rule still holds: the
  host sends each phone only its own part.

### Building it
- `game/Crew.kt` (rules, seeded) and `game/CrewCues.kt` (stations, controls,
  cue wording, review lines), a Crew section in
  `app/src/main/assets/web/index.html` (sliders, dials, switches, hold
  buttons, the meter, the countdown bars, the Stage view), a palette, rules
  text and a badge, one line in `Games.all`. No lobby, network or wire
  change; protocol stays 7. No new permission, library or service.
- **Real time uses what exists:** the host app already calls a game's
  `tick` every 250 ms (D-036). The rules make cues, run out countdowns and
  move the actor on each tick. Phones send each control change as a short
  move ("S:rope2:half"). The page runs countdown bars and the actor's
  movement smoothly between messages, the way the Defuse clock does. The host
  decides every hit and miss by when a move **arrives**, so all phones agree.
- **Timing allowance.** On home Wi-Fi a move normally reaches the host in
  well under a tenth of a second, but a phone can stall now and then. R1 is
  tuned for reactions in **seconds, not split seconds**: countdowns of 5–10 s
  and a one-second window for Together cues. Slider moves for the follow spot
  are sent at most about 5 times a second.
- A dropped player pauses the show (countdowns and the meter stop) and they
  rejoin their station. If the host removes a player, their controls move to
  the others at the next act (a station can be re-dealt, unlike Heist's jobs).
- Tests: the same seed gives the same show; every cue is possible to hit
  (its control exists on some other phone, or on your own only when nobody
  else could have it at 2 players); a hit, a miss by time, a miss by wrong
  setting; a Together cue inside and outside the window; follow-spot scoring;
  the meter leak and the loss at zero; the surprise swap; a pause freezes
  every countdown; no view holds another phone's cues or the Stage view when
  it should not. **Bot shows** (bots that react after a human-like delay and
  sometimes mishear) at 2–8 players for each difficulty, to tune cue speed
  so Normal is usually won but rarely with 3 stars.
- Check with several browser tabs through `tools/ServeForBrowser` and on the
  emulator. Whether it is fun, and whether real Wi-Fi keeps up, is only known
  at a real table.

### Risks
| Risk | Why it matters | How to settle |
|---|---|---|
| Lag on busy Wi-Fi | A late move can turn a hit into a miss and feel unfair. | Generous windows; bot shows with added delay; owner's playtest on the host's own network and on home Wi-Fi. |
| Too loud or too frantic for some groups | Shouting is the point, but may not suit every table. | Easy is noticeably slower; act length can shrink after playtest. |
| Small or old phones (iPhone 6s, 320 px) | Six controls must fit without scrolling while cues arrive. | At most 6 controls; check at 320 px wide. |
| An iPhone locking mid-act | Drops the player and pauses everyone. | Acts are short; the "places" screen reminds about Auto-Lock, as Defuse does. |

### Not in R1 (later, if R1 plays well)
A hidden saboteur in the crew (would overlap Sabotage/Heist); more cue kinds
(a control two people must hold, a sequence across three phones); longer
shows or a show picked in the lobby; sound effects (phones are on a quiet
`http://` page and the room is loud anyway); vibration (no permission, and
iPhone browsers cannot vibrate).

### Owner's decisions needed
1. Setting: **backstage crew of a live show** (recommended) or the airship?
2. Players **2–8** and about **6–8 minutes** a show, or different?
3. Go ahead and build R1 as written?
