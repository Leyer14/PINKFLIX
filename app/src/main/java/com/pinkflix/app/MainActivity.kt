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
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.platform.LocalContext
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.BorderStroke
import androidx.compose.animation.animateContentSize
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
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
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Movie
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.FavoriteBorder
import androidx.compose.material.icons.filled.Bookmark
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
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
private data class PlayerSource(val url: String, val referer: String, val label: String, val score: Int = 0)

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

@Volatile private var activeLordFilm = LORD_FILM

private suspend fun loadFilms(search: String): List<Film> = withContext(Dispatchers.IO) {
    // Follow LordFilm mirror redirects and remember the final working host.
    val base = activeLordFilm
    val target = if (search.isBlank()) base else
        base.trimEnd('/') + "/?do=search&subaction=search&story=" + URLEncoder.encode(search, "UTF-8")
    val doc = Jsoup.connect(target)
        .userAgent("Mozilla/5.0 (Linux; Android 10; K) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/131.0.0.0 Mobile Safari/537.36")
        .referrer(base)
        .header("Accept", "text/html,application/xhtml+xml,application/xml;q=0.9,image/avif,image/webp,*/*;q=0.8")
        .header("Accept-Language", "ru-RU,ru;q=0.9,en-US;q=0.7,en;q=0.6")
        .header("Cache-Control", "no-cache")
        .timeout(30000)
        .followRedirects(true)
        .get()

    val finalUrl = doc.location().ifBlank { target }
    val finalUri = java.net.URI(finalUrl)
    val finalHost = finalUri.host?.lowercase().orEmpty()
    val originalHost = runCatching { java.net.URI(base).host?.lowercase().orEmpty() }.getOrDefault("")
    val allowedHosts = setOf(finalHost, originalHost).filter { it.isNotBlank() }.toSet()
    val origin = finalUri.scheme + "://" + finalUri.rawAuthority + "/"
    activeLordFilm = origin

    val found = LinkedHashMap<String, Film>()
    val selectors = listOf(
        ".shortstory a[href]", ".shortstory-title a[href]", ".movie-item a[href]",
        ".th-item a[href]", ".movie a[href]", ".poster a[href]", ".card a[href]",
        "article a[href]", ".film a[href]", ".content a[href]", ".movie-title[href]", "a[href]"
    )
    for (selector in selectors) {
        for (a in doc.select(selector)) {
            val href = runCatching { java.net.URI(finalUrl).resolve(a.attr("href").trim()).toString() }.getOrDefault("")
            val uri = runCatching { java.net.URI(href) }.getOrNull() ?: continue
            if (uri.scheme !in listOf("http", "https") || uri.host?.lowercase() !in allowedHosts) continue
            if (uri.path.isNullOrBlank() || uri.path == "/" || href.contains("do=search") || href.contains("#")) continue
            val img = a.selectFirst("img") ?: a.parent()?.selectFirst("img") ?: a.parent()?.parent()?.selectFirst("img")
            val titleContainer = a.parents().firstOrNull { it.select("h1,h2,h3,.movie-title,.shortstory-title,.title").isNotEmpty() }
            val headingTitle = titleContainer?.selectFirst("h1,h2,h3,.movie-title,.shortstory-title,.title")?.text().orEmpty()
            val title = (a.attr("title").ifBlank { a.attr("data-title") }
                .ifBlank { headingTitle }.ifBlank { img?.attr("alt").orEmpty() }
                .ifBlank { a.text() }.ifBlank { a.parent()?.text().orEmpty() })
                .replace(Regex("\\s+"), " ").trim()
            val poster = img?.let { image ->
                val raw = listOf("data-src", "data-original", "data-lazy-src", "src").firstNotNullOfOrNull { key ->
                    image.attr(key).takeIf { value -> value.isNotBlank() }
                }.orEmpty()
                if (raw.isBlank() || raw.startsWith("data:")) "" else
                    runCatching { java.net.URI(finalUrl).resolve(raw).toString() }.getOrDefault("")
            }.orEmpty()
            if (title.length < 2 || title.length > 130) continue
            if (title.lowercase() in listOf("войти", "регистрация", "главная", "контакты", "правообладателям")) continue
            if (found.size < 100) found.putIfAbsent(href, Film(title, href, poster))
        }
        if (found.size >= 12) break
    }
    found.values.toList()
}


