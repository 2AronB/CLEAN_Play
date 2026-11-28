# Continue here

**State on 2026-11-28:** version **0.16.6-new-scores**, wire protocol 7. Baseline
approved (D-022). **Browser only since D-047:** one phone hosts in the app
(**Host a game** is the only button); everyone else scans the lobby's QR code
and plays in the browser, and the host plays the same page inside the app.
There is no **Join a game**, no Nearby library, no Bluetooth permission and no
practice table any more. **The rest of S3 and anything later are not
authorized.** Decisions: D-001…D-059.

Standing rule from the owner: when a branch holds only the agent's own edits
and all tests pass, merge it into `main` without asking (never push).

## What the app does now
- Fourteen games, all drawn by the page `app/src/main/assets/web/index.html`:
  Crazy Eights (2–8, was 2–5), Liar's Dice (2–8; Dice each Auto/3/4/5,
  D-048), CLEAN Defuse (2–8,
  Easy/Normal/Hard), Impostor (3–12), Vote (3–12), Telephone (4–12),
  Charades (3–12), Bluff (3–10), Bid (2–10), Heist (3–10, Easy/Normal/Hard),
  Herd (3–12), Categories (2–12; Time per round 90 s/2 min/3 min, D-049)
  Hearts (3–8; Play to 25/50/75/100, D-050) and Crew (2–8, Easy/Normal/Hard, D-051).
- Start screen: name, the game tiles (tap for rules), **Host a game**.
  Lobby: the "Scan to join" card, open by default (QR code,
  address, join code with New code, "make a network from this phone"), players
  with Remove, game tiles, difficulty, Start game. The host needs no Ready.
- Game screen in the app: a one-line bar (name, **? Rules**, **⋮** with End
  game / Close game), the page below it, "Carry on without …" buttons when
  someone drops, and Back to lobby / Play again when a game ends.
