package com.nova.stream

import android.annotation.SuppressLint
import android.os.Bundle
import android.webkit.WebChromeClient
import android.webkit.WebResourceRequest
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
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
import androidx.compose.ui.platform.LocalContext
import org.json.JSONArray
import java.net.URLEncoder

private val BG = Color(0xFF080811)
private val PANEL = Color(0xFF151326)
private val PURPLE = Color(0xFF8B16F9)
private val CYAN = Color(0xFF22DDF2)
private val MUTED = Color(0xFFAAA3C1)

private enum class Platform(val label: String, val tint: Color) {
    KICK("Kick", Color(0xFF53E13B)),
    YOUTUBE("YouTube", Color(0xFFFF315B)),
    TWITCH("Twitch", Color(0xFFAD55FF)),
    NIMO("Nimo TV", Color(0xFF20D7E8))
}

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            MaterialTheme(colorScheme = darkColorScheme(primary = PURPLE, background = BG, surface = PANEL)) {
                NovaApp()
            }
        }
    }
}

@Composable
private fun NovaApp() {
    var page by rememberSaveable { mutableStateOf("home") }
    var platformName by rememberSaveable { mutableStateOf(Platform.KICK.name) }
    var query by rememberSaveable { mutableStateOf("") }
    var activeUrl by rememberSaveable { mutableStateOf("") }
    var activeTitle by rememberSaveable { mutableStateOf("") }
    var activeInput by rememberSaveable { mutableStateOf("") }
    var playerChatMode by rememberSaveable { mutableStateOf(false) }
    var fullScreen by rememberSaveable { mutableStateOf(false) }
    val context = LocalContext.current
    val preferences = remember(context) { context.getSharedPreferences("nova_stream_data", android.content.Context.MODE_PRIVATE) }
    val recent = remember(preferences) { mutableStateListOf<Pair<String, String>>().apply { addAll(readEntries(preferences.getString("recent", "[]") ?: "[]")) } }
    val favorite = remember(preferences) { mutableStateListOf<Pair<String, String>>().apply { addAll(readEntries(preferences.getString("favorites", "[]") ?: "[]")) } }
    LaunchedEffect(recent.toList()) {
        preferences.edit().putString("recent", writeEntries(recent)).apply()
    }
    LaunchedEffect(favorite.toList()) {
        preferences.edit().putString("favorites", writeEntries(favorite)).apply()
    }
    val platform = Platform.valueOf(platformName)

    fun search() {
        if (query.isNotBlank()) {
            activeUrl = makeSearchUrl(platform, query.trim())
            activeTitle = "بحث " + platform.label
            page = "browser"
        }
    }
    fun play(input: String, title: String) {
        activeUrl = makePlayerUrl(platform, input)
        activeTitle = title.ifBlank { platform.label }
        activeInput = input
        playerChatMode = false
        fullScreen = false
        recent.removeAll { it.second == input }
        recent.add(0, platform.name to input)
        page = "player"
    }

    Surface(Modifier.fillMaxSize(), color = BG) {
        if (page == "player" || page == "browser") {
            Column(Modifier.fillMaxSize()) {
                if (!fullScreen) {
                    Row(Modifier.fillMaxWidth().background(PANEL).padding(14.dp), verticalAlignment = Alignment.CenterVertically) {
                        Text("‹", color = Color.White, fontSize = 32.sp, modifier = Modifier.clickable { fullScreen = false; playerChatMode = false; page = if (page == "player") "home" else "search" }.padding(end = 12.dp))
                        Column(Modifier.weight(1f)) {
                            Text(activeTitle, color = Color.White, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            Text(if (page == "player") "NOVA PLAYER" else "WEB SEARCH", color = CYAN, fontSize = 9.sp, letterSpacing = 2.sp)
                        }
                    }
                }
                Box(Modifier.weight(1f).fillMaxWidth()) {
                    NovaWebView(
                    url = if (page == "player" && playerChatMode) makeChatUrl(platform, activeUrl) else activeUrl,
                    modifier = Modifier.fillMaxSize(),
                    onOpenResult = if (page == "browser") { tapped ->
                        activeInput = tapped
                        activeUrl = makePlayerUrl(platform, tapped)
                        activeTitle = "مشاهدة • " + platform.label
                        recent.removeAll { it.second == tapped }
                        recent.add(0, platform.name to tapped)
                        page = "player"
                    } else null
                    )
                    if (fullScreen) {
                        Text("×", color = Color.White, fontSize = 30.sp, modifier = Modifier.align(Alignment.TopEnd).padding(12.dp).clickable { fullScreen = false })
                    }
                }
                if (page == "player" && !fullScreen) {
                    PlayerActionBar(
                        platform = platform,
                        isFavorite = favorite.contains(platform.name to activeInput),
                        isChatMode = playerChatMode,
                        onToggleChat = { playerChatMode = !playerChatMode },
                        onFullScreen = { fullScreen = true },
                        onFavorite = {
                            val entry = platform.name to activeInput
                            if (favorite.contains(entry)) favorite.remove(entry) else favorite.add(0, entry)
                        }
                    )
                }
            }
        } else {
            Column(Modifier.fillMaxSize()) {
                when (page) {
                    "home" -> HomePage(platform, { platformName = it.name }, query, { query = it }, ::search, { page = "categories" }, ::play, recent)
                    "search" -> SearchPage(platform, { platformName = it.name }, query, { query = it }, ::search)
                    "categories" -> CategoriesPage { platformName = it.name; page = "search" }
                    "library" -> LibraryPage(recent, favorite, { p, id -> platformName = p; activeInput = id; activeUrl = makePlayerUrl(Platform.valueOf(p), id); activeTitle = id; playerChatMode = false; fullScreen = false; page = "player" })
                    else -> SettingsPage()
                }
                BottomBar(page) { page = it }
            }
        }
    }
}

@Composable
private fun PlayerActionBar(
    platform: Platform,
    isFavorite: Boolean,
    isChatMode: Boolean,
    onToggleChat: () -> Unit,
    onFullScreen: () -> Unit,
    onFavorite: () -> Unit
) {
    Column(Modifier.fillMaxWidth().background(PANEL).padding(horizontal = 14.dp, vertical = 10.dp), verticalArrangement = Arrangement.spacedBy(9.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text("NOVA PLAYER", color = Color.White, fontWeight = FontWeight.Bold, fontSize = 13.sp)
                Text(platform.label + " • تشغيل داخل التطبيق", color = MUTED, fontSize = 10.sp)
            }
            Text("● LIVE", color = platform.tint, fontWeight = FontWeight.Black, fontSize = 11.sp)
        }
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedButton(onClick = onToggleChat, modifier = Modifier.weight(1f)) {
                Text(if (isChatMode) "▶ المشغّل" else "دردشة المنصة")
            }
            OutlinedButton(onClick = onFullScreen, modifier = Modifier.weight(1f)) {
                Text("⛶ ملء الشاشة")
            }
        }
        Text("الجودة والتحكم بالصوت متاحان من مشغّل المنصة نفسه.", color = MUTED, fontSize = 10.sp)
        OutlinedButton(onClick = onFavorite, modifier = Modifier.fillMaxWidth()) {
            Text(if (isFavorite) "♥ تمت الإضافة إلى المفضلة" else "♡ إضافة إلى المفضلة")
        }
    }
}

