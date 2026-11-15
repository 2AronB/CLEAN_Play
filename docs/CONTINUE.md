# Continue here

**State on 2026-11-15:** baseline approved (D-022). Slices S0 and S1 are
authorized (D-023) and built. **S1 is not accepted yet: nothing has been tested
on real phones.** S2 onward is not authorized. Decisions: D-001…D-026.

## What the app does now (version 0.1.0-networking)
- Start screen: name field (remembered), Host a game, Join a game, privacy note (R-013).
- Host: asks for the nearby-devices permission, then advertises a lobby over
  Google Nearby Connections (star layout, no internet).
- Join: lists nearby games; tap one to join.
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
  18 unit tests, 0 failures (join/ready sync, 8 players + 9th refused, test
  message to all 8, duplicate names, drop and rejoin, removal, host closing,
  version mismatch, garbage input, no traffic to unseated phones, codec).
  Lint: no issues.
- Emulator (Android 17, one device): app launches; name is saved; permission
  prompt appears; hosting starts with no error; ready switch, test message,
  close-game dialog and the Join search screen work. One emulator cannot test
  two devices connecting.
- Merged manifest checked: no INTERNET, no location permission.

## Not verified
- Two real phones finding each other, joining, syncing, dropping, rejoining —
  everything in `docs/TEST-S1.md`. This is the whole point of S1 and is pending.
- Three or more real devices; range; behaviour when a phone sleeps.
- Whether `ACCESS_LOCAL_NETWORK` produces a second prompt on Android 17 phones
  (no separate prompt appeared on the emulator).

## Needs the owner
1. Run `docs/TEST-S1.md` on the two phones and report results.
2. Confirm or reject D-025: two extra no-prompt Wi-Fi permissions that Nearby
   turned out to require (not in the list approved under D-023).

## Known limitations / notes
- Nearby library pinned to 19.3.0 (D-024).
- Anyone nearby with the app can join a lobby (connections are auto-accepted);
  the host can remove them. A matching-code check is a possible later addition.
- The host keeps advertising while in the lobby; stopping it when a game starts
  comes with the first game.
- R-011's on-screen simulated-players mode is not built (tests use the fake).
- Emulator note: Wi-Fi switched itself on while hosting in airplane mode.

## Next action
Wait for the owner's phone results. Fix whatever fails. Then ask for
authorization of S2 (design system and finished shell).
