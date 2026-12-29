@file:OptIn(ExperimentalMaterial3Api::class, ExperimentalFoundationApi::class)
package com.daily.tracker

import android.app.TimePickerDialog
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDirection
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.*
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import java.time.LocalDate
import java.util.Locale

private val GREEN = Color(0xFF2E7D55)
private val RED = Color(0xFFB9484E)

@Composable private fun rememberConfirm(): (Boolean, () -> Unit) -> Unit {
    var pending by remember { mutableStateOf<(() -> Unit)?>(null) }
    pending?.let { action ->
        AlertDialog(onDismissRequest = { pending = null }, text = { Text("سيتم مسح بيانات مكتوبة. هل تريد المتابعة؟") },
            confirmButton = { TextButton({ action(); pending = null }) { Text("نعم، امسح") } },
            dismissButton = { TextButton({ pending = null }) { Text("إلغاء") } })
    }
    return { needed, action -> if (needed) pending = action else action() }
}

@Composable private fun Field(value: String, save: (String) -> Unit, modifier: Modifier = Modifier.fillMaxWidth(), numeric: Boolean = false) {
    var text by remember { mutableStateOf(value) }
    OutlinedTextField(text, { text = if (numeric) it.filter(Char::isDigit).trimStart('0').take(4) else it; save(text) }, modifier,
        shape = RoundedCornerShape(14.dp), singleLine = numeric, keyboardOptions = KeyboardOptions(keyboardType = if (numeric) KeyboardType.Number else KeyboardType.Text))
}

@Composable private fun Title(text: String, add: (() -> Unit)? = null) {
    val (icon, color) = sectionStyle(text)
    Row(verticalAlignment = Alignment.CenterVertically) {
        Box(Modifier.size(42.dp).background(color, RoundedCornerShape(14.dp)), Alignment.Center) { Icon(icon, null, tint = Color.White) }
        Text(text, Modifier.weight(1f).padding(start = 10.dp), color = color, fontSize = 21.sp, fontWeight = FontWeight.Bold)
        if (add != null) FilledTonalIconButton(add) { Icon(Icons.Default.Add, "إضافة") }
    }
}

@Composable private fun Tick(text: String) {
    Row(verticalAlignment = Alignment.CenterVertically) { Text(text); Spacer(Modifier.width(8.dp)); Icon(Icons.Default.Check, null, tint = GREEN) }
}

@Composable private fun YesNo(value: Boolean?, pick: (Boolean) -> Unit) {
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        FilterChip(value == true, { pick(true) }, { Text("اي") })
        FilterChip(value == false, { pick(false) }, { Text("لا") })
    }
}

/** One duration box: digits fill from the right, so 128 reads 1:28. Stored as total minutes. */
@Composable private fun Amount(amount: String, hours: Boolean, modifier: Modifier, save: (String) -> Unit) {
    fun hm(h: Int, m: Int) = "%d:%02d".format(Locale.US, h, m)
    val initial = minutes(amount, hours)
    var total by remember { mutableIntStateOf(initial) }
    var value by remember { mutableStateOf((if (initial > 0) hm(initial / 60, initial % 60) else "").let { TextFieldValue(it, TextRange(it.length)) }) }
    OutlinedTextField(value, { new ->
        val d = new.text.filter(Char::isDigit).map { it.digitToInt() }.joinToString("").trimStart('0').take(4)
        val h = d.dropLast(2).toIntOrNull() ?: 0
        val m = d.takeLast(2).toIntOrNull() ?: 0
        val text = if (d.isEmpty()) "" else hm(h, m)
        value = TextFieldValue(text, TextRange(text.length))
        total = h * 60 + m
        save(if (total > 0) "$total" else "")
    }, modifier, label = { Text("ساعة : دقيقة") }, supportingText = { Text(if (total > 0) duration(total) else "مثال: اكتب 128 لتصير 1:28") },
        shape = RoundedCornerShape(14.dp), singleLine = true, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
        textStyle = TextStyle(fontSize = 22.sp, textDirection = TextDirection.Ltr, textAlign = TextAlign.Center))
}