@Composable
private fun ColumnScope.HomePage(
    selected: Platform, choose: (Platform) -> Unit, query: String, changeQuery: (String) -> Unit,
    search: () -> Unit, explore: () -> Unit, play: (String, String) -> Unit,
    recent: List<Pair<String, String>>
) {
    LazyColumn(Modifier.weight(1f).fillMaxWidth(), contentPadding = PaddingValues(bottom = 20.dp), verticalArrangement = Arrangement.spacedBy(19.dp)) {
        item {
            Row(Modifier.fillMaxWidth().padding(horizontal = 19.dp, vertical = 16.dp), verticalAlignment = Alignment.CenterVertically) {
                Box(Modifier.size(43.dp).clip(RoundedCornerShape(14.dp)).background(Brush.linearGradient(listOf(PURPLE, CYAN))), contentAlignment = Alignment.Center) { Text("▶", color = Color.White, fontSize = 22.sp) }
                Column(Modifier.weight(1f).padding(start = 11.dp)) {
                    Text("NOVA STREAM", color = Color.White, fontSize = 20.sp, fontWeight = FontWeight.Black, letterSpacing = 1.2.sp)
                    Text("WATCH  •  STREAM  •  ENJOY", color = MUTED, fontSize = 9.sp, letterSpacing = 1.4.sp)
                }
                Text("⌕", color = Color.White, fontSize = 28.sp, modifier = Modifier.clickable { explore() }.padding(8.dp))
                Text("♧", color = Color.White, fontSize = 22.sp)
            }
        }
        item {
            Box(Modifier.padding(horizontal = 17.dp).fillMaxWidth().clip(RoundedCornerShape(24.dp)).background(Brush.linearGradient(listOf(Color(0xFF32105E), Color(0xFF17132C), Color(0xFF102D40)))).padding(20.dp)) {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text("NOVA STREAM", color = CYAN, fontWeight = FontWeight.Black, fontSize = 11.sp, letterSpacing = 3.sp)
                    Text("كل بثوثك المفضلة\nفي مكان واحد", color = Color.White, fontSize = 26.sp, lineHeight = 33.sp, fontWeight = FontWeight.ExtraBold)
                    Text("اكتشف القنوات والبثوث المباشرة", color = Color(0xFFD2CBE6), fontSize = 12.sp)
                    Button(onClick = explore, colors = ButtonDefaults.buttonColors(containerColor = PURPLE), shape = RoundedCornerShape(13.dp)) { Text("ابدأ المشاهدة الآن  ▶", color = Color.White, fontWeight = FontWeight.Bold) }
                }
            }
        }
        item { Heading("المنصات الرئيسية", "اختر المنصة التي تريدها") }
        item {
            Row(Modifier.horizontalScroll(rememberScrollState()).padding(horizontal = 17.dp), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                Platform.values().forEach { p ->
                    val active = p == selected
                    Surface(onClick = { choose(p) }, shape = RoundedCornerShape(16.dp), color = if (active) p.tint.copy(.17f) else PANEL, border = BorderStroke(if (active) 1.5.dp else 1.dp, if (active) p.tint else Color.White.copy(.07f))) {
                        Column(Modifier.width(83.dp).padding(vertical = 13.dp), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Box(Modifier.size(34.dp).clip(RoundedCornerShape(11.dp)).background(p.tint.copy(.18f)), contentAlignment = Alignment.Center) { Text(p.label.take(1), color = p.tint, fontSize = 20.sp, fontWeight = FontWeight.Black) }
                            Text(p.label, color = Color.White, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                        }
                    }
                }
            }
        }
        item {
            Column(Modifier.padding(horizontal = 18.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Heading("اكتشف البثوث", "ابحث عن قناة أو رابط مباشر")
                OutlinedTextField(query, changeQuery, Modifier.fillMaxWidth(), placeholder = { Text("اسم القناة أو رابط البث...", color = MUTED, fontSize = 12.sp) }, singleLine = true, shape = RoundedCornerShape(15.dp), colors = OutlinedTextFieldDefaults.colors(unfocusedContainerColor = PANEL, focusedContainerColor = PANEL, unfocusedBorderColor = Color.White.copy(.09f), focusedBorderColor = PURPLE, cursorColor = CYAN))
                Button(onClick = search, Modifier.fillMaxWidth().height(50.dp), shape = RoundedCornerShape(15.dp), colors = ButtonDefaults.buttonColors(containerColor = PURPLE)) { Text("⌕   بحث في " + selected.label, color = Color.White, fontWeight = FontWeight.Bold) }
            }
        }
        item { Heading("محتوى مميز", "منصاتك في واجهة واحدة") }
        item {
            Row(Modifier.horizontalScroll(rememberScrollState()).padding(horizontal = 17.dp), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                Platform.values().forEach { p ->
                    Surface(onClick = { choose(p) }, shape = RoundedCornerShape(18.dp), color = PANEL, border = BorderStroke(1.dp, p.tint.copy(.45f)), modifier = Modifier.width(145.dp).height(90.dp)) {
                        Column(Modifier.padding(13.dp), verticalArrangement = Arrangement.SpaceBetween) {
                            Text("● LIVE", color = p.tint, fontSize = 10.sp, fontWeight = FontWeight.Black)
                            Text(p.label, color = Color.White, fontSize = 17.sp, fontWeight = FontWeight.ExtraBold)
                        }
                    }
                }
            }
        }
        item { Heading("تابع المشاهدة", "آخر ما فتحته") }
        if (recent.isEmpty()) item { EmptyPanel("لا يوجد سجل مشاهدة بعد", "ابحث عن قناة لبدء المشاهدة") }
        else items(recent.take(5)) { item -> RecentRow(item.first, item.second) { play(item.second, item.second) } }
    }
}

@Composable
private fun SearchPage(selected: Platform, choose: (Platform) -> Unit, query: String, change: (String) -> Unit, search: () -> Unit) {
    Column(Modifier.fillMaxSize().padding(18.dp), verticalArrangement = Arrangement.spacedBy(16.dp)) {
        Text("البحث في NOVA STREAM", color = Color.White, fontSize = 23.sp, fontWeight = FontWeight.ExtraBold)
        Text("اختر منصة ثم ابحث عن قناة أو الصق رابطاً", color = MUTED, fontSize = 12.sp)
        Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Platform.values().forEach { p -> FilterChip(selected == p, { choose(p) }, label = { Text(p.label) }) }
        }
        OutlinedTextField(query, change, Modifier.fillMaxWidth(), placeholder = { Text("اسم القناة أو الرابط") }, singleLine = true)
        Button(onClick = search, Modifier.fillMaxWidth()) { Text("بحث") }
        Text("يمكنك لصق رابط القناة أو البث مباشرة.", color = MUTED, fontSize = 12.sp)
    }
}

