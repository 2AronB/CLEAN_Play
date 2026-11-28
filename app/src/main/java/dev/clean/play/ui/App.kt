package dev.clean.play.ui

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import dev.clean.play.PlayViewModel
import dev.clean.play.Ui
import dev.clean.play.game.GameType
import dev.clean.play.game.Games
import dev.clean.play.game.LiarsDice
import dev.clean.play.session.MAX_PLAYERS
import dev.clean.play.session.Player

// The shell (D-040): start screen, lobby and the frame around every game. Since D-047 this
// phone only hosts; everyone else plays in a browser, and so does the host, on the page
// shown inside the frame. Every screen is a body that scrolls plus a bottom bar that
// does not, so the main button is always on screen, even with the keyboard up or large
// text. Colours: Theme.kt. Game screens: GameScreens.kt.

/**
 * Asked for only when the player taps Host. Nearby Wi-Fi devices lets this phone make its own
 * network for the others; on Android 17 the local-network one lets them reach this phone.
 * Neither is a location permission.
 */
private fun hostPermissions(): Array<String> = buildList {
    add(Manifest.permission.NEARBY_WIFI_DEVICES)
    if (Build.VERSION.SDK_INT >= 37) add("android.permission.ACCESS_LOCAL_NETWORK")
}.toTypedArray()

@Composable
fun App(vm: PlayViewModel) {
    val ui = vm.ui
    // A game brings its own colours; everything around the games shares one palette.
    PlayTheme(if (ui is Ui.Playing) Mood.of(ui.gameId) else Mood.Shell) {
        Surface(Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
            var confirmLeave by remember { mutableStateOf(false) }
            BackHandler(enabled = ui != Ui.Home) { confirmLeave = true }
            Column(Modifier.safeDrawingPadding().padding(horizontal = 16.dp)) {
                // A new screen starts at its top, not where the last one was left.
                key(ui::class) {
                    when (ui) {
                        Ui.Home -> Home(vm)
                        is Ui.Lobby -> Lobby(ui, vm, onLeave = { confirmLeave = true })
                        is Ui.Playing -> Playing(ui, vm, onLeave = { confirmLeave = true })
                    }
                }
            }
            if (confirmLeave && ui != Ui.Home) {
                AlertDialog(
                    onDismissRequest = { confirmLeave = false },
                    title = { Text("Close this game?") },
                    text = { Text("Everyone will be disconnected.") },
                    confirmButton = { TextButton(onClick = { confirmLeave = false; vm.leave() }) { Text("Close game") } },
                    dismissButton = { TextButton(onClick = { confirmLeave = false }) { Text("Stay") } },
                )
            }
        }
    }
}

/** A screen: [content] scrolls, [bottom] stays put under it. */
@Composable
private fun Page(bottom: (@Composable ColumnScope.() -> Unit)? = null, content: @Composable ColumnScope.() -> Unit) {
    Column(Modifier.fillMaxSize()) {
        Column(
            Modifier.weight(1f).fillMaxWidth().verticalScroll(rememberScrollState()).padding(vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
            content = content,
        )
        if (bottom != null) {
            Column(Modifier.fillMaxWidth().padding(top = 4.dp, bottom = 10.dp), verticalArrangement = Arrangement.spacedBy(8.dp), content = bottom)
        }
    }
}

@Composable
private fun Tile(modifier: Modifier = Modifier, content: @Composable ColumnScope.() -> Unit) {
    Surface(modifier.fillMaxWidth(), shape = RoundedCornerShape(20.dp), color = MaterialTheme.colorScheme.surfaceVariant, contentColor = MaterialTheme.colorScheme.onSurface) {
        Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp), content = content)
    }
}

