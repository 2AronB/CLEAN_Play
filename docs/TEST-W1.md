# W1 checklist — players without the app (browser)

Needs **one Android phone** (13 or newer) with the test build (0.6.1-web) and
**one iPhone** (any phone with a browser works; an iPhone is the point). About
20 minutes. Rows marked *(seen)* the
agent saw on the emulator, with this computer's browser standing in for the
iPhone; the rest it could not try.

Install the test build on the Android phone: docs/TEST-S1.md, "Install on each
phone". Nothing is installed on the iPhone.

**Before you start: pause any VPN on the host phone** (Tailscale, a privacy
VPN…), or exclude CLEAN Play in the VPN app's settings. While a VPN covers the
app, Android blocks other phones from reaching it, on every network; only the
host phone itself can open the page. The lobby card now says "A VPN is on"
when this applies. (Found on the owner's first try, 2026-11-20.)

**Install this build even if you had W1 before.** Older W1 builds lost browser
players about 15 seconds after CLEAN Play left the screen. This one keeps
hosting in the background and shows a "Hosting a CLEAN Play game"
notification (D-042; seen on the emulator). For rows A1–A9 still keep CLEAN
Play on screen, so a failure points at the network; A10 tries the background.

**Owner result (reported 2026-11-27):** an earlier W1 build, when the browser
had Liar's Dice only, was played by two Android phones and two newer iPhones
in their browsers. It worked great. Earlier, 2026-11-20: a Galaxy S24 in Chrome
(after allowing Nearby devices) and an iPhone 6s on iOS 15.8 also worked.

## A. Same Wi-Fi (both phones on your home Wi-Fi)
| # | Do this | Expect |
|---|---|---|
| A1 | Android: **Host a game**. In the lobby, **Players without the app** > **Show code**. | *(seen)* A QR code and an address like `192.168.1.23:8080`. If it says the phone isn't on Wi-Fi, check Wi-Fi is on. |
| A2a | (Android without the app, if you have one) Scan the code in Chrome. | If Chrome says "This site can't be reached" (ERR_TOO_MANY_RETRIES): Settings > Apps > Chrome > Permissions > **Nearby devices** > Allow, scan again; the host's card says so too. *(Owner, Galaxy S24 / Android 17, 2026-11-20: this fixed it.)* |
| A2 | iPhone: open the Camera, point it at the code, tap the yellow link. | Safari opens **CLEAN Play** with the join code already filled in. Does Safari ask anything (for example about the local network)? Write down what. |
| A3 | iPhone: type a name, **Join the game**. | *(seen)* Lobby: "Kay's game", both players, tonight's game. The Android lobby lists the new player. |
| A4 | Android: pick **Crazy Eights**. | *(seen)* Android bottom line: "… plays in a browser, which can't show Crazy Eights yet." Start stays off. iPhone says it can't show it. |
| A5 | Android: pick **Liar's Dice**. iPhone: **I'm ready**. Android: **Start game**. | *(seen)* Both screens show Liar's Dice; the iPhone shows its own five dice and nobody else's. |
| A6 | Play a few rounds from both phones, including **Call liar** from the iPhone. | *(seen, one round)* Bids appear on both screens at once; the reveal shows everyone's dice; a die is lost. |
| A7 | iPhone: lock the screen for 30 seconds, then unlock. | Android shows the game paused while the iPhone is away; after unlocking, the iPhone reconnects by itself (a "Reconnecting…" line may flash) and the game carries on. |
| A8 | iPhone: close Safari completely (swipe it away), scan the code again. | *(seen: a page reload)* Straight back into the same seat with the same dice. |
| A9 | Play to the end. Android: **Play again**. | iPhone shows the winner, then the new game. |
| A11 | Android: **Close game**, then **Host a game** again. | *(seen)* Same join code and address; the browser player is back in the new lobby by itself within a few seconds. |
| A12 | Android: pick **Crazy Eights**, start with the iPhone in. | *(seen)* The iPhone shows its own hand; playable cards stand up; an eight asks for a suit. Drawing from the iPhone: not yet seen. |
| A13 | With at least two guests in browsers, pick **Impostor**, start. Play a round out loud. | *(seen)* Your own phone shows the game inside the app; each phone covers its word until tapped; one phone says "the impostor"; voting opens when all tap Ready; results show the word and votes. |
| A14 | With at least two guests in browsers, pick **Vote**, start. Play all ten prompts. | *(seen, one prompt)* Answers stay hidden until all are in; the reveal shows who picked whom; scores add up; the winner shows at the end. |
| A15 | With at least three guests in browsers, pick **Telephone**, start. Play it through. | *(seen, up to the reveal)* Write, draw with a finger, describe; nobody sees more than the step before theirs; each starter reveals their chain step by step. |
| A16 | With at least two guests, pick **Charades**, start. Act a few words. | Only the actor's phone shows the word; others see the clock and what has been guessed; **Got it** asks who guessed, both score; time's up passes the turn. | *(seen on the emulator, one turn/round)*
| A17 | With at least two guests, pick **Bluff**, start. Play a round. | Nobody sees the fakes until all are in; typing the real answer is turned away; the pick list is the same on every phone, your own fake greyed; the reveal shows who fooled whom. | *(seen on the emulator, one turn/round)*
| A18 | With at least one guest, pick **Bid**, start. Play a few rounds. | Each phone shows its own 1–13 cards; bids stay hidden until all are in; the highest bid nobody matched wins the prize; a round where every bid matched carries the prize over. | *(seen on the emulator, one turn/round)*
| A19 | With at least two guests, pick **Herd**, start. Play a few questions. | Answers stay hidden until all are in; matching answers (also "cat"/"Cats") are grouped; tap one answer then another to put them together, **Split** undoes it; the biggest group scores after everyone taps Next. | *(seen in browser tabs on the computer)*
| A20 | With at least one guest, pick **Categories** (try 90 s), start. Play a round. | Each phone has its own six boxes; typing is not lost while the clock runs; when time runs out what you typed still counts; the same answer twice, or a wrong letter, is crossed out; **✗** votes an answer down. | *(seen in browser tabs on the computer)*
| A10 | Android: lock the screen for a minute, then open another app for a minute, while the iPhone keeps playing or waits. | The iPhone stays connected throughout. Is there a "Hosting a CLEAN Play game" notification, or only an entry in Android's active-apps list? |

## B. No shared Wi-Fi (the Android phone makes a network)
Forget your home Wi-Fi for this part, or try it somewhere without Wi-Fi.
| # | Do this | Expect |
|---|---|---|
| B1 | Android lobby: **Show code** > **No shared Wi-Fi? Make one from this phone**. | *(seen)* Step 1: a Wi-Fi code with a network name and password. Step 2: the game code. The phone's own Wi-Fi may switch off; that is normal. |
| B2 | iPhone camera on the step 1 code, tap **Join network**. | iPhone joins. It may warn "No Internet Connection"; it should stay connected. |
| B3 | iPhone camera on the step 2 code. | Same as A2–A6. |
| B4 | Leave the iPhone on this network for a few minutes while playing. | Does the iPhone stay on it, or drop back to mobile data? |
| B4a | Android: **Close game**, then **Host a game** again, **Show code**. | *(seen)* Same network name and password; the iPhone stays on it and comes back into the lobby by itself. |
| B4b | (If you have a second Android with the app) join the new game through **Join a game** while this network is on. | Joins as usual (over Bluetooth this time). |
| B5 | Android: **Turn off this phone's network**. | Codes go back to the same-Wi-Fi view. |

## C. Mixed table (optional, needs a second Android phone with the app)
| # | Do this | Expect |
|---|---|---|
| C1 | Second Android phone joins through **Join a game** as usual; the iPhone through the code. | All three in one lobby; Liar's Dice plays with all three. |

## D. CLEAN Defuse in the browser (D1, D-045; build 0.9.0-defuse or later)
Defuse is now played on the page like the other games: the host plays it inside
the app, everyone else scans the code. Needs the host phone plus **at least two**
other phones in their browsers (three players give lamps and the serial code).
**Every phone that still has the app needs this build** (wire protocol 7).
Before starting, set each iPhone's Auto-Lock to 5 minutes or more
(Settings > Display & Brightness > Auto-Lock).
| # | Do this | Expect |
|---|---|---|
| D1 | Host picks **CLEAN Defuse**, guests join by the code and tap I'm ready, host starts. | *(seen)* Every phone shows the clock, mistakes, its lamp and serial part, its own panel and the rules it holds for someone else's panel. The host's phone shows the same page. |
| D2 | Watch the clocks on all phones side by side for a minute. | *(seen, one computer only)* They agree to within about a second. |
| D3 | Read rules aloud and play: cut wires, flip switches and **Lock the switches in**, press symbols. | *(seen)* Symbols in the rules show as shapes (★, ♪…), not blanks. A wrong move adds a ✕ on every phone and says who made it. |
| D4 | Tap **Colour labels** on one phone. | *(seen)* Colour names appear next to that phone's wires or lights only. |
| D5 | Solve every panel. | The final step appears: each phone knows one link of the key order and has **Turn my key**. *(seen with a sample view only)* |
| D6 | Turn the keys in the right order. | "Device defused!" on every phone; the host gets **Play again**. *(win seen in the automated test and a sample view; not played by hand)* |
| D7 | Lock one iPhone in the middle of a mission, wait 20 s, unlock. | Everyone sees "Paused… The clock has stopped." The iPhone comes back to the same panel and the clock carries on. *(seen by closing a browser tab's connection)* |
| D8 | With 5 or more players: wait about a third of the way through. | One phone's lamp starts FLASHING with a warning to tell the table. *(seen with a sample view only)* |
| D9 | Say how it felt: too fast, too slow, rules clear? | — |

## E. Heist in the browser (H1, D-046; build 0.10.1-heist or later)
Needs the host phone plus **at least two** other phones (3–10 players). Set
iPhones' Auto-Lock to 5 minutes or more first.
| # | Do this | Expect |
|---|---|---|
| E1 | Host picks **Heist** (Normal), guests join and tap I'm ready, host starts. | Every phone shows "The job" and a covered role card. Tapping it shows the job; on one phone (most games) "the undercover cop" with its evidence target. |
| E2 | Everyone taps **Ready: start the clock**. | Stage 1 "Get in": a clock, a heat bar, your task with a light and number and six settings, and the rule you hold for someone else. |
| E3 | Talk it through and set every task; on purpose, set one wrong. | The wrong one adds heat on every phone, naming whose task it was and who read the rule. |
| E4 | In the debrief, one person taps **Call a vote**. | Heat +1. Everyone votes; "I trust my team" is first. More than half on one person arrests them; their phone says they're out. Nobody is told if they were the cop. |
| E5 | Play on to the getaway and do the final vote. | Results: who the cop was (or none), their evidence, every arrest, every mistake with the right answer. The host gets **Play again**. |
| E6 | Lock one phone mid-stage, wait 20 s, unlock. | Everyone sees "Paused" and the clock stops; it carries on when the phone is back. |
| E7 | Say how it felt: too much heat, too little time, rules clear, was the cop fun to play? | — |

## F. Coming back after a game ended (D-052; build 0.14.2-polish or later)
| # | Do this | Expect |
|---|---|---|
| F1 | Start any game. Lock one guest phone; when everyone sees "Paused", end the game from the host's menu. Unlock the guest phone. | It comes back to the lobby, not the old game. |

Tell the agent: which rows worked, anything Safari or the iPhone asked or
warned about, and how the browser page looked and felt next to the app.