private suspend fun resolvePlayerUrls(filmUrl: String, filmTitle: String): List<PlayerSource> = withContext(Dispatchers.IO) {
    val userAgent = "Mozilla/5.0 (Linux; Android 10; K) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/131.0.0.0 Mobile Safari/537.36"
    val candidates = LinkedHashMap<String, PlayerSource>()
    val socialHosts = setOf("vk.com", "www.vk.com", "m.vk.com", "ok.ru", "www.ok.ru",
        "facebook.com", "www.facebook.com", "youtube.com", "www.youtube.com",
        "t.me", "telegram.me", "instagram.com", "www.instagram.com")
    val forbiddenPaths = listOf("/login", "/feed", "/groups", "/club", "/id", "/join", "/registration")

    fun addCandidate(rawValue: String, base: String, referer: String, label: String, score: Int, explicitPlayer: Boolean) {
        val raw = rawValue.trim().replace("&amp;", "&").replace("\\/", "/")
            .trim('"', '\'', '(', ')', '[', ']', ',')
        if (raw.isBlank() || raw.startsWith("javascript:", true) || raw.startsWith("data:", true) || isAdUrl(raw)) return
        val absolute = runCatching { java.net.URI(base).resolve(raw).toString() }.getOrDefault("")
        if (!(absolute.startsWith("https://", true) || absolute.startsWith("http://", true)) || isAdUrl(absolute)) return
        val uri = runCatching { java.net.URI(absolute) }.getOrNull() ?: return
        val host = uri.host?.lowercase().orEmpty()
        val path = uri.path?.lowercase().orEmpty()
        val baseHost = runCatching { java.net.URI(base).host?.lowercase().orEmpty() }.getOrDefault("")
        if (host.isBlank()) return
        // Some mirrors host their player on the same domain as the movie page.
        // Permit same-host URLs only when the path or explicit markup identifies a player.
        val sameHostPlayer = host == baseHost &&
            (listOf("/embed", "/player", "/video", "/stream", "/iframe", "video_ext.php").any { path.contains(it) } ||
             explicitPlayer)
        if (host == baseHost && !sameHostPlayer) return
        if (host in socialHosts) {
            val validVkEmbed = host.endsWith("vk.com") && (path.endsWith("/video_ext.php") || path.startsWith("/video"))
            if (!validVkEmbed) return
        }
        if (forbiddenPaths.any { path == it || path.startsWith("$it/") }) return
        val playerPath = listOf("/embed", "/player", "/video", "/stream", "/iframe", "video_ext.php").any { path.contains(it) }
        val playerHost = listOf("nextembed", "kodik", "alloha", "collaps", "videocdn", "hdvb", "bazon").any { host.contains(it) }
        if (!explicitPlayer && !playerPath && !playerHost) return
        val clean = uri.toASCIIString()
        val newScore = score + if (playerPath || playerHost) 40 else 0
        val old = candidates[clean]
        if (old == null || newScore > old.score) candidates[clean] = PlayerSource(clean, referer, label, newScore)
    }

    fun parsePlayerPage(html: org.jsoup.nodes.Document, pageUrl: String, referer: String, label: String, priority: Int) {
        val frameSelectors = listOf("iframe[src]", "iframe[data-src]", "iframe[data-lazy-src]", "iframe[data-original]",
            "video source[src]", "video[src]", "object[data]")
        for (selector in frameSelectors) for (element in html.select(selector)) {
            val raw = listOf("src", "data-src", "data-lazy-src", "data-original", "data")
                .firstNotNullOfOrNull { key -> element.attr(key).takeIf { it.isNotBlank() } } ?: continue
            val hint = (element.attr("id") + " " + element.attr("class") + " " + raw).lowercase()
            val explicit = listOf("player", "video", "embed", "film", "serial", "stream").any { hint.contains(it) }
            addCandidate(raw, pageUrl, referer, label, priority + if (explicit) 60 else 10, explicit)
        }
        val alternateSelectors = listOf("[data-player]", "[data-embed]", "[data-video]", "[data-url]", "[data-src]")
        for (element in html.select(alternateSelectors.joinToString(","))) {
            val hint = (element.text() + " " + element.attr("id") + " " + element.attr("class") + " " + element.attributes()).lowercase()
            val explicit = listOf("плеер", "player", "смотреть", "видео", "online", "embed", "video").any { hint.contains(it) }
            if (!explicit) continue
            for (key in listOf("data-player", "data-embed", "data-video", "data-url", "data-src")) {
                val value = element.attr(key)
                if (value.isBlank()) continue
                val matches = Regex("""(?i)(https?://[^"'\\s<>]+|//[a-z0-9.-]+\\.[a-z]{2,}/[^"'\\s<>]*)""").findAll(value)
                for (match in matches) addCandidate(match.value, pageUrl, referer, label, priority + 50, true)
                if (value.startsWith("http", true) || value.startsWith("//") || value.startsWith("/"))
                    addCandidate(value, pageUrl, referer, label, priority + 50, true)
            }
        }
        val scriptPattern = Regex("""(?i)(https?://[^"'\\s<>]+|//[a-z0-9.-]+\\.[a-z]{2,}/[^"'\\s<>]*)""")
        for (script in html.select("script:not([src])")) {
            val scriptText = script.data().ifBlank { script.html() }
            for (match in scriptPattern.findAll(scriptText)) {
                val value = match.value
                val lower = value.lowercase()
                val explicit = listOf("player", "embed", "video", "stream", "nextembed", "alloha", "kodik", "collaps").any { lower.contains(it) }
                if (explicit) addCandidate(value, pageUrl, referer, label, priority, true)
            }
        }
    }

    // Recover the real movie title from the detail page. Catalog cards can contain
    // generic labels instead of the actual movie title.
    var resolvedFilmTitle = filmTitle
    // First source: selected LordFilm page.
    runCatching {
        val doc = Jsoup.connect(filmUrl).userAgent(userAgent).referrer(LORD_FILM)
            .header("Accept", "text/html,application/xhtml+xml,application/xml;q=0.9,*/*;q=0.8")
            .timeout(25000).followRedirects(true).get()
        parsePlayerPage(doc, doc.location().ifBlank { filmUrl }, filmUrl, "LordFilm", 160)
        fun usefulTitle(value: String): Boolean {
            val t = value.lowercase().trim()
            return t.length in 3..140 && !listOf("поиск фильмов", "поиск фильмов и сериалов",
                "главная", "смотреть онлайн", "онлайн кинотеатр", "lordfilm").any { t == it || t.startsWith("$it ") }
        }
        val h1 = doc.selectFirst("h1")?.text()?.replace(Regex("\\s+"), " ")?.trim().orEmpty()
        val pageTitle = doc.title().substringBefore("|").substringBefore("—").trim()
        resolvedFilmTitle = when {
            usefulTitle(h1) -> h1
            usefulTitle(pageTitle) -> pageTitle
            else -> filmTitle
        }
    }

    // Second source: search KinoGo, but only accept a verified movie detail page.
    // Never load the generic search/home page as if it were a video player.
    val kinogoBase = "https://kinogo.online/"
    val kinogoSearch = kinogoBase + "?do=search&subaction=search&story=" +
        java.net.URLEncoder.encode(resolvedFilmTitle, "UTF-8")
    runCatching {
        val searchDoc = Jsoup.connect(kinogoSearch).userAgent(userAgent).referrer(kinogoBase)
            .header("Accept", "text/html,application/xhtml+xml,application/xml;q=0.9,*/*;q=0.8")
            .timeout(20000).followRedirects(true).get()
        fun normalize(value: String) = value.lowercase()
            .replace(Regex("[^\\p{L}\\p{N}]+"), " ").trim()
        val normalizedTitle = normalize(resolvedFilmTitle)
        val wantedWords = normalizedTitle.split(" ").filter { it.length > 2 }.toSet()
        val resultLinks = searchDoc.select(".shortstory a[href], .shortstory-title a[href], article a[href], .movie-item a[href], .th-item a[href], .poster a[href], a[href]")
        val matching = resultLinks.mapNotNull { link ->
            val href = link.absUrl("href")
            val uri = runCatching { java.net.URI(href) }.getOrNull() ?: return@mapNotNull null
            if (uri.host?.lowercase() !in setOf("kinogo.online", "www.kinogo.online") ||
                uri.path.isNullOrBlank() || uri.path == "/" || href.contains("do=search") || href.contains("#")) return@mapNotNull null
            val card = link.parents().firstOrNull { it.select("h1,h2,h3,.title,.shortstory-title,.movie-title,img").isNotEmpty() }
            val imageTitle = (link.selectFirst("img") ?: card?.selectFirst("img"))?.attr("alt").orEmpty()
            val heading = card?.selectFirst("h1,h2,h3,.title,.shortstory-title,.movie-title")?.text().orEmpty()
            val rawTitle = link.attr("title").ifBlank { heading }.ifBlank { imageTitle }.ifBlank { link.text() }
            val normalized = normalize(rawTitle)
            if (normalized.length < 3) return@mapNotNull null
            val words = normalized.split(" ").filter { it.length > 2 }.toSet()
            val score = if (normalized == normalizedTitle) 100 else if (normalized.contains(normalizedTitle) || normalizedTitle.contains(normalized)) 85
                else if (wantedWords.isEmpty()) 0 else (wantedWords.intersect(words).size * 100 / wantedWords.size)
            if (score >= 65) href to score else null
        }.distinctBy { it.first }.sortedByDescending { it.second }.take(3)
        for ((movieUrl, score) in matching) {
            val movieDoc = Jsoup.connect(movieUrl).userAgent(userAgent).referrer(kinogoBase)
                .timeout(20000).followRedirects(true).get()
            val before = candidates.size
            parsePlayerPage(movieDoc, movieUrl, movieUrl, "KinoGo", 170 + score)
            if (candidates.size == before) {
                // A matched movie page without an extractable embed is not advertised as a player.
            }
        }
    }

    candidates.values.sortedByDescending { it.score }.distinctBy { it.url }.take(10)
}
class MainActivity : ComponentActivity() {
 @OptIn(ExperimentalFoundationApi::class, ExperimentalMaterial3Api::class)
 @SuppressLint("SetJavaScriptEnabled")
 override fun onCreate(savedInstanceState: Bundle?) {
  super.onCreate(savedInstanceState)
  window.statusBarColor=android.graphics.Color.rgb(9,7,17)
  window.navigationBarColor=android.graphics.Color.rgb(9,7,17)
  setContent {
   val ctx=LocalContext.current
   val prefs=remember { ctx.getSharedPreferences("pinkflix_ui",0) }
   var query by remember { mutableStateOf("") }
   var tab by remember { mutableStateOf("Главная") }
   var genre by remember { mutableStateOf("Все") }
   var favorites by remember { mutableStateOf(prefs.getStringSet("favorites", emptySet())?.toSet() ?: emptySet()) }
   var history by remember { mutableStateOf(prefs.getString("last_url",null)?.let { Film(prefs.getString("last_title","Продолжить просмотр") ?: "Продолжить просмотр",it,prefs.getString("last_poster","") ?: "") }) }
   var films by remember { mutableStateOf<List<Film>>(emptyList()) }
   var selected by remember { mutableStateOf<Film?>(null) }
   var playerUrls by remember { mutableStateOf<List<PlayerSource>>(emptyList()) }
   var playerIndex by remember { mutableIntStateOf(0) }
   var playerLoading by remember { mutableStateOf(false) }
   var playerError by remember { mutableStateOf<String?>(null) }
   var loading by remember { mutableStateOf(false) }
   var error by remember { mutableStateOf<String?>(null) }
   val scope= rememberCoroutineScope()
   val keyboard=LocalSoftwareKeyboardController.current
   LaunchedEffect(favorites) { prefs.edit().putStringSet("favorites",favorites.toSet()).apply() }
   fun openFilm(f:Film) {
    selected=f; history=f
    prefs.edit().putString("last_url",f.url).putString("last_title",f.title).putString("last_poster",f.poster).apply()
   }
   fun refresh(search:String=query) {
    scope.launch {
     loading=true; error=null
     try { films=loadFilms(search); if(films.isEmpty()) error="Не удалось получить каталог. Попробуйте обновить страницу." }
     catch(_:Exception) { error="Сайт не ответил. Проверьте подключение и повторите попытку." }
     finally { loading=false }
    }
   }
   LaunchedEffect(Unit) { refresh("") }
   LaunchedEffect(selected?.url) {
    val f=selected ?: return@LaunchedEffect
    playerUrls=emptyList(); playerIndex=0; playerError=null; playerLoading=true
    try { val embeds=resolvePlayerUrls(f.url,f.title); if(embeds.isEmpty()) playerError="На странице фильма не найден адрес видеоплеера." else playerUrls=embeds }
    catch(_:Exception) { playerError="Не удалось определить адрес видеоплеера." }
    finally { playerLoading=false }
   }
   BackHandler(enabled=selected!=null) { selected=null }
   MaterialTheme(colorScheme=darkColorScheme(background=Color(0xFF090711),surface=Color(0xFF171326),surfaceVariant=Color(0xFF211A32),primary=Color(0xFFFF4FA3),secondary=Color(0xFF9B4DFF),onBackground=Color.White,onSurface=Color.White)) {
    Box(Modifier.fillMaxSize().background(Brush.verticalGradient(listOf(Color(0xFF120B22),Color(0xFF090711),Color(0xFF090711))))) {
     if(selected==null) {
      Column(Modifier.fillMaxSize()) {
       Row(Modifier.fillMaxWidth().padding(start=19.dp,end=16.dp,top=15.dp,bottom=11.dp),verticalAlignment=Alignment.CenterVertically) {
        Box(Modifier.size(44.dp).clip(RoundedCornerShape(15.dp)).background(Brush.linearGradient(listOf(Color(0xFFFF4FA3),Color(0xFF8B4DFF)))),contentAlignment=Alignment.Center) { Icon(Icons.Default.PlayArrow,null,tint=Color.White,modifier=Modifier.size(30.dp)) }
        Spacer(Modifier.width(11.dp))
        Column(Modifier.weight(1f)) {
         Text("PINKFLIX",color=Color.White,fontSize=22.sp,fontWeight=FontWeight.Black,letterSpacing=1.7.sp)
         Text(when(tab){"Главная"->"ТВОЙ МИР КИНО";"Каталог"->"ОТКРОЙ НОВОЕ";"Поиск"->"НАЙДИ СВОЮ ИСТОРИЮ";"Избранное"->"ТВОЯ КОЛЛЕКЦИЯ";else->"ПРОФИЛЬ"},color=Color(0xFFB89ACF),fontSize=8.sp,fontWeight=FontWeight.Bold,letterSpacing=1.5.sp)
        }
        IconButton(onClick={refresh("")},enabled=!loading) { if(loading) CircularProgressIndicator(Modifier.size(18.dp),color=Color(0xFFFF4FA3),strokeWidth=2.dp) else Icon(Icons.Default.Refresh,"Обновить",tint=Color(0xFFD8C5EA)) }
       }
       if(tab=="Главная" || tab=="Каталог" || tab=="Поиск") {
        OutlinedTextField(value=query,onValueChange={query=it},modifier=Modifier.fillMaxWidth().padding(horizontal=16.dp,vertical=5.dp),
         placeholder={Text("Фильм, сериал или актёр…",color=Color(0xFF9385A7),fontSize=13.sp)},
         leadingIcon={Icon(Icons.Default.Search,null,tint=Color(0xFFFF75B7))},
         trailingIcon={if(query.isNotEmpty()) IconButton(onClick={query="";if(tab=="Поиск")refresh("")}){Text("×",color=Color.White,fontSize=22.sp)}},
         singleLine=true,shape=RoundedCornerShape(19.dp),keyboardOptions=KeyboardOptions(imeAction=ImeAction.Search),
         keyboardActions=KeyboardActions(onSearch={tab="Поиск";refresh();keyboard?.hide()}),
         colors=OutlinedTextFieldDefaults.colors(focusedBorderColor=Color(0xFFB65CFF),unfocusedBorderColor=Color(0xFF453452),focusedTextColor=Color.White,unfocusedTextColor=Color.White,cursorColor=Color(0xFFFF4FA3),focusedContainerColor=Color(0xAA211A32),unfocusedContainerColor=Color(0x88211A32)))
       }
       when(tab) {
        "Избранное" -> {
         val saved=films.filter{it.url in favorites}
         Column(Modifier.weight(1f)) {
          ScreenTitle("Избранное","Твоя личная коллекция")
          if(saved.isEmpty()) EmptyPanel("Здесь пока пусто","Добавляй фильмы в избранное с помощью сердечка.")
          else LazyVerticalGrid(columns=GridCells.Fixed(2),contentPadding=PaddingValues(16.dp),horizontalArrangement=Arrangement.spacedBy(12.dp),verticalArrangement=Arrangement.spacedBy(16.dp)) {
           items(saved,key={it.url}) { f -> PosterCard(f,true,{openFilm(f)},{favorites=favorites-f.url}) }
          }
         }
        }
        "Профиль" -> {
         Column(Modifier.weight(1f).fillMaxWidth().padding(20.dp),horizontalAlignment=Alignment.CenterHorizontally) {
          Spacer(Modifier.height(32.dp))
          Box(Modifier.size(90.dp).clip(RoundedCornerShape(28.dp)).background(Brush.linearGradient(listOf(Color(0xFFFF4FA3),Color(0xFF8B4DFF)))),contentAlignment=Alignment.Center){Icon(Icons.Default.PlayArrow,null,tint=Color.White,modifier=Modifier.size(52.dp))}
          Spacer(Modifier.height(16.dp));Text("PINKFLIX",color=Color.White,fontSize=25.sp,fontWeight=FontWeight.Black,letterSpacing=2.sp)
          Text("ТВОЙ ПЕРСОНАЛЬНЫЙ КИНОТЕАТР",color=Color(0xFFB89ACF),fontSize=9.sp,letterSpacing=1.3.sp)
          Spacer(Modifier.height(25.dp));InfoPanel("Избранное",favorites.size.toString()+" сохранённых");InfoPanel("Каталог",films.size.toString()+" материалов");InfoPanel("Дизайн","Modern Glass")
         }
        }
        else -> {
         LazyColumn(Modifier.weight(1f).fillMaxWidth(),contentPadding=PaddingValues(bottom=18.dp),verticalArrangement=Arrangement.spacedBy(21.dp)) {
          if(tab=="Главная" && query.isBlank() && films.isNotEmpty()) {
           item { val hero=films.first(); HeroCard(hero, {openFilm(hero)}, {favorites=if(hero.url in favorites)favorites-hero.url else favorites+hero.url},hero.url in favorites) }
           if(history!=null) item { Column { SectionTitle("Продолжить просмотр","Вернуться к последнему фильму"); HistoryCard(history!!){openFilm(history!!)} } }
           item { GenreStrip(genre){genre=it} }
           item { Column { SectionTitle("Популярное","Подборка фильмов и сериалов","Все"){tab="Каталог"}; LazyRow(contentPadding=PaddingValues(horizontal=16.dp),horizontalArrangement=Arrangement.spacedBy(13.dp)){items(films.take(12),key={it.url}){f->PosterCard(f,f.url in favorites,{openFilm(f)},{favorites=if(f.url in favorites)favorites-f.url else favorites+f.url},true)}} } }
           item { Column { SectionTitle("Новые открытия","Истории для твоего вечера"); LazyRow(contentPadding=PaddingValues(horizontal=16.dp),horizontalArrangement=Arrangement.spacedBy(13.dp)){items(films.drop(12).take(12),key={it.url}){f->PosterCard(f,f.url in favorites,{openFilm(f)},{favorites=if(f.url in favorites)favorites-f.url else favorites+f.url},true)}} } }
          } else {
           item { ScreenTitle(if(tab=="Поиск")"Результаты поиска" else "Каталог",if(query.isNotBlank())"По запросу «"+query+"»" else "Выбирай, что посмотреть сегодня"); GenreStrip(genre){genre=it} }
          }
          if(tab!="Главная" || query.isNotBlank()) {
           if(films.isEmpty()&&!loading) item { EmptyPanel(error ?: "Пока ничего не найдено","Измени запрос или обнови каталог."){refresh()} }
           else { item { SectionTitle("Все материалы",films.size.toString()+" найдено") }; items(films,key={it.url}){f->FilmRowCard(f,f.url in favorites,{openFilm(f)},{favorites=if(f.url in favorites)favorites-f.url else favorites+f.url})} }
          }
          if(tab=="Главная"&&films.isEmpty()&&!loading) item { EmptyPanel(error ?: "Каталог пока пуст","Проверь подключение и попробуй ещё раз."){refresh("")} }
         }
        }
       }
       Row(Modifier.fillMaxWidth().padding(horizontal=9.dp,vertical=8.dp).clip(RoundedCornerShape(22.dp)).background(Color(0xF21A1429)).padding(vertical=7.dp),horizontalArrangement=Arrangement.SpaceAround,verticalAlignment=Alignment.CenterVertically) {
        listOf("Главная","Каталог","Поиск","Избранное","Профиль").forEach { t ->
         val active=tab==t
         Column(Modifier.weight(1f).clip(RoundedCornerShape(14.dp)).clickable{tab=t;if(t=="Поиск")keyboard?.show()else keyboard?.hide()}.padding(vertical=5.dp),horizontalAlignment=Alignment.CenterHorizontally) {
          Icon(when(t){"Главная"->Icons.Default.Home;"Каталог"->Icons.Default.Movie;"Поиск"->Icons.Default.Search;"Избранное"->Icons.Default.Favorite;else->Icons.Default.Bookmark},contentDescription=t,tint=if(active)Color(0xFFFF75B7)else Color(0xFF9385A7),modifier=Modifier.size(20.dp))
          Text(t,color=if(active)Color(0xFFFF75B7)else Color(0xFF9385A7),fontSize=8.sp,fontWeight=if(active)FontWeight.Bold else FontWeight.Medium,maxLines=1)
          if(active) Box(Modifier.padding(top=3.dp).size(4.dp).clip(CircleShape).background(Color(0xFFB66BFF)))
         }
        }
       }
      }
     } else {
      val film=selected!!
      val detailScroll=rememberScrollState()
      Column(Modifier.fillMaxSize().verticalScroll(detailScroll)) {
       Box(Modifier.fillMaxWidth().height(300.dp)) {
        if(film.poster.isNotBlank()) AsyncImage(model=film.poster,contentDescription=null,modifier=Modifier.fillMaxSize(),contentScale=ContentScale.Crop)
        else Box(Modifier.fillMaxSize().background(Color(0xFF241A35)),contentAlignment=Alignment.Center){Icon(Icons.Default.Movie,null,tint=Color(0xFF9B72C7),modifier=Modifier.size(70.dp))}
        Box(Modifier.fillMaxSize().background(Brush.verticalGradient(listOf(Color(0xAA090711),Color(0x33090711),Color(0xFF090711)))))
        Row(Modifier.fillMaxWidth().align(Alignment.TopCenter).padding(10.dp),verticalAlignment=Alignment.CenterVertically) {
         IconButton(onClick={selected=null},modifier=Modifier.clip(CircleShape).background(Color(0x5520182B))){Icon(Icons.Default.ArrowBack,"Назад",tint=Color.White)}
         Spacer(Modifier.weight(1f))
         IconButton(onClick={favorites=if(film.url in favorites)favorites-film.url else favorites+film.url},modifier=Modifier.clip(CircleShape).background(Color(0x5520182B))){Icon(if(film.url in favorites)Icons.Default.Favorite else Icons.Default.FavoriteBorder,"В избранное",tint=if(film.url in favorites)Color(0xFFFF4FA3)else Color.White)}
        }
        Row(Modifier.align(Alignment.BottomStart).fillMaxWidth().padding(18.dp),verticalAlignment=Alignment.Bottom) {
         Box(Modifier.width(108.dp).height(150.dp).clip(RoundedCornerShape(16.dp)).background(Color(0xFF30213F))) {
          if(film.poster.isNotBlank()) AsyncImage(model=film.poster,contentDescription=film.title,modifier=Modifier.fillMaxSize(),contentScale=ContentScale.Crop)
          else Icon(Icons.Default.Movie,null,tint=Color(0xFFB88AE8),modifier=Modifier.align(Alignment.Center).size(38.dp))
         }
         Spacer(Modifier.width(14.dp))
         Column(Modifier.weight(1f).padding(bottom=4.dp)) {
          Text("PINKFLIX • КИНОТЕАТР",color=Color(0xFFFF91C8),fontSize=9.sp,fontWeight=FontWeight.Black,letterSpacing=1.sp)
          Spacer(Modifier.height(7.dp))
          Text(film.title,color=Color.White,fontSize=21.sp,fontWeight=FontWeight.Black,lineHeight=25.sp,maxLines=4,overflow=TextOverflow.Ellipsis)
          Spacer(Modifier.height(8.dp))
          Text("ОНЛАЙН-ПРОСМОТР",color=Color(0xFFD3C3E4),fontSize=9.sp,fontWeight=FontWeight.Bold,letterSpacing=.7.sp)
         }
        }
       }
       Row(Modifier.fillMaxWidth().padding(horizontal=17.dp,vertical=14.dp),horizontalArrangement=Arrangement.spacedBy(9.dp),verticalAlignment=Alignment.CenterVertically) {
        Button(onClick={scope.launch{detailScroll.animateScrollTo(380)}},modifier=Modifier.weight(1f).height(48.dp),shape=RoundedCornerShape(14.dp),colors=ButtonDefaults.buttonColors(containerColor=Color(0xFFFF4FA3))) {
         Icon(Icons.Default.PlayArrow,null,modifier=Modifier.size(22.dp));Spacer(Modifier.width(6.dp));Text("Смотреть",fontWeight=FontWeight.Bold,fontSize=13.sp)
        }
        OutlinedButton(onClick={favorites=if(film.url in favorites)favorites-film.url else favorites+film.url},modifier=Modifier.height(48.dp),shape=RoundedCornerShape(14.dp),border=BorderStroke(1.dp,Color(0xFF704B86)),colors=ButtonDefaults.outlinedButtonColors(contentColor=Color.White)) {
         Icon(if(film.url in favorites)Icons.Default.Favorite else Icons.Default.FavoriteBorder,null,tint=if(film.url in favorites)Color(0xFFFF4FA3)else Color.White)
         Spacer(Modifier.width(5.dp));Text(if(film.url in favorites)"Сохранено" else "В избранное",fontSize=10.sp)
        }
       }
       Column(Modifier.fillMaxWidth().padding(horizontal=18.dp)) {
        Text("СМОТРЕТЬ ОНЛАЙН",color=Color.White,fontSize=17.sp,fontWeight=FontWeight.ExtraBold)
        Spacer(Modifier.height(4.dp))
        Text("Видеоплеер • приятного просмотра",color=Color(0xFFAA9ABF),fontSize=11.sp)
       }
       Spacer(Modifier.height(11.dp))
       Box(Modifier.fillMaxWidth().padding(horizontal=11.dp).aspectRatio(16f/9f).clip(RoundedCornerShape(18.dp)).background(Color.Black),contentAlignment=Alignment.Center) {
        when {
         playerLoading->Column(horizontalAlignment=Alignment.CenterHorizontally){CircularProgressIndicator(color=Color(0xFFFF4FA3));Spacer(Modifier.height(11.dp));Text("Подключаем видеоплеер…",color=Color(0xFFB7A0D1),fontSize=11.sp)}
         playerError!=null->Column(Modifier.padding(20.dp),horizontalAlignment=Alignment.CenterHorizontally){Icon(Icons.Default.Movie,null,tint=Color(0xFFB66BFF),modifier=Modifier.size(32.dp));Spacer(Modifier.height(9.dp));Text(playerError!!,color=Color(0xFFD1C0E0),textAlign=TextAlign.Center,fontSize=12.sp)}
         playerUrls.getOrNull(playerIndex)!=null->AndroidView(factory={ c->WebView(c).apply{
          settings.javaScriptEnabled=true;settings.domStorageEnabled=true;settings.databaseEnabled=true
          settings.userAgentString="Mozilla/5.0 (Linux; Android 10; K) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/131.0.0.0 Mobile Safari/537.36"
          settings.loadsImagesAutomatically=true;settings.mediaPlaybackRequiresUserGesture=false
          settings.javaScriptCanOpenWindowsAutomatically=false;settings.setSupportMultipleWindows(false);settings.cacheMode=WebSettings.LOAD_DEFAULT
          CookieManager.getInstance().setAcceptCookie(true);CookieManager.getInstance().setAcceptThirdPartyCookies(this,true)
          webChromeClient=WebChromeClient()
          webViewClient=object:WebViewClient(){
           override fun onReceivedError(view:WebView,request:WebResourceRequest,err:WebResourceError){super.onReceivedError(view,request,err);if(request.isForMainFrame)scope.launch{if(playerIndex<playerUrls.lastIndex)playerIndex++ else playerError="Не удалось открыть найденные видеоплееры. Возможно, видеохостинг временно недоступен."}}
           override fun onReceivedHttpError(view:WebView,request:WebResourceRequest,response:WebResourceResponse){
            super.onReceivedHttpError(view,request,response)
            if(request.isForMainFrame && response.statusCode>=400) scope.launch {
             if(playerIndex<playerUrls.lastIndex) playerIndex++
             else playerError="Видеохостинг отклонил запрос (HTTP "+response.statusCode+"). Попробуйте другой источник или повторите позже."
            }
           }
           override fun shouldInterceptRequest(view:WebView,request:WebResourceRequest):WebResourceResponse?=if(isAdUrl(request.url.toString()))WebResourceResponse("text/plain","utf-8",ByteArrayInputStream(ByteArray(0)))else super.shouldInterceptRequest(view,request)
           override fun shouldOverrideUrlLoading(view:WebView,request:WebResourceRequest)=request.url.scheme !in listOf("http","https")
          }
          tag=playerUrls[playerIndex].url;loadUrl(playerUrls[playerIndex].url,mapOf("Referer" to playerUrls[playerIndex].referer))
         }},modifier=Modifier.fillMaxSize(),update={v->if(v.tag!=playerUrls[playerIndex].url){v.tag=playerUrls[playerIndex].url;v.loadUrl(playerUrls[playerIndex].url,mapOf("Referer" to playerUrls[playerIndex].referer))}})
         else->Text("Плеер готовится к запуску…",color=Color(0xFFB7A0D1),fontSize=12.sp)
        }
       }
       if(playerUrls.size>1) Row(Modifier.fillMaxWidth().padding(horizontal=18.dp,vertical=12.dp),verticalAlignment=Alignment.CenterVertically) {
        Text(playerUrls[playerIndex].label.uppercase() + " • " + (playerIndex+1) + " ИЗ " + playerUrls.size,color=Color(0xFFAA9ABF),fontSize=9.sp,fontWeight=FontWeight.Bold,modifier=Modifier.weight(1f))
        Text("Другой источник  ›",color=Color(0xFFFF75B7),fontSize=11.sp,fontWeight=FontWeight.Bold,modifier=Modifier.clickable{playerIndex=(playerIndex+1)%playerUrls.size})
       }
       Row(Modifier.fillMaxWidth().padding(horizontal=18.dp,vertical=17.dp),verticalAlignment=Alignment.CenterVertically) {
        Box(Modifier.size(33.dp).clip(RoundedCornerShape(10.dp)).background(Brush.linearGradient(listOf(Color(0xFFFF4FA3),Color(0xFF8B4DFF)))),contentAlignment=Alignment.Center){Icon(Icons.Default.PlayArrow,null,tint=Color.White,modifier=Modifier.size(21.dp))}
        Spacer(Modifier.width(9.dp))
        Column {Text("PINKFLIX",color=Color.White,fontSize=11.sp,fontWeight=FontWeight.Black,letterSpacing=1.sp);Text("ТВОЙ ПЕРСОНАЛЬНЫЙ КИНОТЕАТР",color=Color(0xFF8F819F),fontSize=7.sp,letterSpacing=.7.sp)}
       }
       Spacer(Modifier.height(18.dp))
      }

     }
    }
   }
  }
 }
}