@Composable
private fun CategoriesPage(onChoose: (Platform) -> Unit) {
    LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(18.dp), verticalArrangement = Arrangement.spacedBy(13.dp)) {
        item { Text("استكشف المنصات", color = Color.White, fontSize = 24.sp, fontWeight = FontWeight.ExtraBold); Text("اختر منصة لتصفح محتواها", color = MUTED, fontSize = 12.sp) }
        items(Platform.values().toList()) { p ->
            Surface(onClick = { onChoose(p) }, shape = RoundedCornerShape(20.dp), color = PANEL, border = BorderStroke(1.dp, p.tint.copy(.45f))) {
                Row(Modifier.fillMaxWidth().padding(19.dp), verticalAlignment = Alignment.CenterVertically) {
                    Box(Modifier.size(48.dp).clip(RoundedCornerShape(14.dp)).background(p.tint.copy(.16f)), contentAlignment = Alignment.Center) { Text(p.label.take(1), color = p.tint, fontSize = 24.sp, fontWeight = FontWeight.Black) }
                    Column(Modifier.weight(1f).padding(start = 14.dp)) { Text(p.label, color = Color.White, fontSize = 17.sp, fontWeight = FontWeight.Bold); Text("تصفح وابحث عن القنوات", color = MUTED, fontSize = 11.sp) }
                    Text("›", color = p.tint, fontSize = 28.sp)
                }
            }
        }
    }
}

