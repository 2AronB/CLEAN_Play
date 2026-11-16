# Continue here

**State on 2026-11-15:** baseline approved (D-022). Slices S0 and S1 are
authorized (D-023) and built. **S1 mostly passed on the owner's two phones**
(results in docs/TEST-S1.md); three checks are untested and two need a re-run
after security changes. S2 onward is not authorized. Decisions: D-001…D-029.

## What the app does now (version 0.1.0-networking)
- Start screen: name field (remembered), Host a game, Join a game, privacy note (R-013).
- Host: asks for the nearby-devices permission, then advertises a lobby over
  Google Nearby Connections (star layout, no internet).
- Join: lists nearby games; tap one and type the host's 4-digit join code.
- Host sees the join code with a "New code" button. Removing a player changes
  the code and discards their rejoin key (D-028, D-029).
- Lobby on every phone: same player list, ready switch, "send test message to
  everyone", host can remove a player, leave/close with a confirmation.
- A dropped player keeps their seat and gets it back on rejoining (while their
  app stays open). Up to 8 players; a 9th is told the game is full.
- Screens are deliberately plain; the finished look is slice S2.

## Code map
- `app/src/main/java/dev/clean/play/session/` — lobby rules and wire format (no Android code).
- `.../net/Transport.kt` — the boundary; `.../net/NearbyTransport.kt` — the only Nearby code.
- `.../PlayViewModel.kt`, `.../ui/App.kt` — screen state and screens.
- `app/src/test/` — `FakeNetwork` (in-memory phones), `LobbyTest`, `CodecTest`.

## Checks actually run on 2026-11-15
- `.\gradlew.bat :app:testDebugUnitTest :app:assembleDebug :app:lintDebug` — passed.
  25 unit tests, 0 failures (join/ready sync, 8 players + 9th refused, test
  message to all 8, duplicate names, drop and rejoin, removal, host closing,
  version mismatch, garbage input, no traffic to unseated phones, rejoin keys
  never sent to other phones, public id cannot take a seat, wrong/missing join
  code refused, code changes after five wrong guesses, removed player needs
  the new code, host reset, codec). Lint: no issues. Re-run after D-029.
- Emulator after D-029: host lobby shows the join code; "New code" changes it.
  The join-code dialog on a joining phone has not been seen running (it needs
  a second device).
- Emulator (Android 17, one device): app launches; name is saved; permission
  prompt appears; hosting starts with no error; ready switch, test message,
  close-game dialog and the Join search screen work. One emulator cannot test
  two devices connecting.
- Merged manifest checked: no INTERNET, no location permission.

- Owner, two real phones, 2026-11-15 (build before D-027): connection, sync,
  airplane mode, leave/rejoin, remove, close, role swap, name saved and
  rotation all passed. See docs/TEST-S1.md for the exact list and notes.

## Not verified
- On real phones: C3 (screen locked), C4 (out of range and back), D2
  (permission denied); C1–C2, C5 and all of section E on the current build.
- Three or more real devices; range.
- Whether Bluetooth stays on after the app turned it on.
- Whether `ACCESS_LOCAL_NETWORK` produces a second prompt on Android 17 phones
  (no separate prompt appeared on the emulator).

## Needs the owner
1. Reinstall on both phones and run C1–C5, D2 and section E from `docs/TEST-S1.md`.

D-025 (two extra no-prompt Wi-Fi permissions) was approved by the owner on 2026-11-15.

## Known limitations / notes
- Nearby library pinned to 19.3.0 (D-024).
- Security (owner asked 2026-11-15): the app exchanges only small text lobby
  messages, parsed defensively; it has no access to files, contacts, internet
  or location. Rejoin keys are private (D-027) and a join code keeps
  uninvited phones out (D-028). Remaining gap: the radio link is accepted
  without Nearby's matching-digits check, so a determined nearby attacker
  could impersonate a host and learn the code. Revisit before a game with
  secret information ships.
- The host keeps advertising while in the lobby; stopping it when a game starts
  comes with the first game.
- R-011's on-screen simulated-players mode is not built (tests use the fake).
- Emulator note: Wi-Fi switched itself on while hosting in airplane mode.

## Next action
Get the remaining phone results. Then ask for
authorization of S2 (design system and finished shell).
