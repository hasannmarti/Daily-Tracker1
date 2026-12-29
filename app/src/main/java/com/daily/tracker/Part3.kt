@file:OptIn(ExperimentalMaterial3Api::class)
package com.daily.tracker

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.*
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import java.time.LocalDate

@Composable fun Stats(s: UiState, vm: TrackerViewModel, list: LazyListState, filter: MutableLongState, open: (Int) -> Unit) {
    val all by vm.allDays.collectAsStateWithLifecycle()
    val base = if (vm.showArchived) all else s.days
    val scores = remember(s, all) {
        val items = s.items.groupBy { it.dayId }; val tasks = s.tasks.groupBy { it.dayId }
        all.filter { it.hasData }.associate { it.id to scoreOf(it, s.logs[it.id], items[it.id].orEmpty(), tasks[it.id].orEmpty()) }
    }
    val shown = base.filter { (filter.longValue == 0L || it.monthId == filter.longValue) && vm.range?.contains(it.epochDay) != false }
    val started = shown.mapNotNull { scores[it.id] }
    val done = shown.count { it.tasksTotal > 0 && it.tasksDone == it.tasksTotal }
    val today = LocalDate.now().toEpochDay()
    LazyColumn(state = list, contentPadding = PaddingValues(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        item {
            LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                item { FilterChip(filter.longValue == 0L, { filter.longValue = 0L }, { Text("الكل") }) }
                items(base.distinctBy { it.monthId }) { d -> FilterChip(filter.longValue == d.monthId, { filter.longValue = d.monthId }, { Text(label(d.epochDay)) }) }
            }
        }
        item { FilterControls(vm, filter) }
        item { Tiles(listOf("كل الأيام" to shown.size, "مدوّنة" to started.size, "مكتملة" to done, "ناقصة" to started.size - done, "غير مدوّنة" to shown.size - started.size)) }
        item {
            val averages = if (started.isEmpty()) "لا توجد بيانات كافية حتى الآن."
                else "متوسط إنجاز المهام: ${started.map { it.percent }.average().toInt()}%\nمتوسط التقييم: ${started.map { it.total }.average().toInt()} / 100"
            Panel { Text(averages) }
        }
        item { Chart("التقييم اليومي (0–100)", shown.map { it to scores[it.id]?.total }, open) }
        item { Chart("نسبة إنجاز المهام (0–100%)", shown.map { it to scores[it.id]?.percent }, open) }
        items(shown, key = { it.id }) { d ->
            val score = scores[d.id]
            val status = when (d.status(today)) { Status.DONE -> "مكتمل"; Status.PARTIAL -> "غير مكتمل"; Status.MISSED -> "فائت"; Status.TODAY -> "اليوم"; Status.FUTURE -> "قادم" }
            Card({ open(d.number) }, Modifier.fillMaxWidth()) {
                Text("اليوم ${d.number} – ${d.dayInMonth} ${label(d.epochDay)}\nالتاريخ: ${fmt(LocalDate.ofEpochDay(d.epochDay))}\nالمهام: ${d.tasksDone} من ${TASKS[d.weekday - 1].size} (${score?.percent ?: 0}%)\nالتقييم: ${score?.let { "${it.total} / 100" } ?: "—"}\nالحالة: $status${if (s.days.none { it.id == d.id }) "، مؤرشف" else ""}", Modifier.padding(14.dp))
            }
        }
    }
}

@Composable private fun Chart(title: String, values: List<Pair<Day, Int?>>, open: (Int) -> Unit) {
    Column {
        Text(title, style = MaterialTheme.typography.titleMedium)
        LazyRow(Modifier.height(134.dp), horizontalArrangement = Arrangement.spacedBy(3.dp)) {
            items(values) { (day, v) ->
                Column(Modifier.width(26.dp).fillMaxHeight().clickable { open(day.number) }, Arrangement.Bottom, Alignment.CenterHorizontally) {
                    if (v != null) Box(Modifier.width(14.dp).height(v.dp).background(MaterialTheme.colorScheme.primary))
                    Text("${day.number}", fontSize = 9.sp)
                }
            }
        }
    }
}

@Composable private fun Ask(message: String, yes: () -> Unit, no: () -> Unit) {
    AlertDialog(onDismissRequest = no, text = { Text(message) },
        confirmButton = { TextButton({ yes(); no() }) { Text("تأكيد") } }, dismissButton = { TextButton(no) { Text("إلغاء") } })
}

@Composable fun ManageMonths(vm: TrackerViewModel) {
    val months by vm.months.collectAsStateWithLifecycle()
    var chosen by remember { mutableStateOf<MonthInfo?>(null) }
    var daysOf by remember { mutableStateOf<Long?>(null) }
    Button({ vm.addMonth() }) { Text("+ إضافة شهر جديد") }
    months.forEach { m ->
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text("${label(m.firstDay)} (${m.total} يوماً)" + if (m.archived) "، مؤرشف" else "", Modifier.weight(1f))
            TextButton({ daysOf = m.id }) { Text("الأيام") }
            TextButton({ chosen = m }, enabled = m.archived || months.count { !it.archived } > 1) { Text(if (m.archived) "استعادة" else "أرشفة") }
        }
    }
    daysOf?.let { DayManager(vm, it) { daysOf = null } }
    chosen?.let { m ->
        Ask("${if (m.archived) "استعادة" else "أرشفة"} ${label(m.firstDay)} (${m.total} يوماً)؟ لن تُحذف أي بيانات.",
            { vm.archive(m.id, !m.archived) }, { chosen = null })
    }
}

@Composable fun BackupButtons(vm: TrackerViewModel) {
    var message by remember { mutableStateOf("") }
    var picked by remember { mutableStateOf<Uri?>(null) }
    val create = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/json")) { uri ->
        if (uri != null) vm.backup(uri) { message = it }
    }
    val openFile = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { picked = it }
    Button({ create.launch("tracker-backup-${LocalDate.now()}.json") }) { Text("إنشاء نسخة احتياطية") }
    OutlinedButton({ openFile.launch(arrayOf("*/*")) }) { Text("استعادة نسخة احتياطية") }
    Text(message)
    picked?.let { uri -> RestoreDialog(vm, uri, { message = it }) { picked = null } }
}
