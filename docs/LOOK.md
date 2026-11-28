# CLEAN Play — the look, and what a game needs to be accepted

Written 2026-11-28 at the owner's request (D-057), from what the games look like
after M1 (D-056). The owner's taste across all CLEAN apps is in
`..\DESIGN-PREFERENCES.md`; this file turns it into CLEAN Play's own rules.
Part 1 describes the look. Part 3 is the checklist a new game, or a changed
screen, must pass before it is called done. If a rule here gets in the way of
a good game, raise it with the owner rather than quietly breaking it.

Everything below is about the game page, `app/src/main/assets/web/index.html`,
which draws every game (D-043, D-047). The app's own screens (Home, lobby)
follow the same palette idea in `ui/Theme.kt`.

## 1. The look

**In one sentence:** a calm, polished phone app with a colour of its own for
each game, big readable text, one clear thing to do, and real game pieces on
the screen that move just enough to show what happened.

### Layout
- One column, at most 560 px wide, 16 px side margins. Works at 320 px wide
  with no sideways scrolling.
- The body scrolls; the **bottom bar does not**. The main button for this
  moment ("Send my fake", "Draw a card", "Ready") lives in the bottom bar, so
  it stays on screen with the keyboard up.
- One-line game bar at the top: the game's name, **? Rules**, **Leave** (the
  host's page has the app's own bar instead).
- What everyone keeps looking at sits at the top and is drawn large: the clock,
  the bid, the card to beat, the meters.
- One **headline** says what is happening or what you must do ("Your turn",
  "Who is the impostor?"). When it is about *you*, it is in the game's main
  colour (`.headline.mine`).
- No line that repeats what a title or button already says (D-058). Several
  points of explanation are a short `.points` list, never a paragraph.
- Supporting lines are short and soft (`.soft`). Rules and long explanations
  live behind **? Rules** or a fold ("How to read these"), not in play.
- Waiting is shown as a count that names the last few: "Waiting for you and
  Sam", "5 of 7 handed in".

### Colour
- Each game has a palette: a `body.<game>` block with the same ten tokens
  (`--page --raised --high --ink --soft --line --primary --on-primary
  --container --on-container`), **in light and in dark**. Strong but readable;
  pastel backgrounds need dark enough text.
- What the colours mean, everywhere:
  - `--primary`: you, your turn, the thing to tap, the winner.
  - `--container`: a secret (your word, your role), a callout, a banner.
  - `--raised`: tiles, lists, seat chips.
  - `--error` / `--alert` and red: danger, a mistake, losing.
  - Game-specific meanings get their own token (Crew's `--ok --warn --bad`).
- **Colour is never the only signal.** A state also has a word, a mark (✓, ✗,
  ▲) or a shape; Defuse wires can show colour names ("Colour labels").

### Type and shapes
- The phone's own font (system-ui), 17 px body, 22 px bold headline, big bold
  numbers for counts and clocks.
- Rounded shapes: tiles 20 px corners, buttons and chips fully round.
- Symbols are plain text shapes with `︎` so phones never swap in colour
  emoji (♠︎, ★, ▲).

### Building blocks (reuse them)
`.tile`, `.callout`, `.banner`, `.prompt` (the big question card), `.secret`
(tap to show and hide), `.choices` / `.choice` (pick one; the picked one is
`.on` with ✓), `.seats` / `.seat` (`.turn`, `.away`), `.tally` (results and
scores), buttons (filled, `.tonal`, `.text`, `.outline`), `scoreboard()`,
`waitLine()`, `afterGameLine()`, `pausedBanner()`.

## 2. Pictures and motion

### Pictures: draw the real thing
Where a game has physical pieces or instruments, the screen shows them:
dice with spots, playing cards, cut wires and lamps, the table seen from your
seat, a depth gauge, a sonar scope, the boat with its rooms, a drawing.
- Drawn by the page itself: inline SVG, CSS or canvas, built in code (see
  `die()`, `cardFace()`, `dfWire()`, `heartsTable()`, `crewScope()`). **No
  image files, icon fonts, libraries or anything fetched.**
- The words stay. A picture adds to the line the player reads out; it never
  replaces it ("Patrol close! Get quiet." sits under the sonar).
- Colours come from the palette tokens so light and dark both work.
- Every picture has an `aria-label` that says what it shows, or is marked
  `aria-hidden` when the text next to it already says it.

### Secret screens must look alike
Anything only one phone should know (your role, your word) must look **the
same from the next seat** for every role: same colour, same size, same shape.
If one role's text is longer, reserve the space (Heist puts the other role's
text invisibly behind each card).

### Motion: show what just changed
The point of motion is the moment people miss because they were looking at
each other: someone else's move, a result, a new state.
- **Short:** a slide, bump or pop is 0.2–0.5 s; a reveal or count up to
  about 2 s.
