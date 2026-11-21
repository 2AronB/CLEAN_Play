# F2 — three easy browser games, built in parallel (brief for each thread)

Owner (2026-11-21): "three threads work on the next 3 easy games at the same
time, you'll integrate afterwards." Three threads each build one game; one
coordinator (the original session) merges them. The games were picked by the
agent: **Charades**, **Bluff** and **Bid**. Each thread builds only its own.

## Read first
AGENTS.md, docs/CONTINUE.md (top and the F1 section), `..\DESIGN-PREFERENCES.md`.
Then copy the pattern of the two page-only games already built:
- rules: `game/Impostor.kt`, `game/Vote.kt` (+ `ImpostorWords.kt`, `VotePrompts.kt`)
- tests: `ImpostorTest.kt`, `VoteTest.kt`
- page: the `// ---- Impostor ----` and `// ---- Vote ----` sections of
  `app/src/main/assets/web/index.html`
- the host plays through `ui/HostPage.kt`; nothing to change there.

## Where to work
- A new git worktree and branch from local `main` (commit 77c425c or later),
  named `claude/f2-<game id>`. Never commit to `main`, never merge, never push.
- Build, test, lint from the worktree root (see AGENTS.md). The emulator is
  optional: there is only one and the other threads may be using it. The
  coordinator does the emulator check at integration.

## The game contract (same for all three)
- `GameType` with `webOnly = true`, players range given in your prompt, seeded
  randomness only, view = only what that player may see, moves as short text.
- View and move strings: printable ASCII (`' '..'~'`), at most 2000
  characters, fields joined by `;`. Free text typed by players: clean it on the
  host side (printable ASCII, no `;` `,` `=` `|`, trimmed, length-capped).
- `remove(playerId)`: keep the game going if it still can; return false if not.
- No change to the wire protocol, `HostSession`, transports, `Protocol.kt`,
  `HostPage.kt`, the lobby, or other games. If you think you need one, stop and
  say so in your report instead.

## Files
Own (create freely): `game/<Name>.kt`, an optional content file
`game/<Name>Words.kt` / `<Name>Facts.kt`, `test/.../game/<Name>Test.kt`,
`docs/f2/<id>.md`.

Shared (small additions only, nothing else touched, so merging stays easy):
1. `game/Game.kt`: add your object to the end of `Games.all`.
2. `PlayViewModel.kt`: add your id to `WEB_GAMES` (and the import).
3. `ui/Theme.kt`: one `Mood` for your game (palette in your prompt), one line in `of()`.
4. `ui/GameScreens.kt`: one `howToPlay` entry (end it with "Played in the
   browser: guests scan the code; the host plays on this phone.") and one
   `GameBadge` entry.
5. `index.html`: your palette as `body.<id>` (light, plus dark inside the
   existing `@media (prefers-color-scheme: dark)`); your other CSS with class
   names prefixed `<id>-`; entries in `GAME_TITLES`, `PLAYABLE`, `RULES`; one
   dispatch line in `gameScreen()`; one section `// ---- <Name> (game/<Name>.kt) ----`
   placed just before the line `// A phone that was locked or switched away`.
   Use the existing helpers (`h`, `nameOf`, `gameBar`, `lostBanner`,
   `afterGameLine`, `send`, `.choices`, `.choice`, `.tally`, `.prompt`,
   `.secret`, `footer`). The host's page has no Leave button and the app
   frames it; `gameBar()` already handles that.
Do not edit docs/CONTINUE.md, DECISIONS.md, PLAN.md, AGENTS.md, TEST-*.md or
the version number: the coordinator does that once, at integration.

## Content
Any word, fact or prompt list is written by you, family-friendly, no
copyrighted text (no film quotes, lyrics, brand slogans). Facts must be ones
you are certain are true and easy to check; leave out anything doubtful. The
owner reviews every list before the family night.

## Done means
- Rules tests cover: what each phone may see (and must not), every phase, bad
  moves refused, scoring, a player leaving, the content list's format.
- `:app:testDebugUnitTest :app:assembleDebug :app:lintDebug` all pass.
- The page section renders each phase: check in a browser by loading the page
  and feeding `s.view` sample strings with `render()` (as the coordinator did for
  Vote), or on the emulator if it is free.
- Commits on your branch end with the attribution line in AGENTS/CLAUDE.
- `docs/f2/<id>.md`: rules as built, choices you made, content size, checks
  actually run with results, anything not verified, anything you'd ask the owner.
- Your final message: branch name, last commit, checks run and results, open
  questions. Plain language; the owner reads it.
