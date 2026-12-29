package com.daily.tracker

import android.app.Application
import androidx.datastore.preferences.core.edit
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import androidx.room.Room
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.*
import kotlinx.coroutines.launch
import java.time.LocalDate
import android.net.Uri
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.io.File
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.runtime.mutableStateOf

data class UiState(val loading: Boolean = true, val start: LocalDate? = null, val days: List<Day> = emptyList(), val dark: Boolean = false, val scale: Float = 1f,
    val logs: Map<Long, DayLog> = emptyMap(), val tasks: List<Task> = emptyList(), val items: List<Item> = emptyList())

class TrackerViewModel(app: Application) : AndroidViewModel(app) {
    private val db = Room.databaseBuilder(app, Db::class.java, "tracker.db").addMigrations(MIGRATION_1_2, MIGRATION_2_3, MIGRATION_3_4).build()
    private val dao = db.dao()
    private val repo = Repository(db)
    private val store = app.store
    val state = combine(store.data, dao.days(), db.logs().logs(), db.logs().tasks(), db.logs().items()) { p, days, logs, tasks, items ->
        UiState(false, p[START]?.let(LocalDate::ofEpochDay), days, p[DARK] ?: false, p[SCALE] ?: 1f, logs.associateBy { it.dayId }, tasks, items)
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), UiState())
    // Re-reads the real date, so midnight is picked up while the app is open.
    val today = flow { while (true) { emit(LocalDate.now().toEpochDay()); delay(15_000) } }
        .distinctUntilChanged().stateIn(viewModelScope, SharingStarted.WhileSubscribed(), LocalDate.now().toEpochDay())

    fun write(block: suspend Repository.() -> Unit) { viewModelScope.launch { repo.block() } }
    val months = dao.months().stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())
    fun addMonth() { viewModelScope.launch { dao.appendMonth() } }
    fun archive(id: Long, on: Boolean) { viewModelScope.launch { dao.setArchived(id, on) } }

    private fun settings() = state.value.let { JSONObject().put("start", it.start!!.toEpochDay()).put("dark", it.dark).put("scale", it.scale.toDouble()) }
    private fun io(done: (String) -> Unit, work: suspend () -> String) {
        viewModelScope.launch {
            done(try { withContext(Dispatchers.IO) { work() } } catch (e: Exception) { "فشلت العملية: ${e.message}" })
        }
    }
    fun backup(uri: Uri, done: (String) -> Unit) = io(done) {
        val text = export(db, settings())
        getApplication<Application>().contentResolver.openOutputStream(uri, "wt")!!.use { it.write(text.toByteArray()) }
        "تم حفظ النسخة الاحتياطية بنجاح"
    }
    fun load(uri: Uri, done: (String) -> Unit) = io(done) {
        val app = getApplication<Application>()
        val text = app.contentResolver.openInputStream(uri)!!.use { it.readBytes().decodeToString() }
        File(app.filesDir, "before-restore.json").writeText(export(db, settings()))
        val saved = restore(db, text)
        store.edit { it[START] = saved.getLong("start"); it[DARK] = saved.getBoolean("dark"); it[SCALE] = saved.getDouble("scale").toFloat() }
        "تمت الاستعادة بنجاح"
    }
    val allDays = dao.allDays().stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())
    var showArchived by mutableStateOf(false)
    var range by mutableStateOf<LongRange?>(null)
    fun flag(ids: List<Long>, value: Int) { viewModelScope.launch { dao.setFlag(ids, value) } }
    private fun safetyCopy(name: String) = File(getApplication<Application>().filesDir, name).writeText(export(db, settings()))
    fun erase(ids: List<Long>, done: (String) -> Unit) = io(done) { safetyCopy("before-delete.json"); dao.erase(ids); "تم الحذف النهائي" }
    fun mergeFrom(uri: Uri, replace: Boolean, done: (String) -> Unit) = io(done) {
        val text = getApplication<Application>().contentResolver.openInputStream(uri)!!.use { it.readBytes().decodeToString() }
        safetyCopy("before-merge.json")
        merge(db, text, state.value.start!!.toEpochDay(), replace)
    }
    fun begin(date: LocalDate) = viewModelScope.launch { dao.seed(date); store.edit { it[START] = date.toEpochDay() } }
    fun setDark(v: Boolean) = viewModelScope.launch { store.edit { it[DARK] = v } }
    fun setScale(v: Float) = viewModelScope.launch { store.edit { it[SCALE] = v } }
}
