package dev.clean.play.ui

import android.Manifest
import android.content.Intent
import android.content.pm.ApplicationInfo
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
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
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
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import dev.clean.play.PlayViewModel
import dev.clean.play.Ui
import dev.clean.play.game.CrazyEights
import dev.clean.play.game.Defuse
import dev.clean.play.game.DefuseView
import dev.clean.play.game.DiceView
import dev.clean.play.game.EightsView
import dev.clean.play.game.GameType
import dev.clean.play.game.Games
import dev.clean.play.game.LiarsDice
import dev.clean.play.net.FoundHost
import dev.clean.play.session.ClientSession
import dev.clean.play.session.JOIN_CODE_LENGTH
import dev.clean.play.session.MAX_PLAYERS
import dev.clean.play.session.Player
import dev.clean.play.session.RejectReason

// The shell (D-040): start screen, joining, lobby, the practice table's seat switcher, and
// the frame around every game. Every screen is a body that scrolls plus a bottom bar that
// does not, so the main button is always on screen, even with the keyboard up or large
// text. Colours: Theme.kt. Game screens: GameScreens.kt.

/** Asked for only when the player taps Host or Join. None of these is a location permission. */
private fun nearbyPermissions(): Array<String> = buildList {
    add(Manifest.permission.BLUETOOTH_ADVERTISE)
    add(Manifest.permission.BLUETOOTH_CONNECT)
    add(Manifest.permission.BLUETOOTH_SCAN)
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
            val practice = vm.practice
            BackHandler(enabled = ui != Ui.Home) {
                if (ui is Ui.Lobby || ui is Ui.Playing || practice != null) confirmLeave = true else vm.leave()
            }
            Column(Modifier.safeDrawingPadding().padding(horizontal = 16.dp)) {
                if (practice != null) SeatSwitcher(practice, vm, onClose = { confirmLeave = true })
                // A new screen (or another practice seat) starts at its top, not where the last one was left.
                key(ui::class, practice?.seat) {
                    when (ui) {
                        Ui.Home -> Home(vm)
                        is Ui.Finding -> Finding(ui, vm)
                        is Ui.Lobby -> Lobby(ui, vm, onLeave = { confirmLeave = true })
                        is Ui.Playing -> Playing(ui, vm, onLeave = { confirmLeave = true })
                    }
                }
            }
            val isHost = if (practice != null) true else (ui as? Ui.Lobby)?.isHost ?: (ui as? Ui.Playing)?.isHost
            if (confirmLeave && isHost != null) {
                AlertDialog(
                    onDismissRequest = { confirmLeave = false },
                    title = { Text(if (practice != null) "Close the practice table?" else if (isHost) "Close this game?" else "Leave this game?") },
                    text = { Text(if (practice != null) "The game in progress will be lost." else if (isHost) "Everyone will be disconnected." else "You can rejoin while the game is still open.") },
                    confirmButton = { TextButton(onClick = { confirmLeave = false; vm.leave() }) { Text(if (isHost) "Close game" else "Leave") } },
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
        val missing = nearbyPermissions().filter { context.checkSelfPermission(it) != PackageManager.PERMISSION_GRANTED }
        if (missing.isEmpty()) action() else { pending = action; launcher.launch(missing.toTypedArray()) }
    }
    val hasName = vm.name.isNotBlank()

    Page(
        bottom = {
            if (!hasName) Soft("Add your name and you're in.", Modifier.fillMaxWidth())
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                FilledTonalButton(onClick = { withPermissions(vm::find) }, enabled = hasName, modifier = Modifier.weight(1f).heightIn(min = 54.dp)) {
                    Text("Join a game", style = MaterialTheme.typography.titleMedium)
                }
                Button(onClick = { withPermissions(vm::host) }, enabled = hasName, modifier = Modifier.weight(1f).heightIn(min = 54.dp)) {
                    Text("Host a game", style = MaterialTheme.typography.titleMedium)
                }
            }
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
                Text("CLEAN Play needs the \"Nearby devices\" permission to find other phones. It is not used for anything else.")
                OutlinedButton(onClick = {
                    context.startActivity(
                        Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.fromParts("package", context.packageName, null)),
                    )
                }) { Text("Open app settings") }
            }
        }
        Heading("The games")
        Games.all.forEach { game -> GameTile(game, onClick = { rules = game.id }) }
        Soft("Tap a game for its rules. The host picks one in the lobby.")

        // Test builds only (D-038): try every game on one phone, with no second device.
        if (context.applicationInfo.flags and ApplicationInfo.FLAG_DEBUGGABLE != 0) {
            var seats by rememberSaveable { mutableIntStateOf(2) }
            Tile {
                Heading("Practice table")
                Soft("Test builds only. Every player sits on this phone, so it can't show whether real phones connect.")
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("Players", Modifier.weight(1f))
                    OutlinedButton(onClick = { seats-- }, enabled = seats > 2) { Text("−") }
                    Text("$seats", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                    OutlinedButton(onClick = { seats++ }, enabled = seats < MAX_PLAYERS) { Text("+") }
                }
                OutlinedButton(onClick = { vm.practice(seats) }, modifier = Modifier.fillMaxWidth()) { Text("Open a practice table") }
            }
        }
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
                    "CLEAN Play has no accounts, ads or tracking, cannot use the internet, and collects nothing. " +
                        "Phones connect directly to each other using Google Play services on your phone, which follows " +
                        "your phone's own setting at Settings > Google > Usage & diagnostics.",
                )
            },
            confirmButton = { TextButton(onClick = { privacy = false }) { Text("Close") } },
        )
    }
}

