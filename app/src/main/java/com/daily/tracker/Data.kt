package com.daily.tracker

import android.content.Context
import androidx.datastore.preferences.core.*
import androidx.datastore.preferences.preferencesDataStore
import androidx.room.*
import kotlinx.coroutines.flow.Flow
import java.time.LocalDate
import java.time.temporal.ChronoUnit

@Entity data class Month(@PrimaryKey(autoGenerate = true) val id: Long = 0, val position: Int, val archived: Boolean = false)

@Entity(foreignKeys = [ForeignKey(entity = Month::class, parentColumns = ["id"], childColumns = ["monthId"])], indices = [Index("monthId")])
data class Day(
    @PrimaryKey(autoGenerate = true) val id: Long = 0, val monthId: Long,
    val dayInMonth: Int, val number: Int, val epochDay: Long, val weekday: Int,
    val tasksTotal: Int = 0, val tasksDone: Int = 0, val hasData: Boolean = false,
    @ColumnInfo(defaultValue = "0") val flag: Int = 0 // 0 active, 1 archived, 2 erased
)

enum class Status { DONE, PARTIAL, MISSED, TODAY, FUTURE }
fun Day.status(today: Long) = when {
    tasksTotal > 0 && tasksDone == tasksTotal -> Status.DONE
    hasData -> Status.PARTIAL
    epochDay < today -> Status.MISSED
    epochDay == today -> Status.TODAY
    else -> Status.FUTURE
}

data class MonthInfo(val id: Long, val archived: Boolean, val firstDay: Long, val total: Int)

@Dao abstract class TrackerDao {
    @Query("SELECT Day.* FROM Day JOIN Month ON Month.id = Day.monthId WHERE archived = 0 AND flag = 0 ORDER BY epochDay")
    abstract fun days(): Flow<List<Day>>
    @Query("SELECT COUNT(*) FROM Month") abstract suspend fun monthCount(): Int
    @Insert abstract suspend fun addMonth(m: Month): Long
    @Insert abstract suspend fun addDays(d: List<Day>)
    @Query("SELECT Month.id AS id, archived, MIN(epochDay) AS firstDay, COUNT(*) AS total FROM Month JOIN Day ON Day.monthId = Month.id WHERE flag != 2 GROUP BY Month.id ORDER BY position")
    abstract fun months(): Flow<List<MonthInfo>>
    @Query("UPDATE Month SET archived = :on WHERE id = :id") abstract suspend fun setArchived(id: Long, on: Boolean)
    @Query("SELECT MAX(epochDay) FROM Day") abstract suspend fun lastDay(): Long
    @Query("SELECT MAX(number) FROM Day") abstract suspend fun lastNumber(): Int

    @Query("SELECT * FROM Day WHERE flag != 2 ORDER BY epochDay") abstract fun allDays(): Flow<List<Day>>
    @Query("UPDATE Day SET flag = :value WHERE id IN (:ids) AND flag != 2") abstract suspend fun setFlag(ids: List<Long>, value: Int)
    @Query("DELETE FROM DayLog WHERE dayId IN (:ids)") abstract suspend fun wipeLogs(ids: List<Long>)
    @Query("DELETE FROM Task WHERE dayId IN (:ids)") abstract suspend fun wipeTasks(ids: List<Long>)
    @Query("DELETE FROM Item WHERE dayId IN (:ids)") abstract suspend fun wipeItems(ids: List<Long>)
    @Query("UPDATE Day SET flag = 2, hasData = 0, tasksDone = 0 WHERE id IN (:ids)") abstract suspend fun bury(ids: List<Long>)
    /** The erased row stays as an empty marker so its number and date are never reused. */
    @Transaction open suspend fun erase(ids: List<Long>) { wipeLogs(ids); wipeTasks(ids); wipeItems(ids); bury(ids) }

    private suspend fun insertMonth(dates: List<LocalDate>, position: Int, first: Int) {
        val id = addMonth(Month(position = position))
        addDays(dates.mapIndexed { i, d -> Day(monthId = id, dayInMonth = d.dayOfMonth, number = first + i, epochDay = d.toEpochDay(), weekday = d.dayOfWeek.value) })
    }
    @Transaction open suspend fun appendMonth() {
        insertMonth(monthDates(LocalDate.ofEpochDay(lastDay() + 1)), monthCount() + 1, lastNumber() + 1)
    }
    /** 9 calendar months; the first one is partial when the start is mid-month. */
    @Transaction open suspend fun seed(start: LocalDate) {
        if (monthCount() > 0) return
        var from = start
        var number = 1
        repeat(9) { m ->
            val dates = monthDates(from)
            insertMonth(dates, m + 1, number)
            number += dates.size
            from = dates.last().plusDays(1)
        }
    }
}

// Part 2: add tables keyed by Day.id and raise version with a Migration. Never use destructive migration.
@Entity(tableName = "WebState")
data class WebState(@PrimaryKey val id: Int = 1, val payload: String)

@Dao interface WebStateDao {
    @Query("SELECT payload FROM WebState WHERE id = 1") fun load(): String?
    @Insert(onConflict = OnConflictStrategy.REPLACE) fun save(state: WebState)
}

@Database(entities = [Month::class, Day::class, DayLog::class, Task::class, Item::class, WebState::class], version = 4, exportSchema = false)
abstract class Db : RoomDatabase() { abstract fun dao(): TrackerDao; abstract fun logs(): LogDao; abstract fun webState(): WebStateDao }

val Context.store by preferencesDataStore("settings")
val START = longPreferencesKey("start")
val DARK = booleanPreferencesKey("dark")
val SCALE = floatPreferencesKey("scale")