@Composable
private fun Soft(text: String, modifier: Modifier = Modifier) {
    Text(text, modifier, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
}

@Composable
private fun Heading(text: String) {
    Text(text, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
}

/**
 * One game in the library, in that game's own colours. [selected] is null where there is
 * nothing to choose; otherwise the chosen game has an outline and a tick.
 */
@Composable
private fun GameTile(game: GameType, selected: Boolean? = null, onClick: (() -> Unit)? = null) {
    val colors = Mood.of(game.id).colors()
    val body: @Composable () -> Unit = {
        Row(Modifier.padding(14.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(14.dp)) {
            GameBadge(game.id)
            Column(Modifier.weight(1f)) {
                Text(game.title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                Text(game.blurb, style = MaterialTheme.typography.bodyMedium)
                Text("${game.players.first}–${game.players.last} players", style = MaterialTheme.typography.labelLarge, modifier = Modifier.padding(top = 2.dp))
            }
            if (selected == true) {
                Box(Modifier.size(28.dp).background(colors.primary, CircleShape), contentAlignment = Alignment.Center) {
                    Text("✓", color = colors.onPrimary, fontWeight = FontWeight.Bold)
                }
            }
        }
    }
    val shape = RoundedCornerShape(20.dp)
    val border = if (selected == true) BorderStroke(3.dp, colors.primary) else null
    val modifier = Modifier.fillMaxWidth().semantics { if (selected == true) contentDescription = "${game.title}, chosen" }
    if (onClick != null) Surface(onClick = onClick, modifier = modifier, shape = shape, color = colors.primaryContainer, contentColor = colors.onPrimaryContainer, border = border, content = body)
    else Surface(modifier = modifier, shape = shape, color = colors.primaryContainer, contentColor = colors.onPrimaryContainer, border = border, content = body)
}

/** The games in their shelves ([Games.shelves]), each under a small name. */
@Composable
private fun GameShelves(tile: @Composable (GameType) -> Unit) {
    Games.shelves.forEach { (name, games) ->
        Text(
            name.uppercase(),
            Modifier.padding(top = 6.dp).semantics { heading() },
            style = MaterialTheme.typography.labelLarge,
            fontWeight = FontWeight.Bold,
            color = MaterialTheme.colorScheme.primary,
        )
        games.forEach { tile(it) }
    }
}

@Composable
private fun HowToDialog(gameId: String, onClose: () -> Unit) {
    AlertDialog(
        onDismissRequest = onClose,
        title = { Text(Games.byId(gameId)?.title ?: "How to play") },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                howToPlay(gameId).forEach { Text(it, style = MaterialTheme.typography.bodyLarge) }
            }
        },
        confirmButton = { TextButton(onClick = onClose) { Text("Got it") } },
    )
}

@Composable
private fun Home(vm: PlayViewModel) {
    val context = LocalContext.current
    var pending by remember { mutableStateOf<(() -> Unit)?>(null) }
    var denied by rememberSaveable { mutableStateOf(false) }
    var rules by rememberSaveable { mutableStateOf<String?>(null) }
    var privacy by rememberSaveable { mutableStateOf(false) }
    val launcher = rememberLauncherForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) { result ->
        if (result.values.all { it }) { denied = false; pending?.invoke() } else denied = true
        pending = null
    }
    fun withPermissions(action: () -> Unit) {
        val missing = hostPermissions().filter { context.checkSelfPermission(it) != PackageManager.PERMISSION_GRANTED }
        if (missing.isEmpty()) action() else { pending = action; launcher.launch(missing.toTypedArray()) }
    }
    val hasName = vm.name.isNotBlank()

    Page(
        bottom = {
            if (!hasName) Soft("Add your name and you're in.", Modifier.fillMaxWidth())
            Button(onClick = { withPermissions(vm::host) }, enabled = hasName, modifier = Modifier.fillMaxWidth().heightIn(min = 54.dp)) {
                Text("Host a game", style = MaterialTheme.typography.titleMedium)
            }
            Soft("Everyone else joins from their phone's camera and browser: no app needed.", Modifier.fillMaxWidth())
        },
    ) {
        Column(Modifier.padding(top = 12.dp)) {
            Text("CLEAN Play", style = MaterialTheme.typography.displaySmall, fontWeight = FontWeight.Bold)
            Soft("One room, a few phones, no internet.")
        }
        OutlinedTextField(
            value = vm.name,
            onValueChange = vm::updateName,
            label = { Text("Your name") },
            singleLine = true,
            shape = RoundedCornerShape(16.dp),
            modifier = Modifier.fillMaxWidth(),
        )
        if (denied) {
            Tile {
                Text("CLEAN Play needs the \"Nearby devices\" permission so other phones can reach this one in the room. It is not used for anything else.")
                OutlinedButton(onClick = {
                    context.startActivity(
                        Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.fromParts("package", context.packageName, null)),
                    )
                }) { Text("Open app settings") }
            }
        }
        Heading("The games")
        GameShelves { game -> GameTile(game, onClick = { rules = game.id }) }
        Soft("Tap a game for its rules. The host picks one in the lobby.")

        Text(
            "No accounts, no ads, no tracking. Privacy ›",
            Modifier.clip(RoundedCornerShape(8.dp)).clickable { privacy = true }.padding(vertical = 8.dp),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.primary,
        )
    }

    rules?.let { HowToDialog(it) { rules = null } }
    if (privacy) {
        AlertDialog(
            onDismissRequest = { privacy = false },
            title = { Text("Privacy") },
            text = {
                Text(
                    "CLEAN Play has no accounts, ads or tracking and collects nothing. It never contacts the internet: " +
                        "while you host, this phone serves the game page only to phones on the same Wi-Fi, in the room.",
                )
            },
            confirmButton = { TextButton(onClick = { privacy = false }) { Text("Close") } },
        )
    }
}

