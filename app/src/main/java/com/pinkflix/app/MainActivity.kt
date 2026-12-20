package com.pinkflix.app

import android.annotation.SuppressLint
import android.graphics.Bitmap
import android.net.Uri
import android.os.Bundle
import android.webkit.CookieManager
import android.webkit.WebChromeClient
import android.webkit.WebResourceRequest
import android.webkit.WebResourceError
import android.webkit.WebResourceResponse
import android.webkit.WebSettings
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowBack
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import coil.compose.AsyncImage
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.jsoup.Jsoup
import java.io.ByteArrayInputStream
import java.net.URLEncoder

private const val LORD_FILM = "https://lordfilm26-kino56.lat/"
private val Night = Color(0xFF09070B)
private val Panel = Color(0xFF19141D)
private val Pink = Color(0xFFF542A6)
private val Soft = Color(0xFFB7AEBB)

private data class Film(val title: String, val url: String, val poster: String)

private val blockedAdHosts = listOf(
    "doubleclick.net", "googlesyndication.com", "googleadservices.com",
    "adservice.google.", "googletagmanager.com", "adnxs.com", "taboola.com",
    "outbrain.com", "popads.net", "popcash.net", "propellerads.com",
    "adsterra.com", "exoclick.com", "trafficjunky.net", " yandex.ru/ads"
)

private const val PLAYER_ONLY_SCRIPT = """
(function () {
  if (window.__pinkflixPlayerIsolationInstalled) return;
  window.__pinkflixPlayerIsolationInstalled = true;
  var adPattern = /(doubleclick|googlesyndication|googleadservices|taboola|outbrain|popads|popcash|propellerads|adsterra|exoclick|trafficjunky|banner|adserver|ads-)/i;
  var playerPattern = /(player|embed|video|serial|film|cdn|stream|kodik|alloha|collaps|videocdn|hdvb|bazon|iframe)/i;
  function srcOf(el) {
    return el.getAttribute('src') || el.getAttribute('data-src') ||
      el.getAttribute('data-lazy-src') || el.getAttribute('data-original') || '';
  }
  function isolatePlayer() {
    if (!document.body) return false;
    var nodes = Array.prototype.slice.call(document.querySelectorAll('iframe, video'));
    var candidates = nodes.filter(function(el) {
      var src = srcOf(el);
      if (!src || adPattern.test(src)) return false;
      var r = el.getBoundingClientRect();
      var w = Math.max(r.width, parseInt(el.getAttribute('width') || '0', 10) || 0);
      var h = Math.max(r.height, parseInt(el.getAttribute('height') || '0', 10) || 0);
      return (w >= 180 && h >= 90) || playerPattern.test(src) ||
        playerPattern.test(el.id || '') || playerPattern.test(String(el.className || ''));
    });
    if (!candidates.length) return false;
    candidates.sort(function(a,b) {
      var ar=a.getBoundingClientRect(), br=b.getBoundingClientRect();
      var ap=playerPattern.test(srcOf(a)) ? 100000 : 0;
      var bp=playerPattern.test(srcOf(b)) ? 100000 : 0;
      return (bp+br.width*br.height)-(ap+ar.width*ar.height);
    });
    var target = candidates[0];
    // Keep the actual iframe/video node in the same WebView so its cookies/session survive.
    document.body.replaceChildren(target);
    var root = document.documentElement;
    root.style.cssText = 'background:#000!important;margin:0!important;padding:0!important;width:100%!important;height:100%!important;overflow:hidden!important;';
    document.body.style.cssText = 'background:#000!important;margin:0!important;padding:0!important;width:100%!important;height:100%!important;overflow:hidden!important;';
    target.style.cssText = 'display:block!important;visibility:visible!important;opacity:1!important;position:absolute!important;inset:0!important;width:100%!important;height:100%!important;max-width:100%!important;max-height:100%!important;border:0!important;margin:0!important;padding:0!important;';
    return true;
  }
  var attempts=0;
  var timer=setInterval(function(){ attempts++; if(isolatePlayer() || attempts>=60) clearInterval(timer); },500);
  var observer=new MutationObserver(function(){ if(document.body && document.body.children.length>1) isolatePlayer(); });
  if(document.documentElement) observer.observe(document.documentElement,{childList:true,subtree:true,attributes:true,attributeFilter:['src','data-src','data-lazy-src','class','style']});
  setTimeout(function(){observer.disconnect();},60000);
  isolatePlayer();
})();
"""