@Composable
private fun Finding(ui: Ui.Finding, vm: PlayViewModel) {
    KeepScreenOn()
    var picked by remember { mutableStateOf<FoundHost?>(null) }
    var code by remember { mutableStateOf(vm.lastCode) }
    picked?.let { host ->
        AlertDialog(
            onDismissRequest = { picked = null },
            title = { Text("Join ${host.name}'s game") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("Enter the $JOIN_CODE_LENGTH-digit code shown on ${host.name}'s phone.")
                    OutlinedTextField(
                        value = code,
                        onValueChange = { typed -> code = typed.filter { it in '0'..'9' }.take(JOIN_CODE_LENGTH) },
                        label = { Text("Join code") },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    )
                }
            },
            confirmButton = {
                TextButton(onClick = { picked = null; vm.join(host.id, code) }, enabled = code.length == JOIN_CODE_LENGTH) { Text("Join") }
            },
            dismissButton = { TextButton(onClick = { picked = null }) { Text("Cancel") } },
        )
    }
    Page(
        bottom = if (vm.practice == null) ({ OutlinedButton(onClick = vm::leave, modifier = Modifier.fillMaxWidth().heightIn(min = 52.dp)) { Text("Back") } }) else null,
    ) {
        Text("Join a game", Modifier.padding(top = 12.dp), style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.Bold)
        when (ui.status) {
            ClientSession.Status.CONNECTING -> Busy("Joining…")
            ClientSession.Status.LOST -> {
                Text("The connection to the game was lost.")
                Button(onClick = vm::searchAgain, modifier = Modifier.fillMaxWidth().heightIn(min = 52.dp)) { Text("Find the game again") }
            }
            ClientSession.Status.REJECTED -> {
                Text(
                    when (ui.rejectReason) {
                        RejectReason.FULL -> "That game is full ($MAX_PLAYERS players)."
                        RejectReason.VERSION -> "That phone has a different version of CLEAN Play. Update both phones to the same version."
                        RejectReason.REMOVED -> "The host removed you from the game."
                        RejectReason.IN_GAME -> "A game is being played there. You can join when it finishes."
                        RejectReason.WRONG_CODE -> "That code didn't match. Check the code on the host's phone and try again."
                        null -> "Could not join that game."
                    },
                )
                Button(onClick = vm::searchAgain, modifier = Modifier.fillMaxWidth().heightIn(min = 52.dp)) { Text("Look for games") }
            }
            else -> {
                Busy("Looking for nearby games…")
                ui.hosts.forEach { host ->
                    Button(onClick = { picked = host }, modifier = Modifier.fillMaxWidth().heightIn(min = 52.dp)) {
                        Text("Join ${host.name}'s game", style = MaterialTheme.typography.titleMedium)
                    }
                }
                if (ui.hosts.isEmpty()) Soft("Ask the host to tap \"Host a game\". Both phones need Bluetooth on, in the same room.")
            }
        }
        ui.error?.let { ErrorText(it) }
    }
}

