# Continue here

**State on 2026-11-15:** baseline approved (D-022). Slices S0 and S1 are built
and committed locally (branch main, no remote). S1 passed most of the owner's
two-phone checklist on an earlier build; the current build adds a join code and
needs a short re-test. **S2 onward is not authorized.** Decisions: D-001…D-030.

## What the app does now (version 0.1.0-networking, wire protocol 3)
- Start screen: name field (remembered), Host a game, Join a game, privacy note (R-013).
- Host: one nearby-devices prompt, then a lobby advertised over Google Nearby
  Connections. Shows a 4-digit join code with a "New code" button.
- Join: lists nearby games; tap one and type the host's code.
- Lobby on every phone: same player list, ready switch, test message to
  everyone, leave/close with confirmation. Host can remove a player, which
  changes the code.
- A dropped player keeps their seat and gets it back on rejoining while their
  app stays open. Up to 8 players.
- Screens are deliberately plain. There is no game yet.

## Code map
- `app/src/main/java/dev/clean/play/session/` — lobby rules and wire format (no Android code).
- `.../net/Transport.kt` — the boundary; `.../net/NearbyTransport.kt` — the only Nearby code.
- `.../PlayViewModel.kt`, `.../ui/App.kt` — screen state and screens.
- `app/src/test/` — `FakeNetwork` (in-memory phones), `LobbyTest`, `CodecTest`.

## Verified
- 2026-11-15, current build: `.\gradlew.bat :app:testDebugUnitTest :app:assembleDebug :app:lintDebug`
  passed — 25 unit tests, 0 failures; lint no issues.
- Emulator (Android 17), current build: app starts, hosting starts, join code
  shows and "New code" changes it. Earlier build: permission prompt, ready
  switch, test message, close dialog, Join search screen.
- Owner's two phones, build before the join code: connection, sync, airplane
  mode, leave/rejoin, remove, close, role swap, saved name, rotation all passed
  ("works great. Surprisingly fast."). Details in docs/TEST-S1.md.
- Built app has no INTERNET and no location permission.

## Not verified
- On real phones with the current build: section E (join code), C1–C5 (leave,
  rejoin, lock screen, out of range, remove), D2 (permission denied).
- The join-code dialog has never been seen running (needs two devices).
- Three or more real phones; range; whether Bluetooth stays on after the app
  turns it on.

## Needs the owner
1. Reinstall on both phones; run C1–C5, D2 and section E of docs/TEST-S1.md.
2. Decide D-030: Crazy Eights as the first game, before Defuse (PLAN "Next
   slices"; rules in PRODUCT "Crazy Eights").
3. If yes: the two Crazy Eights choices (draw rule, player count), and
   authorize slice S2.

## Notes for whoever works next
- Nearby library is pinned to 19.3.0 on purpose (D-024).
- Security state: rejoin keys private (D-027), join code (D-028, D-029).
  Remaining gap: a nearby attacker could impersonate a host and learn the code;
  add Nearby's matching-digits check before a game with secrets ships.
- The emulator on this PC is shared with other CLEAN projects' test runs and
  can be very slow to start an app (30–60 s) when they are running. Check which
  app is in front before sending taps.
- R-011's on-screen simulated-players mode is not built (tests use the fake).

## Next action
Wait for the owner's re-test results and the D-030 decision. Fix anything the
re-test finds before starting S2.
