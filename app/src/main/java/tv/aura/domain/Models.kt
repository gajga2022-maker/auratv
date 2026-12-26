package tv.aura.domain

import androidx.compose.runtime.Immutable

@Immutable
data class Channel(
    val num: Int,
    val name: String,
    val picon: String,
    val gradA: Long,
    val gradB: Long,
    val bouquet: String,
    val res: String,
    val fps: Int,
    val codec: String,
    val bitrate: String,
    val fav: Boolean,
    val prog: String,
    val time: String,
    val pct: Int,
    val desc: String,
    val next: List<Pair<String, String>>,
    val url: String,
)
