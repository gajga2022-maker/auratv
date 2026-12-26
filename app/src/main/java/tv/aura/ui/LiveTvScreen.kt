package tv.aura.ui

import android.view.KeyEvent
import androidx.activity.compose.BackHandler
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.focusGroup
import androidx.compose.foundation.focusable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.nativeKeyEvent
import androidx.compose.ui.input.key.onKeyEvent
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.media3.common.util.UnstableApi
import androidx.media3.ui.PlayerView
import androidx.tv.foundation.lazy.list.TvLazyColumn
import androidx.tv.foundation.lazy.list.TvLazyRow
import androidx.tv.foundation.lazy.list.items
import androidx.tv.foundation.lazy.list.rememberTvLazyListState
import kotlinx.coroutines.delay
import tv.aura.data.SeedData
import tv.aura.domain.Channel
import tv.aura.player.AspectMode
import tv.aura.player.IptvPlayerManager
import tv.aura.player.Telemetry
import tv.aura.tv.RemoteKeys
import tv.aura.ui.theme.AText
import tv.aura.ui.theme.Aura
import tv.aura.ui.theme.glass
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

enum class AuraTab(val label: String) {
    LIVE("Live TV"), MOVIES("Movies"), SERIES("Series"), CATCHUP("Catch-Up"),
    EPG("EPG Guide"), SEARCH("Search"), SETTINGS("Settings"),
}

/* ───────────────────────────── Floating top pill bar ───────────────────────────── */

@Composable
fun AuraTopBar(selected: AuraTab, onSelect: (AuraTab) -> Unit, modifier: Modifier = Modifier) {
    val clock by produceState("--:--") {
        val f = SimpleDateFormat("HH:mm", Locale.getDefault())
        while (true) { value = f.format(Date()); delay(15_000) }
    }
    Row(
        modifier.fillMaxWidth().glass(Aura.Pill).padding(horizontal = 18.dp, vertical = 9.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            Box(Modifier.size(11.dp).clip(Aura.Pill).background(Brush.linearGradient(listOf(Aura.Cyan, Aura.Violet))))
            AText("AuraTV", size = 19.sp, weight = FontWeight.Bold)
        }
        Spacer(Modifier.weight(1f))
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            AuraTab.values().forEach { t -> NavTab(t.label, t == selected) { onSelect(t) } }
        }
        Spacer(Modifier.weight(1f))
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(14.dp)) {
            Box(
                Modifier.clip(Aura.Pill).background(Aura.Emerald.copy(alpha = 0.12f))
                    .border(1.dp, Aura.Emerald.copy(alpha = 0.35f), Aura.Pill)
                    .padding(horizontal = 10.dp, vertical = 4.dp),
            ) { AText("● 480 Mbps", color = Aura.Emerald, size = 12.sp, weight = FontWeight.SemiBold) }
            AText(clock, size = 15.sp, weight = FontWeight.SemiBold, mono = true)
            Box(
                Modifier.size(32.dp).clip(Aura.Pill)
                    .background(Brush.linearGradient(listOf(Aura.Cyan, Aura.Indigo)))
                    .border(1.dp, Color.White.copy(alpha = 0.35f), Aura.Pill),
                contentAlignment = Alignment.Center,
            ) { AText("A", size = 13.sp, weight = FontWeight.Bold) }
        }
    }
}

@Composable
private fun NavTab(label: String, selected: Boolean, onClick: () -> Unit) {
    var focused by remember { mutableStateOf(false) }
    val scale by animateFloatAsState(if (focused) 1.06f else 1f, label = "navTab")
    Box(
        Modifier.graphicsLayer { scaleX = scale; scaleY = scale }
            .clip(Aura.Pill)
            .background(when { selected -> Aura.TextPrimary; focused -> Aura.Hover; else -> Color.Transparent })
            .border(1.dp, if (focused) Aura.BorderFocus else Color.Transparent, Aura.Pill)
            .onFocusChanged { focused = it.isFocused }
            .clickable(onClick = onClick)
            .padding(horizontal = 17.dp, vertical = 7.dp),
    ) {
        AText(
            label,
            color = when { selected -> Aura.InkOnWhite; focused -> Color.White; else -> Aura.TextSecondary },
            size = 14.sp,
            weight = if (selected) FontWeight.Bold else FontWeight.Medium,
        )
    }
}