- A dropped player pauses the game; a reloaded tab gets its seat back.
- While hosting, a foreground service keeps the page reachable with the screen
  locked or another app open (D-042). Permissions: INTERNET, nearby Wi-Fi
  devices (asked at Host; for the host's own network), local network
  (Android 17), Wi-Fi/network state, foreground service, vibrate (D-054). No location.

## The look, written down (2026-11-28, D-057, docs only)
docs/LOOK.md describes the look and lists what a new game must have to be
accepted (palette, layout, pictures, motion, alike secret screens, checks).
AGENTS.md points to it. Owner: read it and change any rule you disagree with.

## New scores after each round; who Vote is waiting for (2026-11-28, build 0.16.6-new-scores, D-059)
Owner: every score screen between rounds shows the totals with this round's
points already in, and Vote shows who still has to answer or tap Next.
- Shared `scoreboard()` in the page now shows "+n" beside each player who
  scored this round. Herd and Categories count points only when everyone taps
  Next (joins and drop-votes can still change them), so the page adds the
  pending points to the totals it shows ("Scores before this round" is gone).
  Vote and Bluff already counted at the reveal; they gain the "+n".
  Hearts already showed +taken and totals. Page only: no rules or wire change.
- Vote's answer and Next lines use `waitLine` (names who is missing).
  `waitLine` now names the missing players while they are at most half the
  table (or 3), not only up to 3, in every game.
- Checks run: unit tests, assembleDebug, lintDebug all pass; FuzzTest corpus
  through page-check.mjs (448 phones, 31,879 views): no problems. Not yet
  looked at on a phone or emulator.

## Less text on every screen (2026-11-28, build 0.16.5-less-text, D-058)
Owner asked to cut every line that doesn't earn its place. Removed or
shortened: Home's "everyone else joins…" line, the join page's "You're
joining from the browser…" line, "Keep your screen to yourself" on secret
cards, "you can change your vote until…", "points count when everyone taps
Next", the lobby's "The host starts the game…" (now "Waiting for the host to
start" once you're ready), the VPN, Chrome and stay-open notes. Heist's and
Crew's opening paragraphs are now short bullet lists (`.points`). The rules
behind **? Rules** were trimmed too, the same text in the page (`RULES`) and
the app (`howToPlay`). Checks run: unit tests, assembleDebug,
lintDebug all pass; FuzzTest corpus through page-check.mjs (448 phones,
31,879 views): no problems. Not yet looked at on a phone or emulator.

## M1 pictures and motion: Crew and Telephone (2026-11-28, build 0.16.4-crew-telephone-motion, D-056)
Last two games of M1; **M1 is now built** (all six games). Built by two
subagents in their own worktrees, reviewed and merged here.
- **Crew:** depth is an up-and-down gauge (surface on top, the safe band
  shaded, a small boat at its depth) beside the meters, which makes the top
  block shorter; the Navigator's taller gauge shows the next band dashed.
  Sonar has a round scope with a turning sweep and the patrol as a blip at
  far / near / close / overhead (fixed bearing: the view says how near, not
  from where); the words stay. Damage control sees the boat from the side
  with the leaking room red and pulsing. Everything updates in place
  (`crewOn`); with reduce motion on the sweep and pulse stop.
- **Telephone:** in the reveal the newest drawing redraws itself stroke by
  stroke (0.5–2.2 s by amount of ink); a tap on it shows it finished; earlier
  entries and any redraw show the finished picture.
Checks on the merged page: 259 tests (1 skipped), 0 failures; lint 0 errors,
2 warnings; page check over fresh fuzz views no problems. The subagents
checked their screens in the browser pane (Crew at 375 and 320 px, light and
dark; Telephone by counting drawn pixels during replay, tap and redraw).
Not checked: reduce motion on, a real phone. Note for builds in a new
worktree: copy `local.properties` (git-ignored) from the main checkout first.

## M1 pictures and motion: Defuse (2026-11-28, build 0.16.3-defuse-motion, D-056)
Fourth game of M1. A flashing lamp now really blinks
(on/off, 0.9 s, kept in step across redraws; with reduce motion on it gets a
double ring instead, and the word FLASHING stays). A wire just cut springs
apart. Any mistake flashes every phone red for 0.7 s and bumps the Mistakes
line. A solved panel shows a green lamp in its heading (pulsing when it
happens), and seat chips bump when their panel is solved. Checks: 259 tests
(1 skipped), 0 failures; lint 0 errors, 2 warnings; page check over fresh
fuzz views no problems; browser pane with fake views: blink, the one cut
wire's snap, the red flash (removed after), bumps and the solved lamp fired
on the right views and a redraw showed none. Not checked: reduce motion on,
a real phone.

## M1 pictures and motion: Hearts (2026-11-28, build 0.16.2-hearts-motion, D-056)
Third game of M1. Passing: the seat chips
become a small table seen from this phone (you at the bottom, then round to
your left), with ✓ for who has passed and a curved arrow to whoever you pass
to; the cards passed to you drop into your hand when play starts. Playing
(chips stay in a row there, to keep the hand on screen): each card new on the
table slides in from its player's chip; a finished trick gathers into the
winner's chip with "+n" rising; once hearts are broken a cracked-heart line
"Hearts are broken" stays under the trick (it pulses the moment it happens).
Checks: 259 tests (1 skipped), 0 failures; lint 0 errors, 2 warnings; page
check over fresh fuzz views no problems; browser pane at phone size with fake
views (5 players): seat order and arrow position measured, slides, gather,
"+1", pulse and the passed cards all fired on the right views and a redraw
showed none. Fixed while checking: a table chip drew over the bottom bar.
Not checked: reduce motion on, a real phone.

## M1 pictures and motion: Crazy Eights (2026-11-28, build 0.16.1-eights-motion, D-056)
Second game of M1. The page now keeps
the view before the newest one (`s.before`), and `slideFrom(el, from, ms)`
moves an element in from another one. Crazy Eights, once per new view: the
played card flies from its player's seat chip to the table (0.34 s); a suit
called with an 8 pulses three times; seat chips whose card count changed
bump; cards new to your hand drop in (the whole hand at the deal). Checks:
259 tests (1 skipped), 0 failures; lint 0 errors, 2 warnings; page check over
fresh fuzz views (448 phones, 31,879 views) no problems; in the browser pane
with fake views: deal 7 cards in, a played 8 slides from Bo's chip with the
badge pulsing and Bo's count bumping, a draw drops in only the new card, and
a redraw shows none of it. Not checked: reduce motion on, a real phone.

## M1 pictures and motion: Liar's Dice (2026-11-28, build 0.16.0-dice-motion, D-056)
First game of M1 (approved D-056). Shared on the page: `fresh(key)` plays a change only the first
time a phone draws it (a redraw shows the end state at once, nothing with
reduce motion on) and `later(el, ms, fn)`. Liar's Dice: after a liar call the
matching dice light up one by one with "Counting… n", then the verdict
(about 1.4 s for 4 dice, never longer than about 1.8 s); then your new dice
shake (also at the first deal). No buttons wait for it. Seat chips still show
the new dice counts at once. Checks: 259 tests (1 skipped), 0 failures; lint
0 errors, 2 warnings; page check over the fuzz views no problems; in the
browser pane the count, verdict timing and shake were measured with fake
views (connection stubbed). Not checked: reduce motion switched on (the
pane cannot emulate it), a real phone. No rule, wire or permission change.

## Heist role cards look alike (2026-11-28, build 0.15.3-roles, page only)
The cop's open role card was drawn in the alert colour and had more text, so
a neighbour could spot the cop. Now every Heist role card has the same colour
and the same size: the other role's public text sits invisibly behind it
(crew phones use stand-in numbers; they are still never sent the cop's).
Checks: 259 tests (1 skipped), 0 failures; lint 0 errors, 2 warnings; page
check over the fuzz views (448 phones, 31,879 views) no problems; in the
browser pane, cop and crew cards measured equal height and colour at 375 and
320 px wide. Not checked on a phone. No rule, wire or permission change.

## Game shelves (2026-11-28, build 0.15.1-shelves, D-055)
Home and the lobby show the games under four small headings: Work together,
Secret roles, Party games, Cards and dice (`Games.shelves`; `ShelvesTest` checks
every game is on exactly one). Checks: 259 tests (1 skipped), 0 failures; lint 0
errors, 2 warnings as before; Home seen on the emulator (dark theme). The lobby
uses the same code. Build 0.15.2-options: in the lobby the chosen game's setting
(Difficulty, Dice each, Play to, ...) and "How to play" sit right under its card
instead of after the whole list. Checks: 259 tests (1 skipped), 0 failures; lint
0 errors, 2 warnings; lobby seen on the emulator with Defuse (Difficulty) and
Liar's Dice (Dice each, Auto line) chosen. Owner: say if the shelves or their
order should change.

## Sound and vibration cues (2026-11-28, build 0.15.0-cues, D-054)
Owner: "Cues on, VIBRATE yes". On by default; each phone can turn them off.
- **When:** your turn (Crazy Eights, Liar's Dice, Hearts, Charades when you act
  next); a tick each second in a clock's last 10 s (Charades, Heist,
  Categories, Defuse); time's up (the same four); alert (a Defuse mistake;
  in Crew a new leak on Damage control's phone, a fault on Engineering's, a
  patrol on Sonar's, a detection on everyone's); a game pausing because
  someone dropped. The simultaneous games (Impostor, Vote, Telephone, Bluff,
  Bid, Herd) have no cue: everyone moves at once.
