package com.nova.stream

import android.content.Context
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.SystemBarStyle
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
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

private val Bg = Color(0xFF080A12)
private val Panel = Color(0xFF111522)
private val Panel2 = Color(0xFF191F30)
private val Muted = Color(0xFF8D96AA)
private val Accent = Color(0xFF23D9F2)
private val Purple = Color(0xFF9867FF)

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val bars = SystemBarStyle.dark(android.graphics.Color.rgb(8, 10, 18))
        enableEdgeToEdge(statusBarStyle = bars, navigationBarStyle = bars)
        setContent {
            MaterialTheme(colorScheme = darkColorScheme(primary = Accent, background = Bg, surface = Panel)) {
                Surface(Modifier.fillMaxSize(), color = Bg) { Box(Modifier.safeDrawingPadding()) { App() } }
            }
        }
    }
}

@Composable
private fun App() {
    var playing by rememberSaveable { mutableStateOf<String?>(null) }
    var searching by rememberSaveable { mutableStateOf<String?>(null) }
    val prefs = androidx.compose.ui.platform.LocalContext.current.getSharedPreferences("nova", Context.MODE_PRIVATE)
    fun play(source: Source, id: String) {
        val entry = "${source.name}|$id"
        val old = prefs.getString("recents", "")!!.split("\n").filter { it.isNotEmpty() && it != entry }
        prefs.edit().putString("recents", (listOf(entry) + old).take(30).joinToString("\n")).apply()
        playing = entry
    }
    val current = playing
    val search = searching
    when {
        current != null -> { val (name, id) = current.split("|", limit = 2); PlayerScreen(Source.valueOf(name), id) { playing = null } }
        search != null -> { val (name, query) = search.split("|", limit = 2); val source = Source.valueOf(name); SearchScreen(source, query, onPick = { play(source, it) }) { searching = null } }
        else -> Home(onPlay = ::play, onSearch = { source, query -> searching = "${source.name}|$query" })
    }
}

