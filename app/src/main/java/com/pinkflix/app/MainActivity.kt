package com.pinkflix.app

import android.content.Intent
import android.net.Uri
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.media3.common.MediaItem
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.ui.PlayerView
import coil.compose.AsyncImage
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder

private val Night = Color(0xFF09070B)
private val Panel = Color(0xFF19141D)
private val Pink = Color(0xFFF542A6)
private val Soft = Color(0xFFB7AEBB)

data class Film(
    val id: String,
    val title: String,
    val year: String,
    val description: String,
    val creator: String,
    val source: String,
    val pageUrl: String,
    val imageUrl: String = "",
    val directUrl: String = "",
    val license: String = ""
)

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val prefs = getSharedPreferences("pinkflix", MODE_PRIVATE)
        setContent {
            var query by remember { mutableStateOf("") }
            var tab by remember { mutableStateOf("Главная") }
            var films by remember { mutableStateOf(emptyList<Film>()) }
            var busy by remember { mutableStateOf(false) }
            var message by remember { mutableStateOf("Загружаем каталоги…") }
            var selected by remember { mutableStateOf<Film?>(null) }
            var stream by remember { mutableStateOf<String?>(null) }
            var favorites by remember { mutableStateOf(prefs.getStringSet("favorites", emptySet())?.toSet() ?: emptySet()) }
            val scope = rememberCoroutineScope()

            fun load() {
                busy = true
                message = "Ищем сразу в нескольких каталогах…"
                scope.launch {
                    val found = withContext(Dispatchers.IO) {
                        Catalog.search(query.trim(), tab == "Сериалы")
                    }
                    films = if (tab == "Избранное") found.filter { it.id in favorites }
                    else if (tab == "Фильмы") found.filter { !it.source.contains("сериал", true) }
                    else found
                    message = when {
                        films.isEmpty() -> "Ничего не найдено. Попробуйте другое название."
                        else -> ""
                    }
                    busy = false
                }
            }

            LaunchedEffect(Unit) { load() }
            MaterialTheme(colorScheme = darkColorScheme(background = Night, surface = Panel, primary = Pink)) {
                Surface(Modifier.fillMaxSize(), color = Night) {
                    when {
                        stream != null -> PlayerScreen(selected?.title ?: "PINKFLIX", stream!!, { stream = null })
                        selected != null -> DetailScreen(
                            selected!!,
                            selected!!.id in favorites,
                            { selected = null },
                            {
                                val id = selected!!.id
                                favorites = if (id in favorites) favorites - id else favorites + id
                                prefs.edit().putStringSet("favorites", favorites).apply()
                            },
                            {
                                val item = selected!!
                                if (item.directUrl.isNotBlank()) {
                                    stream = item.directUrl
                                } else if (item.source == "Internet Archive") {
                                    busy = true
                                    scope.launch {
                                        val url = withContext(Dispatchers.IO) { Catalog.archiveStream(item.id.removePrefix("ia:")) }
                                        busy = false
                                        if (url != null) stream = url else openSource(item.pageUrl)
                                    }
                                } else openSource(item.pageUrl)
                            }
                        )
                        else -> Column(Modifier.fillMaxSize()) {
                            Row(Modifier.fillMaxWidth().padding(20.dp), verticalAlignment = Alignment.CenterVertically) {
                                Box(Modifier.size(42.dp).clip(RoundedCornerShape(13.dp)).background(Brush.linearGradient(listOf(Pink, Color(0xFF81165D)))), contentAlignment = Alignment.Center) {
                                    Icon(Icons.Default.PlayArrow, null, tint = Color.White, modifier = Modifier.size(30.dp))
                                }
                                Spacer(Modifier.width(11.dp))
                                Column(Modifier.weight(1f)) {
                                    Text("PINKFLIX", color = Color.White, fontSize = 22.sp, fontWeight = FontWeight.Black, letterSpacing = 1.4.sp)
                                    Text("ЕДИНЫЙ ПОИСК ПО ВИДЕОАРХИВАМ", color = Pink, fontSize = 8.sp, fontWeight = FontWeight.Bold)
                                }
                                IconButton(onClick = { load() }) { Icon(Icons.Default.Refresh, null, tint = Color.White) }
                            }
                            OutlinedTextField(
                                value = query, onValueChange = { query = it },
                                modifier = Modifier.fillMaxWidth().padding(horizontal = 18.dp),
                                placeholder = { Text("Название фильма, сериала или видео", color = Soft) },
                                leadingIcon = { Icon(Icons.Default.Search, null, tint = Pink) },
                                trailingIcon = { IconButton(onClick = { load() }) { Icon(Icons.Default.ArrowForward, null, tint = Pink) } },
                                singleLine = true, shape = RoundedCornerShape(15.dp),
                                colors = OutlinedTextFieldDefaults.colors(
                                    focusedBorderColor = Pink, unfocusedBorderColor = Panel,
                                    focusedTextColor = Color.White, unfocusedTextColor = Color.White,
                                    cursorColor = Pink, focusedContainerColor = Panel, unfocusedContainerColor = Panel
                                )
                            )
                            Row(Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 12.dp), horizontalArrangement = Arrangement.SpaceEvenly) {
                                listOf("Главная", "Фильмы", "Сериалы", "Избранное").forEach { name ->
                                    FilterChip(
                                        selected = tab == name, onClick = { tab = name; load() },
                                        label = { Text(name, fontSize = 10.sp) },
                                        colors = FilterChipDefaults.filterChipColors(
                                            selectedContainerColor = Pink, selectedLabelColor = Color.White,
                                            labelColor = Soft, containerColor = Panel
                                        ), border = null
                                    )
                                }
                            }
                            Row(Modifier.fillMaxWidth().padding(horizontal = 20.dp), verticalAlignment = Alignment.CenterVertically) {
                                Text(if (tab == "Избранное") "МОЯ КОЛЛЕКЦИЯ" else "РЕЗУЛЬТАТЫ ИЗ РАЗНЫХ ИСТОЧНИКОВ", color = Color.White, fontSize = 12.sp, fontWeight = FontWeight.ExtraBold, modifier = Modifier.weight(1f))
                                Text("${films.size}", color = Pink, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                            }
                            when {
                                busy -> Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                        CircularProgressIndicator(color = Pink)
                                        Text("Проверяем каталоги…", color = Soft, fontSize = 11.sp, modifier = Modifier.padding(12.dp))
                                    }
                                }
                                films.isEmpty() -> Box(Modifier.fillMaxSize().padding(24.dp), contentAlignment = Alignment.Center) { Text(message, color = Soft) }
                                else -> LazyColumn(contentPadding = PaddingValues(horizontal = 16.dp, vertical = 10.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                                    items(films, key = { it.id }) { film ->
                                        Row(
                                            Modifier.fillMaxWidth().clip(RoundedCornerShape(16.dp)).background(Panel)
                                                .clickable { selected = film }.padding(9.dp),
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            AsyncImage(
                                                model = film.imageUrl.ifBlank {
                                                    if (film.source == "Internet Archive") "https://archive.org/services/img/" + film.id.removePrefix("ia:")
                                                    else null
                                                },
                                                contentDescription = film.title,
                                                modifier = Modifier.width(88.dp).height(118.dp).clip(RoundedCornerShape(10.dp))
                                            )
                                            Spacer(Modifier.width(13.dp))
                                            Column(Modifier.weight(1f)) {
                                                Text(film.title, color = Color.White, fontWeight = FontWeight.Bold, maxLines = 2, overflow = TextOverflow.Ellipsis)
                                                Text(listOf(film.year, film.source).filter { it.isNotBlank() }.joinToString(" • "), color = Pink, fontSize = 10.sp, modifier = Modifier.padding(top = 5.dp))
                                                Text(film.description.ifBlank { "Материал из внешнего цифрового каталога." }, color = Soft, fontSize = 11.sp, maxLines = 3, overflow = TextOverflow.Ellipsis, modifier = Modifier.padding(top = 7.dp))
                                                Text(if (film.directUrl.isNotBlank()) "ВОСПРОИЗВЕСТИ  →" else "ОТКРЫТЬ ИСТОЧНИК  →", color = Pink, fontSize = 9.sp, fontWeight = FontWeight.ExtraBold, modifier = Modifier.padding(top = 8.dp))
                                            }
                                        }
                                    }
                                }
                            }
                            Text("ARCHIVE • LOC • WIKIMEDIA • PEERTUBE • DAILYMOTION • VK", color = Soft, fontSize = 8.sp, modifier = Modifier.align(Alignment.CenterHorizontally).padding(8.dp))
                        }
                    }
                }
            }
        }
    }

    private fun openSource(url: String) {
        try {
            startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url)))
        } catch (_: Exception) { }
    }
}

