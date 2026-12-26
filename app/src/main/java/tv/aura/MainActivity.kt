package tv.aura

import android.content.Context
import android.os.Bundle
import android.view.KeyEvent
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.compose.foundation.layout.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import kotlinx.coroutines.launch
import tv.aura.data.SeedData
import tv.aura.data.db.AuraDb
import tv.aura.data.db.BouquetEntity
import tv.aura.data.db.ChannelEntity
import tv.aura.data.db.FavoriteEntity
import tv.aura.data.db.WatchStateEntity
import tv.aura.player.IptvPlayerManager
import tv.aura.tv.RemoteKeys
import tv.aura.ui.AuraTab
import tv.aura.ui.AuraTopBar
import tv.aura.ui.CatchUpScreen
import tv.aura.ui.EpgGuideScreen
import tv.aura.ui.LiveTvScreen
import tv.aura.ui.MoviesScreen
import tv.aura.ui.SearchScreen
import tv.aura.ui.SeriesScreen
import tv.aura.ui.SettingsScreen
import tv.aura.ui.theme.AuraBackground

class MainActivity : ComponentActivity() {
    private lateinit var manager: IptvPlayerManager

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        manager = IptvPlayerManager(applicationContext)
        val db = AuraDb.get(this)
        setContent { AuraRoot(manager, db) }
    }

    // Hardware media keys not consumed by Compose.
    override fun onKeyDown(keyCode: Int, event: KeyEvent?): Boolean {
        if (RemoteKeys.isPlayPause(keyCode)) {
            val p = manager.player
            when (keyCode) {
                KeyEvent.KEYCODE_MEDIA_PLAY -> p.playWhenReady = true
                KeyEvent.KEYCODE_MEDIA_PAUSE -> p.playWhenReady = false
                else -> p.playWhenReady = !p.playWhenReady
            }
            return true
        }
        return super.onKeyDown(keyCode, event)
    }

    override fun onDestroy() {
        if (isFinishing) manager.release()
        super.onDestroy()
    }
}

@Composable
private fun AuraRoot(manager: IptvPlayerManager, db: AuraDb) {
    val ctx = LocalContext.current
    val dao = remember { db.dao() }
    val scope = rememberCoroutineScope()

    var tab by rememberSaveable { mutableStateOf(AuraTab.LIVE) }
    var fullscreen by remember { mutableStateOf(false) }
    var selectedNum by rememberSaveable { mutableStateOf(SeedData.channels.first().num) }

    val favFlow = remember { dao.favoriteIds() }
    val favIds by favFlow.collectAsState(initial = emptyList())
    val favs = remember(favIds) { favIds.map { it.toInt() }.toSet() }

    // First launch: persist seed bouquets, channels and default favorites into Room.
    LaunchedEffect(Unit) {
        dao.upsertBouquets(
            SeedData.bouquets.drop(1).mapIndexed { i, b -> BouquetEntity(id = b, name = b, sortOrder = i) },
        )
        dao.upsertChannels(
            SeedData.channels.map {
                ChannelEntity(
                    id = it.num.toLong(), num = it.num, name = it.name,
                    bouquetId = it.bouquet, streamUrl = it.url,
                )
            },
        )
        val prefs = ctx.getSharedPreferences("aura", Context.MODE_PRIVATE)
        if (!prefs.getBoolean("seeded", false)) {
            SeedData.channels.filter { it.fav }.forEach { dao.addFavorite(FavoriteEntity(it.num.toLong())) }
            prefs.edit().putBoolean("seeded", true).apply()
        }
    }

    // Play only on the Live tab and while the activity is visible.
    val lifecycleOwner = LocalLifecycleOwner.current
    DisposableEffect(lifecycleOwner, tab) {
        val observer = LifecycleEventObserver { _, event ->
            when (event) {
                Lifecycle.Event.ON_START -> manager.player.playWhenReady = tab == AuraTab.LIVE
                Lifecycle.Event.ON_STOP -> manager.player.playWhenReady = false
                else -> Unit
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        if (lifecycleOwner.lifecycle.currentState.isAtLeast(Lifecycle.State.STARTED)) {
            manager.player.playWhenReady = tab == AuraTab.LIVE
        }
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    BackHandler(tab != AuraTab.LIVE && !fullscreen) { tab = AuraTab.LIVE }

    AuraBackground {
        val pad = if (fullscreen) Modifier
        else Modifier.padding(start = 22.dp, end = 22.dp, top = 16.dp, bottom = 14.dp)
        Column(Modifier.fillMaxSize().then(pad), verticalArrangement = Arrangement.spacedBy(14.dp)) {
            if (!fullscreen) {
                AuraTopBar(selected = tab, onSelect = { tab = it; fullscreen = false })
            }
            Box(Modifier.weight(1f).fillMaxWidth()) {
                when (tab) {
                    AuraTab.LIVE -> LiveTvScreen(
                        manager = manager,
                        selectedNum = selectedNum,
                        onSelect = { selectedNum = it },
                        favs = favs,
                        onToggleFav = { n ->
                            scope.launch {
                                if (n in favs) dao.removeFavorite(n.toLong())
                                else dao.addFavorite(FavoriteEntity(n.toLong()))
                            }
                        },
                        onWatched = { n -> scope.launch { dao.saveWatch(WatchStateEntity(n.toLong())) } },
                        fullscreen = fullscreen,
                        setFullscreen = { fullscreen = it },
                    )
                    AuraTab.MOVIES -> MoviesScreen()
                    AuraTab.SERIES -> SeriesScreen()
                    AuraTab.CATCHUP -> CatchUpScreen()
                    AuraTab.EPG -> EpgGuideScreen()
                    AuraTab.SEARCH -> SearchScreen()
                    AuraTab.SETTINGS -> SettingsScreen()
                }
            }
        }
    }
}
