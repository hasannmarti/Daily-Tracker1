@file:OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
package com.daily.tracker

import android.net.Uri
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import java.time.LocalDate

private fun date(epoch: Long) = fmt(LocalDate.ofEpochDay(epoch))

@Composable fun DayManager(vm: TrackerViewModel, monthId: Long, close: () -> Unit) {
    val all by vm.allDays.collectAsStateWithLifecycle()
    val days = all.filter { it.monthId == monthId }
    var picked by remember { mutableStateOf(setOf<Long>()) }
    var action by remember { mutableIntStateOf(-1) } // 0 restore, 1 archive, 2 delete, 3 final delete
    var message by remember { mutableStateOf("") }
    val chosen = days.filter { it.id in picked }
    AlertDialog(onDismissRequest = close, confirmButton = { TextButton(close) { Text("إغلاق") } }, text = {
        Column(Modifier.verticalScroll(rememberScrollState())) {
            TextButton({ picked = days.map { it.id }.toSet() }) { Text("تحديد الكل") }
            FlowRow(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                days.forEach { d -> FilterChip(d.id in picked, { picked = if (d.id in picked) picked - d.id else picked + d.id },
                    { Text("${d.dayInMonth}" + if (d.flag == 1) " (مؤرشف)" else "") }) }
            }
            listOf("أرشفة المحددة" to 1, "استعادة المحددة" to 0, "حذف نهائي" to 2).forEach { (name, a) ->
                TextButton({ action = a }, enabled = chosen.isNotEmpty()) { Text(name) }
            }
            Text(message)
        }
    })
    if (action < 0) return
    val dates = chosen.joinToString("، ") { date(it.epochDay) }
    val question = when (action) {
        0 -> "استعادة ${chosen.size} يوم: $dates"
        1 -> "أرشفة ${chosen.size} يوم دون حذف أي بيانات: $dates"
        2 -> "حذف ${chosen.size} يوم نهائياً: $dates\nتُمسح المهام وملاحظاتها والذنوب والأخطاء والوقت والنوم والإنجازات والتقييم. لا يمكن التراجع."
        else -> "تأكيد أخير: حذف ${chosen.size} يوم نهائياً؟"
    }
    AlertDialog(onDismissRequest = { action = -1 },
        text = { Text(question, Modifier.verticalScroll(rememberScrollState())) },
        confirmButton = { TextButton({
            val ids = chosen.map { it.id }
            when (action) {
                2 -> action = 3
                3 -> { vm.erase(ids) { message = it }; picked = emptySet(); action = -1 }
                else -> { vm.flag(ids, action); picked = emptySet(); action = -1 }
            }
            Unit
        }) { Text(if (action >= 2) "احذف" else "تأكيد") } },
        dismissButton = { TextButton({ action = -1 }) { Text("إلغاء") } })
}

@Composable fun FilterControls(vm: TrackerViewModel, month: MutableLongState) {
    var pick by remember { mutableStateOf(false) }
    FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        FilterChip(vm.showArchived, { vm.showArchived = !vm.showArchived; month.longValue = 0L }, { Text("إظهار المؤرشف") })
        val range = vm.range
        FilterChip(range != null, { if (range != null) vm.range = null else pick = true; Unit },
            { Text(if (range == null) "يوم أو فترة" else "${date(range.first)} إلى ${date(range.last)} (إلغاء)") })
    }
    if (pick) {
        val state = rememberDateRangePickerState()
        DatePickerDialog(onDismissRequest = { pick = false }, confirmButton = { TextButton({
            state.selectedStartDateMillis?.let { start ->
                val from = start / 86_400_000
                vm.range = from..(state.selectedEndDateMillis?.div(86_400_000) ?: from)
            }
            pick = false
        }) { Text("تطبيق") } }) { DateRangePicker(state, Modifier.height(460.dp)) }
    }
}

@Composable fun RestoreDialog(vm: TrackerViewModel, uri: Uri, result: (String) -> Unit, close: () -> Unit) {
    var destructive by remember { mutableStateOf<(() -> Unit)?>(null) }
    AlertDialog(onDismissRequest = close, confirmButton = { TextButton(close) { Text("إلغاء") } }, text = {
        Column {
            Text("اختر طريقة الاستعادة")
            TextButton({ vm.mergeFrom(uri, false, result); close() }) { Text("دمج مع الاحتفاظ بالبيانات الحالية") }
            TextButton({ destructive = { vm.mergeFrom(uri, true, result) } }) { Text("دمج واستبدال الأيام المتعارضة") }
            TextButton({ destructive = { vm.load(uri, result) } }) { Text("استبدال كامل") }
        }
    })
    destructive?.let { run ->
        AlertDialog(onDismissRequest = { destructive = null }, text = { Text("ستُستبدل بيانات حالية ببيانات الملف. متأكد؟") },
            confirmButton = { TextButton({ run(); close() }) { Text("استبدل") } },
            dismissButton = { TextButton({ destructive = null }) { Text("إلغاء") } })
    }
}