@Composable private fun ScreenTitle(title:String,subtitle:String){Column(Modifier.padding(horizontal=18.dp,vertical=10.dp)){Text(title,color=Color.White,fontSize=24.sp,fontWeight=FontWeight.Black);Text(subtitle,color=Color(0xFFAA9ABF),fontSize=11.sp)}}
@Composable private fun SectionTitle(title:String,subtitle:String,action:String?=null,onAction:(()->Unit)?=null){Row(Modifier.fillMaxWidth().padding(horizontal=18.dp),verticalAlignment=Alignment.CenterVertically){Column(Modifier.weight(1f)){Text(title,color=Color.White,fontSize=18.sp,fontWeight=FontWeight.ExtraBold);Text(subtitle,color=Color(0xFF9F91B3),fontSize=10.sp)};if(action!=null)Text(action,color=Color(0xFFFF75B7),fontSize=11.sp,fontWeight=FontWeight.Bold,modifier=Modifier.clickable{onAction?.invoke()})}}
@Composable private fun HeroCard(f:Film,onOpen:()->Unit,onFavorite:()->Unit,saved:Boolean){
 Box(Modifier.fillMaxWidth().padding(horizontal=16.dp).height(292.dp).clip(RoundedCornerShape(27.dp)).background(Color(0xFF241A35)).clickable(onClick=onOpen)){
  if(f.poster.isNotBlank())AsyncImage(model=f.poster,contentDescription=f.title,modifier=Modifier.fillMaxSize())
  Box(Modifier.fillMaxSize().background(Brush.verticalGradient(0f to Color(0x22090711),.4f to Color(0x44090711),1f to Color(0xF5090711))))
  Text("✦ ВЫБОР PINKFLIX",Modifier.align(Alignment.TopStart).padding(15.dp).clip(RoundedCornerShape(50)).background(Color(0xAA9B4DFF)).padding(horizontal=12.dp,vertical=7.dp),color=Color.White,fontSize=9.sp,fontWeight=FontWeight.Black)
  IconButton(onClick=onFavorite,modifier=Modifier.align(Alignment.TopEnd).padding(8.dp).clip(CircleShape).background(Color(0x88201730))){Icon(if(saved)Icons.Default.Favorite else Icons.Default.FavoriteBorder,null,tint=if(saved)Color(0xFFFF4FA3)else Color.White)}
  Column(Modifier.align(Alignment.BottomStart).padding(19.dp)){Text("ПРЕМЬЕРА • КИНОТЕАТР",color=Color(0xFFFF8AC4),fontSize=9.sp,fontWeight=FontWeight.Bold,letterSpacing=1.5.sp);Text(f.title,color=Color.White,fontSize=24.sp,fontWeight=FontWeight.Black,maxLines=2,overflow=TextOverflow.Ellipsis);Spacer(Modifier.height(11.dp));Button(onClick=onOpen,colors=ButtonDefaults.buttonColors(containerColor=Color(0xFFFF4FA3)),shape=RoundedCornerShape(14.dp)){Icon(Icons.Default.PlayArrow,null);Spacer(Modifier.width(5.dp));Text("Смотреть",fontWeight=FontWeight.Bold)}}
 }
}
@Composable private fun GenreStrip(selected:String,onSelect:(String)->Unit){Column{SectionTitle("Выбери настроение","Жанры и категории");LazyRow(contentPadding=PaddingValues(horizontal=16.dp),horizontalArrangement=Arrangement.spacedBy(8.dp)){items(listOf("Все","Боевики","Комедии","Драмы","Фантастика","Ужасы","Триллеры")){g->val active=g==selected;Surface(onClick={onSelect(g)},shape=RoundedCornerShape(50),color=if(active)Color(0xFF9B4DFF)else Color(0x99231B34),border=BorderStroke(1.dp,if(active)Color(0xFFBD83FF)else Color(0xFF453452))){Text(g,color=Color.White,fontSize=11.sp,fontWeight=FontWeight.SemiBold,modifier=Modifier.padding(horizontal=15.dp,vertical=9.dp))}}}}}
@Composable private fun PosterCard(f:Film,saved:Boolean,onOpen:()->Unit,onSave:()->Unit,compact:Boolean=false){Column(Modifier.width(if(compact)138.dp else 164.dp).animateContentSize()){Box(Modifier.fillMaxWidth().height(if(compact)195.dp else 225.dp).clip(RoundedCornerShape(18.dp)).background(Color(0xFF211A32)).clickable(onClick=onOpen)){if(f.poster.isNotBlank())AsyncImage(model=f.poster,contentDescription=f.title,modifier=Modifier.fillMaxSize())else Icon(Icons.Default.Movie,null,tint=Color(0xFFB88AE8),modifier=Modifier.align(Alignment.Center).size(38.dp));Box(Modifier.fillMaxWidth().height(55.dp).align(Alignment.BottomCenter).background(Brush.verticalGradient(listOf(Color.Transparent,Color(0xCC090711)))));IconButton(onClick=onSave,modifier=Modifier.align(Alignment.TopEnd).padding(4.dp).size(32.dp).clip(CircleShape).background(Color(0xAA171326))){Icon(if(saved)Icons.Default.Favorite else Icons.Default.FavoriteBorder,null,tint=if(saved)Color(0xFFFF4FA3)else Color.White,modifier=Modifier.size(17.dp))};Box(Modifier.align(Alignment.BottomEnd).padding(8.dp).size(29.dp).clip(CircleShape).background(Color(0xFFFF4FA3)),contentAlignment=Alignment.Center){Icon(Icons.Default.PlayArrow,null,tint=Color.White)}};Spacer(Modifier.height(7.dp));Text(f.title,color=Color.White,fontSize=12.sp,fontWeight=FontWeight.Bold,maxLines=2,overflow=TextOverflow.Ellipsis);Text("ФИЛЬМ • PINKFLIX",color=Color(0xFFAA8FC8),fontSize=8.sp,fontWeight=FontWeight.Bold,letterSpacing=1.sp)}}
@Composable private fun HistoryCard(f:Film,onOpen:()->Unit){Row(Modifier.fillMaxWidth().padding(horizontal=16.dp).clip(RoundedCornerShape(19.dp)).background(Color(0xAA211A32)).clickable(onClick=onOpen).padding(10.dp),verticalAlignment=Alignment.CenterVertically){Box(Modifier.size(75.dp,86.dp).clip(RoundedCornerShape(13.dp)).background(Color(0xFF332344))){if(f.poster.isNotBlank())AsyncImage(model=f.poster,contentDescription=f.title,modifier=Modifier.fillMaxSize());Box(Modifier.align(Alignment.Center).size(31.dp).clip(CircleShape).background(Color(0xDDFF4FA3)),contentAlignment=Alignment.Center){Icon(Icons.Default.PlayArrow,null,tint=Color.White)}};Spacer(Modifier.width(13.dp));Column(Modifier.weight(1f)){Text("ПОСЛЕДНИЙ ПРОСМОТР",color=Color(0xFFFF75B7),fontSize=8.sp,fontWeight=FontWeight.Black);Text(f.title,color=Color.White,fontSize=13.sp,fontWeight=FontWeight.Bold,maxLines=2);Text("Продолжить  ›",color=Color(0xFFC9A7F0),fontSize=11.sp)}}}
@Composable private fun FilmRowCard(f:Film,saved:Boolean,onOpen:()->Unit,onSave:()->Unit){Row(Modifier.fillMaxWidth().padding(horizontal=16.dp).clip(RoundedCornerShape(18.dp)).background(Color(0xAA211A32)).clickable(onClick=onOpen).padding(9.dp),verticalAlignment=Alignment.CenterVertically){Box(Modifier.size(84.dp,110.dp).clip(RoundedCornerShape(13.dp)).background(Color(0xFF30213F))){if(f.poster.isNotBlank())AsyncImage(model=f.poster,contentDescription=f.title,modifier=Modifier.fillMaxSize())else Icon(Icons.Default.Movie,null,tint=Color(0xFFB88AE8),modifier=Modifier.align(Alignment.Center))};Spacer(Modifier.width(13.dp));Column(Modifier.weight(1f)){Text(f.title,color=Color.White,fontSize=13.sp,fontWeight=FontWeight.Bold,maxLines=3,overflow=TextOverflow.Ellipsis);Text("ФИЛЬМ • PINKFLIX",color=Color(0xFFFF75B7),fontSize=8.sp,fontWeight=FontWeight.Black);Spacer(Modifier.height(8.dp));Text("Открыть просмотр  ›",color=Color(0xFFB9A7CE),fontSize=10.sp)};IconButton(onClick=onSave){Icon(if(saved)Icons.Default.Favorite else Icons.Default.FavoriteBorder,null,tint=if(saved)Color(0xFFFF4FA3)else Color(0xFFAA9ABF))}}}
@Composable private fun EmptyPanel(title:String,subtitle:String,onRetry:(()->Unit)?=null){Column(Modifier.fillMaxWidth().padding(32.dp),horizontalAlignment=Alignment.CenterHorizontally){Box(Modifier.size(65.dp).clip(RoundedCornerShape(22.dp)).background(Color(0xFF241A36)),contentAlignment=Alignment.Center){Icon(Icons.Default.Movie,null,tint=Color(0xFFB66BFF),modifier=Modifier.size(31.dp))};Spacer(Modifier.height(13.dp));Text(title,color=Color.White,fontSize=15.sp,fontWeight=FontWeight.Bold,textAlign=TextAlign.Center);Text(subtitle,color=Color(0xFFAA9ABF),fontSize=11.sp,textAlign=TextAlign.Center);if(onRetry!=null){Spacer(Modifier.height(12.dp));Button(onClick=onRetry,colors=ButtonDefaults.buttonColors(containerColor=Color(0xFF9B4DFF)),shape=RoundedCornerShape(13.dp)){Text("Повторить")}}}}
@Composable private fun InfoPanel(label:String,value:String){Row(Modifier.fillMaxWidth().padding(vertical=5.dp).clip(RoundedCornerShape(15.dp)).background(Color(0xAA211A32)).padding(15.dp)){Text(label,color=Color(0xFFB7A0D1),modifier=Modifier.weight(1f),fontSize=12.sp);Text(value,color=Color.White,fontSize=12.sp,fontWeight=FontWeight.SemiBold)}}