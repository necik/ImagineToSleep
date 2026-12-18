package cz.jirnec.imaginetosleep.data

import android.content.Context
import androidx.room.Dao
import androidx.room.Database
import androidx.room.Entity
import androidx.room.Insert
import androidx.room.PrimaryKey
import androidx.room.Query
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.Update
import kotlinx.coroutines.flow.Flow

@Entity(tableName = "session")
data class SleepRecord(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val startedAt: Long,
    /** Actual playing time, without pauses. */
    val playedMs: Long,
    val words: Int,
    val completed: Boolean,
)

@Dao
interface StatsDao {
    @Query("SELECT * FROM session ORDER BY startedAt DESC")
    fun all(): Flow<List<SleepRecord>>

    @Insert suspend fun insert(record: SleepRecord): Long
    @Update suspend fun update(record: SleepRecord)
    @Query("DELETE FROM session WHERE id = :id") suspend fun delete(id: Long)
    @Query("DELETE FROM session") suspend fun clear()
}

@Database(entities = [SleepRecord::class], version = 1, exportSchema = false)
abstract class StatsDb : RoomDatabase() {
    abstract fun dao(): StatsDao

    companion object {
        fun create(context: Context): StatsDb =
            Room.databaseBuilder(context, StatsDb::class.java, "stats.db").build()
    }
}