@Composable
private fun Lobby(ui: Ui.Lobby, vm: PlayViewModel, onLeave: () -> Unit) {
    KeepScreenOn()
    var rules by rememberSaveable { mutableStateOf<String?>(null) }

    Page(
        bottom = {
            ui.startProblem?.let { Soft(it) }
            Button(onClick = vm::startGame, enabled = ui.startProblem == null, modifier = Modifier.fillMaxWidth().heightIn(min = 54.dp)) {
                Text("Start game", style = MaterialTheme.typography.titleMedium)
            }
        },
    ) {
        Row(Modifier.padding(top = 4.dp), verticalAlignment = Alignment.CenterVertically) {
            Text("Your game", Modifier.weight(1f), style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.Bold)
            TextButton(onClick = onLeave) { Text("Close game") }
        }
        ui.error?.let { ErrorText(it) }
        BrowserJoinCard(ui.browser, ui.joinCode, vm)

        Heading("Players · ${ui.players.size} of ${Games.byId(ui.gameId)?.players?.last ?: MAX_PLAYERS}")
        Surface(Modifier.fillMaxWidth(), shape = RoundedCornerShape(20.dp), color = MaterialTheme.colorScheme.surfaceVariant, contentColor = MaterialTheme.colorScheme.onSurface) {
            Column {
                ui.players.forEachIndexed { index, player ->
                    if (index > 0) HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                    PlayerRow(player, isMe = player.id == ui.myId, canRemove = !player.isHost, onRemove = { vm.remove(player.id) })
                }
            }
        }

        Heading("Pick a game")
        // The chosen game's setting and rules sit right under its card, not at the end of the list.
        GameShelves { g ->
            GameTile(g, selected = g.id == ui.gameId, onClick = { vm.selectGame(g.id) })
            if (g.id == ui.gameId) ChosenGameExtras(g, ui, vm, onRules = { rules = g.id })
        }
    }
    rules?.let { HowToDialog(it) { rules = null } }
}

/** Under the chosen game's card in the lobby: its one setting, if it has one, and its rules. */
@Composable
private fun ChosenGameExtras(game: GameType, ui: Ui.Lobby, vm: PlayViewModel, onRules: () -> Unit) {
    Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        if (game.options.isNotEmpty()) {
            // The label sits above the buttons so four of them still fit on a phone.
            Text(game.optionLabel, style = MaterialTheme.typography.titleMedium)
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                game.options.forEachIndexed { index, label ->
                    // The chosen one is the filled button and also says so in words.
                    if (index == ui.option) Button(onClick = {}) { Text("$label ✓") }
                    else OutlinedButton(onClick = { vm.selectOption(index) }) { Text(label) }
                }
            }
            if (game.id == LiarsDice.id && ui.option == 0) {
                val n = ui.players.size
                Soft(if (n < 2) "Auto: 5 dice each for 2–3 players, 4 for 4–5, 3 for 6–8." else "Auto: ${LiarsDice.startDice(n, 0)} dice each for $n players (5 for 2–3, 4 for 4–5, 3 for 6–8).")
            }
        }
        TextButton(onClick = onRules) { Text("How to play ${game.title}") }
    }
}

/**
 * The frame around every game: a one-line bar (name, rules, menu), then the game itself,
 * drawn by the same page the other players have in their browsers (D-043, D-047).
 */