/* ───────────────────────────────── Live TV screen ───────────────────────────────── */

@Composable
fun LiveTvScreen(
    manager: IptvPlayerManager,
    selectedNum: Int,
    onSelect: (Int) -> Unit,
    favs: Set<Int>,
    onToggleFav: (Int) -> Unit,
    onWatched: (Int) -> Unit,
    fullscreen: Boolean,
    setFullscreen: (Boolean) -> Unit,
) {
    val bouquets = SeedData.bouquets
    val all = remember { SeedData.channels }
    var bouquet by remember { mutableStateOf("All") }
    val channels = remember(bouquet) { if (bouquet == "All") all else all.filter { it.bouquet == bouquet } }
    val current = all.firstOrNull { it.num == selectedNum } ?: all.first()

    var showStats by remember { mutableStateOf(false) }
    var subsOn by remember { mutableStateOf(false) }
    var osd by remember { mutableStateOf(true) }
    var digits by remember { mutableStateOf("") }
    var focusTarget by remember { mutableStateOf<Int?>(current.num) }
    var pillsFocused by remember { mutableStateOf(false) }
    var pillsTrigger by remember { mutableStateOf(0) }
    var fsFocused by remember { mutableStateOf(false) }
    var firstRun by remember { mutableStateOf(true) }

    val listState = rememberTvLazyListState()
    val rowRequesters = remember { mutableMapOf<Int, FocusRequester>() }
    val pillsReq = remember { FocusRequester() }
    val fsReq = remember { FocusRequester() }
    val telemetry by manager.telemetry.collectAsState()
    val aspect by manager.aspect.collectAsState()

    fun setBouquet(b: String, moveFocus: Boolean) {
        bouquet = b
        val l = if (b == "All") all else all.filter { it.bouquet == b }
        onSelect(l.first().num)
        if (moveFocus) focusTarget = l.first().num
    }
    fun cycleBouquet(d: Int) =
        setBouquet(bouquets[(bouquets.indexOf(bouquet) + d + bouquets.size) % bouquets.size], true)
    fun zap(d: Int) {
        val i = channels.indexOfFirst { it.num == current.num }.coerceAtLeast(0)
        val n = channels[(i + d + channels.size) % channels.size].num
        onSelect(n)
        if (!fullscreen) focusTarget = n
    }

    // Fast-zap: debounce so rapid D-pad scrolling doesn't re-tune on every row.
    LaunchedEffect(current.num) {
        delay(200)
        manager.play(current.url)
        onWatched(current.num)
    }

    // Numeric jump overlay: commits 900 ms after the last digit and resets bouquet to All.
    LaunchedEffect(digits) {
        if (digits.isNotEmpty()) {
            delay(900)
            val n = digits.toIntOrNull()
            if (n != null && all.any { it.num == n }) {
                bouquet = "All"
                onSelect(n)
                focusTarget = n
            }
            digits = ""
        }
    }

    // FocusRequester restoration: scroll the target row into composition, then focus it.
    LaunchedEffect(focusTarget, fullscreen) {
        val t = focusTarget ?: return@LaunchedEffect
        if (fullscreen) return@LaunchedEffect
        val idx = channels.indexOfFirst { it.num == t }
        if (idx >= 0) {
            listState.scrollToItem(idx)
            delay(60)
            runCatching { rowRequesters[t]?.requestFocus() }
        }
        focusTarget = null
    }
    LaunchedEffect(fullscreen) {
        if (fullscreen) {
            osd = true
            delay(60)
            runCatching { fsReq.requestFocus() }
        } else if (!firstRun) {
            focusTarget = current.num
        }
        firstRun = false
    }
    LaunchedEffect(osd, fullscreen, pillsFocused) {
        if (fullscreen && osd && !pillsFocused) { delay(5000); osd = false }
    }
    LaunchedEffect(pillsTrigger) {
        if (pillsTrigger > 0) { osd = true; delay(60); runCatching { pillsReq.requestFocus() } }
    }

    BackHandler(fullscreen) { setFullscreen(false) }
    BackHandler(!fullscreen && pillsFocused) { focusTarget = current.num }

    Box(
        Modifier.fillMaxSize().onPreviewKeyEvent { e ->
            if (e.type != KeyEventType.KeyDown) return@onPreviewKeyEvent false
            val code = e.nativeKeyEvent.keyCode
            val d = RemoteKeys.digit(code)
            when {
                d != null -> { if (digits.length < 4) digits += d; true }
                RemoteKeys.isChannelUp(code) -> { zap(1); true }
                RemoteKeys.isChannelDown(code) -> { zap(-1); true }
                RemoteKeys.isFavorite(code) -> { onToggleFav(current.num); true }
                RemoteKeys.isStats(code) -> { showStats = !showStats; true }
                RemoteKeys.isFullscreenToggle(code) -> { setFullscreen(!fullscreen); true }
                RemoteKeys.isMenu(code) -> { pillsTrigger++; true }
                else -> false
            }
        },
    ) {
        if (fullscreen) {
            Box(
                Modifier.fillMaxSize()
                    .onKeyEvent { e ->
                        if (e.type != KeyEventType.KeyDown || !fsFocused) return@onKeyEvent false
                        val code = e.nativeKeyEvent.keyCode
                        when {
                            code == KeyEvent.KEYCODE_DPAD_UP -> { zap(-1); osd = true; true }
                            code == KeyEvent.KEYCODE_DPAD_DOWN -> { zap(1); osd = true; true }
                            RemoteKeys.isSelect(code) -> { osd = !osd; true }
                            else -> false
                        }
                    }
                    .focusRequester(fsReq)
                    .onFocusChanged { fsFocused = it.isFocused }
                    .focusable(),
            ) {
                PreviewCard(
                    manager = manager, ch = current, fav = current.num in favs, aspect = aspect,
                    t = telemetry, showStats = showStats, subsOn = subsOn,
                    fullscreen = true, showOverlay = osd, pillsReq = pillsReq,
                    onPillsFocus = { pillsFocused = it },
                    onFullscreen = { setFullscreen(false) },
                    onFav = { onToggleFav(current.num) },
                    onStats = { showStats = !showStats },
                    onAudio = { manager.cycleAudio() },
                    onSubs = { subsOn = manager.toggleSubtitles() },
                    onAspect = { manager.cycleAspect() },
                    modifier = Modifier.fillMaxSize(),
                )
            }
        } else {
            Row(Modifier.fillMaxSize(), horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                // Left rail (41%)
                Column(Modifier.weight(0.41f).fillMaxHeight().glass()) {
                    TvLazyRow(
                        contentPadding = PaddingValues(horizontal = 14.dp, vertical = 12.dp),
                        horizontalArrangement = Arrangement.spacedBy(7.dp),
                    ) {
                        items(bouquets.size) { i ->
                            val b = bouquets[i]
                            BouquetPill(b, b == bouquet) { setBouquet(b, false) }
                        }
                    }
                    HairlineDivider()
                    Row(
                        Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 6.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        AText("${channels.size} CHANNELS", color = Aura.TextMuted, size = 11.sp, weight = FontWeight.SemiBold)
                        AText("SORTED BY NUMBER", color = Aura.TextMuted, size = 11.sp, weight = FontWeight.SemiBold)
                    }
                    HairlineDivider()
                    TvLazyColumn(
                        state = listState,
                        modifier = Modifier.weight(1f).fillMaxWidth().onKeyEvent { e ->
                            if (e.type != KeyEventType.KeyDown) return@onKeyEvent false
                            when (e.nativeKeyEvent.keyCode) {
                                KeyEvent.KEYCODE_DPAD_LEFT -> { cycleBouquet(-1); true }
                                KeyEvent.KEYCODE_DPAD_RIGHT -> { cycleBouquet(1); true }
                                else -> false
                            }
                        },
                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 8.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        items(channels, key = { it.num }) { ch ->
                            val req = rowRequesters.getOrPut(ch.num) { FocusRequester() }
                            ChannelRow(
                                ch = ch,
                                active = ch.num == current.num,
                                fav = ch.num in favs,
                                requester = req,
                                onFocus = { onSelect(ch.num) },
                                onClick = { setFullscreen(true) },
                            )
                        }
                    }
                    HairlineDivider()
                    KeyLegend()
                }
                // Right pane (59%)
                Column(Modifier.weight(0.59f).fillMaxHeight(), verticalArrangement = Arrangement.spacedBy(14.dp)) {
                    PreviewCard(
                        manager = manager, ch = current, fav = current.num in favs, aspect = aspect,
                        t = telemetry, showStats = showStats, subsOn = subsOn,
                        fullscreen = false, showOverlay = true, pillsReq = pillsReq,
                        onPillsFocus = { pillsFocused = it },
                        onFullscreen = { setFullscreen(true) },
                        onFav = { onToggleFav(current.num) },
                        onStats = { showStats = !showStats },
                        onAudio = { manager.cycleAudio() },
                        onSubs = { subsOn = manager.toggleSubtitles() },
                        onAspect = { manager.cycleAspect() },
                        modifier = Modifier.weight(1f).fillMaxWidth(),
                    )
                    EpgCard(current)
                }
            }
        }

        if (digits.isNotEmpty()) {
            Box(
                Modifier.align(Alignment.TopEnd).padding(top = 8.dp, end = 16.dp)
                    .clip(RoundedCornerShape(18.dp))
                    .background(Aura.Glass.copy(alpha = 0.92f))
                    .border(1.dp, Aura.Cyan.copy(alpha = 0.65f), RoundedCornerShape(18.dp))
                    .padding(horizontal = 24.dp, vertical = 14.dp),
            ) { AText(digits, color = Aura.Cyan, size = 34.sp, weight = FontWeight.Bold, mono = true) }
        }
    }
}