@Composable
private fun DetailScreen(film: Film, favorite: Boolean, back: () -> Unit, toggle: () -> Unit, play: () -> Unit) {
    Column(Modifier.fillMaxSize().background(Night)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = back) { Icon(Icons.Default.ArrowBack, null, tint = Color.White) }
            Text("О МАТЕРИАЛЕ", color = Color.White, fontWeight = FontWeight.Bold)
        }
        AsyncImage(
            model = film.imageUrl.ifBlank { if (film.source == "Internet Archive") "https://archive.org/services/img/" + film.id.removePrefix("ia:") else null },
            contentDescription = film.title,
            modifier = Modifier.fillMaxWidth().weight(1f).padding(horizontal = 30.dp).clip(RoundedCornerShape(20.dp))
        )
        Text(film.title, color = Color.White, fontSize = 23.sp, fontWeight = FontWeight.ExtraBold, modifier = Modifier.padding(22.dp))
        Text(listOf(film.year, film.creator, film.source).filter { it.isNotBlank() }.joinToString(" • "), color = Pink, fontSize = 12.sp, modifier = Modifier.padding(horizontal = 22.dp))
        Text(film.description.ifBlank { "Материал найден во внешнем цифровом каталоге." }, color = Soft, fontSize = 13.sp, modifier = Modifier.padding(22.dp), maxLines = 5, overflow = TextOverflow.Ellipsis)
        if (film.license.isNotBlank()) Text("Лицензия: ${film.license}", color = Soft, fontSize = 10.sp, modifier = Modifier.padding(horizontal = 22.dp))
        Button(onClick = play, modifier = Modifier.fillMaxWidth().padding(horizontal = 22.dp), colors = ButtonDefaults.buttonColors(containerColor = Pink)) {
            Icon(if (film.directUrl.isNotBlank() || film.source == "Internet Archive") Icons.Default.PlayArrow else Icons.Default.OpenInBrowser, null)
            Spacer(Modifier.width(8.dp)); Text(if (film.directUrl.isNotBlank() || film.source == "Internet Archive") "СМОТРЕТЬ" else "ОТКРЫТЬ НА САЙТЕ ИСТОЧНИКА")
        }
        OutlinedButton(onClick = toggle, modifier = Modifier.fillMaxWidth().padding(22.dp), colors = ButtonDefaults.outlinedButtonColors(contentColor = Color.White)) {
            Icon(if (favorite) Icons.Default.Favorite else Icons.Default.FavoriteBorder, null, tint = Pink)
            Spacer(Modifier.width(8.dp)); Text(if (favorite) "УБРАТЬ ИЗ ИЗБРАННОГО" else "В ИЗБРАННОЕ")
        }
    }
}

