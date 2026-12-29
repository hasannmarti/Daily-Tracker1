package com.daily.tracker

import androidx.room.*
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

const val SIN = 0; const val ERR = 1; const val WIN = 2; const val TIME = 3

@Entity(foreignKeys = [ForeignKey(entity = Day::class, parentColumns = ["id"], childColumns = ["dayId"])])
data class DayLog(@PrimaryKey val dayId: Long, val noSins: Boolean = false, val noErrors: Boolean = false, val wasted: Boolean? = null,
    val sleepAt: Int? = null, val late: Boolean? = null, val lateAmount: String = "", val lateHours: Boolean = false, val lateReason: String = "")

@Entity(primaryKeys = ["dayId", "name"], foreignKeys = [ForeignKey(entity = Day::class, parentColumns = ["id"], childColumns = ["dayId"])])
data class Task(val dayId: Long, val name: String, val state: Int = 0, val note: String = "") // 0 empty, 1 done, 2 not done

@Entity(foreignKeys = [ForeignKey(entity = Day::class, parentColumns = ["id"], childColumns = ["dayId"])], indices = [Index("dayId")])
data class Item(@PrimaryKey(autoGenerate = true) val id: Long = 0, val dayId: Long, val kind: Int, val text: String = "", val hours: Boolean = false)

@Dao interface LogDao {
    @Query("SELECT * FROM DayLog") fun logs(): Flow<List<DayLog>>
    @Query("SELECT * FROM Task") fun tasks(): Flow<List<Task>>
    @Query("SELECT * FROM Item ORDER BY id") fun items(): Flow<List<Item>>
    @Query("SELECT * FROM DayLog WHERE dayId = :d") suspend fun log(d: Long): DayLog?
    @Query("SELECT * FROM Task WHERE dayId = :d") suspend fun tasksOf(d: Long): List<Task>
    @Query("SELECT * FROM Item WHERE dayId = :d") suspend fun itemsOf(d: Long): List<Item>
    @Query("SELECT * FROM Item WHERE id = :id") suspend fun item(id: Long): Item?
    @Upsert suspend fun save(x: DayLog)
    @Upsert suspend fun save(x: Task)
    @Upsert suspend fun save(x: Item)
    @Delete suspend fun delete(x: Item)
    @Query("DELETE FROM Item WHERE dayId = :d AND kind = :k") suspend fun clear(d: Long, k: Int)
    @Query("UPDATE Day SET tasksTotal = :total, tasksDone = :done, hasData = :has WHERE id = :d") suspend fun mark(d: Long, total: Int, done: Int, has: Boolean)
}

/** The only write path: every change also refreshes the day's colour in the same transaction. */
class Repository(private val db: Db) {
    private val dao = db.logs()
    private val lock = Mutex()
    private suspend fun change(day: Day, block: suspend LogDao.() -> Unit) = lock.withLock {
        db.withTransaction {
            dao.block()
            val names = TASKS[day.weekday - 1]
            val tasks = dao.tasksOf(day.id)
            val log = dao.log(day.id)
            val has = (log != null && log != DayLog(day.id)) || tasks.any { it.state != 0 || it.note.isNotBlank() } || dao.itemsOf(day.id).any { it.text.isNotBlank() }
            dao.mark(day.id, names.size, tasks.count { it.state == 1 && it.name in names }, has)
        }
    }
    suspend fun editLog(day: Day, f: (DayLog) -> DayLog) = change(day) { save(f(log(day.id) ?: DayLog(day.id))) }
    suspend fun editTask(day: Day, name: String, f: (Task) -> Task) = change(day) { save(f(tasksOf(day.id).find { it.name == name } ?: Task(day.id, name))) }
    suspend fun addItem(day: Day, kind: Int) = change(day) { save(Item(dayId = day.id, kind = kind)) }
    suspend fun editItem(day: Day, id: Long, f: (Item) -> Item) = change(day) { item(id)?.let { save(f(it)) } }
    suspend fun deleteItem(day: Day, x: Item) = change(day) { delete(x) }
    suspend fun setNone(day: Day, kind: Int, on: Boolean) = change(day) {
        if (on) clear(day.id, kind)
        val l = log(day.id) ?: DayLog(day.id)
        save(if (kind == SIN) l.copy(noSins = on) else l.copy(noErrors = on))
    }
    suspend fun setWasted(day: Day, yes: Boolean) = change(day) {
        if (!yes) clear(day.id, TIME) else if (itemsOf(day.id).none { it.kind == TIME }) save(Item(dayId = day.id, kind = TIME))
        save((log(day.id) ?: DayLog(day.id)).copy(wasted = yes))
    }
}

val MIGRATION_2_3 = object : Migration(2, 3) {
    override fun migrate(db: SupportSQLiteDatabase) { db.execSQL("ALTER TABLE `Day` ADD COLUMN `flag` INTEGER NOT NULL DEFAULT 0") }
}

val MIGRATION_1_2 = object : Migration(1, 2) {
    override fun migrate(db: SupportSQLiteDatabase) {
        val fk = "FOREIGN KEY(`dayId`) REFERENCES `Day`(`id`) ON UPDATE NO ACTION ON DELETE NO ACTION"
        db.execSQL("CREATE TABLE IF NOT EXISTS `DayLog` (`dayId` INTEGER NOT NULL, `noSins` INTEGER NOT NULL, `noErrors` INTEGER NOT NULL, `wasted` INTEGER, `sleepAt` INTEGER, `late` INTEGER, `lateAmount` TEXT NOT NULL, `lateHours` INTEGER NOT NULL, `lateReason` TEXT NOT NULL, PRIMARY KEY(`dayId`), $fk)")
        db.execSQL("CREATE TABLE IF NOT EXISTS `Task` (`dayId` INTEGER NOT NULL, `name` TEXT NOT NULL, `state` INTEGER NOT NULL, `note` TEXT NOT NULL, PRIMARY KEY(`dayId`, `name`), $fk)")
        db.execSQL("CREATE TABLE IF NOT EXISTS `Item` (`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, `dayId` INTEGER NOT NULL, `kind` INTEGER NOT NULL, `text` TEXT NOT NULL, `hours` INTEGER NOT NULL, $fk)")
        db.execSQL("CREATE INDEX IF NOT EXISTS `index_Item_dayId` ON `Item` (`dayId`)")
    }
}

val MIGRATION_3_4 = object : Migration(3, 4) {
    override fun migrate(db: SupportSQLiteDatabase) {
        db.execSQL("CREATE TABLE IF NOT EXISTS `WebState` (`id` INTEGER NOT NULL, `payload` TEXT NOT NULL, PRIMARY KEY(`id`))")
    }
}