@Composable
private fun LibraryPage(recent: List<Pair<String, String>>, favorite: List<Pair<String, String>>, open: (String, String) -> Unit) {
    LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(18.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        item { Text("مكتبتي", color = Color.White, fontSize = 24.sp, fontWeight = FontWeight.ExtraBold); Text("المفضلة وسجل المشاهدة", color = MUTED, fontSize = 12.sp) }
        item { Text("♥  المفضلة", color = Color.White, fontSize = 17.sp, fontWeight = FontWeight.Bold) }
        if (favorite.isEmpty()) item { EmptyPanel("قائمتك فارغة", "ستظهر القنوات المفضلة هنا") }
        items(favorite) { RecentRow(it.first, it.second) { open(it.first, it.second) } }
        item { Text("◷  سجل المشاهدة", color = Color.White, fontSize = 17.sp, fontWeight = FontWeight.Bold) }
        if (recent.isEmpty()) item { EmptyPanel("لا يوجد سجل بعد", "ستظهر هنا القنوات التي فتحتها") }
        items(recent) { RecentRow(it.first, it.second) { open(it.first, it.second) } }
    }
}

@Composable
private fun SettingsPage() {
    Column(Modifier.fillMaxSize().padding(18.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
        Text("الإعدادات", color = Color.White, fontSize = 24.sp, fontWeight = FontWeight.ExtraBold)
        Text("NOVA STREAM  •  الإصدار 0.3", color = CYAN, fontSize = 11.sp)
        listOf("المظهر" to "الوضع الليلي", "جودة التشغيل" to "تلقائي", "اللغة" to "العربية", "الإشعارات" to "قريباً", "حول التطبيق" to "NOVA STREAM").forEach { item ->
            Surface(shape = RoundedCornerShape(15.dp), color = PANEL) { Row(Modifier.fillMaxWidth().padding(17.dp), horizontalArrangement = Arrangement.SpaceBetween) { Text(item.first, color = Color.White, fontWeight = FontWeight.SemiBold); Text(item.second, color = MUTED, fontSize = 12.sp) } }
        }
    }
}

@Composable
private fun BottomBar(page: String, navigate: (String) -> Unit) {
    val destinations = listOf("home" to ("الرئيسية" to "⌂"), "library" to ("المكتبة" to "▣"), "search" to ("بحث" to "⌕"), "categories" to ("استكشاف" to "♡"), "settings" to ("الإعدادات" to "⚙"))
    Row(Modifier.fillMaxWidth().background(Color(0xFF11101D)).padding(horizontal = 2.dp, vertical = 5.dp), horizontalArrangement = Arrangement.SpaceAround, verticalAlignment = Alignment.CenterVertically) {
        destinations.forEach { item ->
            TextButton(onClick = { navigate(item.first) }, contentPadding = PaddingValues(horizontal = 4.dp, vertical = 4.dp)) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(item.second.second, color = if (page == item.first) CYAN else MUTED, fontSize = 21.sp, fontWeight = FontWeight.Bold)
                    Text(item.second.first, color = if (page == item.first) Color.White else MUTED, fontSize = 9.sp)
                }
            }
        }
    }
}