@Composable
private fun PlayerScreen(title: String, url: String, back: () -> Unit) {
    val context = androidx.compose.ui.platform.LocalContext.current
    val exoPlayer = remember(url) { ExoPlayer.Builder(context).build().apply { setMediaItem(MediaItem.fromUri(url)); prepare(); playWhenReady = true } }
    DisposableEffect(exoPlayer) { onDispose { exoPlayer.release() } }
    Column(Modifier.fillMaxSize().background(Color.Black)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = back) { Icon(Icons.Default.ArrowBack, null, tint = Color.White) }
            Text(title, color = Color.White, fontWeight = FontWeight.Bold, maxLines = 1)
        }
        AndroidView(factory = { ctx -> PlayerView(ctx).apply { player = exoPlayer; useController = true } }, modifier = Modifier.fillMaxWidth().aspectRatio(16f / 9f))
    }
}

private object Catalog {
    fun search(term: String, series: Boolean): List<Film> {
        val jobs = listOf(
            runCatching { archiveSearch(term, series) }.getOrDefault(emptyList()),
            runCatching { locSearch(term) }.getOrDefault(emptyList()),
            runCatching { commonsSearch(term) }.getOrDefault(emptyList()),
            runCatching { peerTubeSearch(term) }.getOrDefault(emptyList()),
            runCatching { dailyMotionSearch(term) }.getOrDefault(emptyList()),
            runCatching { vkSearchPortal(term) }.getOrDefault(emptyList())
        ).flatten()
        return jobs.distinctBy { it.id }
            .sortedWith(compareBy<Film> { if (term.isBlank()) 0 else if (it.title.contains(term, true)) 0 else 1 }.thenBy { it.title.lowercase() })
    }