@Composable private fun TaskRow(name: String, task: Task?, edit: ((Task) -> Task) -> Unit) {
    var menu by remember { mutableStateOf(false) }
    val state = task?.state ?: 0
    val mark = when (state) { 1 -> GREEN; 2 -> RED; else -> MaterialTheme.colorScheme.primary }
    val fill by animateColorAsState(if (state == 0) Color.Transparent else mark, label = "task")
    Column(Modifier.background(mark.copy(alpha = .09f), RoundedCornerShape(18.dp)).padding(10.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box {
                Box(Modifier.size(46.dp).clip(CircleShape).background(fill).border(2.dp, mark, CircleShape)
                    .combinedClickable(onLongClick = { menu = true }) { edit { it.copy(state = if (it.state == 0) 1 else 0) } }, Alignment.Center) {
                    if (state != 0) Icon(if (state == 1) Icons.Default.Check else Icons.Default.Close, if (state == 1) "منجزة" else "غير منجزة", tint = Color.White)
                }
                DropdownMenu(menu, { menu = false }) {
                    listOf("سويت المهمة" to 1, "ما سويت المهمة" to 2).forEach { (label, v) ->
                        DropdownMenuItem({ Text(label) }, { menu = false; edit { it.copy(state = v) } })
                    }
                }
            }
            Text(name, Modifier.padding(start = 12.dp), fontSize = 18.sp, fontWeight = FontWeight.Medium)
        }
        Field(task?.note ?: "", { v -> edit { it.copy(note = v) } })
    }
}

/** Shared by sins, errors and achievements. */
@Composable private fun Lines(title: String, kind: Int, day: Day, items: List<Item>, flag: Boolean?, flagLabel: String, vm: TrackerViewModel) {
    val confirm = rememberConfirm()
    val mine = items.filter { it.kind == kind }
    val count = mine.count { it.text.isNotBlank() }
    Title("$title ($count)", if (flag == true) null else ({ vm.write { addItem(day, kind) } }))
    if (flag != true) mine.forEachIndexed { i, item -> key(item.id) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text("${i + 1}-", Modifier.width(32.dp))
            Field(item.text, { v -> vm.write { editItem(day, item.id) { it.copy(text = v) } } }, Modifier.weight(1f))
            IconButton({ confirm(item.text.isNotBlank()) { vm.write { deleteItem(day, item) } } }) { Icon(Icons.Default.Delete, "حذف") }
        }
    } }
    if (flag != null) FilterChip(flag, { if (flag) vm.write { setNone(day, kind, false) } else confirm(count > 0) { vm.write { setNone(day, kind, true) } } },
        { Text(flagLabel) }, trailingIcon = { if (flag) Icon(Icons.Default.Check, null, tint = GREEN) })
}

@Composable private fun TimeSection(day: Day, log: DayLog, items: List<Item>, vm: TrackerViewModel) {
    val confirm = rememberConfirm()
    val rows = items.filter { it.kind == TIME }
    Title("الوقت", if (log.wasted == true) ({ vm.write { addItem(day, TIME) } }) else null)
    Text("ضيعت وقت؟")
    YesNo(log.wasted) { yes -> confirm(!yes && rows.any { it.text.isNotEmpty() }) { vm.write { setWasted(day, yes) } } }
    if (log.wasted == true) {
        rows.forEachIndexed { i, item -> key(item.id) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text("${i + 1}-", Modifier.width(28.dp))
                Amount(item.text, item.hours, Modifier.weight(1f)) { v -> vm.write { editItem(day, item.id) { it.copy(text = v, hours = false) } } }
                IconButton({ confirm(item.text.isNotEmpty()) { vm.write { deleteItem(day, item) } } }) { Icon(Icons.Default.Delete, "حذف") }
            }
        } }
        Text("الإجمالي: " + duration(rows.sumOf { minutes(it.text, it.hours) }))
    }
    if (log.wasted == false) Tick("ما ضيعت وقت اليوم")
}

private fun clock(t: Int) = "%d:%02d %s".format(Locale.US, (t / 60 + 11) % 12 + 1, t % 60, if (t < 720) "ص" else "م")

@Composable private fun SleepSection(day: Day, log: DayLog, vm: TrackerViewModel) {
    val context = LocalContext.current
    val confirm = rememberConfirm()
    Title("النوم")
    Row(verticalAlignment = Alignment.CenterVertically) {
        Text("الساعة بيش نمت؟", Modifier.weight(1f))
        OutlinedButton({
            val t = log.sleepAt ?: (23 * 60)
            TimePickerDialog(context, { _, h, m -> vm.write { editLog(day) { it.copy(sleepAt = h * 60 + m) } } }, t / 60, t % 60, false).show()
        }) { Text(log.sleepAt?.let(::clock) ?: "اختر") }
        if (log.sleepAt != null) IconButton({ vm.write { editLog(day) { it.copy(sleepAt = null) } } }) { Icon(Icons.Default.Close, "مسح وقت النوم") }
    }
    Text("تأخرت نومتي عن اليوم القبلة؟")
    YesNo(log.late) { yes ->
        confirm(!yes && (log.lateAmount.isNotEmpty() || log.lateReason.isNotBlank())) {
            vm.write { editLog(day) { if (yes) it.copy(late = true) else it.copy(late = false, lateAmount = "", lateHours = false, lateReason = "") } }
        }
    }
    if (log.late == true) DelayFields(day, log, vm)
    if (log.late == false) Tick("ما تأخرت نومتي")
}