- **Never in the way:** buttons work during every animation; nothing makes a
  player wait to act.
- **Once:** it plays the first time this phone draws that change. Any redraw
  (a tap, another view, a reconnect) shows the end state at once.
- **Reduce motion:** with the phone's "reduce motion" on, nothing moves. The
  information must still be on screen without motion (Defuse's flashing lamp
  gets a double ring and the word FLASHING).
- **Loops only when the loop is the state:** a flashing lamp, a turning sonar.
  Keep loops in step across redraws and slower than 3 flashes a second. A
  loop that stands for time passing (the sonar sweep) stops while the game
  is paused; one that stands for a state (the lamp) keeps showing it.
- Pair with the sound and vibration cues (D-054) for "your turn", clocks and
  alerts; motion shows *what* changed, the cue says *look now*.

### The toolkit (in `index.html`)
- `fresh(key)`: true the first time this phone draws `key` in this game, and
  only if motion is allowed. Use `"<game>|" + s.view` for "this new view".
- `s.before`: the view before the newest one; decode it to see what changed.
- `later(el, ms, fn)`: run something after a delay if `el` is still on screen.
- `slideFrom(el, from, ms)`: slide an element in from another (a card from its
  player's seat chip).
- CSS classes that play once: `.count-in`, `.shake`, `.rise-in`, `.pulse`,
  `.bump`, `.arrive`, `.float`. Add any new ones to a reduce-motion rule.
- Screens that are not rebuilt per view (Crew while sailing, typing screens):
  build the picture once and update it in place (`crewOn`), so taps and typing
  are never lost.

## 3. Checklist: what a game needs to be accepted

A new game (or a reworked screen) is done when every line below is true and
the checks in the last group were actually run and written in CONTINUE.

**Look**
- [ ] Own palette, light and dark, in `body.<game>`; text readable on every
      background.
- [ ] Layout as in part 1: game bar, the shared thing pinned and large, one
      headline, main button in the bottom bar, rules behind ? Rules.
- [ ] Uses the building blocks; no new look for something that already has one.
- [ ] Works at 320 px wide and with the keyboard up; no sideways scroll.
- [ ] No state shown by colour alone.

**Pictures**
- [ ] The game's pieces or instruments are drawn as recognisable pictures
      where the game has them (cards, dice, a board, a gauge, a timer you read
      from across a room), not described in text.
- [ ] Drawn by the page; no files, fonts or libraries; labelled for screen
      readers.
- [ ] Secret screens look the same for every role.

**Motion**
- [ ] Every move by another player that changes what you see or must do is
      shown on your screen when it arrives (slides in from them, bumps, lights
      up), not only written in a line.
- [ ] The game's big moment (a reveal, a result, a winner) has a short reveal
      that explains it (Liar's Dice counts the dice; Telephone replays the
      drawing).
- [ ] Follows the motion rules: short, never blocks a tap, once per change,
      end state on redraw, nothing with reduce motion on, loops only for states.

**Checks**
- [ ] `FuzzTest` has a `Spec` for the game; the full build, tests and lint pass.
- [ ] `page-check.mjs` over freshly saved views: no problems.
- [ ] Seen in the browser pane at phone size (375 and 320 px), light and dark,
      with each animation fired from fake views and a redraw checked.
- [ ] What could not be checked (reduce motion, a real phone, a table of
      people) is written down as not checked.

**Not accepted**
- Animation that makes anyone wait, replays on every redraw, or decorates
  without telling anyone anything.
- Pictures that hide the words players need to say out loud.
- Image files, downloaded fonts, animation libraries.
- A role, word or hand that a neighbour can tell from colour, size or motion.
- Flashing faster than 3 times a second.

## 4. Where each game stands (reference)

| Game | Pictures | Motion that shows a change |
|---|---|---|
| Liar's Dice | Dice with spots, the bid as dice | Count-up of matching dice after "Liar!"; your new dice shake |
| Crazy Eights | Cards, draw pile, called suit badge | Played card flies from the player's seat; called suit pulses; counts bump; new cards drop in |
| Hearts | Cards; the table from your seat with a pass arrow; cracked heart | Trick cards slide in, gather to the winner with "+n"; passed cards drop in |
| CLEAN Defuse | Wires, switches, symbols, lamps, clock bar | Lamp blinks; wire snaps; red flash on a mistake; green lamp when solved |
| Crew | Meters, depth gauge, sonar scope, boat with rooms | Sweep turns; leak pulses; meters and the boat glide |
| Telephone | The drawings | Newest drawing replays stroke by stroke |
| Impostor, Vote, Bluff, Bid, Charades, Herd, Categories, Heist | Mostly text, cards and bars | Not yet. Ideas are under "Smaller gains" in docs/PLAN.md (M1), not approved |

The games in the last row were built before this checklist. They are not
required to meet part 3 until the owner asks for that work.