    private fun archiveSearch(term: String, series: Boolean): List<Film> {
        val q = if (series) {
            "mediatype:movies AND (subject:television OR subject:episode OR subject:\"TV series\")"
        } else {
            "mediatype:movies"
        }
        val safeTerm = term.replace("\"", "").trim()
        val full = if (safeTerm.isBlank()) q else q + " AND (title:\"" + safeTerm + "\" OR description:\"" + safeTerm + "\" OR subject:\"" + safeTerm + "\")"
        val endpoint = "https://archive.org/advancedsearch.php?q=" + enc(full) + "&fl[]=identifier,title,description,year,creator,licenseurl,rights&rows=80&page=1&output=json&sort[]=downloads+desc"
        val docs = request(URL(endpoint)).getJSONObject("response").getJSONArray("docs")
        return (0 until minOf(docs.length(), 18)).mapNotNull { i ->
            val d = docs.optJSONObject(i) ?: return@mapNotNull null
            val id = d.optString("identifier")
            if (id.isBlank()) return@mapNotNull null
            val streamUrl = runCatching { archiveStream(id) }.getOrNull().orEmpty()
            Film(
                "ia:" + id, d.optString("title", "Без названия"), d.optString("year"),
                clean(d.opt("description")), clean(d.opt("creator")), "Internet Archive",
                "https://archive.org/details/" + id,
                directUrl = streamUrl,
                license = d.optString("licenseurl").ifBlank { d.optString("rights") }
            )
        }
    }

    private fun locSearch(term: String): List<Film> {
        if (term.isBlank()) return emptyList()
        val endpoint = "https://www.loc.gov/film-and-videos/?q=" + enc(term) + "&fo=json&c=12"
        val results = request(URL(endpoint)).optJSONArray("results") ?: return emptyList()
        return (0 until results.length()).mapNotNull { i ->
            val d = results.optJSONObject(i) ?: return@mapNotNull null
            val page = d.optString("id").replace("http://", "https://")
            val title = d.optString("title")
            if (page.isBlank() || title.isBlank()) return@mapNotNull null
            val detail = runCatching { request(URL(page.trimEnd('/') + "/?fo=json")) }.getOrNull() ?: return@mapNotNull null
            if (detail.optJSONObject("item")?.optBoolean("access_restricted", false) == true) return@mapNotNull null
            val direct = findLocVideo(detail) ?: return@mapNotNull null
            Film("loc:" + page, title, d.optString("date"), clean(d.opt("description")),
                clean(d.opt("contributor")), "Library of Congress", page,
                imageUrl = d.optString("image"), directUrl = direct)
        }
    }