@Composable
private fun Lobby(ui: Ui.Lobby, vm: PlayViewModel, onLeave: () -> Unit) {
    KeepScreenOn()
    val me = ui.players.firstOrNull { it.id == ui.myId }
    val hostName = ui.players.firstOrNull { it.isHost }?.name ?: "Host"
    val game = Games.byId(ui.gameId)
    var rules by rememberSaveable { mutableStateOf<String?>(null) }

    Page(
        bottom = {
            if (ui.isHost) ui.startProblem?.let { Soft(it) }
            else Soft("The host starts the game when everyone is ready.")
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                Text("I'm ready", style = MaterialTheme.typography.titleMedium)
                Switch(checked = me?.ready == true, onCheckedChange = vm::setReady)
                if (ui.isHost) {
                    Button(onClick = vm::startGame, enabled = ui.startProblem == null, modifier = Modifier.weight(1f).heightIn(min = 54.dp)) {
                        Text("Start game", style = MaterialTheme.typography.titleMedium)
                    }
                }
            }
        },
    ) {
        Row(Modifier.padding(top = 4.dp), verticalAlignment = Alignment.CenterVertically) {
            Text(if (ui.isHost) "Your game" else "$hostName's game", Modifier.weight(1f), style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.Bold)
            TextButton(onClick = onLeave) { Text(if (ui.isHost) "Close game" else "Leave game") }
        }
        if (ui.error != null) {
            ErrorText(ui.error)
            if (ui.isHost) Text("Other phones cannot find this game. Close it, check Bluetooth is on, and try again.")
        }
        if (ui.joinCode != null) {
            Surface(Modifier.fillMaxWidth(), shape = RoundedCornerShape(20.dp), color = MaterialTheme.colorScheme.primaryContainer, contentColor = MaterialTheme.colorScheme.onPrimaryContainer) {
                Row(Modifier.padding(start = 16.dp, top = 10.dp, bottom = 10.dp, end = 6.dp), verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text("Join code", style = MaterialTheme.typography.labelLarge)
                        Text(ui.joinCode.toList().joinToString(" "), style = MaterialTheme.typography.displayMedium, fontWeight = FontWeight.Bold)
                        Text("Nearby phones find this game under your name.", style = MaterialTheme.typography.bodySmall)
                    }
                    TextButton(onClick = vm::resetCode) { Text("New code") }
                }
            }
        }
        ui.browser?.let { BrowserJoinCard(it, vm) }

        Heading("Players · ${ui.players.size} of ${Games.byId(ui.gameId)?.players?.last ?: MAX_PLAYERS}")
        Surface(Modifier.fillMaxWidth(), shape = RoundedCornerShape(20.dp), color = MaterialTheme.colorScheme.surfaceVariant, contentColor = MaterialTheme.colorScheme.onSurface) {
            Column {
                ui.players.forEachIndexed { index, player ->
                    if (index > 0) HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                    PlayerRow(player, isMe = player.id == ui.myId, canRemove = ui.isHost && !player.isHost, onRemove = { vm.remove(player.id) })
                }
            }
        }

        Heading(if (ui.isHost) "Pick a game" else "Tonight's game")
        if (ui.isHost) {
            Games.all.forEach { g -> GameTile(g, selected = g.id == ui.gameId, onClick = { vm.selectGame(g.id) }) }
        } else if (game != null) {
            GameTile(game, onClick = { rules = game.id })
        }
        val options = game?.options.orEmpty()
        if (options.isNotEmpty()) {
            if (ui.isHost) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("Difficulty", Modifier.weight(1f), style = MaterialTheme.typography.titleMedium)
                    options.forEachIndexed { index, label ->
                        // The chosen one is the filled button and also says so in words.
                        if (index == ui.option) Button(onClick = {}) { Text("$label ✓") }
                        else OutlinedButton(onClick = { vm.selectOption(index) }) { Text(label) }
                    }
                }
            } else {
                options.getOrNull(ui.option)?.let { Text("Difficulty: $it", style = MaterialTheme.typography.titleMedium) }
            }
        }
        if (ui.gameId == Defuse.id) ColourblindSwitch(vm)
        if (game != null && ui.isHost) {
            TextButton(onClick = { rules = game.id }) { Text("How to play ${game.title}") }
        }
        // A leftover connection check from the first networking slice (docs/TEST-S1.md).
        TextButton(onClick = vm::ping) { Text("Send a test message to everyone", style = MaterialTheme.typography.bodySmall) }
        ui.pings.asReversed().forEach { Text(it, style = MaterialTheme.typography.bodySmall) }
    }
    rules?.let { HowToDialog(it) { rules = null } }
}