private fun isAdUrl(url: String): Boolean {
    val lower = url.lowercase()
    return blockedAdHosts.any { it.trim() in lower } ||
        lower.contains("/ads/") || lower.contains("/advert/") ||
        lower.contains("banner-") || lower.contains("popup")
}

private suspend fun loadFilms(search: String): List<Film> = withContext(Dispatchers.IO) {
    val target = if (search.isBlank()) LORD_FILM else
        LORD_FILM + "?do=search&subaction=search&story=" + URLEncoder.encode(search, "UTF-8")
    val doc = Jsoup.connect(target)
        .userAgent("Mozilla/5.0 (Linux; Android 10) AppleWebKit/537.36 Chrome/120 Mobile Safari/537.36")
        .timeout(18000)
        .followRedirects(true)
        .get()

    val found = LinkedHashMap<String, Film>()
    val selectors = listOf(
        ".shortstory a[href]", ".movie-item a[href]", ".th-item a[href]",
        ".movie a[href]", ".poster a[href]", ".card a[href]", "article a[href]",
        ".film a[href]", ".content a[href]", "a[href]"
    )
    for (selector in selectors) {
        for (a in doc.select(selector)) {
            val href = a.absUrl("href")
            if (!href.startsWith("http") || !href.contains("lordfilm26-kino56.lat")) continue
            if (href == LORD_FILM || href.contains("do=search") || href.contains("#")) continue
            val img = a.selectFirst("img") ?: a.parent()?.selectFirst("img")
            val title = (a.attr("title").ifBlank { img?.attr("alt").orEmpty() }
                .ifBlank { a.text() }).trim()
            val poster = img?.let { image ->
                val raw = listOf("data-src", "data-original", "src").firstNotNullOfOrNull { key ->
                    image.attr(key).takeIf { value -> value.isNotBlank() }
                }.orEmpty()
                when {
                    raw.startsWith("http") -> raw
                    raw.startsWith("//") -> "https:$raw"
                    raw.isNotBlank() -> LORD_FILM + raw.trimStart('/')
                    else -> ""
                }
            }.orEmpty()
            if (title.length < 2 || title.length > 130) continue
            if (title.lowercase() in listOf("войти", "регистрация", "главная", "контакты", "правообладателям")) continue
            if (found.size < 80) found.putIfAbsent(href, Film(title, href, poster))
        }
        if (found.size >= 12) break
    }
    found.values.toList()
}


private suspend fun resolvePlayerUrls(filmUrl: String): List<String> = withContext(Dispatchers.IO) {
    val doc = Jsoup.connect(filmUrl)
        .userAgent("Mozilla/5.0 (Linux; Android 10) AppleWebKit/537.36 Chrome/131.0.0.0 Mobile Safari/537.36")
        .referrer(LORD_FILM).timeout(25000).followRedirects(true).get()
    val candidates = LinkedHashMap<String, Int>()
    val selectors = listOf("iframe[src]", "iframe[data-src]", "iframe[data-lazy-src]", "iframe[data-original]", "video source[src]", "video[src]")
    for (selector in selectors) for (element in doc.select(selector)) {
        val key = listOf("src", "data-src", "data-lazy-src", "data-original").firstOrNull { element.attr(it).isNotBlank() } ?: continue
        val absolute = runCatching { java.net.URI(filmUrl).resolve(element.attr(key).trim()).toString() }.getOrDefault("")
        if (!(absolute.startsWith("https://") || absolute.startsWith("http://")) || isAdUrl(absolute)) continue
        val host = runCatching { Uri.parse(absolute).host.orEmpty().lowercase() }.getOrDefault("")
        if (host.isBlank() || host == Uri.parse(filmUrl).host?.lowercase()) continue
        val hint = (element.attr("id") + " " + element.attr("class") + " " + absolute).lowercase()
        val score = (if (hint.contains("player") || hint.contains("video") || hint.contains("embed")) 100 else 0) +
            (if ((element.attr("width").toIntOrNull() ?: 0) >= 300 || (element.attr("height").toIntOrNull() ?: 0) >= 200) 20 else 0) +
            (if (absolute.startsWith("https://")) 5 else 0)
        candidates[absolute] = maxOf(candidates[absolute] ?: Int.MIN_VALUE, score)
    }
    candidates.entries.sortedByDescending { it.value }.map { it.key }.take(12)
}

