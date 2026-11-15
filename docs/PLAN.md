# CLEAN Play — plan (draft, nothing authorized)

Everything here is a recommendation until the owner approves the baseline in
docs/PRODUCT.md and authorizes a named slice.

## Technical approach (proposed)
- **Stack:** Android only (D-010). Proposed: Kotlin + Jetpack Compose, the same
  as the other CLEAN apps (D-011).
- **Layers:**
  1. *Game core* — pure rules per game: state, player intents, a function that
     applies an intent, and a function that produces each player's private view.
     Seeded randomness. No UI or network code.
  2. *Session framework* — players, lobby/ready, phases, timers, scoring,
     results, replay. Shared by all games.
  3. *Transport* — an interface for "send intent to host" / "send view to
     player". First implementation: in-memory, for the simulated debug mode.
     Real local networking is a later implementation of the same interface.
  4. *UI* — design system, shell screens, and per-game screens that only render
     the view they are given.
- **Authority:** host holds the state; clients never receive other players' secrets.

## Risks and unknowns
| Risk | Why it matters | How to settle |
|---|---|---|
| Local transport (Q-2) | Biggest technical unknown: every game depends on it. Google's docs state no device limit, so 8 phones is unproven; emulator support is not documented. | Build it first (S1, D-018) and test on real phones. If 8 is unreliable, fall back to a lower maximum or add same-Wi-Fi option B. |
| Test devices | Owner has 2 Android phones (Q-9). That verifies 2-player only; 3–8 players and the group-scaling features (R-012) cannot be confirmed on real hardware. | Verify 2 phones in S1. Try emulators as extra players (undocumented; may not work). Plan a borrowed-phones test night before claiming more than 2 players works; report larger counts as unverified until then. |
| Host leaves / phone sleeps (Q-5) | Can end a game for everyone. | Agree a policy before the networking slice. |
| Defuse fun with 2 vs 8 players | With everyone operating (D-016), 8 players means 8 panels and several conversations at once; timer and rule complexity must scale. | Simulated playtest in the Defuse slice; tune time per player count. |
| Google Play review (D-013) | Bluetooth/nearby/location permissions need a stated reason and a data-safety declaration; Play policies change. | Check current Play policy when proposing S1 permissions; see CLEAN Stretch docs/PLAY_RELEASE.md for the owner's existing checklist. |
| Over-building the framework | Only one game exists to shape it. | Extract shared pieces only as Defuse needs them; validate with game two. |

## Transport options (Android only; this comparison table is from general
knowledge — option A's facts are verified in the section below it)
| Option | Needs a router? | Library | Permissions (roughly) | Notes |
|---|---|---|---|---|
| **A. Nearby Connections** (recommended) | No — works anywhere | Google Play services `play-services-nearby` | Bluetooth scan/advertise/connect, nearby Wi-Fi devices; location on older Android versions | Built for exactly this: offline discovery and connection, picks Bluetooth/Wi-Fi itself. Star layout (host in the middle) fits D-008. Google SDK, but no account or internet. Reliability at 8 phones must be tested. |
| **B. Same Wi-Fi + sockets** | Yes — everyone on one Wi-Fi or the host's hotspot | None (platform APIs) | Internet permission (required even for local sockets) | Simplest and most transparent; QR code carries the address. Fails where there is no Wi-Fi and on guest networks that block device-to-device traffic. |
| C. Wi-Fi Direct | No | None | Nearby Wi-Fi devices / location | Platform API but historically unreliable across phone makers. Not recommended. |
| D. Raw Bluetooth LE | No | None | Bluetooth | Slow, about 7 connections, a lot of custom code. Not recommended. |

Chosen by the owner 2026-11-15: A (D-012), behind the transport interface so B
could be added later if needed. Networking is built first (D-018).

### Nearby Connections — checked against Google's docs on 2026-11-15
Source: developers.google.com/nearby/connections (overview, get-started,
strategies, discover-devices, manage-connections, exchange-data).
- Works "in a fully-offline peer-to-peer manner"; no internet permission listed.
  Connections are encrypted. Optional short matching code on both phones to
  confirm the right devices are pairing.
