package com.daily.tracker

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.json.JSONObject
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.time.LocalDate

@RunWith(RobolectricTestRunner::class) @Config(sdk = [34])
class DataTest {
    private fun fresh() = Room.inMemoryDatabaseBuilder(ApplicationProvider.getApplicationContext<Context>(), Db::class.java).allowMainThreadQueries().build()
    private val start = LocalDate.of(2027, 1, 15)
    private val settings = JSONObject().put("start", start.toEpochDay()).put("dark", false).put("scale", 1.0)

    @Test fun datesArchiveBackupRestoreMerge() = runBlocking {
        val a = fresh(); a.dao().seed(start)
        var days = a.dao().days().first()
        assertEquals(15, days.first().dayInMonth)
        assertEquals(LocalDate.of(2027, 9, 30).toEpochDay(), days.last().epochDay)
        val day = days[20]
        Repository(a).editTask(day, TASKS[day.weekday - 1][0]) { it.copy(state = 1, note = "ملاحظة") }
        Repository(a).addItem(day, WIN)
        a.dao().setFlag(listOf(days[1].id), 1)
        a.dao().appendMonth()
        days = a.dao().days().first()
        assertEquals(3, neighbor(days, days[0], true)!!.number)
        assertEquals(LocalDate.of(2027, 10, 31).toEpochDay(), days.last().epochDay)
        val backup = export(a, settings)
        val b = fresh(); restore(b, backup)
        assertEquals(a.dao().allDays().first(), b.dao().allDays().first())
        assertEquals(a.logs().tasks().first(), b.logs().tasks().first())
        assertEquals(a.logs().items().first(), b.logs().items().first())
        val c = fresh(); c.dao().seed(start)
        repeat(2) { merge(c, backup, start.toEpochDay(), false) }
        assertEquals(1, c.logs().tasks().first().size)
        assertEquals(1, c.logs().items().first().size)
        assertEquals(a.dao().allDays().first().size, c.dao().allDays().first().size)
        c.dao().erase(listOf(day.id))
        assertTrue(c.logs().tasks().first().isEmpty())
        assertTrue(c.dao().allDays().first().none { it.id == day.id })
    }
}