@Composable
private fun Playing(ui: Ui.Playing, vm: PlayViewModel, onLeave: () -> Unit) {
    KeepScreenOn()
    val waiting = ui.waitingFor
    var rules by rememberSaveable { mutableStateOf(false) }
    var menu by remember { mutableStateOf(false) }

    Column(Modifier.fillMaxSize()) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                Games.byId(ui.gameId)?.title ?: "Game",
                Modifier.weight(1f),
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.primary,
            )
            TextButton(onClick = { rules = true }) { Text("? Rules") }
            Box {
                TextButton(onClick = { menu = true }, modifier = Modifier.semantics { contentDescription = "Menu" }) {
                    Text("⋮", style = MaterialTheme.typography.titleLarge)
                }
                DropdownMenu(expanded = menu, onDismissRequest = { menu = false }) {
                    DropdownMenuItem(
                        text = { Text(if (ui.over) "Back to lobby" else "End game for everyone") },
                        onClick = { menu = false; vm.endGame() },
                    )
                    DropdownMenuItem(
                        text = { Text(if (vm.cues) "Sounds and vibration: on ✓" else "Sounds and vibration: off") },
                        onClick = { vm.updateCues(!vm.cues) },
                    )
                    DropdownMenuItem(text = { Text("Close game") }, onClick = { menu = false; onLeave() })
                }
            }
        }

        // The page shows its own pause line; the host's "carry on without" buttons stay here.
        if (waiting.isNotEmpty()) {
            Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                waiting.forEach { player -> OutlinedButton(onClick = { vm.remove(player.id) }) { Text("Carry on without ${player.name}") } }
            }
        }
        if (ui.pageUrl != null) HostPage(ui.pageUrl, vm.cues, Modifier.weight(1f).fillMaxWidth())
        else Box(Modifier.weight(1f)) { ErrorText("This phone can't show ${Games.byId(ui.gameId)?.title} right now. End the game from the menu.") }

        // When a game ends, what to do next sits under it.
        if (ui.over) {
            Column(Modifier.fillMaxWidth().padding(bottom = 10.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                ui.startProblem?.let { Soft(it) }
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    OutlinedButton(onClick = vm::endGame, modifier = Modifier.weight(1f).heightIn(min = 54.dp)) { Text("Back to lobby") }
                    Button(onClick = vm::startGame, enabled = ui.startProblem == null, modifier = Modifier.weight(1f).heightIn(min = 54.dp)) {
                        Text("Play again", style = MaterialTheme.typography.titleMedium)
                    }
                }
            }
        }
    }
    if (rules) HowToDialog(ui.gameId) { rules = false }
}

@Composable
private fun PlayerRow(player: Player, isMe: Boolean, canRemove: Boolean, onRemove: () -> Unit) {
    Row(Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 8.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        // Status is always written out in words too, never shown by colour alone.
        val ready = player.connected && player.ready
        Box(
            Modifier.size(26.dp).background(if (ready) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surface, CircleShape),
            contentAlignment = Alignment.Center,
        ) { if (ready) Text("✓", color = MaterialTheme.colorScheme.onPrimary, fontWeight = FontWeight.Bold, style = MaterialTheme.typography.labelLarge) }
        Column(Modifier.weight(1f)) {
            val tags = listOfNotNull("host".takeIf { player.isHost }, "you".takeIf { isMe })
            Text(
                player.name + if (tags.isEmpty()) "" else " (${tags.joinToString(", ")})",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = if (isMe) FontWeight.Bold else FontWeight.Normal,
            )
            Text(
                when {
                    !player.connected -> "Disconnected — waiting for them to rejoin"
                    player.ready -> "Ready"
                    else -> "Not ready"
                },
                style = MaterialTheme.typography.bodyMedium,
                color = if (!player.connected) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        if (canRemove) TextButton(onClick = onRemove) { Text("Remove") }
    }
}

@Composable
private fun ErrorText(text: String) {
    Text(text, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodyMedium)
}

/** Stops the phone sleeping mid-lobby, which would drop the connection. */
@Composable
private fun KeepScreenOn() {
    val view = LocalView.current
    DisposableEffect(view) {
        view.keepScreenOn = true
        onDispose { view.keepScreenOn = false }
    }
}