/* ─────────────────────────────── Left rail pieces ─────────────────────────────── */

@Composable
private fun HairlineDivider() {
    Box(Modifier.fillMaxWidth().height(1.dp).background(Aura.Hairline))
}

@Composable
private fun BouquetPill(name: String, active: Boolean, onClick: () -> Unit) {
    var focused by remember { mutableStateOf(false) }
    Box(
        Modifier.clip(Aura.Pill)
            .background(if (active) Aura.Cyan.copy(alpha = 0.18f) else Color.White.copy(alpha = if (focused) 0.12f else 0.05f))
            .border(
                1.dp,
                when {
                    focused -> Aura.BorderFocus
                    active -> Aura.Cyan.copy(alpha = 0.55f)
                    else -> Color.White.copy(alpha = 0.08f)
                },
                Aura.Pill,
            )
            .onFocusChanged { focused = it.isFocused }
            .clickable(onClick = onClick)
            .padding(horizontal = 14.dp, vertical = 6.dp),
    ) {
        AText(name, color = if (active) Color.White else Aura.TextSecondary, size = 13.sp, weight = FontWeight.SemiBold)
    }
}

/** Lightweight row: flat fills, no blur/shadow, one animated float, one drawBehind accent bar. */
@Composable
private fun ChannelRow(
    ch: Channel,
    active: Boolean,
    fav: Boolean,
    requester: FocusRequester,
    onFocus: () -> Unit,
    onClick: () -> Unit,
) {
    var focused by remember { mutableStateOf(false) }
    val scale by animateFloatAsState(if (focused) 1.02f else if (active) 1.01f else 1f, label = "row")
    val shape = Aura.RowShape
    Row(
        Modifier.fillMaxWidth()
            .graphicsLayer { scaleX = scale; scaleY = scale }
            .clip(shape)
            .background(
                when {
                    active -> Aura.ActiveFill
                    focused -> Aura.Hover
                    else -> Color.White.copy(alpha = 0.025f)
                },
            )
            .border(
                1.dp,
                when {
                    active -> Color.White.copy(alpha = 0.55f)
                    focused -> Color.White.copy(alpha = 0.22f)
                    else -> Color.White.copy(alpha = 0.06f)
                },
                shape,
            )
            .drawBehind {
                if (active) {
                    val inset = 10.dp.toPx()
                    drawRoundRect(
                        Brush.verticalGradient(
                            listOf(Aura.Cyan, Aura.Violet),
                            startY = inset,
                            endY = size.height - inset,
                        ),
                        topLeft = Offset(0f, inset),
                        size = Size(4.dp.toPx(), size.height - 2 * inset),
                        cornerRadius = CornerRadius(4.dp.toPx()),
                    )
                }
            }
            .focusRequester(requester)
            .onFocusChanged { focused = it.isFocused; if (it.isFocused) onFocus() }
            .clickable(onClick = onClick)
            .padding(horizontal = 13.dp, vertical = 9.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        AText(
            "${ch.num}", Modifier.width(48.dp),
            color = if (active) Aura.Cyan else Aura.TextSecondary,
            size = 18.sp, weight = FontWeight.Bold, mono = true,
        )
        Box(
            Modifier.size(width = 58.dp, height = 36.dp)
                .clip(RoundedCornerShape(9.dp))
                .background(Brush.linearGradient(listOf(Color(ch.gradA), Color(ch.gradB))))
                .border(1.dp, Color.White.copy(alpha = 0.22f), RoundedCornerShape(9.dp)),
            contentAlignment = Alignment.Center,
        ) { AText(ch.picon, size = 12.sp, weight = FontWeight.ExtraBold) }
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
            AText(ch.name, size = 17.sp, weight = FontWeight.SemiBold, color = Color.White)
            AText("${ch.prog} · ${ch.time}", size = 13.sp, color = Aura.TextSecondary)
            ProgressBar(ch.pct / 100f, Modifier.padding(top = 2.dp), height = 4.dp)
        }
        Column(horizontalAlignment = Alignment.End, verticalArrangement = Arrangement.spacedBy(4.dp)) {
            ResBadge(ch.res)
            if (fav) AText("★", color = Aura.Gold, size = 14.sp)
        }
    }
}

