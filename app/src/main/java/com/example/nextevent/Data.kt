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

@Entity(tableName = "events")
data class Event(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val name: String,
    val dateEpochDay: Long // LocalDate.toEpochDay()
)

@Dao
interface EventDao {
    @Insert
    suspend fun insert(event: Event)

    @Query("SELECT * FROM events WHERE dateEpochDay >= :today ORDER BY dateEpochDay ASC LIMIT 1")
    suspend fun nearestFrom(today: Long): Event?

    @Query("SELECT * FROM events ORDER BY dateEpochDay ASC")
    suspend fun all(): List<Event>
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
    suspend fun add(name: String, date: LocalDate) {
        dao.insert(Event(name = name, dateEpochDay = date.toEpochDay()))
    }

    suspend fun nearest(today: LocalDate = LocalDate.now()): Event? {
        return dao.nearestFrom(today.toEpochDay())
    }
}
