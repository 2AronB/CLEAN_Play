package dev.clean.play.ui

import android.annotation.SuppressLint
import android.graphics.Color
import android.webkit.WebResourceRequest
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.viewinterop.AndroidView

/**
 * The host's seat in a page-only game (D-043): the same page browser players see, served
 * by this phone's own web server and shown inside the app with Android's built-in WebView.
 * It may only ever show that page; any other address is refused.
 */
@SuppressLint("SetJavaScriptEnabled") // The page is the app's own, from its own server on this phone.
@Composable
internal fun HostPage(url: String, modifier: Modifier = Modifier) {
    val origin = url.substringBefore("/#").removeSuffix("/")
    AndroidView(
        modifier = modifier,
        factory = { context ->
            WebView(context).apply {
                settings.javaScriptEnabled = true
                settings.domStorageEnabled = true
                settings.allowFileAccess = false
                settings.allowContentAccess = false
                setBackgroundColor(Color.TRANSPARENT)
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
