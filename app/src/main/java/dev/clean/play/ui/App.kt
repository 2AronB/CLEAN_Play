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
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.semantics.Role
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
import dev.clean.play.game.Games
import dev.clean.play.game.LiarsDice
import dev.clean.play.net.FoundHost
import dev.clean.play.session.JOIN_CODE_LENGTH
import dev.clean.play.session.ClientSession
import dev.clean.play.session.MAX_PLAYERS
import dev.clean.play.session.Player
import dev.clean.play.session.RejectReason

// The shell: start screen, joining, lobby, the practice table's seat switcher, and the
// frame around every game. Start screen and lobby are still deliberately plain; their
// finished look (design system, game library) is slice S3. Game screens: GameScreens.kt.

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
    MaterialTheme(colorScheme = if (isSystemInDarkTheme()) darkColorScheme() else lightColorScheme()) {
        Surface(Modifier.fillMaxSize()) {
            var confirmLeave by remember { mutableStateOf(false) }
            val ui = vm.ui
            val practice = vm.practice
            BackHandler(enabled = ui != Ui.Home) {
                if (ui is Ui.Lobby || ui is Ui.Playing || practice != null) confirmLeave = true else vm.leave()
            }
            Column(Modifier.safeDrawingPadding().padding(horizontal = 16.dp)) {
                if (practice != null) SeatSwitcher(practice, vm, onClose = { confirmLeave = true })
                // In a game, the status strip stays put and only the rest scrolls.
                if (ui is Ui.Playing) PlayingHeader(ui, vm)
                // A new screen (or another practice seat) starts at its top, not where the last one was left.
                val scroll = key(ui::class, practice?.seat) { rememberScrollState() }
                Column(
                    Modifier.weight(1f).fillMaxWidth().verticalScroll(scroll).padding(vertical = 12.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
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

@Composable
private fun Home(vm: PlayViewModel) {
    val context = LocalContext.current
    var pending by remember { mutableStateOf<(() -> Unit)?>(null) }
    var denied by rememberSaveable { mutableStateOf(false) }
    val launcher = rememberLauncherForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) { result ->
        if (result.values.all { it }) { denied = false; pending?.invoke() } else denied = true
        pending = null
    }
    fun withPermissions(action: () -> Unit) {
        val missing = nearbyPermissions().filter { context.checkSelfPermission(it) != PackageManager.PERMISSION_GRANTED }
        if (missing.isEmpty()) action() else { pending = action; launcher.launch(missing.toTypedArray()) }
    }

    Text("CLEAN Play", style = MaterialTheme.typography.headlineLarge)
    Text("Games for people in the same room. One phone hosts, the others join.", style = MaterialTheme.typography.bodyMedium)
    OutlinedTextField(
        value = vm.name,
        onValueChange = vm::updateName,
        label = { Text("Your name") },
        singleLine = true,
        modifier = Modifier.fillMaxWidth(),
    )
    val hasName = vm.name.isNotBlank()
    Button(onClick = { withPermissions(vm::host) }, enabled = hasName, modifier = Modifier.fillMaxWidth()) { Text("Host a game") }
    Button(onClick = { withPermissions(vm::find) }, enabled = hasName, modifier = Modifier.fillMaxWidth()) { Text("Join a game") }
    if (!hasName) Text("Enter a name so other players can recognise you.", style = MaterialTheme.typography.bodySmall)
    if (denied) {
        Card(Modifier.fillMaxWidth()) {
            Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("CLEAN Play needs the \"Nearby devices\" permission to find other phones. It is not used for anything else.")
                OutlinedButton(onClick = {
                    context.startActivity(
                        Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.fromParts("package", context.packageName, null)),
                    )
                }) { Text("Open app settings") }
            }
        }
    }
    // Test builds only (D-038): try every game on one phone, with no second device.
    if (context.applicationInfo.flags and ApplicationInfo.FLAG_DEBUGGABLE != 0) {
        var seats by rememberSaveable { mutableStateOf(2) }
        Card(Modifier.fillMaxWidth()) {
            Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("Practice table (test builds only)", style = MaterialTheme.typography.titleMedium)
                Text(
                    "Every player is on this phone and you switch between their screens. Nothing is sent anywhere, so it cannot show whether real phones connect.",
                    style = MaterialTheme.typography.bodySmall,
                )
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("Players", Modifier.weight(1f))
                    OutlinedButton(onClick = { seats-- }, enabled = seats > 2) { Text("−") }
                    Text("$seats", style = MaterialTheme.typography.titleLarge)
                    OutlinedButton(onClick = { seats++ }, enabled = seats < MAX_PLAYERS) { Text("+") }
                }
                OutlinedButton(onClick = { vm.practice(seats) }, modifier = Modifier.fillMaxWidth()) { Text("Open a practice table") }
            }
        }
    }
    Spacer(Modifier.height(8.dp))
    Text("Privacy", style = MaterialTheme.typography.titleSmall)
    Text(
        "CLEAN Play has no accounts, ads or tracking, cannot use the internet, and collects nothing. " +
            "Phones connect directly to each other using Google Play services on your phone, which follows " +
            "your phone's own setting at Settings > Google > Usage & diagnostics.",
        style = MaterialTheme.typography.bodySmall,
    )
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
    Text("Join a game", style = MaterialTheme.typography.headlineSmall)
    when (ui.status) {
        ClientSession.Status.CONNECTING -> Busy("Joining…")
        ClientSession.Status.LOST -> {
            Text("The connection to the game was lost.")
            Button(onClick = vm::searchAgain, modifier = Modifier.fillMaxWidth()) { Text("Find the game again") }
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
            Button(onClick = vm::searchAgain, modifier = Modifier.fillMaxWidth()) { Text("Look for games") }
        }
        else -> {
            Busy("Looking for nearby games…")
            ui.hosts.forEach { host ->
                Button(onClick = { picked = host }, modifier = Modifier.fillMaxWidth()) { Text("Join ${host.name}'s game") }
            }
            if (ui.hosts.isEmpty()) {
                Text(
                    "Ask the host to tap \"Host a game\". Both phones need Bluetooth turned on and should be in the same room.",
                    style = MaterialTheme.typography.bodySmall,
                )
            }
        }
    }
    ui.error?.let { ErrorText(it) }
    if (vm.practice == null) OutlinedButton(onClick = vm::leave, modifier = Modifier.fillMaxWidth()) { Text("Back") }
}