@Composable
private fun Heading(title: String, subtitle: String) {
    Row(Modifier.fillMaxWidth().padding(horizontal = 19.dp), verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f)) { Text(title, color = Color.White, fontSize = 17.sp, fontWeight = FontWeight.ExtraBold); Text(subtitle, color = MUTED, fontSize = 10.sp) }
        Text("•••", color = PURPLE, fontSize = 15.sp)
    }
}

@Composable
private fun EmptyPanel(title: String, subtitle: String) {
    Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(18.dp)).background(PANEL).padding(23.dp), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(7.dp)) {
        Text("▶", color = PURPLE, fontSize = 26.sp)
        Text(title, color = Color.White, fontWeight = FontWeight.Bold)
        Text(subtitle, color = MUTED, fontSize = 11.sp)
    }
}

@Composable
private fun RecentRow(platform: String, id: String, onClick: () -> Unit) {
    val p = runCatching { Platform.valueOf(platform) }.getOrDefault(Platform.KICK)
    Surface(onClick = onClick, modifier = Modifier.fillMaxWidth(), shape = RoundedCornerShape(15.dp), color = PANEL) {
        Row(Modifier.padding(13.dp), verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.size(42.dp).clip(RoundedCornerShape(12.dp)).background(p.tint.copy(.16f)), contentAlignment = Alignment.Center) { Text(p.label.take(1), color = p.tint, fontWeight = FontWeight.Black, fontSize = 20.sp) }
            Column(Modifier.weight(1f).padding(horizontal = 12.dp)) { Text(id, color = Color.White, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis); Text(p.label, color = MUTED, fontSize = 10.sp) }
            Text("▶", color = CYAN)
        }
    }
}

@SuppressLint("SetJavaScriptEnabled")
@Composable
private fun NovaWebView(url: String, modifier: Modifier = Modifier, onOpenResult: ((String) -> Unit)? = null) {
    key(url) {
        AndroidView(modifier = modifier, factory = { context ->
            WebView(context).apply {
                settings.javaScriptEnabled = true
                settings.domStorageEnabled = true
                settings.mediaPlaybackRequiresUserGesture = false
                webChromeClient = WebChromeClient()
                webViewClient = object : WebViewClient() {
                    override fun shouldOverrideUrlLoading(view: WebView?, request: WebResourceRequest?): Boolean {
                        val target = request?.url?.toString() ?: return false
                        if (onOpenResult != null && request.isForMainFrame &&
                            (target.contains("kick.com/") || target.contains("youtube.com/watch") ||
                             target.contains("youtu.be/") || target.contains("twitch.tv/") ||
                             target.contains("nimo.tv/"))) {
                            onOpenResult(target)
                            return true
                        }
                        return false
                    }
                }
                loadUrl(url)
            }
        })
    }
}

