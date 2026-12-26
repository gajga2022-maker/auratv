package tv.aura.data.db

import android.content.Context
import androidx.room.*
import kotlinx.coroutines.flow.Flow

@Entity(tableName = "bouquets")
data class BouquetEntity(@PrimaryKey val id: String, val name: String, val sortOrder: Int = 0)

@Entity(tableName = "channels", indices = [Index("bouquetId")])
data class ChannelEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val num: Int,
    val name: String,
    val bouquetId: String,
    val streamUrl: String,
    val logoUrl: String? = null,
    val epgChannelId: String? = null,
)

@Entity(tableName = "favorites")
data class FavoriteEntity(@PrimaryKey val channelId: Long)

@Entity(tableName = "watch_state")
data class WatchStateEntity(
    @PrimaryKey val channelId: Long,
    val positionMs: Long = 0,
    val updatedAt: Long = System.currentTimeMillis(),
)

@Dao
interface AuraDao {
    @Query("SELECT * FROM bouquets ORDER BY sortOrder") fun bouquets(): Flow<List<BouquetEntity>>
    @Query("SELECT * FROM channels ORDER BY num") fun channels(): Flow<List<ChannelEntity>>
    @Query("SELECT * FROM channels WHERE bouquetId = :b ORDER BY num")
    fun channelsIn(b: String): Flow<List<ChannelEntity>>
    @Query("SELECT channelId FROM favorites") fun favoriteIds(): Flow<List<Long>>
    @Insert(onConflict = OnConflictStrategy.REPLACE) suspend fun upsertBouquets(b: List<BouquetEntity>)
    @Insert(onConflict = OnConflictStrategy.REPLACE) suspend fun upsertChannels(c: List<ChannelEntity>)
    @Insert(onConflict = OnConflictStrategy.REPLACE) suspend fun addFavorite(f: FavoriteEntity)
    @Query("DELETE FROM favorites WHERE channelId = :id") suspend fun removeFavorite(id: Long)
    @Insert(onConflict = OnConflictStrategy.REPLACE) suspend fun saveWatch(w: WatchStateEntity)
    @Query("DELETE FROM channels") suspend fun clearChannels()
    @Query("DELETE FROM bouquets") suspend fun clearBouquets()
}

@Database(
    entities = [BouquetEntity::class, ChannelEntity::class, FavoriteEntity::class, WatchStateEntity::class],
    version = 1, exportSchema = false,
)
abstract class AuraDb : RoomDatabase() {
    abstract fun dao(): AuraDao

    companion object {
        @Volatile private var inst: AuraDb? = null
        fun get(ctx: Context): AuraDb = inst ?: synchronized(this) {
            inst ?: Room.databaseBuilder(ctx.applicationContext, AuraDb::class.java, "aura.db")
                .fallbackToDestructiveMigration().build().also { inst = it }
        }
    }
}