@Composable
private fun Home(onPlay: (Source, String) -> Unit, onSearch: (Source, String) -> Unit) {
    val prefs = androidx.compose.ui.platform.LocalContext.current.getSharedPreferences("nova", Context.MODE_PRIVATE)
    var selected by rememberSaveable { mutableStateOf(Source.KICK) }
    var query by rememberSaveable { mutableStateOf("") }
    var tab by rememberSaveable { mutableStateOf("الرئيسية") }
    val recents = remember { prefs.getString("recents", "")!!.split("\n").filter { it.isNotEmpty() } }
    val platforms = listOf(Source.KICK, Source.YOUTUBE, Source.TWITCH, Source.NIMO)
    Column(Modifier.fillMaxSize()) {
        LazyColumn(Modifier.weight(1f).fillMaxWidth(), contentPadding = PaddingValues(bottom = 24.dp), verticalArrangement = Arrangement.spacedBy(20.dp)) {
            item {
                Row(Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 16.dp), verticalAlignment = Alignment.CenterVertically) {
                    Box(Modifier.size(42.dp).clip(RoundedCornerShape(14.dp)).background(Brush.linearGradient(listOf(Accent, Purple))), contentAlignment = Alignment.Center) { Text("N", color = Bg, fontWeight = FontWeight.Black, fontSize = 25.sp) }
                    Column(Modifier.weight(1f).padding(start = 12.dp)) {
                        Text("NOVA STREAM", fontSize = 20.sp, fontWeight = FontWeight.Black, letterSpacing = 1.5.sp, color = Color.White)
                        Text("كل بثوثك في مكان واحد", fontSize = 11.sp, color = Muted)
                    }
                    Surface(shape = CircleShape, color = Panel2, border = BorderStroke(1.dp, Color.White.copy(.07f))) { Text("●", color = Color(0xFF4FE39A), modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp), fontSize = 12.sp) }
                }
            }
            item {
                Column(Modifier.padding(horizontal = 18.dp)) {
                    Box(Modifier.fillMaxWidth().clip(RoundedCornerShape(26.dp)).background(Brush.linearGradient(listOf(Color(0xFF20264A), Color(0xFF17182E), Color(0xFF102B3A)))).padding(20.dp)) {
                        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                            Text("LIVE YOUR WORLD", color = Accent, fontSize = 10.sp, fontWeight = FontWeight.Bold, letterSpacing = 2.sp)
                            Text("اكتشف البث المباشر\nمن منصاتك المفضلة", color = Color.White, fontSize = 25.sp, lineHeight = 32.sp, fontWeight = FontWeight.ExtraBold)
                            Text("YouTube · Kick · Twitch · Nimo TV", color = Color(0xFFB8C2D8), fontSize = 12.sp)
                            Button(onClick = { tab = "استكشاف" }, colors = ButtonDefaults.buttonColors(containerColor = Accent, contentColor = Bg), shape = RoundedCornerShape(14.dp), contentPadding = PaddingValues(horizontal = 18.dp, vertical = 10.dp)) { Text("ابدأ الاستكشاف", fontWeight = FontWeight.Bold) }
                        }
                    }
                }
            }
            item {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    SectionTitle("المنصات", "اختر عالمك")
                    Row(Modifier.horizontalScroll(rememberScrollState()).padding(horizontal = 18.dp), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        platforms.forEach { source ->
                            val active = source == selected
                            Surface(onClick = { selected = source }, shape = RoundedCornerShape(16.dp), color = if (active) Color(source.color).copy(alpha = .16f) else Panel, border = BorderStroke(if (active) 1.5.dp else 1.dp, if (active) Color(source.color) else Color.White.copy(.07f))) {
                                Row(Modifier.padding(horizontal = 17.dp, vertical = 13.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    Box(Modifier.size(8.dp).clip(CircleShape).background(Color(source.color)))
                                    Text(source.title, color = if (active) Color.White else Muted, fontWeight = FontWeight.Bold, fontSize = 13.sp)
                                }
                            }
                        }
                    }
                }
            }
            item {
                Column(Modifier.padding(horizontal = 18.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    SectionTitle("ابحث عن بث", "قناة أو رابط مباشر")
                    OutlinedTextField(value = query, onValueChange = { query = it }, modifier = Modifier.fillMaxWidth(), placeholder = { Text("اكتب اسم القناة أو ألصق الرابط", color = Muted, fontSize = 13.sp) }, singleLine = true, shape = RoundedCornerShape(16.dp), colors = OutlinedTextFieldDefaults.colors(unfocusedContainerColor = Panel, focusedContainerColor = Panel, unfocusedBorderColor = Color.White.copy(.09f), focusedBorderColor = Accent, cursorColor = Accent))
                    Button(onClick = { if (query.isNotBlank()) onSearch(selected, query.trim()) }, modifier = Modifier.fillMaxWidth().height(52.dp), shape = RoundedCornerShape(16.dp), colors = ButtonDefaults.buttonColors(containerColor = Accent, contentColor = Bg)) { Text("⌕   بحث في ${selected.title}", fontWeight = FontWeight.ExtraBold, fontSize = 15.sp) }
                    val direct = parseInput(selected, query)
                    if (direct != null && selected != Source.YOUTUBE) TextButton(onClick = { onPlay(selected, direct) }, modifier = Modifier.align(Alignment.End)) { Text("تشغيل القناة مباشرة", color = Accent) }
                }
            }
            item { SectionTitle("الوصول السريع", "ابدأ من آخر ما شاهدت") }
            if (recents.isEmpty()) {
                item {
                    Box(Modifier.padding(horizontal = 18.dp).fillMaxWidth().clip(RoundedCornerShape(20.dp)).background(Panel).padding(22.dp), contentAlignment = Alignment.Center) {
                        Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Text("▶", color = Accent, fontSize = 28.sp)
                            Text("لا توجد مشاهدات بعد", color = Color.White, fontWeight = FontWeight.Bold)
                            Text("ابحث عن قناة وابدأ المشاهدة، وستظهر هنا", color = Muted, fontSize = 12.sp)
                        }
                    }
                }
            } else {
                items(recents.take(8)) { entry ->
                    val (name, id) = entry.split("|", limit = 2)
                    val source = Source.valueOf(name)
                    Surface(onClick = { onPlay(source, id) }, modifier = Modifier.padding(horizontal = 18.dp).fillMaxWidth(), shape = RoundedCornerShape(16.dp), color = Panel, border = BorderStroke(1.dp, Color.White.copy(.06f))) {
                        Row(Modifier.padding(14.dp), verticalAlignment = Alignment.CenterVertically) {
                            Box(Modifier.size(42.dp).clip(RoundedCornerShape(13.dp)).background(Color(source.color).copy(.15f)), contentAlignment = Alignment.Center) { Text(source.title.take(1), color = Color(source.color), fontWeight = FontWeight.Black, fontSize = 19.sp) }
                            Column(Modifier.weight(1f).padding(horizontal = 12.dp)) { Text(id, color = Color.White, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis); Text(source.title, color = Muted, fontSize = 11.sp) }
                            Text("▶", color = Accent, fontSize = 18.sp)
                        }
                    }
                }
            }
        }
        Row(Modifier.fillMaxWidth().padding(horizontal = 18.dp, vertical = 8.dp).clip(RoundedCornerShape(22.dp)).background(Color(0xFF151A29)).padding(vertical = 4.dp), horizontalArrangement = Arrangement.SpaceAround, verticalAlignment = Alignment.CenterVertically) {
            listOf("الرئيسية" to "⌂", "استكشاف" to "⌕", "المكتبة" to "▤", "حسابي" to "◉").forEach { (label, icon) ->
                val active = tab == label
                TextButton(onClick = { tab = label }) { Column(horizontalAlignment = Alignment.CenterHorizontally) { Text(icon, color = if (active) Accent else Muted, fontSize = 20.sp); Text(label, color = if (active) Color.White else Muted, fontSize = 10.sp, fontWeight = if (active) FontWeight.Bold else FontWeight.Normal) } }
            }
        }
    }
}

@Composable
private fun SectionTitle(title: String, subtitle: String) {
    Row(Modifier.fillMaxWidth().padding(horizontal = 20.dp), verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f)) { Text(title, color = Color.White, fontWeight = FontWeight.ExtraBold, fontSize = 17.sp); Text(subtitle, color = Muted, fontSize = 11.sp) }
        Text("•••", color = Muted, fontSize = 14.sp)
    }
}