@Composable
private fun ProgressBar(fraction: Float, modifier: Modifier = Modifier, height: Dp) {
    Box(modifier.fillMaxWidth().height(height).clip(Aura.Pill).background(Color.White.copy(alpha = 0.12f))) {
        Box(
            Modifier.fillMaxWidth(fraction.coerceIn(0f, 1f)).fillMaxHeight()
                .background(Brush.horizontalGradient(listOf(Aura.Cyan, Aura.Emerald))),
        )
    }
}

@Composable
private fun ResBadge(res: String) {
    val (fg, bg, bd) = when {
        res.contains("4K") -> Triple(Aura.Gold, Aura.Gold.copy(alpha = 0.14f), Aura.Gold.copy(alpha = 0.35f))
        res.contains("FHD") -> Triple(Aura.Cyan, Aura.Cyan.copy(alpha = 0.14f), Aura.Cyan.copy(alpha = 0.32f))
        else -> Triple(Aura.TextPrimary, Color.White.copy(alpha = 0.10f), Color.White.copy(alpha = 0.18f))
    }
    Box(
        Modifier.clip(RoundedCornerShape(6.dp)).background(bg)
            .border(1.dp, bd, RoundedCornerShape(6.dp))
            .padding(horizontal = 7.dp, vertical = 2.dp),
    ) { AText(res, color = fg, size = 10.sp, weight = FontWeight.Bold, mono = true) }
}