@Composable private fun DelayFields(day: Day, log: DayLog, vm: TrackerViewModel) {
    if (log.lateAmount.isEmpty()) Text("تفاصيل التأخير تحتاج إلى إدخال", color = MaterialTheme.colorScheme.error)
    Text("شكد تأخرت؟")
    Amount(log.lateAmount, log.lateHours, Modifier.fillMaxWidth()) { v -> vm.write { editLog(day) { it.copy(lateAmount = v, lateHours = false) } } }
    Text("السبب:")
    Field(log.lateReason, { v -> vm.write { editLog(day) { it.copy(lateReason = v) } } })
}

@Composable private fun ScoreSection(day: Day, log: DayLog, items: List<Item>, tasks: List<Task>) {
    Title("التقييم اليومي")
    if (!day.hasData) { Text("لم يبدأ تدوين هذا اليوم بعد."); Text("—", fontSize = 32.sp); return }
    val r = scoreOf(day, log, items, tasks)
    val shown by animateFloatAsState(r.total / 100f, tween(900), label = "score")
    val color = if (r.total >= 70) GREEN else if (r.total >= 40) Color(0xFFD97706) else RED
    Box(Modifier.fillMaxWidth(), Alignment.Center) {
        CircularProgressIndicator({ shown }, Modifier.size(170.dp), color = color, strokeWidth = 16.dp, trackColor = color.copy(alpha = .15f))
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Text("${r.total}", color = color, fontSize = 46.sp, fontWeight = FontWeight.Bold)
            Text("من 100")
        }
    }
    Text("نسبة إنجاز المهام: ${r.percent}%")
    LinearProgressIndicator({ r.percent / 100f }, Modifier.fillMaxWidth().height(10.dp))
    listOf("نقاط المهام" to r.tasks, "خصم الذنوب" to r.sins, "خصم الأخطاء" to r.errors, "خصم تأخير النوم" to r.late, "نقاط الإنجازات" to r.wins).forEach { (n, v) ->
        Row(Modifier.fillMaxWidth(), Arrangement.SpaceBetween) { Text(n); Text("$v", fontWeight = FontWeight.Bold) }
    }
}

@Composable fun DaySections(day: Day, s: UiState, vm: TrackerViewModel) {
    val log = s.logs[day.id] ?: DayLog(day.id)
    val items = s.items.filter { it.dayId == day.id }
    val tasks = s.tasks.filter { it.dayId == day.id }
    Panel {
        Title("المهام")
        TASKS[day.weekday - 1].forEach { name -> TaskRow(name, tasks.find { it.name == name }) { f -> vm.write { editTask(day, name, f) } } }
    }
    Panel { Lines("الذنوب", SIN, day, items, log.noSins, "ما سويت ذنوب اليوم", vm) }
    Panel { Lines("الأخطاء", ERR, day, items, log.noErrors, "ما سويت أخطاء اليوم", vm) }
    Panel { TimeSection(day, log, items, vm) }
    Panel { SleepSection(day, log, vm) }
    Panel { Lines("الإنجازات", WIN, day, items, null, "", vm) }
    Panel { ScoreSection(day, log, items, tasks) }
}

@Composable fun Delays(s: UiState, vm: TrackerViewModel) {
    var editing by remember { mutableLongStateOf(0L) }
    val confirm = rememberConfirm()
    val rows = s.days.sortedByDescending { it.epochDay }.mapNotNull { d ->
        s.logs[d.id]?.takeIf { it.late == true && minutes(it.lateAmount, false) > 0 }?.let { d to it }
    }
    if (rows.isEmpty()) Box(Modifier.fillMaxSize(), Alignment.Center) { Text("لا توجد تأخيرات نوم مسجلة حتى الآن.") }
    else LazyColumn(contentPadding = PaddingValues(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        items(rows, key = { it.first.id }) { (d, l) ->
            Card({ editing = d.id }, Modifier.fillMaxWidth()) {
                Text("التاريخ: ${fmt(LocalDate.ofEpochDay(d.epochDay))}\nاليوم: ${d.number}\nمدة التأخير: ${duration(minutes(l.lateAmount, l.lateHours))}\nالسبب: ${l.lateReason}", Modifier.padding(14.dp))
            }
        }
    }
    val day = s.days.find { it.id == editing }
    val log = s.logs[editing]
    if (day != null && log != null) AlertDialog(onDismissRequest = { editing = 0 },
        text = { Column(Modifier.verticalScroll(rememberScrollState())) { DelayFields(day, log, vm) } },
        confirmButton = { TextButton({ editing = 0 }) { Text("تم") } },
        dismissButton = { TextButton({ confirm(true) { vm.write { editLog(day) { it.copy(lateAmount = "", lateReason = "") } }; editing = 0 } }) { Text("حذف السجل") } })
}