- Star strategy = one hub, N spokes — fits host-authoritative play (D-008).
  **The docs give no maximum device count** for any strategy; 8 phones is unproven.
- Messages: byte arrays up to about 32k, delivered in order — plenty for game state.
- Docs advise stopping discovery once everyone has joined, because searching
  can break existing connections. The lobby should do this when the game starts.
- Usage analytics are collected by Google Play services' Nearby SDK (user can
  opt out in Settings > Google > Usage & diagnostics). This is Google's, not
  ours, but it is relevant to the "no tracking" principle — owner to weigh.
- Not stated in those pages: Gradle coordinates/version, minimum Android
  version, emulator support, whether a Google account is needed, reconnect
  behaviour. Assume real phones with Google Play services are required until
  the spike shows otherwise.

## Dependency / permission proposals (none approved yet)
For the networking slice (S1):
- Library: Google Play services Nearby (exact coordinates/version to confirm
  from the Play services setup page when the project is created).
- Manifest permissions as listed by Google's get-started page:
  - Android 13+ (asked at runtime): `BLUETOOTH_ADVERTISE`, `BLUETOOTH_CONNECT`,
    `BLUETOOTH_SCAN` and `NEARBY_WIFI_DEVICES` (both flagged neverForLocation).
    **No location permission on Android 13 and newer.**
  - Android 17+ when targeting SDK 37: `ACCESS_LOCAL_NETWORK` (runtime).
  - Older Android only: `BLUETOOTH`, `BLUETOOTH_ADMIN` (≤11);
    `ACCESS_WIFI_STATE`, `CHANGE_WIFI_STATE`, `ACCESS_COARSE_LOCATION`,
    `ACCESS_FINE_LOCATION` (≤12). Setting the minimum supported Android version
    to 13 would avoid ever asking for location — recommended, owner to decide.
  - Not needed: `INTERNET`, storage (we send no files).
- **What S1 actually ships (2026-11-15):** library `play-services-nearby:19.3.0`
  (D-024). Manifest: the four Android 13+ permissions above plus
  `ACCESS_LOCAL_NETWORK`, and — contrary to Google's page — `ACCESS_WIFI_STATE`
  and `CHANGE_WIFI_STATE`, which Nearby demanded on the Android 17 emulator
  (D-025, awaiting owner confirmation). The library adds `ACCESS_NETWORK_STATE`
  itself (D-026). No `INTERNET`, no location.
- Camera (QR join): not needed for S1; nearby discovery lists hosts by name.
  Decide later whether QR adds anything.
- Standard Android build tooling (Gradle, Kotlin, Jetpack Compose) for S0.

## Milestone slices (proposed)
| Slice | Content | Requirements | Verification |
|---|---|---|---|
| S0 | Project setup: empty app that builds and runs; local Git. | — | Build + lint. |
| S1 | **Networking first (D-018).** Plain-looking host/join screens and a lobby over Nearby Connections on real phones: host a game, others find it and join, names and ready status stay in sync, a test message reaches every phone, drop and rejoin behave. Transport interface plus an in-memory fake for automated tests. | R-002, R-003, R-010 (R-011's on-screen simulated mode is not built; the fake exists for tests only) | Unit tests on the session/lobby logic through the fake; manual multi-phone checklist (2 phones, then as many as available up to 8; no Wi-Fi/airplane-mode-with-Bluetooth case; drop/rejoin). Needs library + permissions approved. |
| S2 | Design system and finished-looking shell: game library, create/join, lobby, settings — on top of the working S1 connection. | R-001–R-003, R-006 | UI navigation checks; manual look. |
| S3 | Session framework + Defuse core: mission generator, three panel types, per-player views (own panel + another's rules), group-scaling features (D-017), timer, win/lose. | R-004, R-005, R-007–R-009, R-012 | Rule/generator unit tests (seeded: every mission solvable at every player count 2–8, no player can solve alone, no secret leaks into the wrong view). |
| S4 | Defuse screens end to end on real phones: play, results, replay. | R-004–R-008 | Navigation checks; human playtest at 2 players and at the largest group available. |
| S5 | Second game (simple card game) on the same framework. | R-009 | Rule tests; confirms little shell code changed. |

Heist and the rest of the backlog are not planned.
