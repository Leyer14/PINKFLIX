package com.pinkflix.app

import android.annotation.SuppressLint
import android.os.Bundle
import android.webkit.CookieManager
import android.webkit.WebChromeClient
import android.webkit.WebSettings
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowBack
import androidx.compose.material.icons.filled.ArrowForward
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.platform.LocalContext
import android.content.Context
import java.net.URLEncoder

private const val LORD_FILM = "https://lordfilm26-kino56.lat/"
private val Night = Color(0xFF09070B)
private val Panel = Color(0xFF19141D)
private val Pink = Color(0xFFF542A6)
private val Soft = Color(0xFFB7AEBB)

class MainActivity : ComponentActivity() {
    @SuppressLint("SetJavaScriptEnabled")
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent {
            var query by remember { mutableStateOf("") }
            var currentUrl by remember { mutableStateOf(LORD_FILM) }
            var pageTitle by remember { mutableStateOf("LordFilm") }
            var canGoBack by remember { mutableStateOf(false) }
            var webView by remember { mutableStateOf<WebView?>(null) }
            var loading by remember { mutableStateOf(true) }
            val keyboard = LocalSoftwareKeyboardController.current

            fun search() {
                val q = query.trim()
                if (q.isNotEmpty()) {
                    // LordFilm/DLE-style site search. The site's own pages and player stay inside this app.
                    currentUrl = LORD_FILM + "?do=search&subaction=search&story=" + URLEncoder.encode(q, "UTF-8")
                    webView?.loadUrl(currentUrl)
                    keyboard?.hide()
                }
            }

            BackHandler(enabled = canGoBack) {
                webView?.goBack()
            }

            MaterialTheme(colorScheme = darkColorScheme(background = Night, surface = Panel, primary = Pink)) {
                Column(Modifier.fillMaxSize().background(Night)) {
                    Row(
                        Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 12.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Box(
                            Modifier.size(42.dp).background(
                                Brush.linearGradient(listOf(Pink, Color(0xFF81165D))),
                                RoundedCornerShape(13.dp)
                            ),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(Icons.Default.PlayArrow, null, tint = Color.White, modifier = Modifier.size(30.dp))
                        }
                        Spacer(Modifier.width(10.dp))
                        Column(Modifier.weight(1f)) {
                            Text("PINKFLIX", color = Color.White, fontSize = 21.sp, fontWeight = FontWeight.Black, letterSpacing = 1.2.sp)
                            Text("ЕДИНСТВЕННЫЙ ИСТОЧНИК • LORDFILM", color = Pink, fontSize = 8.sp, fontWeight = FontWeight.Bold)
                        }
                        IconButton(onClick = { webView?.reload() }) {
                            Icon(Icons.Default.Refresh, null, tint = Color.White)
                        }
                    }
                    Row(
                        Modifier.fillMaxWidth().padding(horizontal = 14.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        OutlinedTextField(
                            value = query,
                            onValueChange = { query = it },
                            modifier = Modifier.weight(1f),
                            placeholder = { Text("Название фильма или сериала", color = Soft, fontSize = 13.sp) },
                            singleLine = true,
                            shape = RoundedCornerShape(14.dp),
                            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                            keyboardActions = KeyboardActions(onSearch = { search() }),
                            colors = OutlinedTextFieldDefaults.colors(
                                focusedBorderColor = Pink, unfocusedBorderColor = Panel,
                                focusedTextColor = Color.White, unfocusedTextColor = Color.White,
                                cursorColor = Pink, focusedContainerColor = Panel, unfocusedContainerColor = Panel
                            )
                        )
                        Spacer(Modifier.width(8.dp))
                        FilledIconButton(onClick = { search() }, colors = IconButtonDefaults.filledIconButtonColors(containerColor = Pink)) {
                            Icon(Icons.Default.ArrowForward, contentDescription = "Искать", tint = Color.White)
                        }
                    }
                    Row(
                        Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(pageTitle, color = Color.White, fontSize = 11.sp, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f), maxLines = 1)
                        if (loading) {
                            CircularProgressIndicator(Modifier.size(15.dp), color = Pink, strokeWidth = 2.dp)
                        }
                    }
                    AndroidView(
                        modifier = Modifier.fillMaxSize(),
                        factory = { context ->
                            WebView(context).apply {
                                settings.javaScriptEnabled = true
                                settings.domStorageEnabled = true
                                settings.loadsImagesAutomatically = true
                                settings.mediaPlaybackRequiresUserGesture = false
                                settings.javaScriptCanOpenWindowsAutomatically = true
                                settings.setSupportMultipleWindows(true)
                                settings.cacheMode = WebSettings.LOAD_DEFAULT
                                CookieManager.getInstance().setAcceptCookie(true)
                                CookieManager.getInstance().setAcceptThirdPartyCookies(this, true)
                                webChromeClient = WebChromeClient()
                                webViewClient = object : WebViewClient() {
                                    override fun onPageStarted(view: WebView, url: String, favicon: android.graphics.Bitmap?) {
                                        currentUrl = url
                                        loading = true
                                        canGoBack = view.canGoBack()
                                    }
                                    override fun onPageFinished(view: WebView, url: String) {
                                        currentUrl = url
                                        pageTitle = view.title?.takeIf { it.isNotBlank() } ?: "LordFilm"
                                        loading = false
                                        canGoBack = view.canGoBack()
                                    }
                                }
                                webView = this
                                loadUrl(LORD_FILM)
                            }
                        },
                        update = { view -> if (view.url != currentUrl && currentUrl.startsWith("https://")) view.loadUrl(currentUrl) }
                    )
                }
            }
        }
    }

    override fun onDestroy() {
        // WebView is released with the Activity lifecycle.
        super.onDestroy()
    }
}
