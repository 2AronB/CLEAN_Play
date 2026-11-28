package dev.clean.play.ui

import android.annotation.SuppressLint
import android.content.Context
import android.graphics.Color
import android.os.VibrationEffect
import android.os.VibratorManager
import android.webkit.JavascriptInterface
import android.webkit.WebResourceRequest
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.viewinterop.AndroidView

/**
 * The host's seat in a page-only game (D-043): the same page browser players see, served
 * by this phone's own web server and shown inside the app with Android's built-in WebView.
 * It may only ever show that page; any other address is refused.
 *
 * [cues] is the host's sound-and-vibration switch (D-054). Android's WebView cannot vibrate
 * by itself, so the page asks the app through [CueBridge], which can only ever make a short buzz.
 */
@SuppressLint("SetJavaScriptEnabled") // The page is the app's own, from its own server on this phone.
@Composable
internal fun HostPage(url: String, cues: Boolean, modifier: Modifier = Modifier) {
    val origin = url.substringBefore("/#").removeSuffix("/")
    val bridge = remember { CueBridge() }
    bridge.on = cues
    AndroidView(
        modifier = modifier,
        factory = { context ->
            bridge.context = context.applicationContext
            WebView(context).apply {
                settings.javaScriptEnabled = true
                settings.domStorageEnabled = true
                settings.allowFileAccess = false
                settings.allowContentAccess = false
                // The page's own short tones may play without a tap first, as in a game app.
                settings.mediaPlaybackRequiresUserGesture = false
                setBackgroundColor(Color.TRANSPARENT)
                addJavascriptInterface(bridge.self(), "CleanHost")
                webViewClient = object : WebViewClient() {
                    override fun shouldOverrideUrlLoading(view: WebView, request: WebResourceRequest): Boolean =
                        !request.url.toString().startsWith(origin)
                }
                loadUrl(url)
            }
        },
        update = { view -> if (view.url != url) view.loadUrl(url) },
        onRelease = { it.destroy() },
    )
}

/** What the host's page may ask of the app: whether cues are on, and a short buzz. Nothing else. */
internal class CueBridge {
    @Volatile var on = true
    @Volatile var context: Context? = null

    /** This object, typed for lint (it cannot see through Compose's remember). */
    fun self(): CueBridge = this

    @JavascriptInterface
    fun cues(): Boolean = on

    /** [pattern] is buzz and pause lengths in milliseconds, "60,60,60"; at most 9 parts of 1 s. */
    @JavascriptInterface
    fun vibrate(pattern: String) {
        if (!on) return
        val timings = CueBridge.timings(pattern) ?: return
        val manager = context?.getSystemService(VibratorManager::class.java) ?: return
        manager.defaultVibrator.takeIf { it.hasVibrator() }?.vibrate(VibrationEffect.createWaveform(timings, -1))
    }

    companion object {
        /** Android's waveform starts with a pause: "60,60,60" becomes 0, 60, 60, 60. Null if not a short pattern. */
        fun timings(pattern: String): LongArray? {
            val parts = pattern.split(',').map { it.trim().toLongOrNull() ?: return null }
            if (parts.isEmpty() || parts.size > 9 || parts.any { it !in 1..1000 }) return null
            return (listOf(0L) + parts).toLongArray()
        }
    }
}
