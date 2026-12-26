package tv.aura.data.m3u

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOn
import java.io.BufferedReader

data class M3uEntry(
    val name: String,
    val url: String,
    val group: String?,
    val logo: String?,
    val tvgId: String?,
)

object M3uParser {
    private val attr = Regex("""([\w-]+)="([^"]*)"""")

    fun parse(reader: BufferedReader): Flow<M3uEntry> = flow {
        var meta: Map<String, String> = emptyMap()
        var title = ""
        reader.useLines { lines ->
            for (raw in lines) {
                val line = raw.trim()
                when {
                    line.startsWith("#EXTINF") -> {
                        meta = attr.findAll(line).associate { it.groupValues[1] to it.groupValues[2] }
                        title = line.substringAfterLast(',', "").trim()
                    }
                    line.isNotEmpty() && !line.startsWith("#") -> {
                        emit(M3uEntry(
                            name = title.ifEmpty { meta["tvg-name"] ?: line },
                            url = line, group = meta["group-title"],
                            logo = meta["tvg-logo"], tvgId = meta["tvg-id"],
                        ))
                        meta = emptyMap(); title = ""
                    }
                }
            }
        }
    }.flowOn(Dispatchers.IO)
}
