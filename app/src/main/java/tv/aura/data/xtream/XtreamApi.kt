package tv.aura.data.xtream

import com.jakewharton.retrofit2.converter.kotlinx.serialization.asConverterFactory
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import retrofit2.Retrofit
import retrofit2.http.GET
import retrofit2.http.Query
import java.util.concurrent.TimeUnit

@Serializable
data class XtreamCategory(
    @SerialName("category_id") val id: String = "",
    @SerialName("category_name") val name: String = "",
)

@Serializable
data class XtreamLive(
    val num: Int? = null,
    val name: String = "",
    @SerialName("stream_id") val streamId: Int = 0,
    @SerialName("stream_icon") val icon: String? = null,
    @SerialName("epg_channel_id") val epgId: String? = null,
    @SerialName("category_id") val categoryId: String? = null,
)

interface XtreamApi {
    @GET("player_api.php")
    suspend fun categories(
        @Query("username") u: String, @Query("password") p: String,
        @Query("action") action: String = "get_live_categories",
    ): List<XtreamCategory>

    @GET("player_api.php")
    suspend fun liveStreams(
        @Query("username") u: String, @Query("password") p: String,
        @Query("action") action: String = "get_live_streams",
    ): List<XtreamLive>

    companion object {
        private val json = Json { ignoreUnknownKeys = true; coerceInputValues = true; isLenient = true }

        fun create(baseUrl: String): XtreamApi {
            val client = OkHttpClient.Builder()
                .connectTimeout(15, TimeUnit.SECONDS)
                .readTimeout(60, TimeUnit.SECONDS).build()
            val url = if (baseUrl.endsWith("/")) baseUrl else "$baseUrl/"
            return Retrofit.Builder().baseUrl(url).client(client)
                .addConverterFactory(json.asConverterFactory("application/json".toMediaType()))
                .build().create(XtreamApi::class.java)
        }

        fun liveUrl(base: String, u: String, p: String, id: Int) =
            "${base.trimEnd('/')}/live/$u/$p/$id.m3u8"
    }
}