    private fun findLocVideo(root: JSONObject): String? {
        fun scan(value: Any?): String? {
            when (value) {
                is JSONObject -> {
                    if (!value.optBoolean("rights_restricted", false) && !value.optBoolean("download_restricted", false)) {
                        val mime = value.optString("mimetype").lowercase()
                        val direct = value.optString("video_stream").ifBlank { value.optString("video").ifBlank { value.optString("url") } }
                        if (direct.startsWith("https://") && (mime.startsWith("video/") || direct.substringBefore("?").matches(Regex("(?i).*\\.(mp4|m4v|mov|webm|m3u8|mpeg)$")))) return direct
                    }
                    val keys = value.keys()
                    while (keys.hasNext()) { val found = scan(value.opt(keys.next())); if (found != null) return found }
                }
                is org.json.JSONArray -> for (i in 0 until value.length()) { val found = scan(value.opt(i)); if (found != null) return found }
            }
            return null
        }
        return scan(root.opt("resources")) ?: scan(root.opt("resource"))
    }

    private fun commonsSearch(term: String): List<Film> {
        val search = if (term.isBlank()) "filetype:video" else term + " filetype:video"
        val endpoint = "https://commons.wikimedia.org/w/api.php?action=query&generator=search&gsrsearch=" + enc(search) +
            "&gsrnamespace=6&gsrlimit=30&prop=imageinfo&iiprop=url%7Cextmetadata&iiurlwidth=360&format=json"
        val pages = request(URL(endpoint)).optJSONObject("query")?.optJSONObject("pages") ?: return emptyList()
        val out = mutableListOf<Film>()
        val keys = pages.keys()
        while (keys.hasNext()) {
            val p = pages.optJSONObject(keys.next()) ?: continue
            val title = p.optString("title")
            val info = p.optJSONArray("imageinfo")?.optJSONObject(0) ?: continue
            val direct = info.optString("url")
            if (!direct.substringBefore("?").matches(Regex("(?i).*\\.(mp4|webm|ogv|ogg)$"))) continue
            val meta = info.optJSONObject("extmetadata")
            val license = meta?.optJSONObject("LicenseShortName")?.optString("value").orEmpty()
            val descriptionUrl = info.optString("descriptionurl")
            out.add(Film(
                "commons:" + p.optString("pageid"), title.removePrefix("File:"),
                "", "Свободный видеофайл из Wikimedia Commons.",
                "", "Wikimedia Commons", descriptionUrl.ifBlank { "https://commons.wikimedia.org/wiki/" + enc(title.replace(" ", "_")) },
                imageUrl = info.optString("thumburl"), directUrl = direct, license = license
            ))
        }
        return out
    }

    private fun peerTubeSearch(term: String): List<Film> {
        if (term.isBlank()) return emptyList()
        val endpoint = "https://peertube2.cpy.re/api/v1/search/videos?search=" + enc(term) + "&count=30&sort=-views"
        val data = request(URL(endpoint)).optJSONArray("data") ?: return emptyList()
        return (0 until data.length()).mapNotNull { i ->
            val v = data.optJSONObject(i) ?: return@mapNotNull null
            val privacy = v.optJSONObject("privacy")?.optInt("id", -1) ?: v.optInt("privacy", -1)
            val state = v.optJSONObject("state")?.optInt("id", -1) ?: v.optInt("state", -1)
            val licence = v.optJSONObject("licence")?.optInt("id", -1) ?: v.optInt("licence", -1)
            if (privacy != 1 || state != 1) return@mapNotNull null
            val hls = v.optJSONArray("streamingPlaylists")?.optJSONObject(0)?.optString("playlistUrl").orEmpty()
            val file = v.optJSONArray("files")?.optJSONObject(0)?.optString("fileUrl").orEmpty()
            val direct = hls.ifBlank { file }
            if (!direct.startsWith("https://")) return@mapNotNull null
            val host = v.optJSONObject("channel")?.optString("host") ?: v.optJSONObject("account")?.optString("host").orEmpty()
            val page = v.optString("url").ifBlank { "https://" + host + "/videos/watch/" + v.optString("uuid") }
            val thumb = v.optJSONArray("thumbnails")?.optJSONObject(0)?.optString("fileUrl").orEmpty().ifBlank { v.optString("thumbnailPath") }
            val image = if (thumb.startsWith("/")) "https://" + host + thumb else thumb
            Film("pt:" + v.optString("uuid"), v.optString("name", "Видео"), v.optString("publishedAt").take(4),
                clean(v.optString("description")), v.optJSONObject("account")?.optString("displayName").orEmpty(),
                "PeerTube", page, imageUrl = image, directUrl = direct,
                license = v.optJSONObject("licence")?.optString("label").orEmpty())
        }
    }
    private fun dailyMotionSearch(term: String): List<Film> {
        if (term.isBlank()) return emptyList()
        val endpoint = "https://api.dailymotion.com/videos?search=" + enc(term) +
            "&fields=id,title,thumbnail_url,url,created_time,owner.screenname,description&limit=20"
        val data = request(URL(endpoint)).optJSONArray("list") ?: return emptyList()
        return (0 until data.length()).mapNotNull { i ->
            val v = data.optJSONObject(i) ?: return@mapNotNull null
            val id = v.optString("id")
            val title = v.optString("title")
            val page = v.optString("url").ifBlank { if (id.isNotBlank()) "https://www.dailymotion.com/video/" + id else "" }
            if (id.isBlank() || title.isBlank() || !page.startsWith("https://")) return@mapNotNull null
            Film(
                "dm:" + id, title, v.optLong("created_time", 0L).let { if (it > 0) java.text.SimpleDateFormat("yyyy", java.util.Locale.US).format(java.util.Date(it * 1000)) else "" },
                clean(v.optString("description")), v.optString("owner.screenname"),
                "Dailymotion", page, imageUrl = v.optString("thumbnail_url")
            )
        }
    }

