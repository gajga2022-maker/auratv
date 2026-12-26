package tv.aura.ui

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.tv.foundation.lazy.list.TvLazyColumn
import androidx.tv.foundation.lazy.list.TvLazyRow
import androidx.tv.foundation.lazy.list.items
import tv.aura.data.SeedData
import tv.aura.domain.Channel
import tv.aura.ui.theme.AText
import tv.aura.ui.theme.Aura
import tv.aura.ui.theme.glass

@Composable
fun MoviesScreen() {
    val movies = remember { SeedData.channels.filter { it.bouquet == "Movies" } }
    PosterShelfScreen("Movies", "VOD movies from your Xtream playlist will appear here.", movies)
}

@Composable
fun SeriesScreen() {
    val shows = remember {
        SeedData.channels.filter { it.bouquet == "Entertainment" || it.bouquet == "Docs" }
    }
    PosterShelfScreen("Series", "Series and episodes from your playlist will appear here.", shows)
}

@Composable
fun CatchUpScreen() {
    Column(Modifier.fillMaxSize().glass().padding(22.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        AText("Catch-Up", size = 28.sp, weight = FontWeight.Bold)
        AText("Archive / timeshift programmes will appear here.", color = Aura.TextSecondary, size = 14.sp)
        TvLazyColumn(verticalArrangement = Arrangement.spacedBy(6.dp)) {
            items(SeedData.channels, key = { it.num }) { ch ->
                FocusRow {
                    AText("${ch.num}", Modifier.width(48.dp), color = Aura.Cyan, size = 16.sp, weight = FontWeight.Bold, mono = true)
                    AText(ch.name, Modifier.weight(1f), size = 15.sp, weight = FontWeight.SemiBold)
                    AText("7-day archive", color = Aura.TextMuted, size = 12.sp)
                }
            }
        }
    }
}

@Composable
fun EpgGuideScreen() {
    Column(Modifier.fillMaxSize().glass().padding(22.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        AText("EPG Guide", size = 28.sp, weight = FontWeight.Bold)
        AText("A full multi-channel time grid will replace this list.", color = Aura.TextSecondary, size = 14.sp)
        TvLazyColumn(verticalArrangement = Arrangement.spacedBy(6.dp)) {
            items(SeedData.channels, key = { it.num }) { ch ->
                FocusRow {
                    AText("${ch.num}", Modifier.width(48.dp), color = Aura.Cyan, size = 16.sp, weight = FontWeight.Bold, mono = true)
                    AText(ch.name, Modifier.width(190.dp), size = 14.sp, weight = FontWeight.SemiBold)
                    AText(ch.time, Modifier.width(110.dp), color = Aura.Amber, size = 12.sp, mono = true)
                    AText(ch.prog, Modifier.weight(1f), size = 14.sp)
                    AText(ch.next.firstOrNull()?.second.orEmpty(), color = Aura.TextSecondary, size = 12.sp)
                }
            }
        }
    }
}

@Composable
fun SearchScreen() {
    var query by remember { mutableStateOf("") }
    var inputFocused by remember { mutableStateOf(false) }
    val results = remember(query) {
        if (query.isBlank()) emptyList()
        else SeedData.channels.filter {
            it.name.contains(query, true) || it.prog.contains(query, true) ||
                it.num.toString().contains(query)
        }
    }
    Column(Modifier.fillMaxSize().glass().padding(22.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        AText("Search", size = 28.sp, weight = FontWeight.Bold)
        BasicTextField(
            value = query, onValueChange = { query = it }, singleLine = true,
            textStyle = TextStyle(color = Aura.TextPrimary, fontSize = 16.sp),
            cursorBrush = SolidColor(Aura.Cyan),
            modifier = Modifier.fillMaxWidth()
                .clip(Aura.RowShape).background(Color.White.copy(alpha = 0.05f))
                .border(1.dp, if (inputFocused) Aura.Cyan else Aura.Hairline, Aura.RowShape)
                .onFocusChanged { inputFocused = it.isFocused }
                .padding(14.dp),
        )
        if (query.isBlank()) {
            AText("Type a channel name, number or programme.", color = Aura.TextMuted, size = 13.sp)
        } else if (results.isEmpty()) {
            AText("No results for \"$query\".", color = Aura.TextMuted, size = 13.sp)
        } else {
            TvLazyColumn(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                items(results, key = { it.num }) { ch ->
                    FocusRow {
                        AText("${ch.num}", Modifier.width(48.dp), color = Aura.Cyan, size = 16.sp, weight = FontWeight.Bold, mono = true)
                        AText(ch.name, Modifier.weight(1f), size = 15.sp, weight = FontWeight.SemiBold)
                        AText(ch.prog, color = Aura.TextSecondary, size = 12.sp)
                    }
                }
            }
        }
    }
}

@Composable
fun SettingsScreen(onSave: (server: String, user: String, pass: String) -> Unit = { _, _, _ -> }) {
    var server by remember { mutableStateOf("http://") }
    var user by remember { mutableStateOf("") }
    var pass by remember { mutableStateOf("") }
    var status by remember { mutableStateOf("Not connected") }
    var btnFocused by remember { mutableStateOf(false) }
    Column(
        Modifier.width(560.dp).glass().padding(28.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        AText("Playlist login (Xtream Codes)", size = 22.sp, weight = FontWeight.Bold)
        FormField("Server URL", server) { server = it }
        FormField("Username", user) { user = it }
        FormField("Password", pass, secret = true) { pass = it }
        Box(
            Modifier.clip(Aura.Pill)
                .background(if (btnFocused) Aura.Cyan else Aura.Cyan.copy(alpha = 0.35f))
                .onFocusChanged { btnFocused = it.isFocused }
                .clickable {
                    onSave(server.trim(), user.trim(), pass)
                    status = "Saved. Playlist import is not wired up yet."
                }
                .padding(horizontal = 24.dp, vertical = 10.dp),
        ) { AText("Connect", size = 14.sp, weight = FontWeight.SemiBold) }
        AText(status, color = Aura.TextSecondary, size = 12.sp)
    }
}

@Composable
private fun PosterShelfScreen(title: String, subtitle: String, list: List<Channel>) {
    Column(Modifier.fillMaxSize().glass().padding(22.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        AText(title, size = 28.sp, weight = FontWeight.Bold)
        AText(subtitle, color = Aura.TextSecondary, size = 14.sp)
        TvLazyRow(horizontalArrangement = Arrangement.spacedBy(14.dp)) {
            items(list, key = { it.num }) { ch -> PosterCard(ch) }
        }
    }
}

@Composable
private fun PosterCard(ch: Channel) {
    var focused by remember { mutableStateOf(false) }
    val scale by animateFloatAsState(if (focused) 1.06f else 1f, label = "poster")
    val shape = RoundedCornerShape(14.dp)
    Box(
        Modifier.size(width = 150.dp, height = 220.dp)
            .graphicsLayer { scaleX = scale; scaleY = scale }
            .clip(shape)
            .background(Brush.linearGradient(listOf(Color(ch.gradA), Color(ch.gradB))))
            .border(1.dp, if (focused) Aura.BorderFocus else Color.White.copy(alpha = 0.18f), shape)
            .onFocusChanged { focused = it.isFocused }
            .clickable { }
            .padding(12.dp),
        contentAlignment = Alignment.BottomStart,
    ) { AText(ch.prog, size = 15.sp, weight = FontWeight.Bold, maxLines = 3) }
}

@Composable
private fun FocusRow(content: @Composable RowScope.() -> Unit) {
    var focused by remember { mutableStateOf(false) }
    Row(
        Modifier.fillMaxWidth().clip(Aura.RowShape)
            .background(if (focused) Aura.ActiveFill else Color.White.copy(alpha = 0.025f))
            .border(
                1.dp,
                if (focused) Color.White.copy(alpha = 0.55f) else Color.White.copy(alpha = 0.06f),
                Aura.RowShape,
            )
            .onFocusChanged { focused = it.isFocused }
            .clickable { }
            .padding(horizontal = 13.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        content = content,
    )
}

@Composable
private fun FormField(label: String, value: String, secret: Boolean = false, onChange: (String) -> Unit) {
    var focused by remember { mutableStateOf(false) }
    Column {
        AText(label, color = Aura.TextSecondary, size = 12.sp)
        Spacer(Modifier.height(4.dp))
        BasicTextField(
            value = value, onValueChange = onChange, singleLine = true,
            textStyle = TextStyle(color = Aura.TextPrimary, fontSize = 15.sp),
            cursorBrush = SolidColor(Aura.Cyan),
            visualTransformation = if (secret) PasswordVisualTransformation() else VisualTransformation.None,
            modifier = Modifier.fillMaxWidth()
                .clip(Aura.RowShape).background(Color.White.copy(alpha = 0.05f))
                .border(1.dp, if (focused) Aura.Cyan else Aura.Hairline, Aura.RowShape)
                .onFocusChanged { focused = it.isFocused }
                .padding(12.dp),
        )
    }
}