/**
 * The frame around every game: a one-line bar (name, rules, menu), the game's status, its
 * body (the only part that scrolls) and its buttons, which stay at the bottom.
 */
@Composable
private fun Playing(ui: Ui.Playing, vm: PlayViewModel, onLeave: () -> Unit) {
    KeepScreenOn()
    val waiting = ui.waitingFor
    val canAct = waiting.isEmpty()
    val eights = if (ui.gameId == CrazyEights.id) EightsView.decode(ui.view) else null
    val dice = if (ui.gameId == LiarsDice.id) DiceView.decode(ui.view) else null
    val defuse = if (ui.gameId == Defuse.id) DefuseView.decode(ui.view) else null
    // Page-only games (D-043) are drawn by the page; the app only frames them.
    val page = Games.byId(ui.gameId)?.webOnly == true
    val over = if (page) ui.over else eights?.over ?: dice?.let { it.winner != null } ?: defuse?.over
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
                    if (defuse != null) {
                        DropdownMenuItem(
                            text = { Text(if (vm.colourblind) "Colour labels: on ✓" else "Colour labels: off") },
                            onClick = { vm.updateColourblind(!vm.colourblind); menu = false },
                        )
                    }
                    if (ui.isHost) {
                        DropdownMenuItem(
                            text = { Text(if (over == true) "Back to lobby" else "End game for everyone") },
                            onClick = { menu = false; vm.endGame() },
                        )
                    }
                    DropdownMenuItem(text = { Text(if (ui.isHost) "Close game" else "Leave game") }, onClick = { menu = false; onLeave() })
                }
            }
        }

        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            if (waiting.isNotEmpty() && !page) {
                Surface(Modifier.fillMaxWidth(), shape = RoundedCornerShape(16.dp), color = MaterialTheme.colorScheme.secondaryContainer, contentColor = MaterialTheme.colorScheme.onSecondaryContainer) {
                    Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text("Game paused", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                        Text("Waiting for ${waiting.joinToString { it.name }} to rejoin.")
                        if (ui.isHost) {
                            waiting.forEach { player ->
                                OutlinedButton(onClick = { vm.remove(player.id) }) { Text("Carry on without ${player.name}") }
                            }
                        }
                    }
                }
            }
            eights?.let { EightsStatus(it, ui, canAct, vm::move) }
            dice?.let { DiceStatus(it, ui) }
            defuse?.let { DefuseStatus(it, ui, canAct, vm.colourblind) }
        }

        if (page) {
            // The page shows its own pause line; the host's "carry on without" buttons stay here.
            if (ui.isHost && waiting.isNotEmpty()) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    waiting.forEach { player -> OutlinedButton(onClick = { vm.remove(player.id) }) { Text("Carry on without ${player.name}") } }
                }
            }
            if (ui.pageUrl != null) HostPage(ui.pageUrl, Modifier.weight(1f).fillMaxWidth())
            else Box(Modifier.weight(1f)) { ErrorText("This phone can't show ${Games.byId(ui.gameId)?.title} right now. End the game from the menu.") }
        } else Column(
            Modifier.weight(1f).fillMaxWidth().verticalScroll(rememberScrollState()).padding(vertical = 12.dp),
            // A hand of cards sits at the bottom, near the thumbs; other games read from the top.
            verticalArrangement = Arrangement.spacedBy(12.dp, if (eights != null) Alignment.Bottom else Alignment.Top),
        ) {
            eights?.let { EightsBody(it, ui, canAct, vm::move) }
            dice?.let { DiceBody(it, ui) }
            defuse?.let { DefuseBody(it, ui, canAct, vm.colourblind, vm::move) }
            if (over == null) ErrorText("This phone could not read the game. Make sure every phone has the same version of CLEAN Play.")
        }

        Column(Modifier.fillMaxWidth().padding(bottom = 10.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            eights?.let { EightsActions(it, ui, canAct, vm::move) }
            dice?.let { DiceActions(it, ui, canAct, vm::move) }
            defuse?.let { DefuseActions(it, ui, canAct, vm::move) }
            // When a game ends, what to do next takes the place of the game's own buttons.
            if (over == true) {
                if (ui.isHost) {
                    ui.startProblem?.let { Soft(it) }
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        OutlinedButton(onClick = vm::endGame, modifier = Modifier.weight(1f).heightIn(min = 54.dp)) { Text("Back to lobby") }
                        Button(onClick = vm::startGame, enabled = ui.startProblem == null, modifier = Modifier.weight(1f).heightIn(min = 54.dp)) {
                            Text("Play again", style = MaterialTheme.typography.titleMedium)
                        }
                    }
                } else {
                    Soft("The host can start another game.", Modifier.fillMaxWidth())
                }
            }
        }
    }
    if (rules) HowToDialog(ui.gameId) { rules = false }
}