@Composable
private fun KeyLegend() {
    Row(
        Modifier.fillMaxWidth().background(Color.Black.copy(alpha = 0.38f))
            .padding(horizontal = 16.dp, vertical = 10.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        listOf(
            "Favs (F)" to Aura.Live, "Stats (S)" to Aura.Emerald,
            "0-9 Jump" to Aura.Gold, "OK Fullscreen" to Aura.Cyan,
        ).forEach { (t, c) ->
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                Box(Modifier.size(9.dp).clip(Aura.Pill).background(c))
                AText(t, color = Aura.TextSecondary, size = 12.sp)
            }
        }
    }
}

/* ───────────────────────────────── Right pane pieces ───────────────────────────────── */

@androidx.annotation.OptIn(UnstableApi::class)
@Composable
private fun VideoSurface(manager: IptvPlayerManager, resizeMode: Int, modifier: Modifier) {
    AndroidView(
        modifier = modifier,
        factory = { c ->
            PlayerView(c).apply {
                useController = false
                isFocusable = false
                isFocusableInTouchMode = false
                setKeepContentOnPlayerReset(true)
                player = manager.player
            }
        },
        update = { it.resizeMode = resizeMode; it.player = manager.player },
    )
}

@Composable
private fun PreviewCard(
    manager: IptvPlayerManager,
    ch: Channel,
    fav: Boolean,
    aspect: AspectMode,
    t: Telemetry,
    showStats: Boolean,
    subsOn: Boolean,
    fullscreen: Boolean,
    showOverlay: Boolean,
    pillsReq: FocusRequester,
    onPillsFocus: (Boolean) -> Unit,
    onFullscreen: () -> Unit,
    onFav: () -> Unit,
    onStats: () -> Unit,
    onAudio: () -> Unit,
    onSubs: () -> Unit,
    onAspect: () -> Unit,
    modifier: Modifier,
) {
    val shape = if (fullscreen) RoundedCornerShape(0.dp) else Aura.Major
    Box(
        modifier.clip(shape).background(Color.Black)
            .border(if (fullscreen) 0.dp else 1.dp, Aura.Hairline, shape),
    ) {
        VideoSurface(manager, aspect.resize, Modifier.fillMaxSize())
        Box(
            Modifier.fillMaxSize().drawBehind {
                drawRect(Brush.verticalGradient(listOf(Color.Black.copy(alpha = 0.12f), Color.Black.copy(alpha = 0.78f))))
                drawRect(
                    Brush.radialGradient(
                        listOf(Aura.Cyan.copy(alpha = 0.16f), Color.Transparent),
                        center = Offset(size.width * 0.28f, size.height * 0.36f),
                        radius = size.width * 0.55f,
                    ),
                )
            },
        )
        if (showOverlay) {
            val padH = if (fullscreen) 44.dp else 24.dp
            val padV = if (fullscreen) 32.dp else 20.dp
            Column(
                Modifier.fillMaxSize().padding(horizontal = padH, vertical = padV),
                verticalArrangement = Arrangement.SpaceBetween,
            ) {
                Row(
                    Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    LivePill()
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        TechBadge(ch.res, if (ch.res.contains("4K")) Aura.Gold else Aura.Cyan)
                        TechBadge("${ch.fps}fps", Aura.Violet)
                        TechBadge(ch.codec, Aura.Emerald)
                        TechBadge(ch.bitrate, Aura.TextPrimary, tinted = false)
                    }
                }
                Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
                    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        AText("${ch.num} · ${ch.name}", color = Aura.Cyan, size = 15.sp, weight = FontWeight.SemiBold)
                        AText(ch.prog, color = Color.White, size = 32.sp, weight = FontWeight.Bold)
                    }
                    ActionRow(
                        fav, subsOn, aspect, pillsReq, onPillsFocus,
                        onFullscreen, onFav, onStats, onAudio, onSubs, onAspect,
                    )
                }
            }
        }
        if (showStats) {
            StatsHud(ch, t, Modifier.align(Alignment.TopEnd).padding(top = 66.dp, end = 24.dp))
        }
    }
}