private fun makeSearchUrl(platform: Platform, query: String): String {
    val q = URLEncoder.encode(query, "UTF-8")
    if (query.startsWith("http")) return query
    return when (platform) {
        Platform.KICK -> "https://kick.com/search?query=$q"
        Platform.YOUTUBE -> "https://m.youtube.com/results?search_query=$q"
        Platform.TWITCH -> "https://m.twitch.tv/search?term=$q"
        Platform.NIMO -> "https://www.nimo.tv/search?keyword=$q"
    }
}

private fun makePlayerUrl(platform: Platform, input: String): String {
    val clean = input.trim()
    val uri = runCatching { android.net.Uri.parse(clean) }.getOrNull()
    val host = uri?.host?.lowercase().orEmpty()
    val path = uri?.path.orEmpty().trim('/')

    return when (platform) {
        Platform.KICK -> {
            val channel = if (clean.startsWith("http", true)) {
                path.split('/').firstOrNull().orEmpty().takeIf {
                    it.isNotBlank() && it !in listOf("video", "videos", "categories", "clips")
                }.orEmpty()
            } else clean.removePrefix("@").substringBefore('/').substringBefore('?')
            if (channel.isNotBlank()) "https://player.kick.com/" + channel else clean
        }
        Platform.YOUTUBE -> {
            val videoId = when {
                host.contains("youtu.be") -> path.substringBefore('/')
                else -> Regex("(?:v=|/live/|/shorts/|/embed/)([A-Za-z0-9_-]{11})").find(clean)?.groupValues?.get(1)
            }
            when {
                videoId != null -> "https://www.youtube.com/embed/" + videoId + "?autoplay=1&playsinline=1"
                clean.startsWith("http", true) -> clean
                else -> "https://www.youtube.com/embed/" + clean + "?autoplay=1&playsinline=1"
            }
        }
        Platform.TWITCH -> {
            val channel = if (clean.startsWith("http", true)) {
                path.split('/').firstOrNull().orEmpty().takeIf { it !in listOf("videos", "directory", "downloads") }.orEmpty()
            } else clean.removePrefix("@").substringBefore('/').substringBefore('?')
            if (channel.isNotBlank()) "https://player.twitch.tv/?channel=" + channel + "&parent=appassets.androidplatform.net" else clean
        }
        Platform.NIMO -> {
            if (clean.startsWith("http", true)) clean else "https://www.nimo.tv/" + clean
        }
    }
}


private fun makeChatUrl(platform: Platform, playerUrl: String): String {
    val uri = runCatching { android.net.Uri.parse(playerUrl) }.getOrNull()
    return when (platform) {
        Platform.KICK -> {
            val channel = uri?.path?.trim('/')?.substringBefore('/')?.orEmpty()
            if (channel.isNotBlank()) "https://kick.com/" + channel + "/chatroom" else "https://kick.com"
        }
        Platform.TWITCH -> {
            val channel = uri?.getQueryParameter("channel").orEmpty()
            if (channel.isNotBlank()) "https://www.twitch.tv/embed/" + channel + "/chat?parent=appassets.androidplatform.net" else "https://www.twitch.tv"
        }
        Platform.YOUTUBE -> {
            val videoId = Regex("/embed/([A-Za-z0-9_-]{11})").find(playerUrl)?.groupValues?.get(1)
            if (videoId != null) "https://www.youtube.com/live_chat?v=" + videoId + "&embed_domain=appassets.androidplatform.net" else "https://m.youtube.com"
        }
        Platform.NIMO -> {
            val channel = uri?.path?.trim('/')?.substringBefore('/')?.orEmpty()
            if (channel.isNotBlank()) "https://www.nimo.tv/" + channel else "https://www.nimo.tv"
        }
    }
}

private fun readEntries(raw: String): List<Pair<String, String>> = runCatching {
    val array = JSONArray(raw)
    (0 until array.length()).mapNotNull { index ->
        val item = array.optJSONArray(index) ?: return@mapNotNull null
        val first = item.optString(0)
        val second = item.optString(1)
        if (first.isBlank() || second.isBlank()) null else first to second
    }
}.getOrDefault(emptyList())

private fun writeEntries(entries: List<Pair<String, String>>): String {
    val array = JSONArray()
    entries.forEach { (platform, value) ->
        array.put(JSONArray().put(platform).put(value))
    }
    return array.toString()
}