/** Practice table only: choose whose screen this phone is showing. */
@Composable
private fun SeatSwitcher(practice: PlayViewModel.Practice, vm: PlayViewModel, onClose: () -> Unit) {
    // Kept small: it is a test tool and must not push the game off the screen.
    Surface(Modifier.fillMaxWidth().padding(top = 4.dp), shape = RoundedCornerShape(12.dp), color = MaterialTheme.colorScheme.surfaceVariant) {
        Column(Modifier.padding(horizontal = 8.dp, vertical = 4.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text("Practice · whose phone:", Modifier.weight(1f), style = MaterialTheme.typography.labelMedium)
                if (practice.canDisconnect) Text("Disconnect", Modifier.clickable(onClick = vm::disconnectSeat).padding(6.dp), style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary)
                Text("Close", Modifier.clickable(onClick = onClose).padding(6.dp), style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary)
            }
            Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                practice.names.forEachIndexed { index, name ->
                    val shown = index == practice.seat
                    Surface(
                        onClick = { vm.showSeat(index) },
                        shape = RoundedCornerShape(50),
                        color = if (shown) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surface,
                        contentColor = if (shown) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurface,
                    ) {
                        // The shown seat is marked in words as well as by colour.
                        Text(if (shown) "● $name" else name, Modifier.padding(horizontal = 12.dp, vertical = 6.dp), style = MaterialTheme.typography.labelLarge)
                    }
                }
            }
        }
    }
}

/** A per-phone display choice (D-019). It never changes the puzzle and is not sent anywhere. */
@Composable
private fun ColourblindSwitch(vm: PlayViewModel) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f)) {
            Text("Colour labels on this phone", style = MaterialTheme.typography.titleMedium)
            Soft("Writes each colour's name next to it. Same puzzle either way.")
        }
        Switch(checked = vm.colourblind, onCheckedChange = vm::updateColourblind)
    }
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
private fun Busy(text: String) {
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        CircularProgressIndicator(Modifier.size(20.dp), strokeWidth = 2.dp)
        Text(text)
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