- **How:** short tones made by the page (Web Audio, no sound files), allowed by
  browsers after the first tap; `navigator.vibrate` on Android browsers
  (iPhones: sound only, and the iPhone's silent switch mutes it). The host's
  page plays sound without a tap and vibrates through `CueBridge` in
  `ui/HostPage.kt` (only "are cues on" and a short buzz of at most 9 parts of 1 s).
- **Switch:** guests: "Sounds and vibration" in the page's lobby and in every
  game's Rules dialog (saved in that browser); host: the ⋮ menu (saved in the
  app's settings). Files: the "Sound and vibration cues" block in
  `assets/web/index.html`, `HostPage.kt`, `App.kt` menu, `PlayViewModel.cues`,
  `VIBRATE` in the manifest, `CueBridgeTest`.
Checks: `:app:testDebugUnitTest :app:assembleDebug :app:lintDebug` passed, 258
tests (1 skipped), 0 failures, lint 2 warnings (unchanged). Page checker on
31879 fuzz views: no problems; cues fired (1071 turn, 136 tick, 24 time, 169
alert). Seen in the browser pane: after a real tap the page's audio runs; on
Ann's Crazy Eights turn exactly one cue (buzz 60,60,60 and tones 660/880 Hz);
the switch in the lobby and Rules dialog, and nothing at all once off.
Emulator (Pixel 8, 0.15.0-cues): VIBRATE granted at install with no prompt;
hosting Crazy Eights with two browser players, the vibrator log shows the
app's buzz on the host's turn; ⋮ shows the switch; with it off, no buzz on
the host's next turn. **Not checked:** hearing the tones (no speaker check),
any real phone, iPhone sound, Charades/Heist/Categories/Defuse ticks live
(covered by the page checker only), whether the cues are too loud, too quiet
or too many at a real table.

## Fuzz tests and screen sweep (2026-11-28, build 0.14.3-sweep, D-053)
Owner asked for long, testable work: (1) stress and secrecy tests for every
game, then (2) an on-screen check of what nobody had seen.
**New checks (tests only, no new library):**
- `game/FuzzTest.kt` plays every game at every table size and setting with
  sensible players, near misses and junk, clock ticks and removals, and checks
  after every step: no crash; a refused move or a quiet tick changes no phone's
  view; views fit the wire (printable ASCII, 16000 chars) and read back as the
  page reads them; finished stays finished; same seed, same game; secret
  choices (bids, votes, fakes, passes, Herd/Categories answers, arrest votes)
  look identical to every other phone; roles and hands reach only their owner
  (Impostor, Heist officer, Charades word, Defuse rules, Crew stations, hands).
  `sessions` does the same through HostSession and phones over LocalNetwork
  with drops, rejoins, removals, End game and restarts: no stale screen ever,
  nothing moves while paused. Each check was shown to fail on a planted bug.
- `app/src/test/js/page-check.mjs` (plain Node): with `CLEAN_PAGE_CORPUS`
  set, FuzzTest saves views; the script runs the real page script in a fake
  browser on them (31879 views, ~10500 random taps, typing and presses) and
  flags script errors and screens showing undefined/NaN/null/[object].
**Fixed:** Hearts let a removed player still move; Hearts kept its seat circle
across lobbies although seat ids restart at p1 (new `GameType.newTable()`,
called when a lobby opens); Crew sent every phone the trip log while sailing,
which named the leak and the faulted channel (now only between legs and at
the end, which is all the page shows). Page: Herd's scoring group is a whole
highlighted card; Heist's arrest ballot comes before the heat list; ties read
"A, B and C"; Telephone names only the last 1–3 still writing; Liar's Dice
faces fit 320 px; Crew's power rows keep − and + on screen with large text.
**Seen:** every game at its biggest table (8–12) in dark and light, at 375 px,
320 px and 375 px with text at 130% (views from the fuzz runs fed to the real
page); a live 5-player Crew trip won with 3 stars (Ballast, Sonar with the
chart, a leak patched, a power fault, the leg log between legs); live
8-player Crew stations (Navigator, Life support, Decoys load and launch);
emulator: 0.14.3-sweep installed, Herd hosted with two browser players, the
reveal drawn inside the app. Checks: `:app:testDebugUnitTest :app:assembleDebug
:app:lintDebug` passed, 256 tests (1 skipped), 0 failures, lint 2 warnings
(unchanged). **Not seen / known:** real phones; the narrows live; a 320 px
phone with 130% text still pushes Liar's Dice's bid row slightly wide; one
brief tab drop during the live Crew trip while the browser pane was hidden
(rejoined by itself; most likely the pane throttling background tabs).

## Game-night polish (2026-11-28, build 0.14.1-polish, page only)
Owner asked for the games "as cleaned up as you can get" before hosting, no
questions. Two read-only review agents went through every game's page and
rules; the fixes below are all in `assets/web/index.html` (no rules, wire,
permission or dependency change; protocol still 7).
- **All games:** Leave in a game asks first (one stray tap paused the table).
  Join screen: Enter joins. Waiting lines name the last 1–3 people
  ("5 of 7 fakes in · waiting for Ann and Bo") in Bluff, Bid and Herd.
- **Host page safety:** the host's own page, if ever turned away (stale key),
  reloads once instead of retrying every second. Found in testing: a stale
  host tab's retries counted as wrong join codes and reset the join code every
  few seconds, locking guests out.
- **Typing kept:** Bluff and Herd no longer rebuild the text box when others
  answer; Categories no longer rebuilds it when editing after Done.
  Telephone keeps iPhone apostrophes and accents (were dropped) and Enter hands in.
- **Crew:** meters show their numbers (Air 62%); hold buttons now show their
  fill (a CSS rule hid it) and can't get stuck after a finished hold; filter
  goes red at 35 and says "swap it when red"; tanks say empty ← → full;
  pause banner says the clock stopped; fault wording.
- **Hearts:** last trick of each round shown on the scores screen; old pass
  picks no longer carry into Play again; "No passing this round."; "across the table".
- **Charades:** after Got it, "who guessed it?" comes first and the way back
  is a quiet "Oops, not guessed yet" link, not where Got it was.
- **Liar's Dice:** reveal reads "Liar! Only 2." / "True: 5 on the table." and
  folds again for each new reveal. **Crazy Eights:** empty draw pile says
  Draw a card (it reshuffles), not Pass. **Bid/Bluff/Herd:** rules line only
  in round 1; Bid "an 8"; Bid rows no longer repeat "N cards left".
Checks: `:app:testDebugUnitTest :app:assembleDebug :app:lintDebug` passed,
238 tests, 0 failures, lint 2 warnings (unchanged); page script parsed with
`node --check`. Seen in the browser pane at phone size, 4 players through
`ServeForBrowser`: Crew 4-player stations (Engineering, Helm, Damage control,
Sonar and the chart), meter numbers, a leg completed, hold fill drawn;
Crazy Eights start; Charades "who guessed it?"; Bluff typing kept while
another player sent a fake, waiting names. 

**Second pass (build 0.14.2-polish):**
- **Rejoin bug fixed (host, `HostSession.hello`):** a player whose phone
  dropped mid-game, if the host ended that game before they came back, was
  stuck on the old game's screen (nothing told the page). The host now sends
  End to anyone who (re)joins while no game runs. Test added
  (`GameSessionTest`); two `WebTransportTest`s now expect End after Welcome.
  No wire-format change (protocol still 7).
- Charades and Heist update only their clock each second, so a tap is never
  lost to a redraw; their pause banner says the clock stopped (Defuse, Crew and
  Categories already did). Waiting lines put this phone first as "you"
  ("waiting for you, Host and Ben"), Telephone included. Crew: "No leaks. Pumps
  on to drain the water." while water is inside.
- The host app already keeps its screen on in the lobby and in games (`KeepScreenOn` in `ui/App.kt`).
Checks: same command passed, 239 tests (1 skipped), 0 failures, lint 2
warnings (unchanged); `node --check` on the page. Seen in the browser pane,
4 players: Charades clock ticks without rebuilding Got it, pauses ("The clock
has stopped.") and resumes on rejoin; Heist clock in place, a tap still
updates; Hearts pass by tapping, last trick on the scores screen, Play again
starts with no picks; Herd typing kept with the new waiting line; Categories
editing after Done keeps text and focus; Telephone "it’s a café" arrives as
"it's a cafe"; Crew leak in leg 2 patched by holding (fill 51% midway), and the
rejoin fix (Cleo back in the lobby, not the dead game). **Not seen:** the
emulator, real phones, and the last Crew wording (code only).
**Tips for tonight:** Hearts at 7 — pick Play to 50 (100 is long). Ask
everyone to set auto-lock to 5 minutes; a locked phone pauses the game.
Vibration and sound cues: done since (D-054, above).

## Game-night notes (for 2026-11-28, seven people)
- Everyone must be on the same Wi-Fi as the host, or join the host phone's
  own network (second QR code). Keep CLEAN Play open on the host phone.
- An Android that says "Site can't be reached": Chrome needs Nearby devices
  (Settings > Apps > Chrome > Permissions).
- After **End game**, guests tap I'm ready again before the next game;
  **Play again** needs no ready.
- Crazy Eights with 7: five cards each, 17 left to draw.

## D-051 — Crew (built 2026-11-27, build 0.14.0-crew)
**Page fixes after screenshots (2026-11-27):** Ballast drew "[object
HTMLDivElement]" instead of its tanks (fixed, seen fixed in the browser pane);
the filter bar did not change colour as it clogged (fixed, not seen); the
Patch and Load progress fill was hard to see (now `--on-primary` at 30%, not
seen). Checks after: 238 tests, 0 failures, build and lint passed.
**Still to look at on screen:** Life support's filter colour and a held Patch.

A real-time submarine for 2–8, page-only, as in docs/PLAN.md R1 and its
"As built: R1a Crew": shared meters, coupled controls, each station's details
on its own phone, four core stations plus one split off per player from 5,
three legs, Easy/Normal/Hard. Files: `game/Crew.kt`, `CrewTest`, a Crew
section in `assets/web/index.html`, a palette in `ui/Theme.kt`, rules and an
anchor badge in `ui/GameScreens.kt`, `Crew` in `Games.all`.
Checks: `:app:testDebugUnitTest :app:assembleDebug :app:lintDebug` passed,
238 tests, 0 failures (19 new in `CrewTest`, among them bot trips at 2–8
players for each difficulty: Normal won 75–95%, Hard 42–72%); lint 2 warnings,
unchanged. Seen in the browser pane at phone size through
`tools/ServeForBrowser`, host page plus two guest tabs (3 players): stations
screen, Helm (speed and planes changing depth), Engineering (power buttons
rebalancing), Damage control, Sonar hearing a patrol and a ping giving the
seconds, patrols passing and hearing us, a lost trip by three detections with
the ship's log, Play again with new stations, leg 1 done and leg 2 starting
with power topped up, a dropped guest pausing everyone (controls disabled)
and rejoining their station. Fixed on the way: Noise above the line now shows
amber, not red (it only matters with a patrol overhead); the leg screen's
top-up wording. **Not seen:** 4+ players (Ballast, Life support, Navigator,
Decoys, the narrows and the chart are covered by tests only), a won trip and
its stars on screen, light theme, the emulator, real phones and Wi-Fi.
No new stored data, permission or dependency. Deep (R1b, the mole) is
proposed in PLAN, not approved.

## D-050 — Hearts (built 2026-11-27, build 0.13.0-hearts)
Hearts for 3–8 players, page-only, as in docs/PLAN.md C1 "As built": seat
question first (clashes asked again), pass 3 (2 at 7–8) left/right/across/
hold, the usual trick rules, moon, Play to 25/50/75/100, seats kept for Play
again. Checks: `:app:testDebugUnitTest :app:assembleDebug :app:lintDebug`
passed, 219 tests after merging Herd and Categories, 0 failures (21 new in `HeartsTest`: deck sizes, seats and
clashes, pass direction and secrecy, every play rule, scoring, moon, end and
ties, removal, same seed, bot games at 3–8 for every target); lint 2
warnings, unchanged. Page checked in the browser pane at phone size with
three players (two tabs plus the host page through `tools/ServeForBrowser`):
seat clash and fix, pass left, 2♣ lead with other cards dimmed, finished
trick shown, round scores, pass right in round 2, hold in round 3, game
end at 25, Play again kept the seats. Emulator: 0.13.0-hearts installed and
the Hearts tile (Q♥ badge, wine palette, 3–8 players) shows on the start
screen. **Not checked:** the lobby's Play to buttons in the app, and real
people and phones. No new
stored data, permission or dependency.

## D-049 — Herd and Categories (built 2026-11-27, build 0.12.0-herd)
Owner asked for Hearts, Categories, Herd and Treaty in the backlog and for
Categories and Herd to be built. Files: `game/Herd.kt`, `game/HerdPrompts.kt`
(90 prompts), `game/Categories.kt`, `game/CategoriesLists.kt` (70 categories),
their tests, a section each in `assets/web/index.html`, palettes (sky blue,
chartreuse) in `ui/Theme.kt` and the page, rules and badges in
`ui/GameScreens.kt`, two entries in `Games.all`. No wire, session, dependency
or permission change. Hearts and Treaty are backlog only (PRODUCT.md); Hearts has proposal C1 in PLAN.md.
Rules as built: Herd — 8 prompts; answers match ignoring case, spaces,
punctuation, a/an/the and plural s; anyone can join two groups by hand
("J:p1:p3") or split a hand-joined group; the biggest group(s) score when
everyone taps Next; no match, no points. Categories — 3 rounds, 6 categories,
letters from ABCDEFGHJKLMNOPRSTW; answers are sent as typed (0.4 s pause), so
time running out keeps them; Done by everyone ends early; 1 point unless wrong
letter, same as another player's, or voted down by more than half the others.
Checks run: `:app:testDebugUnitTest :app:assembleDebug :app:lintDebug`
passed, 198 tests (16 new), lint 0 errors (same 2 version warnings). Seen in
this computer's browser through `ServeForBrowser`, host page plus two guest
tabs, phone size, dark: Herd — answering, "Friday"/"fridays" grouped, a hand
join and Split, scores, the next prompt; Categories — six boxes, typing over
several clock updates kept, Done, the review (duplicate and wrong letter
crossed out, a vote-down by two of two), a round ended by the clock with an
un-submitted answer counted, the tie winner screen. Found and fixed on the way:
Split showed on groups the game matched itself; vote hint wording.
Not seen: the emulator or real phones, light theme, 5+ players, the app's
lobby tile and the Time setting row on screen. Content: the owner chose not
to read the lists (it would spoil the games); the agent did a second pass
instead (2 Herd prompts and 8 categories swapped: too hard for children,
no clear "herd" answer, or overlapping another category). Replace any that
fall flat on game night. Note: port 8099 on this computer was
being hit by a stale tab from another session (join code kept resetting);
use `CLEAN_PORT` with another port for `ServeForBrowser`.

## D-048 — Liar's Dice "Dice each" (built 2026-11-27, build 0.11.1-dice)
Checks run: `:app:testDebugUnitTest :app:assembleDebug :app:lintDebug` passed,
182 tests (2 new: Auto and fixed counts; three dice each always ends with a
winner for 2–8 players), lint 0 errors. Seen on the emulator: the lobby row
(Auto ✓, 3, 4, 5) fits, with the Auto line under it. Not seen: a game started
with each setting on screen (covered by the rules tests).

## Code map
- `app/src/main/java/dev/clean/play/game/` — one file per game plus word and
  prompt lists; `Game.kt` (`GameType`, `Games.all`). Pure rules, no Android code.
- `.../session/` — `HostSession`, `ClientSession` (the player side, used by the
  tests in place of a browser), `Protocol.kt`.
- `.../net/Transport.kt` — the boundary; `WebTransport.kt` — the host's web
  server and WebSocket, the only way in; `LocalNetwork.kt` — in-memory, for the
  tests; `LocalHotspot.kt` — the host's own network.
- `app/src/main/assets/web/index.html` — the page: join, lobby, every game.
- `.../PlayViewModel.kt` (hosting, the game clock), `.../ui/App.kt` (start
  screen, lobby, game frame), `.../ui/HostPage.kt` (the page in a WebView),
  `.../ui/BrowserJoin.kt` (lobby card), `.../ui/QrCode.kt`, `.../ui/Theme.kt`
  (palettes), `.../ui/GameScreens.kt` (rules text and game badges only).
- `app/src/test/` — rules tests per game, `LobbyTest`, `GameSessionTest`,
  `DefuseSessionTest`, `WebTransportTest`, `CodecTest`, `QrCodeTest`, and
  `tools/ServeForBrowser` (not a test: serves the real page on this computer
  for trying games with several browser tabs; see the file).

## D-047 — browser only (built 2026-11-27, build 0.11.0-browser)
Checks run: `.\gradlew.bat :app:testDebugUnitTest :app:assembleDebug
:app:lintDebug` passed, 180 tests, 0 failures, lint 0 errors (the same 2
version warnings). Lint first caught that the VPN check needed
ACCESS_NETWORK_STATE, which Nearby used to bring in; now declared directly.
Merged manifest checked: no Bluetooth, no location.
Seen in this computer's browser, host page plus three guest tabs through
`ServeForBrowser`: Crazy Eights, Impostor (to the vote), Vote (a prompt and
its reveal), Telephone (phrases to the drawing step), Bluff, Bid and Charades
(first screens; Charades clock counting), Heist (briefing and first task).
Seen on the emulator (Pixel 8), with this computer's browser as the guest:
start screen with Host only; lobby card open with code; Crazy Eights on the
page inside the app, a card played each way; End game from ⋮; Liar's Dice
opened on the host. The emulator ran the edited page, so it loads; **not seen on screen:** the
new Vote/Bluff/Bid/Heist lines (plain text), any game to the end in this
build, the permission prompt on a fresh install, real phones.



## Verified
- 2026-11-20, W1: `.\gradlew.bat :app:testDebugUnitTest :app:assembleDebug
  :app:lintDebug` passed — 106 unit tests, 0 failures; lint 0 errors, 2
  warnings (newer Gradle and Compose versions exist; not acted on). The web
  tests run the real server over sockets on this computer: page, WebSocket,
  join, ready, a Liar's Dice bid both ways, drop and rejoin with the same
  dice, refusing a game the page cannot draw, bad frames. QR codes: checked
  against the standard's worked example and tables, read back by the test,
  and decoded by OpenCV (6 samples, versions 2–8, and the codes on the
  emulator's screen).
- **Seen on the emulator (Pixel 8) with this computer's browser as the
  "iPhone"** (port forwarded with adb): lobby card and QR code; joining from
  the page with the code filled in from the QR address; host sees the player
  and the "can't show CLEAN Defuse" message; Liar's Dice started, a bid from
  the host, "Call liar" and the reveal in the browser; a page reload went
  straight back to the same seat and dice; End game sent the page back to its
  lobby; the hotspot button made a network (name, password, two QR codes that
  decode) and switched the emulator's own Wi-Fi off. Found and fixed on the
  way: a reloaded tab used to land on the join screen; a new code scanned into
  an open tab was ignored.
- Not tried: a real iPhone or any second device over real Wi-Fi; the hotspot
  reached from another phone; a locked iPhone; the INTERNET permission
  blocked; the page in light theme on a phone.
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
- Built app (0.5.0-look) had no INTERNET and no location permission. Since W1 it has INTERNET (D-041); still no location.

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
1. The game night (see Next action) and docs/TEST-W1.md. TEST-S1/S2/S5/S6
   tested app joining and the practice table, which D-047 removed.
2. Review the agent's choices when convenient: D-035–D-040, D-044, D-046, D-047.
3. Agree or change the order in docs/PLAN.md "Next steps".
4. Play Hearts (0.13.0-hearts) with real people: does the seat question work
   at the table, and does 25 feel like a short game?
5. Play Crew (0.14.0-crew) with real people, ideally once at 3 and once with
   the biggest group: too frantic, too easy, too quiet? Does real Wi-Fi keep
   up? Then decide on Deep (R1b in docs/PLAN.md, the same ship with a mole).

## Notes for whoever works next
- Security: rejoin keys private (D-027), join code (D-028, D-029). Since
  D-047 the open gap is the page itself: anyone on the same Wi-Fi who has the
  code can join, and traffic is not encrypted on shared Wi-Fi. Fine for a
  living room; revisit before any release.
- The Ping messages in Protocol.kt are leftovers from S1; nothing sends them now.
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

## W1 first real try (2026-11-20)
Owner: the second phone joined the network but could not open the page, on
home Wi-Fi and on the host's own network; the page opened on the host phone.
Cause, read off the owner's phone over adb (read-only; nothing installed or
changed): Tailscale's VPN was on. Android adds an incoming-interface filter
for every app a VPN covers (CLEAN Play included), so connections from other
devices are dropped and only the phone itself gets through. The app cannot
change another app's VPN; the lobby card now warns "A VPN is on" and says to
pause it or exclude CLEAN Play. Also seen: the Eufy camera app holds port 8080
inside that phone (localhost only); harmless so far, and CLEAN Play falls back
to another port if 8080 is ever taken. Not verified yet: the page from another
phone with the VPN paused, and the warning on a phone with a VPN (the emulator
has none).

## W1 second try (2026-11-20)
Owner: VPNs off, same Wi-Fi, still no page on the second phone. Read off the
owner's phone (adb, read-only): VPN gone, CLEAN Play serving on port 40859
because the Eufy app holds 8080; the computer could ping the phone but got no
answer from that port. At that moment CLEAN Play was in the background (the
Claude app was on screen), and that phone has Android's "no network for
background apps" rule on. Reproduced on the emulator from *outside* it
(emulator port redirect, not adb's shortcut, which hid this): page loads with
the app on screen; about 15 s after it leaves the screen, outside connections
are dropped; it recovers when the app returns. Most likely the owner's test
had Chrome or Claude in front of CLEAN Play. Done (merged): a bold "keep
CLEAN Play on screen" line under the QR code; the page now says "Can't reach
the host. Ask them to open CLEAN Play on their phone." Also seen: the owner's
Android 16 has local-network protection active, and CLEAN Play cannot ask for
that permission on 16 (it does not exist there). Not yet known whether that
blocks it too; the emulator only has Android 17, where Host asks for it.
Then (approved, D-042, merged): a foreground service while hosting, so the
host keeps serving with its screen off or another app open. On the emulator,
reached from outside: still connected 40 s after leaving the screen (without
it, dropped at 15 s), a fresh join worked, and leaving stopped the service.

## W1 third try (2026-11-20, build 0.6.1-web)
Owner: hosted on the phone and played from the computer's browser — works.
So the host phone serves the page to other devices, and Android 16's
local-network protection does not block it. The owner's second phone still
could not connect, on shared Wi-Fi or on the host phone's own network. Cause
found (Galaxy S24, Android 17, Chrome: "This site can't be reached",
ERR_TOO_MANY_RETRIES): Chrome lacked Android's **Nearby devices** permission,
which Android 17 needs for any app to reach local addresses. Watching the host
phone showed no connection ever arrived. Allowing it fixed it; the game then
worked. The host's join card now tells players where that setting is (the page
itself cannot, since it never loads). Owner then: it also works on an iPhone 6s
(iOS 15.8.8), and on the host phone's own network with the Android.

Owner's bug: after "Close game" and hosting again, browser players needed a
new address. Fixed: the port and join code are kept from one hosted game to
the next until the app is closed, so the page's own retry lands in the new
lobby. Seen on the emulator (browser joined, Close game, Host again: same code,
the browser player was back in the lobby by itself); two new unit tests.

Owner then asked to keep the phone's own network too: it now stays on between
hosted games and ends when the host turns it off, joins someone else's game,
or closes the app. Seen on the emulator: Google Play services (Nearby)
switches Wi-Fi when a new game starts advertising, which ended the network;
while this phone's network is on, Nearby is now asked not to switch Wi-Fi
(`setDisruptiveUpgrade(false)`), so app players connect over Bluetooth only.
With that, the same network survived close and host again. Also fixed: after
Android stopped the network, it could not be started again until the app
restarted. Not verified: Nearby joining while the network is on (needs two
phones).

## F1 — family night, browser first (approved 2026-11-20, D-043)
F1a done: Crazy Eights in the browser. Seen on the emulator, browser pane as
the guest: cards, playable cards raised, eight with the suit picker, the
called suit shown, turns both ways. Not seen: drawing from the browser.
F1b done: Impostor (3–12), page-only. The host plays it through the same page
inside the app (WebView, from this phone's own server at 127.0.0.1; the host's
private key gets the host's seat). Lobbies take up to 12; wire protocol 6, so
every app phone needs this build. Seen on the emulator: host in the app plus
two browser guests, a full round (ready, secret vote, the caught impostor's
guess, results), then Play again with a fresh, covered word. 300 words in 15
categories in `game/ImpostorWords.kt`: **the owner should skim them**.
F1c done: Vote (3–12), page-only. Ten prompts: seven "who" (pick a player;
a point for picking the room's favourite, none if nobody agrees) and three
1–10 (a point for closest to the average). 100 + 40 prompts in
`game/VotePrompts.kt`: **the owner should skim them**. Seen on the emulator
with two browser guests: a "who" prompt answered and revealed; the number,
reveal and final screens checked by feeding the page sample views.
F1d done (2026-11-21): Telephone (4–12), page-only. Everyone writes a
phrase; it passes round: draw, describe, draw…, at most 8 steps; each chain's
starter then reveals it step by step. Drawings are finger strokes sent as
compact text (at most 3000 characters each). To carry a chain with its
drawings, the message limits went up: game data 2000 -> 16000 characters,
messages 8 KB -> 20 KB (under Nearby's 32 KB), browser frames 16 -> 24 KB.
A player leaving mid-round ends the game (the chains no longer line up with
the seats); during the reveal it carries on. Seen on the emulator, host in the
app plus three browser guests: phrases, a touch drawing on the host and a
mouse drawing in a browser each arriving on the next player's screen, typing
kept while others hand in, describing, and the reveal step by step on every
screen. Not seen: a whole game to "That's every chain!" (covered by tests).
F2 merged (2026-11-21, D-044): Charades, Bluff and Bid, built by three
parallel threads (brief docs/f2/BRIEF.md; each game's rules as built, choices
and questions in docs/f2/charades.md, bluff.md, bid.md). Merging needed only
the shared one-line lists joined, plus one fix: Liar's Dice's `.bid` CSS
class became `.dice-bid` (the page puts the game id on `<body>`, so Bid's
whole page turned huge). Content to skim: 200 Charades words
(`game/CharadesWords.kt`), 84 Bluff facts (`game/BluffFacts.kt`; bluff.md
lists the few worth a second look).
Checks at merge: `:app:testDebugUnitTest :app:assembleDebug :app:lintDebug`
passed, 169 unit tests, 0 failures, lint 0 errors (same 2 version warnings).
A CharadesTest loop that never ended was fixed (the Charades thread had not
got as far as running the build). Seen on the emulator, host in the app plus
three browser guests: Charades (only the actor's phone and data hold the word;
Got it, pick the guesser, both score; time's up passes the turn), Bluff (the
real answer and a copied fake turned away privately; picks; reveal and
scoring), Bid (bids hidden until all in; matched 12s crossed out, the 9 wins).
Not seen: any of the three played to the end, dark/light of every screen,
Liar's Dice after the `.dice-bid` rename (one class name, used in one place).

Owner, next time: install 0.8.0-family (wire protocol 6, so every app phone
needs it), skim the Impostor words, Vote prompts, Charades words and Bluff
facts, and try the browser games with guests (docs/TEST-W1.md rows A12–A18).

**Owner result (reported 2026-11-27):** an earlier W1 build, when the browser
had Liar's Dice only, was played by two Android phones and two newer iPhones
in their browsers. It worked great. Earlier, 2026-11-20: a Galaxy S24 in Chrome
(after allowing Nearby devices) and an iPhone 6s on iOS 15.8 also worked.

## D1 — CLEAN Defuse in the browser (built 2026-11-27, D-045, build 0.9.0-defuse)
Owner: "Go ahead" and "All games should have one host and the rest scan the
QR code to join." Defuse is now page-only: the host plays it on the page inside
the app, everyone else in the browser. The page draws the clock (counted down
between messages, stopped while paused), mistakes, lamp (and flashing),
serial parts, each panel, the rules a phone holds, the key step and the result.
Rule sentences are written by the host (`Line.text`) and sent with each view;
symbols go as `{#2605}` because game data on the wire is plain ASCII. Colour
labels: a link on the panel, saved in that browser. The app's Defuse screen and
its colour-labels setting were removed; the practice table can no longer play
Defuse (it has no browsers). Wire protocol 7: **every app phone needs this build**.
Checks run: `.\gradlew.bat :app:testDebugUnitTest :app:assembleDebug
:app:lintDebug` passed, 169 tests, 0 failures, lint 0 errors (the same 2
version warnings). New/changed tests: every view's sentences match the rules'
wording and are plain ASCII; a whole mission won by three browser seats (host
key plus two guests) through the real web server; the Defuse session tests run
with the in-memory network standing in for browsers.
Seen on the emulator (Pixel 8, dark) as host, with two tabs of this computer's
browser as guests (one at 320 px, light): lobby to mission; every panel kind;
rules with symbol shapes (first try showed blanks, fixed); colour labels; a
wrong cut, wrong presses and a wrong lock-in each counted on every phone; three
mistakes ended it on host and guests; Play again dealt a new mission; a guest
dropping paused everyone and stopped the clock, and it went on when they came
back; a reloaded tab rejoined its seat mid-mission. Key step, flashing lamp and
win seen only by feeding a page sample views. Not seen: a real win by hand,
running out of time, 5+ players, real phones, an iPhone.
Owner next: docs/TEST-W1.md section D.

## H1 — CLEAN Heist, first version (built 2026-11-27, D-046, build 0.10.0-heist)
Page-only, 3–10 players, Easy/Normal/Hard. Rules: docs/PLAN.md "Proposal:
CLEAN Heist" plus its "As built" notes. Files: `game/Heist.kt`,
`game/HeistJobs.kt` (ten jobs, written for this game), the Heist section of
`assets/web/index.html`, a palette (olive) in `ui/Theme.kt` and the page,
rules text and a "$" badge in `ui/GameScreens.kt`, `Heist` in `Games.all`
and `WEB_GAMES`. No wire, session, dependency or permission change.
Checks run: `.\gradlew.bat :app:testDebugUnitTest :app:assembleDebug
:app:lintDebug` passed, 184 tests, 0 failures (15 new in `HeistTest`: phones
never told who the cop is, honest play solvable for 3–10 players at every
difficulty, heat, votes, both arrest outcomes, every final-vote row, bad
moves). The page was checked in the browser pane at phone size by feeding it
views from a real game (briefing, cop card, task, rule, debrief, vote,
arrested, final vote, results); two wording bugs found and fixed. **Not
checked:** on the emulator (it was in use) and with real people and phones.
0.10.1-heist (same day): heat limit raised to 4 plus half the players
(Normal) after bot simulations showed the cop winning 53–82% under a flat 5;
numbers in PLAN "As built". Checks re-run: 184 tests, build, lint (2
warnings, unchanged) passed.

## Next action
Owner (2026-11-28): install 0.11.0-browser on the host phone only and play
through the games with seven people; report what confused anyone, and
whether Defuse and Heist felt right (heat, time, the cop). Still to skim: the
Impostor words, Vote prompts, Charades words and Bluff facts. Older history
below is kept as it was written; anything there about Join a game, Nearby or
the practice table is superseded by D-047.
