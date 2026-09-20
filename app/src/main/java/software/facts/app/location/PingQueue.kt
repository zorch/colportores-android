package software.facts.app.location

import android.content.Context
import androidx.room.ColumnInfo
import androidx.room.Dao
import androidx.room.Database
import androidx.room.Entity
import androidx.room.Insert
import androidx.room.PrimaryKey
import androidx.room.Query
import androidx.room.Room
import androidx.room.RoomDatabase
import kotlinx.coroutines.flow.Flow

/** A GPS fix waiting to be uploaded. Survives tunnels, dead zones and the process being killed. */
@Entity(tableName = "pings")
data class Ping(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val latitude: Double,
    val longitude: Double,
    val accuracy: Float,
    @ColumnInfo(name = "recorded_at") val recordedAt: String,
)

@Dao
interface PingQueue {
    @Insert
    suspend fun add(ping: Ping)

    @Query("SELECT * FROM pings ORDER BY id LIMIT :limit")
    suspend fun oldest(limit: Int): List<Ping>

    @Query("DELETE FROM pings WHERE id IN (:ids)")
    suspend fun remove(ids: List<Long>)

    /** Keeps the newest [max] fixes: a phone that stays offline for days must not grow the queue forever. */
    @Query("DELETE FROM pings WHERE id NOT IN (SELECT id FROM pings ORDER BY id DESC LIMIT :max)")
    suspend fun trim(max: Int)

    @Query("DELETE FROM pings")
    suspend fun clear()

    @Query("SELECT COUNT(*) FROM pings")
    fun count(): Flow<Int>
}

@Database(entities = [Ping::class], version = 1, exportSchema = false)
abstract class PingDatabase : RoomDatabase() {
    abstract fun queue(): PingQueue

    companion object {
        fun open(context: Context): PingDatabase = Room.databaseBuilder(context, PingDatabase::class.java, "location-queue.db").build()
    }
}
