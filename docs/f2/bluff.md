# Bluff (F2) — notes from the build thread

Branch `claude/f2-bluff`, from `main` at 14d71fa. Not merged; the coordinator
integrates.

## Rules as built
- Id `bluff`, title "Bluff", 3–10 players, page-only (`webOnly = true`).
- Seven rounds, each a true fact with a blank, drawn at random (seeded) from
  `game/BluffFacts.kt`.
- **Write:** everyone types a fake answer. The host cleans it (printable ASCII,
  no `;` `,` `=` `|`, runs of spaces made single, trimmed, 40 characters at
  most). A player may rewrite theirs until all fakes are in. Others see only
  *who* has written, never what.
- Turned away, with a note on that player's phone only:
  - the real answer → "That's the real answer! Keep it to yourself and try another."
  - another player's fake → "Someone already wrote that one. Try another."
- **Pick:** every phone shows the fakes plus the truth in the same seeded
  shuffled order. Your own fake is shown but cannot be picked. A pick may be
  changed until everyone has picked; others see only who has picked.
- **Scoring:** +2 for picking the truth; +1 to a fake's author for each
  player who picked it.
- **Reveal:** the fact filled in, each answer with its author and who picked
  it, points this round, scores. Everyone taps Next (as in Vote). After round
  seven: final scoreboard, ties shown as ties.
- **A player leaving:** the game goes on while 3 or more remain. While
  writing, their fake is dropped. While picking, their fake stays on screen
  (so nobody's choice moves) but fooling people with it no longer scores.
  Any step everyone else had finished moves on.

## Choices I made (owner may want to know)
- "Same answer" ignores case, a leading "a"/"an"/"the", spaces **and
  punctuation** (so "Unicorn." and "the unicorn" both count as the truth).
  Duplicates of another fake use the same test, not only exact matches: two
  answers that look the same on screen would give the game away.
- A turned-away fake is a move the host accepts without changing the game, so
  the player's phone gets a fresh view carrying the note. No change to the
  session or protocol was needed.
- Telling someone "someone already wrote that" does reveal one other fake to
  them a little early. The prompt asked for it; it seemed the lesser evil.
- The page turns accents and curly quotes into plain letters before sending
  (iPhones type curly apostrophes; the wire only carries plain ASCII).
- Badge: "?!" on a gold rounded square. Accent colours (not in the prompt)
  are the same as the other games'.

## Content
`game/BluffFacts.kt`: 84 facts (I wrote 99 and cut the 15 least certain or
least surprising). Answers 1–3 words. Worth a second look before family night:
- "Sharks have been around longer than ___." (trees) — true by the usual
  dates (sharks ~450 million years, trees ~385 million), but it's a dating question.
- "Oxford University is older than the ___ Empire." (Aztec) — true counting
  from teaching at Oxford (1096) vs Tenochtitlan (1325).
- "Cleopatra lived closer in time to the Moon landing than to the building of
  the ___." (Great Pyramid) — true; often doubted, so be ready to show the dates.
- "Olympic gold medals are made mostly of ___." (silver) — true for modern
  Games (gold-plated silver).
- "A shrimp's heart is in its ___." (head) — the heart is in the head-and-chest
  part (cephalothorax); "head" is the usual way of saying it.
- "Velcro was invented after a walk where ___ stuck to a dog's fur." (burrs).
- "Australia is wider than the ___." (Moon) — ~4,000 km vs 3,474 km.
- The animal group names (bloat, business, prickle, kindle, dazzle, ...) are
  real but old-fashioned; nobody uses them in daily life.

## Content review (2026-11-27)
All 84 facts were re-checked, then 70 more were added (154 in all), held to the same rule. The main risk found was a fact where a *fake*
answer is also true (e.g. "Sharks have been around longer than ___": "dinosaurs"
is true too), which ruins the round. 17 facts were replaced and 2 reworded; the
commit message lists each one and why. The doubtful ones above (sharks, Oxford,
Cleopatra, shrimp, Australia) are gone; Olympic medals and Velcro were checked and kept.

## Checks actually run (2026-11-21)
- `.\gradlew.bat :app:testDebugUnitTest :app:assembleDebug :app:lintDebug`:
  BUILD SUCCESSFUL. 138 unit tests, 0 failures (13 new in `BluffTest`); lint
  0 errors, 2 warnings (the existing "newer versions available" ones).
- `BluffTest` covers: seven rounds then over; same seed same game; nobody sees
  fakes, the truth or authors before they should; host-side cleaning and the
  40-character cap; the truth refused (case, spaces, articles); duplicates
  refused; the shuffled options identical on every phone; own fake not
  pickable; picks secret until all are in; scoring; Next; a player leaving in
  each phase; views decode and fit the wire limits (10 players); the fact
  list's format.
- Page, in the app's browser pane at phone width, by loading `index.html` and
  feeding sample `s.view` strings to `render()`: write (empty, with a fake,
  with the "real answer" note), pick (own fake greyed and labelled, pick
  ticked), reveal, final scoreboard. Typing survived another player's update
  redrawing the page (text and focus kept); Enter sends; "Crème “brûlée”;
  pie,  ok" was sent as `F:Creme "brulee" pie ok`. Found and fixed: reveal
  rows put the "Fake by" line beside the answer instead of under it.

## Not verified
- Dark colours on the page (the pane renders local files light only) and the
  app's Compose badge/palette on screen.
- The emulator and real phones: left to the coordinator, as the brief says.
- Anything with real people playing.