    private fun vkSearchPortal(term: String): List<Film> {
        if (term.isBlank()) return emptyList()
        val page = "https://vk.com/video?q=" + enc(term)
        return listOf(
            Film(
                "vk-search:" + term.lowercase().hashCode(), "Искать «" + term + "» в VK Видео",
                "", "Откройте публичные результаты поиска VK. Воспроизведение зависит от доступности видео и правил самой площадки.",
                "", "VK Видео", page
            )
        )
    }

    fun archiveStream(id: String): String? {
        val json = request(URL("https://archive.org/metadata/" + enc(id)))
        val metadata = json.optJSONObject("metadata") ?: return null
        val license = metadata.optString("licenseurl").ifBlank { metadata.optString("rights") }.lowercase()
        val allowed = license.contains("creativecommons.org") || license.contains("public domain") ||
            license.contains("publicdomain") || license.contains("cc0")
        if (!allowed) return null
        val files = json.optJSONArray("files") ?: return null
        val candidates = (0 until files.length()).mapNotNull { i ->
            val f = files.optJSONObject(i) ?: return@mapNotNull null
            val name = f.optString("name")
            val format = f.optString("format").lowercase()
            if (name.matches(Regex("(?i).*\\.(mp4|m4v|webm|ogv)$")) || format.contains("mpeg4") || format.contains("h.264")) name else null
        }
        val name = candidates.firstOrNull() ?: return null
        return "https://archive.org/download/" + id + "/" + name.split("/").joinToString("/") { enc(it).replace("+", "%20") }
    }

    private fun clean(v: Any?): String = when (v) {
        null, JSONObject.NULL -> ""
        is org.json.JSONArray -> (0 until v.length()).joinToString(", ") { v.optString(it) }
        else -> v.toString()
    }.replace(Regex("<[^>]*>"), " ").replace(Regex("\\s+"), " ").trim()

    private fun enc(s: String) = URLEncoder.encode(s, "UTF-8")

    private fun request(url: URL): JSONObject {
        val c = url.openConnection() as HttpURLConnection
        c.connectTimeout = 12000
        c.readTimeout = 18000
        c.setRequestProperty("User-Agent", "PINKFLIX-Android/1.1 (catalog search)")
        c.setRequestProperty("Accept", "application/json")
        return try {
            val code = c.responseCode
            if (code !in 200..299) error("HTTP " + code)
            JSONObject(c.inputStream.bufferedReader().use { it.readText() })
        } finally { c.disconnect() }
    }
}
