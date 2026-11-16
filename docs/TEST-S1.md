# S1 phone checklist — networking

Only the owner can do this: it needs two real Android phones (13 or newer).

## Results so far
**2026-11-15, owner, two phones, build 0.1.0-networking (commit 7c6aa07):**
"I tested all but (C3, C4, D2) and it works great. Surprisingly fast."
- Passed as reported: A1–A5, B1–B2, C1, C2, C5, C6, C7, D1, D3, D4.
- B1 note: Wi-Fi did not turn on by itself (unlike the emulator).
- D1 note: with Bluetooth off, hosting or joining turned Bluetooth on rather
  than showing an error. Not yet known whether it stays on after leaving.
- **Not tested:** C3 (screen locked 60 s), C4 (walk out of range and back),
  D2 (denying the permission).
- Later builds keep rejoin keys private (D-027) and add a join code (D-028,
  D-029), so **C1–C2 and C5 need one more run and section E is new**.
  Both phones must be reinstalled: old and new builds refuse each other.
- Build 0.2.0-games adds a game picker and a Start button to the lobby; the
  steps below are otherwise unchanged. Game checks are in docs/TEST-S2.md.

## Install on each phone
1. On the phone: Settings > About phone > tap "Build number" seven times, then
   Settings > System > Developer options > turn on "USB debugging".
2. Plug the phone into the PC with a USB cable and tap "Allow" on the phone.
3. In PowerShell, in the CLEAN Play folder:
   ```powershell
   $env:JAVA_HOME = 'C:\Program Files\Android\Android Studio\jbr'
   .\gradlew.bat :app:installDebug
   ```
4. Unplug, plug in the second phone, and run the same command again.

Installing adds a new app called "CLEAN Play". It does not touch other apps or data.

## A. Basic connection (both phones on the table, Bluetooth on)
| # | Do this | Expect |
|---|---|---|
| A1 | Phone 1: open the app, type a name, tap **Host a game**. | One system prompt about nearby devices. After Allow: "Your game", your name with "(host, you)". No red error text. |
| A2 | Phone 2: type a different name, tap **Join a game**, Allow. | Within about 10 seconds a button "Join [name]'s game" appears. |
| A3 | Phone 2: tap that button, type the 4-digit join code shown on phone 1, tap Join. | Both phones show the same two players. No location prompt at any point. |
| A4 | Each phone: flip **I'm ready** on and off. | The other phone shows Ready / Not ready within a second or two. |
| A5 | Each phone: tap **Send a test message to everyone** (small link at the bottom of the lobby). | The message appears on both phones. |

## B. No internet, no router
| # | Do this | Expect |
|---|---|---|
| B1 | Close the game. On both phones turn on airplane mode, then turn Bluetooth back on (leave Wi-Fi however the phone sets it). Repeat A1–A5. | Everything still works. Note whether the phone switches Wi-Fi on by itself (the emulator did). |
| B2 | Same, away from home Wi-Fi if you can (or with the router unplugged). | Still works. |

## C. Dropping and rejoining
| # | Do this | Expect |
|---|---|---|
| C1 | In a lobby, on phone 2 press Back > **Leave**. | Phone 1 shows phone 2 as "Disconnected — waiting for them to rejoin". |
| C2 | Phone 2: Join a game > tap the host > Join (the code is already filled in). | Phone 2 is back in the same row (not a second row), connected. |
| C3 | In a lobby, lock phone 2's screen for 60 seconds, then unlock. | Note what happens: still connected, or "connection was lost"? If lost, **Find the game again** should get it back in. |
| C4 | In a lobby, walk phone 2 to another room until it drops, then come back and rejoin. | Phone 1 shows Disconnected, then connected again after rejoining. |
| C5 | Phone 1 (host): tap **Remove** next to phone 2. | Phone 2 says the host removed it; phone 1's list shows one player and a different join code. |
| C6 | Rejoin, then phone 1: **Close game** > Close game. | Phone 2 says the connection was lost. Phone 1 is back at the start screen. |
| C7 | Swap roles: phone 2 hosts, phone 1 joins. Repeat A3–A5. | Same results. |

## D. Other
| # | Do this | Expect |
|---|---|---|
| D1 | Turn Bluetooth off on one phone and tap Host or Join. | A readable error, not a crash. Write down the exact text. |
| D2 | Tap "Don't allow" on the permission prompt (uninstall and reinstall the app first if you already allowed it). | A card explaining why the permission is needed, with "Open app settings". |
| D3 | Close and reopen the app. | Your name is still there. |
| D4 | Rotate a phone while in the lobby. | Still in the lobby, still connected. |

## E. Join code (new)
| # | Do this | Expect |
|---|---|---|
| E1 | Phone 1 hosts. Phone 2: Join a game > tap the host > type a wrong code. | "That code didn't match." Phone 1's player list does not change. |
| E2 | Phone 2: Look for games > tap the host > type the right code. | Joined. |
| E3 | Phone 1: tap **New code**. | The code changes; phone 2 stays in the lobby. |
| E4 | Phone 1: **Remove** phone 2. Phone 2: try to join with the old code (it is pre-filled). | Refused. Typing the new code from phone 1's screen lets it back in. |
| E5 | After leaving any game, check whether Bluetooth is still on if the app turned it on. | Write down what you see. |

## Not covered by this checklist
- Three or more players (needs more phones — a borrowed-phones test night).
- How far apart phones can be, battery use, and long sessions.