@Composable
private fun LivePill() {
    Row(
        Modifier.clip(Aura.Pill).background(Aura.Live.copy(alpha = 0.16f))
            .border(1.dp, Aura.Live.copy(alpha = 0.42f), Aura.Pill)
            .padding(horizontal = 14.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Box(Modifier.size(8.dp).clip(Aura.Pill).background(Aura.Live))
        AText("LIVE", color = Aura.LiveText, size = 12.sp, weight = FontWeight.Bold)
    }
}

@Composable
private fun TechBadge(text: String, color: Color, tinted: Boolean = true) {
    val shape = RoundedCornerShape(8.dp)
    Box(
        Modifier.clip(shape).background(Color(0xFF121216).copy(alpha = 0.78f))
            .border(1.dp, if (tinted) color.copy(alpha = 0.4f) else Color.White.copy(alpha = 0.16f), shape)
            .padding(horizontal = 11.dp, vertical = 5.dp),
    ) { AText(text, color = color, size = 12.sp, weight = FontWeight.Bold, mono = true) }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ActionRow(
    fav: Boolean,
    subsOn: Boolean,
    aspect: AspectMode,
    pillsReq: FocusRequester,
    onPillsFocus: (Boolean) -> Unit,
    onFullscreen: () -> Unit,
    onFav: () -> Unit,
    onStats: () -> Unit,
    onAudio: () -> Unit,
    onSubs: () -> Unit,
    onAspect: () -> Unit,
) {
    FlowRow(
        Modifier.onFocusChanged { onPillsFocus(it.hasFocus) }.focusRequester(pillsReq).focusGroup(),
        horizontalArrangement = Arrangement.spacedBy(10.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        ActionPill("Fullscreen (Enter)", primary = true, onClick = onFullscreen)
        ActionPill(if (fav) "★ Favorited (F)" else "☆ Favorite (F)", onClick = onFav)
        ActionPill("Stream Stats (S)", onClick = onStats)
        ActionPill("Audio: EN 5.1", onClick = onAudio)
        ActionPill("Subtitles: ${if (subsOn) "On" else "Off"}", onClick = onSubs)
        ActionPill("Aspect: ${aspect.label}", onClick = onAspect)
    }
}

@Composable
private fun ActionPill(label: String, primary: Boolean = false, onClick: () -> Unit) {
    var focused by remember { mutableStateOf(false) }
    val scale by animateFloatAsState(if (focused) 1.05f else 1f, label = "pill")
    Box(
        Modifier.graphicsLayer { scaleX = scale; scaleY = scale }
            .clip(Aura.Pill)
            .background(
                when {
                    primary -> Color.White
                    focused -> Color.White.copy(alpha = 0.22f)
                    else -> Color.White.copy(alpha = 0.11f)
                },
            )
            .border(
                1.dp,
                when {
                    focused -> Aura.BorderFocus
                    primary -> Color.White
                    else -> Color.White.copy(alpha = 0.22f)
                },
                Aura.Pill,
            )
            .onFocusChanged { focused = it.isFocused }
            .clickable(onClick = onClick)
            .padding(horizontal = 17.dp, vertical = 9.dp),
    ) {
        AText(label, color = if (primary) Aura.InkOnWhite else Color.White, size = 13.sp, weight = FontWeight.SemiBold)
    }
}

@Composable
private fun EpgCard(ch: Channel) {
    Row(
        Modifier.fillMaxWidth().glass().padding(horizontal = 22.dp, vertical = 18.dp),
        horizontalArrangement = Arrangement.spacedBy(22.dp),
    ) {
        Column(Modifier.weight(1.3f)) {
            AText("NOW PLAYING", color = Aura.Cyan, size = 11.sp, weight = FontWeight.Bold)
            Spacer(Modifier.height(6.dp))
            AText(ch.prog, size = 20.sp, weight = FontWeight.Bold)
            Spacer(Modifier.height(5.dp))
            AText(ch.desc, color = Aura.TextSecondary, size = 14.sp, maxLines = 2)
            Spacer(Modifier.height(12.dp))
            ProgressBar(ch.pct / 100f, height = 4.dp)
        }
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(9.dp)) {
            AText("UP NEXT", color = Aura.Cyan, size = 11.sp, weight = FontWeight.Bold)
            ch.next.forEach { (time, title) ->
                Row(
                    Modifier.fillMaxWidth().clip(RoundedCornerShape(13.dp))
                        .background(Color.White.copy(alpha = 0.04f))
                        .border(1.dp, Color.White.copy(alpha = 0.08f), RoundedCornerShape(13.dp))
                        .padding(horizontal = 13.dp, vertical = 9.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    AText(time, color = Aura.Amber, size = 13.sp, weight = FontWeight.Bold, mono = true)
                    AText(title, size = 14.sp, weight = FontWeight.SemiBold)
                }
            }
        }
    }
}

@Composable
fun StatsHud(ch: Channel, t: Telemetry, modifier: Modifier = Modifier) {
    val res = if (t.resolution == "-") ch.res else t.resolution
    val fps = if (t.fps > 0) "%.0f".format(t.fps) else "${ch.fps}"
    val codec = if (t.codec == "-") ch.codec else t.codec
    val bitrate = if (t.videoKbps > 0) "%.1f Mbps".format(t.videoKbps / 1000f) else ch.bitrate
    val buffer = "%.1fs".format(t.bufferMs / 1000f)
    val health = if (t.bufferMs >= 1000) "Healthy" else "Low"
    Column(
        modifier.width(248.dp).clip(Aura.RowShape)
            .background(Color(0xFF0A0A0E).copy(alpha = 0.9f))
            .border(1.dp, Aura.Emerald.copy(alpha = 0.38f), Aura.RowShape)
            .padding(horizontal = 16.dp, vertical = 14.dp),
    ) {
        HudLine("Channel:", Aura.Cyan, "${ch.num} ${ch.name}")
        HudLine("Video:", Aura.Gold, "$res @ ${fps}fps")
        HudLine("Codec:", Aura.Emerald, "$codec / AAC 5.1")
        HudLine("Bitrate:", Aura.Violet, bitrate)
        HudLine("Buffer:", Aura.Emerald, "$buffer ($health)")
        HudLine("Dropped:", Aura.TextSecondary, "${t.dropped} frames")
    }
}

@Composable
private fun HudLine(label: String, color: Color, value: String) {
    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        AText(label, color = color, size = 12.sp, weight = FontWeight.Bold, mono = true)
        AText(value, size = 12.sp, mono = true)
    }
}
