package com.pinkflix.app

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

data class Film(val id: String, val title: String, val year: String, val description: String, val creator: String)

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val prefs = getSharedPreferences("pinkflix", MODE_PRIVATE)
        setContent {
            var query by remember { mutableStateOf("") }
            var tab by remember { mutableStateOf("Главная") }
            var films by remember { mutableStateOf(emptyList<Film>()) }
            var busy by remember { mutableStateOf(false) }
            var message by remember { mutableStateOf("Загружаем каталог…") }
            var selected by remember { mutableStateOf<Film?>(null) }
            var stream by remember { mutableStateOf<String?>(null) }
            var favorites by remember { mutableStateOf(prefs.getStringSet("favorites", emptySet())?.toSet() ?: emptySet()) }
            val scope = rememberCoroutineScope()
            fun load() {
                busy = true
                scope.launch {
                    try {
                        val found = withContext(Dispatchers.IO) { Archive.search(query, tab == "Сериалы") }
                        films = if (tab == "Избранное") found.filter { it.id in favorites } else found
                        message = if (films.isEmpty()) "Ничего не найдено. Попробуйте другое название." else ""
                    } catch (_: Exception) { message = "Ошибка загрузки. Проверьте подключение к интернету." }
                    busy = false
                }
            }
            LaunchedEffect(Unit) { load() }
            MaterialTheme(colorScheme = darkColorScheme(background = Night, surface = Panel, primary = Pink)) {
                Surface(Modifier.fillMaxSize(), color = Night) {
                    when {
                        stream != null -> PlayerScreen(selected?.title ?: "PINKFLIX", stream!!, { stream = null })
                        selected != null -> DetailScreen(selected!!, selected!!.id in favorites, { selected = null }, {
                            val id = selected!!.id
                            favorites = if (id in favorites) favorites - id else favorites + id
                            prefs.edit().putStringSet("favorites", favorites).apply()
                        }, {
                            busy = true
                            scope.launch {
                                try {
                                    val url = withContext(Dispatchers.IO) { Archive.stream(selected!!.id) }
                                    if (url == null) message = "Совместимый видеопоток с открытой лицензией не найден."
                                    else stream = url
                                } catch (_: Exception) { message = "Не удалось получить видеопоток." }
                                busy = false
                            }
                        })
                        else -> Column(Modifier.fillMaxSize()) {
                            Row(Modifier.fillMaxWidth().padding(20.dp), verticalAlignment = Alignment.CenterVertically) {
                                Box(Modifier.size(42.dp).clip(RoundedCornerShape(13.dp)).background(Brush.linearGradient(listOf(Pink, Color(0xFF81165D)))), contentAlignment = Alignment.Center) {
                                    Icon(Icons.Default.PlayArrow, null, tint = Color.White, modifier = Modifier.size(30.dp))
                                }
                                Spacer(Modifier.width(11.dp))
                                Column(Modifier.weight(1f)) {
                                    Text("PINKFLIX", color = Color.White, fontSize = 22.sp, fontWeight = FontWeight.Black, letterSpacing = 1.4.sp)
                                    Text("ТВОЁ КИНО. ТВОИ ПРАВИЛА.", color = Pink, fontSize = 8.sp, fontWeight = FontWeight.Bold)
                                }
                                IconButton(onClick = { load() }) { Icon(Icons.Default.Refresh, null, tint = Color.White) }
                            }
                            OutlinedTextField(
                                value = query, onValueChange = { query = it }, modifier = Modifier.fillMaxWidth().padding(horizontal = 18.dp),
                                placeholder = { Text("Название фильма или сериала", color = Soft) },
                                leadingIcon = { Icon(Icons.Default.Search, null, tint = Pink) },
                                trailingIcon = { IconButton(onClick = { load() }) { Icon(Icons.Default.ArrowForward, null, tint = Pink) } },
                                singleLine = true, shape = RoundedCornerShape(15.dp),
                                colors = OutlinedTextFieldDefaults.colors(focusedBorderColor = Pink, unfocusedBorderColor = Panel, focusedTextColor = Color.White, unfocusedTextColor = Color.White, cursorColor = Pink, focusedContainerColor = Panel, unfocusedContainerColor = Panel)
                            )
                            Row(Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 12.dp), horizontalArrangement = Arrangement.SpaceEvenly) {
                                listOf("Главная", "Фильмы", "Сериалы", "Избранное").forEach { name ->
                                    FilterChip(selected = tab == name, onClick = { tab = name; load() }, label = { Text(name, fontSize = 10.sp) }, colors = FilterChipDefaults.filterChipColors(selectedContainerColor = Pink, selectedLabelColor = Color.White, labelColor = Soft, containerColor = Panel), border = null)
                                }
                            }
                            Text(if (tab == "Избранное") "МОЯ КОЛЛЕКЦИЯ" else "СМОТРИТЕ БЕСПЛАТНО", color = Color.White, fontSize = 14.sp, fontWeight = FontWeight.ExtraBold, modifier = Modifier.padding(horizontal = 20.dp, vertical = 8.dp))
                            when {
                                busy -> Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) { CircularProgressIndicator(color = Pink) }
                                films.isEmpty() -> Box(Modifier.fillMaxSize().padding(24.dp), contentAlignment = Alignment.Center) { Text(message, color = Soft) }
                                else -> LazyColumn(contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                                    items(films, key = { it.id }) { film ->
                                        Row(Modifier.fillMaxWidth().clip(RoundedCornerShape(16.dp)).background(Panel).clickable { selected = film }.padding(9.dp), verticalAlignment = Alignment.CenterVertically) {
                                            AsyncImage(model = "https://archive.org/services/img/" + film.id, contentDescription = film.title, modifier = Modifier.width(88.dp).height(118.dp).clip(RoundedCornerShape(10.dp)))
                                            Spacer(Modifier.width(13.dp))
                                            Column(Modifier.weight(1f)) {
                                                Text(film.title, color = Color.White, fontWeight = FontWeight.Bold, maxLines = 2, overflow = TextOverflow.Ellipsis)
                                                Text(film.year.ifBlank { "Открытый архив" }, color = Pink, fontSize = 11.sp, modifier = Modifier.padding(top = 5.dp))
                                                Text(film.description.ifBlank { "Бесплатный материал из открытого архива." }, color = Soft, fontSize = 11.sp, maxLines = 3, overflow = TextOverflow.Ellipsis, modifier = Modifier.padding(top = 7.dp))
                                                Text("СМОТРЕТЬ  →", color = Pink, fontSize = 10.sp, fontWeight = FontWeight.ExtraBold, modifier = Modifier.padding(top = 8.dp))
                                            }
                                        }
                                    }
                                }
                            }
                            Text("ОТКРЫТЫЙ КАТАЛОГ INTERNET ARCHIVE", color = Soft, fontSize = 9.sp, modifier = Modifier.align(Alignment.CenterHorizontally).padding(10.dp))
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun DetailScreen(film: Film, favorite: Boolean, back: () -> Unit, toggle: () -> Unit, play: () -> Unit) {
    Column(Modifier.fillMaxSize().background(Night)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = back) { Icon(Icons.Default.ArrowBack, null, tint = Color.White) }
            Text("О МАТЕРИАЛЕ", color = Color.White, fontWeight = FontWeight.Bold)
        }
        AsyncImage(model = "https://archive.org/services/img/" + film.id, contentDescription = film.title, modifier = Modifier.fillMaxWidth().weight(1f).padding(horizontal = 30.dp).clip(RoundedCornerShape(20.dp)))
        Text(film.title, color = Color.White, fontSize = 23.sp, fontWeight = FontWeight.ExtraBold, modifier = Modifier.padding(22.dp))
        Text(listOf(film.year, film.creator).filter { it.isNotBlank() }.joinToString(" • "), color = Pink, fontSize = 12.sp, modifier = Modifier.padding(horizontal = 22.dp))
        Text(film.description.ifBlank { "Материал из открытого цифрового архива Internet Archive." }, color = Soft, fontSize = 13.sp, modifier = Modifier.padding(22.dp), maxLines = 5, overflow = TextOverflow.Ellipsis)
        Button(onClick = play, modifier = Modifier.fillMaxWidth().padding(horizontal = 22.dp), colors = ButtonDefaults.buttonColors(containerColor = Pink)) { Icon(Icons.Default.PlayArrow, null); Spacer(Modifier.width(8.dp)); Text("СМОТРЕТЬ") }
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

private object Archive {
    fun search(term: String, series: Boolean): List<Film> {
        val category = if (series) "(subject:television OR subject:episode OR subject:\\"TV series\\")" else "(collection:feature_films OR collection:classic_cinema)"
        val license = "(licenseurl:*creativecommons.org* OR licenseurl:*publicdomain*)"
        val q = "mediatype:movies AND " + category + " AND " + license + if (term.isBlank()) "" else " AND title:\\"" + term.replace("\\"", "").trim() + "\\""
        val endpoint = "https://archive.org/advancedsearch.php?q=" + URLEncoder.encode(q, "UTF-8") + "&fl[]=identifier,title,description,year,creator&rows=50&page=1&output=json&sort[]=downloads+desc"
        val docs = request(URL(endpoint)).getJSONObject("response").getJSONArray("docs")
        return (0 until docs.length()).mapNotNull { i ->
            val d = docs.optJSONObject(i) ?: return@mapNotNull null
            val id = d.optString("identifier")
            if (id.isBlank()) null else Film(id, d.optString("title", "Без названия"), d.optString("year"), clean(d.opt("description")), clean(d.opt("creator")))
        }
    }
    fun stream(id: String): String? {
        val json = request(URL("https://archive.org/metadata/" + URLEncoder.encode(id, "UTF-8")))
        val license = json.optJSONObject("metadata")?.optString("licenseurl").orEmpty().lowercase()
        if (!license.contains("creativecommons.org") && !license.contains("publicdomain")) return null
        val files = json.optJSONArray("files") ?: return null
        val names = (0 until files.length()).mapNotNull { i ->
            val f = files.optJSONObject(i) ?: return@mapNotNull null
            val n = f.optString("name"); val format = f.optString("format").lowercase()
            if (n.endsWith(".mp4", true) || format.contains("mpeg4") || format.contains("h.264")) n else null
        }
        val name = names.firstOrNull() ?: return null
        return "https://archive.org/download/" + id + "/" + name.split("/").joinToString("/") { URLEncoder.encode(it, "UTF-8").replace("+", "%20") }
    }
    private fun clean(v: Any?): String = when (v) {
        null, JSONObject.NULL -> ""
        is org.json.JSONArray -> (0 until v.length()).joinToString(", ") { v.optString(it) }
        else -> v.toString()
    }.replace(Regex("<[^>]*>"), " ").replace(Regex("\\\\s+"), " ").trim()
    private fun request(url: URL): JSONObject {
        val c = url.openConnection() as HttpURLConnection
        c.connectTimeout = 15000; c.readTimeout = 20000
        c.setRequestProperty("User-Agent", "PINKFLIX-Android/1.0")
        return try {
            val code = c.responseCode
            if (code !in 200..299) error("HTTP " + code)
            JSONObject(c.inputStream.bufferedReader().use { it.readText() })
        } finally { c.disconnect() }
    }
}
