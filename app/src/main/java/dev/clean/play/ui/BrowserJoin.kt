package dev.clean.play.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import dev.clean.play.PlayViewModel
import dev.clean.play.Ui
import dev.clean.play.net.LocalHotspot

/**
 * Host's lobby (D-041, D-047): how everyone else gets in. They scan a code with the
 * phone camera and play in the browser; there is no other way to join. With no shared Wi-Fi, this phone can make a
 * small network of its own: one code to join it, a second to open the game.
 */
@Composable
internal fun BrowserJoinCard(browser: Ui.Browser, joinCode: String, vm: PlayViewModel) {
    var open by rememberSaveable { mutableStateOf(true) }
    val spot = browser.hotspot
    Surface(Modifier.fillMaxWidth(), shape = RoundedCornerShape(20.dp), color = MaterialTheme.colorScheme.surfaceVariant, contentColor = MaterialTheme.colorScheme.onSurface) {
        Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text("Everyone joins from their phone", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                    Soft("Scan with the camera. iPhone or Android, no app needed.")
                }
                TextButton(onClick = { open = !open }) { Text(if (open) "Hide" else "Show code") }
            }
            if (browser.vpn) {
                Surface(shape = RoundedCornerShape(14.dp), color = MaterialTheme.colorScheme.errorContainer, contentColor = MaterialTheme.colorScheme.onErrorContainer) {
                    Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text("A VPN is on", fontWeight = FontWeight.Bold)
                        Text(
                            "While a VPN app covers CLEAN Play, Android blocks other phones from reaching this game. " +
                                "Pause the VPN, or exclude CLEAN Play in the VPN app's settings, then try again.",
                            style = MaterialTheme.typography.bodyMedium,
                        )
                    }
                }
            }
            if (!open) return@Column
            // The code is in the QR address; this is for anyone who types the address instead.
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text("Join code  ${joinCode.toList().joinToString(" ")}", Modifier.weight(1f), style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                TextButton(onClick = vm::resetCode) { Text("New code") }
            }
            when (spot) {
                is LocalHotspot.State.On -> {
                    Step("1. Join this phone's Wi-Fi")
                    Qr(wifiCode(spot.name, spot.password), "Wi-Fi network ${spot.name}")
                    Soft("Network: ${spot.name}" + (spot.password?.let { "\nPassword: $it" } ?: ""), center = true)
                    Step("2. Then open the game")
                    PageCode(browser)
                    CantReach()
                    StayOpen()
                    TextButton(onClick = vm::stopHotspot, modifier = Modifier.align(Alignment.CenterHorizontally)) { Text("Turn off this phone's network") }
                }
                else -> {
                    PageCode(browser)
                    if (browser.pageUrl != null) Soft("They need to be on the same Wi-Fi as you.", center = true)
                    CantReach()
                    StayOpen()
                    when (spot) {
                        LocalHotspot.State.Starting -> Soft("Making a network…", center = true)
                        is LocalHotspot.State.Failed -> Text(spot.reason, color = MaterialTheme.colorScheme.error)
                        else -> Unit
                    }
                    if (spot != LocalHotspot.State.Starting) {
                        TextButton(onClick = vm::startHotspot, modifier = Modifier.align(Alignment.CenterHorizontally)) { Text("No shared Wi-Fi? Make one from this phone") }
                    }
                }
            }
        }
    }
}

@Composable
private fun PageCode(browser: Ui.Browser) {
    if (browser.pageUrl == null || browser.address == null) {
        browser.problem?.let { Soft(it, center = true) }
        return
    }
    Qr(browser.pageUrl, "the game page")
    Text(
        browser.address.removePrefix("http://"),
        Modifier.fillMaxWidth(),
        style = MaterialTheme.typography.titleMedium,
        fontWeight = FontWeight.Bold,
        textAlign = TextAlign.Center,
    )
}

/**
 * Android cuts off an app's network a few seconds after it leaves the screen, so browser
 * players lose the game if the host switches apps (seen on the emulator, 2026-11-20).
 */
@Composable
private fun StayOpen() {
    Text(
        "Keep this game open. Locking the phone or switching apps is fine; closing the game ends it for everyone.",
        Modifier.fillMaxWidth(),
        style = MaterialTheme.typography.bodySmall,
        fontWeight = FontWeight.Bold,
        textAlign = TextAlign.Center,
    )
}

/**
 * Newer Android blocks Chrome from local addresses until it has the Nearby devices
 * permission; the browser then shows "This site can't be reached" (owner's Galaxy S24,
 * Android 17, 2026-11-20). The page cannot say this itself because it never loads.
 */
@Composable
private fun CantReach() {
    Soft(
        "\"Site can't be reached\" on an Android? In its Settings > Apps > Chrome > Permissions, allow Nearby devices, then scan again.",
        center = true,
    )
}

@Composable
private fun Step(text: String) {
    Text(text, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
}

@Composable
private fun Soft(text: String, center: Boolean = false) {
    Text(
        text,
        Modifier.fillMaxWidth(),
        style = MaterialTheme.typography.bodyMedium,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        textAlign = if (center) TextAlign.Center else TextAlign.Start,
    )
}

/** The text phone cameras read as "join this Wi-Fi network". */
internal fun wifiCode(name: String, password: String?): String {
    fun esc(s: String) = s.replace(Regex("""([\\;,:"])"""), """\\$1""")
    return if (password == null) "WIFI:T:nopass;S:${esc(name)};;" else "WIFI:T:WPA;S:${esc(name)};P:${esc(password)};;"
}

/** A QR code, always dark on white (cameras need the contrast) with the standard margin. */
@Composable
private fun Qr(text: String, label: String, size: Dp = 220.dp) {
    val modules = remember(text) { QrCode.encode(text) }
    Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
        Canvas(Modifier.size(size).semantics { contentDescription = "QR code for $label" }) {
            val count = modules.size + 8
            val cell = this.size.minDimension / count
            drawRect(Color.White)
            for (y in modules.indices) for (x in modules.indices) {
                if (modules[y][x]) drawRect(Color.Black, Offset((x + 4) * cell, (y + 4) * cell), Size(cell + 0.5f, cell + 0.5f))
            }
        }
    }
}
