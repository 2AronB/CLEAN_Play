# Charades (F2) — as built

Branch `claude/f2-charades`. Page-only game (D-043), id `charades`, 3–12 players.

## Rules as built
- Turn order: the players shuffled once (seeded), then that same order again.
  2 turns each with 3–5 players, 1 each with 6 or more.
- Before each turn the next actor's phone shows **Start my turn**; everyone
  else sees "<name> acts next". The first turn starts the same way.
- Acting: the actor's phone shows the category, the word, a 60-second clock
  and **Skip** / **Got it**. Other phones show "<name> is acting", the clock,
  the words guessed so far this turn (with who guessed each) and the scores.
- **Skip**: next word, no points. **Got it**: the clock stops and the actor
  picks who guessed it from the other players; actor and guesser score 1
  each and the next word shows. **Back: not guessed yet** undoes a mis-tap.
- Clock at 0: the turn ends. Everyone sees "Time's up!" with that turn's
  guessed words, and the next actor gets **Start my turn**.
- After the last turn: winner (or tie) and the scoreboard.
- Moves: `S` start, `K` skip, `Y` got it, `G:<id>` who guessed, `B` back.
- View (10 fields, `;`): phase W/A/C/D; turn; turns; actor; seconds left;
  category and word (both empty on every phone except the actor's while
  acting); guessed `word=id,…`; last turn's actor; scores `id=n,…`.

## Choices I made (the owner may want to change them)
- **The clock stops while the actor picks who guessed it**, so a word guessed
  at 0:01 still counts. It could be abused to stall, but a family won't.
- The actor sees the category (Animal, Job…) so they can mime it first;
  guessers do not.
- The word skipped or unfinished at time-up is never revealed to guessers.
- A player leaving (host removes them):
  - the actor, mid-turn: the turn ends (points already scored stand), their
    remaining turns are dropped, the next actor gets Start my turn;
  - the next actor, while waiting: the turn passes to the one after;
  - a guesser: the turn goes on; their points and guessed words go with them.
  - The game goes on down to 2 players (one acts, one guesses); fewer ends it.
- The host's clock ticks every 250 ms; a new view goes out once per second
  while a turn runs (about 12 small messages a second at 12 players).
- After an actor leaves mid-turn the waiting screen still says "Time's up!".
  Minor; left as is.

## Content
`game/CharadesWords.kt`: 200 words and short phrases, 40 each in Action,
Animal, Job, Sport, Thing. Written for this app; no film, book, song or
brand names. **The owner should skim them.**

## Checks run (2026-11-21)
- Unit tests `CharadesTest` (11): turns per player; every player acts the
  right number of times then the game ends; guessers' views never contain
  the word or category (acting, after a skip, while picking); the clock
  counts down, stops while picking and ends the turn; scoring for actor and
  guesser, none for skip; bad moves refused; actor leaving mid-turn; guesser
  leaving while picking; next actor leaving while waiting; views decode in
  every phase and are printable ASCII; word list format and uniqueness.
- `:app:testDebugUnitTest :app:assembleDebug :app:lintDebug`: see the final
  report of this thread for the result.
- Page: loaded `index.html` in the built-in browser and fed sample views to
  `render()`: actor acting, actor picking who guessed, guesser acting,
  guesser while picking, waiting (first turn; after a turn, as next actor and
  as someone else), and the final scoreboard with a tie. All drew as
  expected, light theme.

## Not verified
- Dark theme of the page (the local preview always renders light).
- The emulator or any real phone; a real game with people; the clock
  between real phones; the app's library tile with the new badge.
- Whether 60 seconds and 2/1 turns feel right.

## Questions for the owner
1. Should the clock keep running while the actor picks who guessed?
2. Should guessers also see the category?