@Composable
private fun Lobby(ui: Ui.Lobby, vm: PlayViewModel, onLeave: () -> Unit) {
    KeepScreenOn()
    val me = ui.players.firstOrNull { it.id == ui.myId }
    val hostName = ui.players.firstOrNull { it.isHost }?.name ?: "Host"
    Text(if (ui.isHost) "Your game" else "$hostName's game", style = MaterialTheme.typography.headlineSmall)
    if (ui.error != null) {
        ErrorText(ui.error)
        if (ui.isHost) Text("Other phones cannot find this game. Close it, check Bluetooth is on, and try again.")
    } else {
        Text(
            if (ui.isHost) "Other phones can now find this game under your name." else "You are connected.",
            style = MaterialTheme.typography.bodyMedium,
        )
    }
    if (ui.joinCode != null) {
        Card(Modifier.fillMaxWidth()) {
            Row(Modifier.padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text("Join code", style = MaterialTheme.typography.titleSmall)
                    Text(ui.joinCode.toList().joinToString(" "), style = MaterialTheme.typography.displaySmall)
                    Text("Players need this to join. It changes if you remove someone.", style = MaterialTheme.typography.bodySmall)
                }
                TextButton(onClick = vm::resetCode) { Text("New code") }
            }
        }
    }
    Text("Players (${ui.players.size} of $MAX_PLAYERS)", style = MaterialTheme.typography.titleMedium)
    Card(Modifier.fillMaxWidth()) {
        Column {
            ui.players.forEachIndexed { index, player ->
                if (index > 0) HorizontalDivider()
                PlayerRow(player, isMe = player.id == ui.myId, canRemove = ui.isHost && !player.isHost, onRemove = { vm.remove(player.id) })
            }
        }
    }
    Row(verticalAlignment = Alignment.CenterVertically) {
        Text("I'm ready", Modifier.weight(1f), style = MaterialTheme.typography.titleMedium)
        Switch(checked = me?.ready == true, onCheckedChange = vm::setReady)
    }
    Text("Game", style = MaterialTheme.typography.titleMedium)
    if (ui.isHost) {
        Games.all.forEach { game ->
            Row(
                Modifier.fillMaxWidth().selectable(selected = game.id == ui.gameId, role = Role.RadioButton, onClick = { vm.selectGame(game.id) }),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                RadioButton(selected = game.id == ui.gameId, onClick = null, modifier = Modifier.padding(12.dp))
                Column {
                    Text("${game.title} (${game.players.first}–${game.players.last} players)")
                    Text(game.blurb, style = MaterialTheme.typography.bodySmall)
                }
            }
        }
        val options = Games.byId(ui.gameId)?.options.orEmpty()
        if (options.isNotEmpty()) {
            Text("Difficulty", style = MaterialTheme.typography.titleMedium)
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                options.forEachIndexed { index, label ->
                    // The chosen one is the filled button and also says so in words.
                    if (index == ui.option) Button(onClick = {}) { Text("$label ✓") }
                    else OutlinedButton(onClick = { vm.selectOption(index) }) { Text(label) }
                }
            }
        }
        if (ui.gameId == Defuse.id) ColourblindSwitch(vm)
        Button(onClick = vm::startGame, enabled = ui.startProblem == null, modifier = Modifier.fillMaxWidth()) { Text("Start game") }
        ui.startProblem?.let { Text(it, style = MaterialTheme.typography.bodySmall) }
    } else {
        val game = Games.byId(ui.gameId)
        if (game != null) {
            Text("${game.title} (${game.players.first}–${game.players.last} players)")
            Text(game.blurb, style = MaterialTheme.typography.bodySmall)
            game.options.getOrNull(ui.option)?.let { Text("Difficulty: $it") }
        }
        if (ui.gameId == Defuse.id) ColourblindSwitch(vm)
        Text("The host starts the game when everyone is ready.", style = MaterialTheme.typography.bodySmall)
    }
    OutlinedButton(onClick = onLeave, modifier = Modifier.fillMaxWidth()) { Text(if (ui.isHost) "Close game" else "Leave game") }
    TextButton(onClick = vm::ping) { Text("Send a test message to everyone") }
    ui.pings.asReversed().forEach { Text(it, style = MaterialTheme.typography.bodySmall) }
}