class MainActivity : ComponentActivity() {
    @OptIn(ExperimentalFoundationApi::class)
    @SuppressLint("SetJavaScriptEnabled")
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent {
            var query by remember { mutableStateOf("") }
            var films by remember { mutableStateOf<List<Film>>(emptyList()) }
            var selected by remember { mutableStateOf<Film?>(null) }
            var playerUrls by remember { mutableStateOf<List<String>>(emptyList()) }
            var playerIndex by remember { mutableIntStateOf(0) }
            var playerLoading by remember { mutableStateOf(false) }
            var playerError by remember { mutableStateOf<String?>(null) }
            var loading by remember { mutableStateOf(false) }
            var error by remember { mutableStateOf<String?>(null) }
            var reloadKey by remember { mutableIntStateOf(0) }
            val scope = rememberCoroutineScope()
            val keyboard = LocalSoftwareKeyboardController.current

            fun refresh(search: String = query) {
                scope.launch {
                    loading = true
                    error = null
                    try {
                        films = loadFilms(search)
                        if (films.isEmpty()) error = "Не удалось получить каталог. Попробуйте обновить страницу или изменить запрос."
                    } catch (e: Exception) {
                        error = "Не удалось загрузить каталог. Проверьте подключение и повторите попытку."
                    } finally {
                        loading = false
                    }
                }
            }

            LaunchedEffect(Unit) { refresh("") }
            LaunchedEffect(selected?.url) {
                val film = selected ?: return@LaunchedEffect
                playerUrls = emptyList()
                playerIndex = 0
                playerError = null
                playerLoading = true
                try {
                    // Open only the provider embed, never the full film page.
                    val embeds = resolvePlayerUrls(film.url)
                    if (embeds.isEmpty()) playerError = "На странице фильма не найден адрес видеоплеера."
                    else playerUrls = embeds
                } catch (_: Exception) {
                    playerError = "Не удалось определить адрес видеоплеера. Попробуйте другой материал."
                } finally {
                    playerLoading = false
                }
            }
            BackHandler(enabled = selected != null) { selected = null }

            MaterialTheme(colorScheme = darkColorScheme(
                background = Night, surface = Panel, primary = Pink,
                onBackground = Color.White, onSurface = Color.White
            )) {
                Column(Modifier.fillMaxSize().background(Night)) {
                    Row(
                        Modifier.fillMaxWidth().padding(horizontal = 18.dp, vertical = 14.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        if (selected != null) {
                            IconButton(onClick = { selected = null }) {
                                Icon(Icons.Default.ArrowBack, "Назад", tint = Color.White)
                            }
                        } else {
                            Box(
                                Modifier.size(44.dp).clip(RoundedCornerShape(14.dp)).background(
                                    Brush.linearGradient(listOf(Pink, Color(0xFF81165D)))
                                ),
                                contentAlignment = Alignment.Center
                            ) { Icon(Icons.Default.PlayArrow, null, tint = Color.White, modifier = Modifier.size(30.dp)) }
                        }
                        Spacer(Modifier.width(11.dp))
                        Column(Modifier.weight(1f)) {
                            Text("PINKFLIX", color = Color.White, fontSize = 22.sp, fontWeight = FontWeight.Black, letterSpacing = 1.3.sp)
                            Text(if (selected == null) "КИНОТЕАТР" else "ПРОСМОТР", color = Pink, fontSize = 9.sp, fontWeight = FontWeight.Bold, letterSpacing = 1.6.sp)
                        }
                        if (selected == null) {
                            IconButton(onClick = { refresh() }, enabled = !loading) {
                                Icon(Icons.Default.Refresh, "Обновить", tint = Color.White)
                            }
                        }
                    }

                    if (selected == null) {
                        Row(
                            Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 5.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            OutlinedTextField(
                                value = query,
                                onValueChange = { query = it },
                                modifier = Modifier.weight(1f),
                                placeholder = { Text("Найти фильм или сериал", color = Soft, fontSize = 13.sp) },
                                singleLine = true,
                                shape = RoundedCornerShape(15.dp),
                                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                                keyboardActions = KeyboardActions(onSearch = { refresh(); keyboard?.hide() }),
                                colors = OutlinedTextFieldDefaults.colors(
                                    focusedBorderColor = Pink, unfocusedBorderColor = Panel,
                                    focusedTextColor = Color.White, unfocusedTextColor = Color.White,
                                    cursorColor = Pink, focusedContainerColor = Panel, unfocusedContainerColor = Panel
                                )
                            )
                            Spacer(Modifier.width(8.dp))
                            FilledIconButton(
                                onClick = { refresh(); keyboard?.hide() },
                                colors = IconButtonDefaults.filledIconButtonColors(containerColor = Pink)
                            ) { Icon(Icons.Default.Search, "Поиск", tint = Color.White) }
                        }
                        Row(
                            Modifier.fillMaxWidth().padding(horizontal = 18.dp, vertical = 14.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(Modifier.weight(1f)) {
                                Text(if (query.isBlank()) "СМОТРИТЕ СЕЙЧАС" else "РЕЗУЛЬТАТЫ ПОИСКА", color = Color.White, fontSize = 17.sp, fontWeight = FontWeight.ExtraBold)
                                Text("Фильмы и сериалы", color = Soft, fontSize = 11.sp)
                            }
                            if (loading) CircularProgressIndicator(Modifier.size(20.dp), color = Pink, strokeWidth = 2.dp)
                        }
                        if (error != null && films.isEmpty()) {
                            Column(Modifier.fillMaxWidth().weight(1f).padding(28.dp), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center) {
                                Text(error!!, color = Soft, fontSize = 14.sp)
                                Spacer(Modifier.height(14.dp))
                                Button(onClick = { refresh() }, colors = ButtonDefaults.buttonColors(containerColor = Pink)) { Text("Повторить") }
                            }
                        } else {
                            LazyVerticalGrid(
                                columns = GridCells.Fixed(2),
                                modifier = Modifier.fillMaxSize(),
                                contentPadding = PaddingValues(start = 14.dp, end = 14.dp, bottom = 24.dp),
                                horizontalArrangement = Arrangement.spacedBy(12.dp),
                                verticalArrangement = Arrangement.spacedBy(15.dp)
                            ) {
                                items(films, key = { it.url }) { film ->
                                    Column(Modifier.fillMaxWidth().clickable { selected = film }) {
                                        Box(
                                            Modifier.fillMaxWidth().aspectRatio(0.69f).clip(RoundedCornerShape(15.dp)).background(Panel),
                                            contentAlignment = Alignment.Center
                                        ) {
                                            if (film.poster.isNotBlank()) {
                                                AsyncImage(model = film.poster, contentDescription = film.title, modifier = Modifier.fillMaxSize())
                                            } else {
                                                Icon(Icons.Default.PlayArrow, null, tint = Pink, modifier = Modifier.size(48.dp))
                                            }
                                            Box(Modifier.align(Alignment.BottomEnd).padding(8.dp).size(34.dp).clip(RoundedCornerShape(50)).background(Pink), contentAlignment = Alignment.Center) {
                                                Icon(Icons.Default.PlayArrow, null, tint = Color.White)
                                            }
                                        }
                                        Spacer(Modifier.height(8.dp))
                                        Text(film.title, color = Color.White, fontSize = 13.sp, fontWeight = FontWeight.SemiBold, maxLines = 2, overflow = TextOverflow.Ellipsis)
                                    }
                                }
                            }
                        }
                    } else {
                        val film = selected!!
                        Column(Modifier.fillMaxSize().padding(horizontal = 16.dp)) {
                            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(bottom = 14.dp)) {
                                if (film.poster.isNotBlank()) {
                                    AsyncImage(model = film.poster, contentDescription = film.title,
                                        modifier = Modifier.size(width = 76.dp, height = 108.dp).clip(RoundedCornerShape(12.dp)))
                                }
                                Spacer(Modifier.width(14.dp))
                                Column(Modifier.weight(1f)) {
                                    Text(film.title, color = Color.White, fontSize = 18.sp, fontWeight = FontWeight.Bold,
                                        maxLines = 3, overflow = TextOverflow.Ellipsis)
                                    Spacer(Modifier.height(6.dp))
                                    Text("СМОТРИТЕ В PINKFLIX", color = Pink, fontSize = 10.sp, fontWeight = FontWeight.Bold, letterSpacing = 1.sp)
                                }
                            }
                            Box(Modifier.fillMaxWidth().aspectRatio(16f / 9f).clip(RoundedCornerShape(18.dp)).background(Color.Black),
                                contentAlignment = Alignment.Center) {
                                when {
                                    playerLoading -> CircularProgressIndicator(color = Pink)
                                    playerError != null -> Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.padding(22.dp)) { Text(playerError!!, color = Soft, fontSize = 13.sp) }
                                    playerUrls.getOrNull(playerIndex) != null -> AndroidView(
                                        modifier = Modifier.fillMaxSize(),
                                        factory = { context ->
                                            WebView(context).apply {
                                                settings.javaScriptEnabled = true
                                                settings.domStorageEnabled = true
                                                settings.databaseEnabled = true
                                                settings.userAgentString = "Mozilla/5.0 (Linux; Android 10; K) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/131.0.0.0 Mobile Safari/537.36"
                                                settings.loadsImagesAutomatically = true
                                                settings.mediaPlaybackRequiresUserGesture = false
                                                settings.javaScriptCanOpenWindowsAutomatically = false
                                                settings.setSupportMultipleWindows(false)
                                                settings.cacheMode = WebSettings.LOAD_DEFAULT
                                                CookieManager.getInstance().setAcceptCookie(true)
                                                CookieManager.getInstance().setAcceptThirdPartyCookies(this, true)
                                                webChromeClient = WebChromeClient()
                                                webViewClient = object : WebViewClient() {
                                                    override fun onPageFinished(view: WebView, url: String) { super.onPageFinished(view, url) }
                                                    override fun onReceivedError(view: WebView, request: WebResourceRequest, error: WebResourceError) {
                                                        super.onReceivedError(view, request, error)
                                                        if (request.isForMainFrame) scope.launch {
                                                            if (playerIndex < playerUrls.lastIndex) playerIndex += 1
                                                            else playerError = "Не удалось открыть найденные видеоплееры. Возможно, видеохостинг временно недоступен."
                                                        }
                                                    }
                                                    override fun shouldInterceptRequest(view: WebView, request: WebResourceRequest): WebResourceResponse? {
                                                        return if (isAdUrl(request.url.toString())) WebResourceResponse("text/plain", "utf-8", ByteArrayInputStream(ByteArray(0)))
                                                        else super.shouldInterceptRequest(view, request)
                                                    }
                                                    override fun shouldOverrideUrlLoading(view: WebView, request: WebResourceRequest): Boolean {
                                                        return request.url.scheme !in listOf("http", "https")
                                                    }
                                                }
                                                tag = playerUrls[playerIndex]
                                                loadUrl(playerUrls[playerIndex], mapOf("Referer" to film.url))
                                            }
                                        },
                                        update = { view ->
                                            if (view.tag != playerUrls[playerIndex]) {
                                                view.tag = playerUrls[playerIndex]
                                                view.loadUrl(playerUrls[playerIndex], mapOf("Referer" to film.url))
                                            }
                                        }
                                    )
                                    else -> Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.padding(22.dp)) {
                                        Icon(Icons.Default.PlayArrow, null, tint = Pink, modifier = Modifier.size(42.dp))
                                        Spacer(Modifier.height(8.dp))
                                        Text(playerError ?: "Плеер пока недоступен", color = Soft, fontSize = 13.sp)
                                    }
                                }
                            }
                            Spacer(Modifier.height(16.dp))
                            Text("ПРИЯТНОГО ПРОСМОТРА", color = Pink, fontSize = 11.sp, fontWeight = FontWeight.Bold, letterSpacing = 1.2.sp)
                            Text("В приложении открывается встроенный плеер источника, без страницы каталога сайта. Чтобы вернуться к каталогу, нажмите стрелку назад.",
                                color = Soft, fontSize = 12.sp, modifier = Modifier.padding(top = 6.dp))
                        }
                    }
                }
            }
        }
    }
}
