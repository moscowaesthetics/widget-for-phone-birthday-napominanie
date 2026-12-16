package com.example.nextevent

import android.content.Context
import androidx.room.Dao
import androidx.room.Database
import androidx.room.Entity
import androidx.room.Insert
import androidx.room.PrimaryKey
import androidx.room.Query
import androidx.room.Room
import androidx.room.RoomDatabase
import java.time.LocalDate
import kotlinx.coroutines.flow.Flow

@Entity(tableName = "events")
data class Event(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val name: String,
    val dateEpochDay: Long // LocalDate.toEpochDay()
)

@Dao
interface EventDao {
    @Insert
    suspend fun insertAll(events: List<Event>)

    @Query("SELECT * FROM events WHERE dateEpochDay >= :today ORDER BY dateEpochDay ASC LIMIT 1")
    suspend fun nearestFrom(today: Long): Event?

    @Query("SELECT * FROM events WHERE dateEpochDay >= :today ORDER BY dateEpochDay ASC LIMIT :limit")
    suspend fun nearestList(today: Long, limit: Int): List<Event>

    @Query("SELECT * FROM events ORDER BY dateEpochDay ASC")
    fun allFlow(): Flow<List<Event>>

    @Query("DELETE FROM events WHERE id = :id")
    suspend fun delete(id: Long)

    @Query("DELETE FROM events")
    suspend fun clear()
}

@Database(entities = [Event::class], version = 1, exportSchema = false)
abstract class AppDb : RoomDatabase() {
    abstract fun eventDao(): EventDao

    companion object {
        @Volatile private var INSTANCE: AppDb? = null

        fun get(context: Context): AppDb = INSTANCE ?: synchronized(this) {
            INSTANCE ?: Room.databaseBuilder(
                context.applicationContext,
                AppDb::class.java,
                "events.db"
            ).build().also { INSTANCE = it }
        }
    }
}

class EventRepository(private val dao: EventDao) {
    val allEvents: Flow<List<Event>> = dao.allFlow()

    suspend fun addAll(events: List<Event>) {
        if (events.isNotEmpty()) dao.insertAll(events)
    }

    suspend fun nearest(today: LocalDate = LocalDate.now()): Event? {
        return dao.nearestFrom(today.toEpochDay())
    }

    suspend fun nearestTwo(today: LocalDate = LocalDate.now()): List<Event> {
        return dao.nearestList(today.toEpochDay(), 2)
    }

    suspend fun delete(id: Long) = dao.delete(id)

    suspend fun clear() = dao.clear()
}