/** The part of a game that never scrolls away: title, pause notice, and the game's own status. */
@Composable
private fun PlayingHeader(ui: Ui.Playing, vm: PlayViewModel) {
    val waiting = ui.waitingFor
    Column(Modifier.padding(top = 8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(Games.byId(ui.gameId)?.title ?: "Game", style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.primary)
        if (waiting.isNotEmpty()) {
            Card(Modifier.fillMaxWidth()) {
                Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text("Game paused", style = MaterialTheme.typography.titleMedium)
                    Text("Waiting for ${waiting.joinToString { it.name }} to rejoin.")
                    if (ui.isHost) {
                        waiting.forEach { player ->
                            OutlinedButton(onClick = { vm.remove(player.id) }) { Text("Carry on without ${player.name}") }
                        }
                    }
                }
            }
        }
        when (ui.gameId) {
            CrazyEights.id -> EightsView.decode(ui.view)?.let { EightsStatus(it, ui) }
            LiarsDice.id -> DiceView.decode(ui.view)?.let { DiceStatus(it, ui) }
            Defuse.id -> DefuseView.decode(ui.view)?.let { DefuseStatus(it, ui, waiting.isEmpty(), vm.colourblind) }
        }
        HorizontalDivider()
    }
}

/** The scrolling part of a game: the game itself, then the buttons for after it. */
@Composable
private fun Playing(ui: Ui.Playing, vm: PlayViewModel, onLeave: () -> Unit) {
    KeepScreenOn()
    val waiting = ui.waitingFor
    val canAct = waiting.isEmpty()
    val eights = if (ui.gameId == CrazyEights.id) EightsView.decode(ui.view) else null
    val dice = if (ui.gameId == LiarsDice.id) DiceView.decode(ui.view) else null
    val defuse = if (ui.gameId == Defuse.id) DefuseView.decode(ui.view) else null
    val over = eights?.over ?: dice?.let { it.winner != null } ?: defuse?.over
    // When a game ends, what to do next comes first, not below everything else.
    if (over == true) {
        if (ui.isHost) {
            Button(onClick = vm::startGame, enabled = ui.startProblem == null, modifier = Modifier.fillMaxWidth()) { Text("Play again") }
            ui.startProblem?.let { Text(it, style = MaterialTheme.typography.bodySmall) }
        } else {
            Text("The host can start another game.", style = MaterialTheme.typography.bodyMedium)
        }
    }
    eights?.let { EightsScreen(it, ui, canAct, vm::move) }
    dice?.let { DiceScreen(it, ui, canAct, vm::move) }
    defuse?.let { DefuseScreen(it, ui, canAct, vm.colourblind, move = vm::move) }
    if (over == null) ErrorText("This phone could not read the game. Make sure every phone has the same version of CLEAN Play.")
    if (defuse != null) ColourblindSwitch(vm)
    if (ui.isHost) {
        OutlinedButton(onClick = vm::endGame, modifier = Modifier.fillMaxWidth()) { Text(if (over == true) "Back to lobby" else "End game for everyone") }
    }
    OutlinedButton(onClick = onLeave, modifier = Modifier.fillMaxWidth()) { Text(if (ui.isHost) "Close game" else "Leave game") }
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
            Text("Colour labels on this phone")
            Text("Writes each colour's name next to it. Same puzzle either way.", style = MaterialTheme.typography.bodySmall)
        }
        Switch(checked = vm.colourblind, onCheckedChange = vm::updateColourblind)
    }
}

@Composable
private fun PlayerRow(player: Player, isMe: Boolean, canRemove: Boolean, onRemove: () -> Unit) {
    Row(Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f)) {
            val tags = listOfNotNull("host".takeIf { player.isHost }, "you".takeIf { isMe })
            Text(
                player.name + if (tags.isEmpty()) "" else " (${tags.joinToString(", ")})",
                fontWeight = if (isMe) FontWeight.Bold else FontWeight.Normal,
            )
            // Status is always written out in words, never shown by colour alone.
            Text(
                when {
                    !player.connected -> "Disconnected — waiting for them to rejoin"
                    player.ready -> "Ready"
                    else -> "Not ready"
                },
                style = MaterialTheme.typography.bodySmall,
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
