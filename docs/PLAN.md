# CLEAN Play — plan

Status on 2026-11-21: slices S0–S2, S4–S6, W1 (browser players, D-041),
F1 (browser first: Impostor, Vote, Telephone, D-043) and F2 (Charades, Bluff,
Bid, D-044) are built and merged into `main`. Only the host needs the app. **Nothing further is authorized.** "Next steps" below is a proposal; each
slice needs the owner's go-ahead.
Built: M1, pictures and motion (end of this file, D-056); its smaller gains are not approved.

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


## Proposal: Crew and Deep, one submarine (R1 — R1a Crew approved and built 2026-11-27, D-051; R1b Deep proposed, not approved)

**Owner's ask (2026-11-27):** Crew as a real-time game, "like a ship crew",
combined with Deep (PRODUCT backlog: "Submarine operation with possible
betrayal") into "a real time reaction version of Heist". Keep both ideas
going while they are built out. Owner's idea: meters shared by everyone,
with coupled effects.

**Recommendation: one submarine, two games, built in two steps.**
- **R1a Crew:** the submarine with everyone on the same side. It shows
  whether real-time play on phones is fun and fair before anything rests on
  it. 2–8 players.
- **R1b Deep:** the same submarine plus, in about two games out of three, a
  secret **mole**, with Heist's debriefs and votes (D-046). 4–8 players.
- One rules file runs the ship for both; each is its own tile with the usual
  one lobby setting (Easy / Normal / Hard). Why two tiles instead of one game
  with a mole switch: the lobby has one setting per game (D-036), and a game
  everyone knows has no mole plays differently (nobody holds back).

The first draft of R1 (a backstage crew running a live show, with cues
called out to the player who has the control) is dropped for the ship. Its
"together" moments and talked-in steering are kept below.

Why phones are needed: each phone is a different station with its own
controls, and some things can only be seen on one station (Sonar sees what is
out there). The room has to talk the whole time. No game built so far is
played this way: they are turn by turn, or timed puzzles talked through and
then answered.

### The ship: shared meters with coupled effects
Every phone shows the same meters along the top, as bars with green, amber
and red zones:

| Meter | Lost if | Goes down by itself? |
|---|---|---|
| **Progress** to the destination | — (fill it to finish the leg) | no |
| **Air** | it reaches zero | yes, slowly |
| **Power** (battery) | — (at zero, nothing powered works) | used by everything |
| **Hull** | it reaches zero (the sub is lost) | when too deep, or flooding |
| **Noise** | — (see Detections) | falls when systems go quiet |
| **Depth**, with the safe band marked | — (outside the band, other meters suffer) | sinks when flooding |
| **Detections** (0 of 3) | the third one (the hunter finds you) | never |

**Every control moves more than one meter**, so helping one thing hurts
another. That is the coupling, and the reason the crew must agree:

| Station | Control | Helps | Costs |
|---|---|---|---|
| Helm | Speed lever (stop / slow / half / full) | Progress | Power, Noise |
| Helm | Dive planes (up / level / down) | Depth, quickly, only while moving | — |
| Ballast | Fill / blow each of two tanks | Depth, a lot but **slowly** (5–10 s to take effect) | Blowing is loud: Noise |
| Engineering | Power split: Engines / Air / Pumps, three sliders that always add up to 100% | whatever gets power works | the others get less |
| Life support | Scrubbers on / off | Air | Power, a little Noise |
| Damage control | Pumps | Removes flooding | Power, Noise |
| Damage control | Patch (hold for 3 s) | Stops a leak | Pumps must be off while you hold |
| Sonar | Listen (always) / **Ping** | Shows what is ahead; a ping shows much more | A ping is very loud |

Chains this creates: going faster raises Noise, a patrol gets closer, so
everyone goes quiet, so scrubbers go off and Air falls. A leak floods the
sub, so it sinks out of the band and the Hull takes strain. Ballast must
blow, which is loud, just as Sonar hears a patrol. Who has which station:
see "Roles" below.

**What only one phone sees.** The meters are shared, as the owner suggested.
The *future* is not:
- **Sonar** sees threats coming and the seafloor ahead (where the safe band
  will move), and has to tell the others in time.
- **Engineering** sees exactly where the power is going; the others see the
  effect only.
- Each station's card lists what its own controls do. The others learn it by
  asking.

**Moments that need several phones at once** (kept from the first draft):
- **Silent running:** a patrol passes overhead. Noise must stay below a line
  for about 15 seconds, so Helm, Life support and Damage control all cut
  their systems together and the crew watches Air fall.
- **Crash dive:** the seafloor rises or a contact is close. Helm (planes
  down), Ballast (fill both) and Engineering (power to Engines) inside a few
  seconds. Someone counts "3, 2, 1, go".
- **Steering through a gap:** Sonar talks Helm through a narrow passage
  ("left… more… hold") that only Sonar can see.

**A trip is three legs** (Normal about 2 minutes each), each harder and with
more events (leaks, patrols, the band moving, a power fault). A short
"stations" screen comes first: try every control, then Ready. Between legs
is the **ship's log** (below). Finish the third leg to win; the result
screen in Crew gives 1–3 stars for Hull and Air left.

### Roles: four core stations, split as the crew grows
Recommended: **four core roles are always on board**. Each extra player
**splits a job off** an existing role, rather than adding a role that stands
alone. Every split creates a new person you depend on: Helm can no longer
change depth by a lot without Ballast, and Engineering no longer controls
Air. So more players means more handoffs, more talking and more room for
something to slip. That is the "more connections" the owner described, and
in Deep it is more places for a mole to hide.

| Players | Roles on board |
|---|---|
| 4 | The core four: Helm (with Ballast), Engineering (with Life support), Sonar (with Navigation), Damage control |
| 5 | + **Ballast** split off Helm |
| 6 | + **Life support** split off Engineering |
| 7 | + **Navigator** split off Sonar |
| 8 | + **Decoys**, new: a few noisemakers that pull a patrol away. They run out, and a decoy launched at the wrong time draws the hunter in |
| 2–3 (Crew only) | The four core roles shared out: two each at 2 players; at 3, one player has two |

**What everyone sees, and what each role sees better** (owner: a mix of
shared and hidden information). Every phone has the same meter bars at the
top: green, amber or red, with no numbers. Below the bars, each role has its
own controls and a **detail panel** that only that phone gets:

| Role | Controls | Only this phone sees |
|---|---|---|
| Helm | Speed lever, dive planes | Exact speed and heading; how far to the end of the leg |
| Ballast | Fill / blow two tanks | Tank levels, and an arrow for where Depth is heading over the next 10 s |
| Engineering | Power split (Engines / Air / Pumps) | Exact power flow; battery time left at this rate |
| Life support | Scrubbers, an air reserve (once a leg) | Air time left; how fast it is falling |
| Sonar | Ping | Contacts: where they are, which way they move, how close |
| Navigator | Mark the route | The chart: where the safe depth band goes next, gaps, the seafloor |
| Damage control | Pumps, Patch (hold) | Which compartment leaks, and how fast it is flooding |
| Decoys | Launch a decoy (limited) | How many are left; where each one went |

Before the Navigator is split off, Sonar sees both the contacts and the
chart. Before Ballast is split off, Helm has the tanks too, and so on.

**Hidden during a leg, shown afterwards (Deep).** The ship's log after each
leg shows a little of what the private panels showed ("Sonar had a contact
at 0:48"). So a lie told during the leg can come out later, but only if the
crew remembers what was said. Exactly how much is shown gets tuned with bot
trips: too much and the mole is easy, too little and the votes are guesses.

**Who gets which role:** dealt at random, shown on the stations screen
before Ready (like Heist's jobs). Choosing would let a mole take the
strongest seat in Deep (Sonar or Navigator, who see the future).

**No computer crew members.** A computer running the empty seats perfectly
would take away the talking, and in Deep it would be a crew member everyone
knows they can trust. With fewer people the jobs are doubled up instead.
Not in R1: an "autopilot" for an empty seat that only holds things steady
(tried only if small Crew games feel crowded).

### Balancing for 2 players and for 8 (owner's worry, 2026-11-27)
The owner's worry: too much for each person in a small group, too easy in a
big one. The rule that answers it: **keep each person's work about the same
at every size, not the ship.** The ship grows and shrinks with the crew.

**Small groups (2–4): a simpler ship, not doubled-up stations.**
- When two roles sit on one phone, they become **one smaller station**, not
  both full stations side by side. For example Helm + Ballast is a speed lever
  and one up/down lever; Engineering + Life support is two power sliders and
  no separate scrubbers.
- Some systems are left out until there are people for them. At 2–3 there
  is no chart (the safe depth band moves less), no decoys and at most one
  leak at a time.
- Fewer things happen: events per minute go up with the number of players.

**Big groups (6–8): more to do, more to pass on.**
- More events, and **two at once** more often (a leak during a patrol), so
  the crew must split its attention instead of everyone watching one thing.
- More "together" moments, needing three or four stations instead of two.
- Splitting roles puts information on a different phone from the control
  that needs it (only the Navigator sees where the band moves; Helm has to
  hear it). Every handoff is a chance to slip, and eight people talking in
  one room is harder than three.
- **Every role always has something to do:** each has a small ongoing chore
  (air that must be topped up, decoys to reload, a tank to trim), so nobody
  stands idle while others play.

**One number per size, set by testing.** Each player count gets its own
settings (events per minute, how many at once, the depth band's width, the
air drain, how many controls a station has). They live in one table in the
rules, like Heist's heat limit by size. Bot trips at every size measure:

| Measure | Target at every size (Normal; first guesses) |
|---|---|
| Crew trips won | about 60–75% |
| Actions each person must make per minute | about the same at 2 and at 8 |
| Longest time a role has nothing to do | under about 10 s |
| Times two things need the same person at once | rare at 2–3, common at 7–8 |

Then the host's Easy / Normal / Hard moves everything up or down from there.

**Deep only:** at 4 players the mole is a quarter of the crew, at 8 an
eighth. The number of Detections the mole needs, and how much the log
reveals, are set per size too, tuned so the mole wins about a third to a
half of the time at each size (as Heist was).

**Adjusting during a trip:** not recommended. If leg 2 got easier after a bad
leg 1, a good crew would feel cheated, and in Deep it would hide the mole's
work. The difficulty is fixed when the trip starts.

**What testing can and cannot show:** bots measure workload and win rates.
Only real groups show whether 2 feels frantic and 8 feels dull. The owner's
first tests are best at 3 players (the smallest Deep is 4) and at the
largest group available.

### Deep: the mole (R1b)
Built on the Heist rules (D-046) so the two feel related, with the ship in
place of the heist:
- **Roles:** every phone shows the same "hold to see your role" card. About
  two games in three, one player is the mole, secretly working for the
  hunter. Moles are held as a list, as in Heist.
- **The mole's goal:** the hunter needs a trail. The mole wins if the sub is
  lost (Hull, Air or the third Detection), or if the sub arrives with at
  least 2 Detections and the final vote does not name them. So playing
  straight cannot win, as with Heist's evidence.
- **How the mole works:** with the same controls as everyone, used slightly
  wrong: blowing a tank a little early, leaving the engines on too long, a
  power split that starves the pumps, a Sonar bearing read out wrong. All
  of it looks like an honest mistake under pressure, and the coupling gives
  cover ("the noise was the pumps, not me"). Once a leg the mole may also send
  a **radio click**, a burst of Noise. The ocean sends some of its own
  (whales, the hull creaking), so a spike is never proof.
- **Ship's log** (the debrief, after each leg): a short timeline of what
  mattered, the same on every phone: "1:12 Ballast blew tank 2 (Sam), Noise
  red, detected", "1:40 Noise spike, cause unknown". As in Heist, one random
  phone may be told that a spike was the ocean. Buttons: **Continue** and
  **Call a vote**. A vote costs Air (the crew stood around arguing), "I trust
  my crew" is first, and more than half on one player puts them in the brig.
- **The brig:** their stations go to the others for the rest of the trip
  (harder, never impossible). If they were the mole, the clicks and the
  mole's goal stop; nothing says whether they were.
- **Final vote** on arrival, and the win table, as in Heist ("There was no
  mole" when nobody names anyone).
- **What each phone gets (R-004):** only your own role. The mole's identity,
  where any spike came from, and whether a jailed player was the mole are
  sent to nobody before the results. Sonar's picture goes only to Sonar.

### Building it
- `game/Sub.kt`: the ship (meters, controls, coupling, events), seeded, with
  no screen. `game/Crew.kt` and `game/Deep.kt` are thin games on top (Deep
  adds roles, the log and the votes, reusing what it can from Heist). A
  section in `app/src/main/assets/web/index.html` for the stations, shared by
  both. Palettes, rules text, badges, two lines in `Games.all`. No lobby,
  network or wire change; protocol stays 7. No new permission, library or
  service.
- **Real time with what exists:** the host app already calls a game's `tick`
  every 250 ms (D-036). The ship moves its meters on each tick from the
  current control settings. Phones send each control change as a short move
  ("B:2:blow"), sliders at most about 5 times a second. The page draws the
  meters smoothly between updates, as the Defuse clock does. Only the host
  decides what happened, so every phone agrees.
- **Timing:** tuned for reactions in seconds, not split seconds (warnings
  5–10 s ahead, "together" windows of a few seconds), so a slow Wi-Fi moment
  does not lose the game.
- A dropped player pauses the ship (meters stop) and rejoins their station.
  If the host removes a player, their stations go to the others.
- Tests: same seed, same trip; each control moves the meters it should;
  each way to lose; silent running and crash dive inside and outside their
  windows; a pause freezes everything; Sonar's picture only on Sonar's phone;
  in Deep, no view names the mole or a spike's cause before results, the brig
  hands stations over, and every win-table row. **Bot trips** (bots that
  react after a human-like delay and sometimes get it wrong) at each size and
  difficulty, to tune Normal so a careful crew usually arrives, and, in Deep,
  so the mole wins about a third to a half of the time (as Heist was tuned).
- Check with several browser tabs through `tools/ServeForBrowser`, then the
  emulator. Fun, fairness and real Wi-Fi are only known at a real table.

### Risks
| Risk | Why it matters | How to settle |
|---|---|---|
| Too much to watch | Seven meters and coupled controls could overwhelm a new group. | Leg 1 uses only Progress, Air, Power and Noise; Hull, Depth and the rest come in at leg 2. Easy is slower. |
| Lag on busy Wi-Fi | A late move could cause a detection and feel unfair. | Warnings seconds ahead; bot trips with added delay; owner's playtest. |
| The mole cannot be found | If coupling hides everything, the votes are guesses. | The log names who changed what; bot and real games show how often the crew finds the mole. |
| Small phones (320 px) | A station must fit with the meters without scrolling. | At most 5 controls per screen; extra stations go in tabs. |
| An iPhone locking | Drops the player and pauses everyone. | Short legs; the stations screen reminds about Auto-Lock, as Defuse does. |

### Not in R1
More stations (torpedoes, radio); two moles; a captain role giving orders;
longer trips picked in the lobby; sound; vibration (no permission, and iPhone
browsers cannot vibrate). The backstage setting could come back later as
another skin of the same engine.

### Owner's answers so far (2026-11-27)
- A ship crew, not the backstage setting; combine with Deep into a real-time
  version of Heist; keep both ideas going while they are built out. Shared
  meters with coupled effects.
- **Two tiles:** Crew (no mole) and Deep (possible mole).
- **Information:** some on every phone, and each role sees its own system in
  more detail, a mix of shared and hidden (see "Roles").
- **The mole:** mess the trip up without getting caught, as recommended (a
  trail of at least 2 Detections plus escaping the final vote).
- Owner asked whether roles are a core set plus more with more players, or
  picked with the computer playing the rest. Proposed above: four core
  roles, splits from 5 players, random deal, no computer crew.
- Owner's worry: too much in small groups, too easy in big ones. Proposed
  in "Balancing": the ship scales with the crew, settings per size set by
  bot trips, nothing adjusted mid-trip.

- (Later the same day) "Yes, build Crew": roles and balancing as proposed.

### As built: R1a Crew (2026-11-27, build 0.14.0-crew)
Built as written above, with these details settled while building:
- Files: `game/Crew.kt` (rules, `CrewTuning`, seeded), `CrewTest` (19 tests,
  including the bot trips), a Crew section in the page, a deep-teal palette,
  an anchor badge. No lobby, network or wire change; protocol stays 7.
- **The stations screen** explains each station and who has what, then
  Ready; controls cannot be tried before the dive (simpler than a practice
  mode). Helm and Sonar are never on the same phone.
- **Every leg has all the meters**; event kinds come in leg by leg instead
  (leg 1: patrols, depth changes and the ocean's own noise; leg 2 adds leaks
  and power faults; leg 3 adds the narrows).
- **Without Life support** (2–5 players) the scrubbers run by themselves,
  more quietly, and never clog; **without Ballast** (2–4) the dive planes are
  stronger; **without a chart** (2–3) the safe depth moves less and with no
  warning, and there are no narrows.
- Patrols: Sonar hears them about 14 s before they are overhead; a ping (3 s,
  then 8 s to cool down) gives the exact seconds but is very loud. A patrol
  overhead hears you after a short time above the noise line (Normal: 0.8 s,
  plus 0.15 s per player over 2).
- Decoys: 2 a leg, loaded by holding for 2 s; one only fools a patrol that is
  close or overhead. Patch: hold 3 s with the pumps off. Air reserve: +25, once
  a leg. Between legs: +25 power, +15 air, leaks and patrols cleared.
- Stars on a won trip: 3 for Hull ≥ 70 and never heard, 2 for Hull ≥ 40 and
  heard at most once, else 1.
- **Bot trips** (40 per size and difficulty). The bots look at their station
  every 1–2 s, a person with two stations handles one per glance, 7% of glances
  are a slip, and anything only another phone shows reaches them 1.5–3 s late
  (sometimes 3 s later still, longer in big groups). Results after tuning:

  | Players | Easy won | Normal won | Hard won | Normal moves/person/min |
  |---|---|---|---|---|
  | 2 | 100% | 75% | 42% | 11 |
  | 3 | 100% | 90% | 72% | 9 |
  | 4 | 100% | 82% | 60% | 10 |
  | 5 | 100% | 80% | 57% | 12 |
  | 6 | 97% | 95% | 57% | 12 |
  | 7 | 100% | 95% | 60% | 10 |
  | 8 | 95% | 87% | 57% | 9 |

  A trip takes about 6½ minutes. Bots never panic or mishear a number, so
  people will likely lose more; the first real games decide the next tuning.
  The settings that differ by size: events per minute, events at once, the
  depth band's width and how far it moves, the noise line (lower at 2–4) and
  how long a patrol forgives noise.

### Owner's decisions still needed
1. After playing Crew: go ahead with R1b Deep (the mole)?

## Proposal: vibration and sound cues (approved 2026-11-28, D-054: on by default, VIBRATE yes)
Owner (2026-11-28): "We'll do vibration and sound after." Short cues for the
moments people miss when they look away: your turn, a timer's last 10 seconds,
time's up, a leak or patrol in Crew, a pause.
- **Sound on the page:** short tones made by the browser itself (Web Audio),
  no sound files, after the player's first tap (browsers require one). A
  mute switch saved on that phone only, like colour labels. No permission.
- **Vibration on the page:** `navigator.vibrate` on Android browsers only;
  iPhones ignore it, so sound or the screen must carry every cue. No permission.
- **Vibration on the host app:** needs the `VIBRATE` permission (normal,
  granted at install, shown on the Play listing). **Needs the owner's
  approval** under the permissions rule; without it the host gets sound only.
- Cues come from the view each phone already gets; no wire change. Off by
  default or on? Owner to choose.


## Proposal: pictures and motion that help play (M1 — approved 2026-11-28, D-056; built 2026-11-28, builds 0.16.0–0.16.4)
**Owner's ask (2026-11-28):** look through each game and find where new
images or animations would significantly improve gameplay. This is part of
S3 (finished look), which is not authorized; nothing below is built.

**What the review found.** The page draws almost everything as text and
still shapes; it has no animations apart from short slides (a playable card
rising, a lever, a seat chip). The biggest gap is **what changed on someone
else's turn**: people look at each other, not their phones, and a single
grey line ("Sam played 7♥") is easy to miss. The cues (D-054) cover your
turn, timers and alerts, but not what just happened on the table.

### Ground rules (from DESIGN-PREFERENCES: motion that explains, never waits)
- Every animation is short (about 0.2–0.8 s) and **never blocks a tap**;
  buttons work at once and a new view cuts an animation short.
- Phones with "reduce motion" switched on (`prefers-reduced-motion`) get the
  end state with no movement, plus the same highlight colour.
- Pictures are drawn by the page itself (SVG and CSS, like the dice already
  are). No image files, fonts, libraries, permissions or services.
- No wire change, protocol stays 7. Animations are worked out on each phone by
  comparing the view before with the new one, the way `cueFor` picks a cue.
  (The page rebuilds the screen on every view, so ordinary CSS transitions do
  not run between views; each change has to be spotted and played on purpose.)
- **Secret screens look the same for every role** from across the table: same
  colour, same shape, same size. A picture must never tell a neighbour your role.

### Recommended: changes that help people play
1. **Liar's Dice: the count after "Liar!".** Matching dice light up one at
   a time, phone by phone, with a running count
   toward the bid, then "True" or "Liar!" and who loses a die. The result opens
   unfolded for a moment instead of as a folded box. Your own dice give a short
   shake when a new round deals them, so losing a die is noticed.
2. **Crazy Eights: show the move, not just a line about it.** The new top
   card slides in from the player's seat chip; a called suit (after an 8)
   pulses as a large suit badge until the next play; seat card counts tick
   down; a drawn card lands in your hand highlighted. The called suit is the
   thing most often missed, and missing it causes wrong plays.
3. **Hearts: the table as a picture.** (a) A small circle of seats from this
   phone's point of view, with an arrow for this round's pass, replacing
   "Sam (left)" chips. (b) When a trick is complete, its cards slide toward
   the winner and "+n" rises from them. (c) A broken-heart mark appears the
   moment hearts are broken and stays by the trick area.
4. **CLEAN Defuse: feedback the puzzle depends on.** A flashing lamp really
   blinks (it is a puzzle input and now is a still dot with the word
   FLASHING). A cut wire snaps apart. A mistake flashes every phone red
   briefly, besides the buzz. A solved panel shows a green lamp.
5. **Crew: depth that reads like depth.** An up-and-down depth gauge (or a
   side view of the boat) with the safe band, and on the chart the next band,
   instead of the sideways "shallow ← → deep" bar. Sonar gets a sweep with the
   patrol as a blip at its distance. Damage control sees the leak marked on a
   small outline of the boat (bow to stern).
6. **Telephone: replay each drawing.** In the reveal, a drawing redraws itself
   stroke by stroke over about two seconds (tap to skip). The strokes are
   already stored in order, so this costs no wire change.

### Smaller gains (only if the six above go well)
- **Bid:** everyone's card turns over at once, then matched bids get struck
  through before the winner's card moves to the prize. Teaches the "matched
  bids can't win" rule.
- **Heist:** a heat pip fills with a flash (heat rising has no cue today); the
  task's light and number drawn as a device readout to read aloud.
- **Vote, Bluff, Impostor:** result bars grow and votes appear one by one.
- **Charades, Categories:** a countdown ring that reads across a room. (The
  Categories letter spin would be decoration only.)
- **Herd:** joined answer groups slide together.

### Found along the way: a role tell in Heist (fixed 2026-11-28, build 0.15.3-roles)
The undercover cop's role card is drawn in the alert colour
(`.secret.heist-cop`), while crew cards use the normal colour, so a
neighbour can tell the cop at a glance when it is open. Impostor's two cards
already look the same. Owner approved the fix on its own; now every Heist
role card has the same colour and size (the cop's card was also taller).

### Building it
- One shared helper in `index.html` that, given the previous and the new view,
  marks what changed and plays it, honouring reduce motion; then each game in
  the order above, one game per step, each a small build of its own.
- Owned by the page only: no Kotlin, lobby, network or rules change.
- Checks: `page-check.mjs` draws each game's saved views as now (animations
  must not change the end state it checks); the full build, tests and lint;
  several browser tabs with `tools/ServeForBrowser`, including one with
  reduce motion on; the emulator for the host's page. Whether it feels better
  at a table is only known from the owner's game night.

### Owner's decisions needed
1. Approve M1, all six recommended games or only some (which first)?
2. Include the smaller gains after the six, or leave them out?
