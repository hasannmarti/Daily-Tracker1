@file:OptIn(ExperimentalMaterial3Api::class)
package com.daily.tracker

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.grid.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.*
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import java.time.LocalDate

private val ORDINAL = listOf("الأول","الثاني","الثالث","الرابع","الخامس","السادس","السابع","الثامن","التاسع")
val WEEK = listOf("الاثنين","الثلاثاء","الأربعاء","الخميس","الجمعة","السبت","الأحد")
private fun monthName(n: Int) = "الشهر " + (ORDINAL.getOrNull(n - 1) ?: n.toString())
fun fmt(d: LocalDate) = "%d/%02d/%02d".format(java.util.Locale.US, d.year, d.monthValue, d.dayOfMonth)

@Composable fun SetupScreen(onStart: (LocalDate) -> Unit) {
    val picker = rememberDatePickerState(initialSelectedDateMillis = LocalDate.of(2027, 1, 1).toEpochDay() * 86_400_000)
    Column(Modifier.fillMaxSize().safeDrawingPadding().verticalScroll(rememberScrollState()).padding(12.dp), horizontalAlignment = Alignment.CenterHorizontally) {
        Text("مرحباً بك في متتبعي اليومي", style = MaterialTheme.typography.headlineSmall)
        Text("متى تريد بدء برنامجك؟")
        DatePicker(picker, title = null)
        Button(enabled = picker.selectedDateMillis != null, onClick = { onStart(LocalDate.ofEpochDay(picker.selectedDateMillis!! / 86_400_000)) },
            modifier = Modifier.fillMaxWidth().height(56.dp)) { Text("بدء البرنامج") }
    }
}

@Composable fun App(s: UiState, vm: TrackerViewModel) {
    val today by vm.today.collectAsStateWithLifecycle()
    val everyDay by vm.allDays.collectAsStateWithLifecycle()
    var tab by rememberSaveable { mutableIntStateOf(0) }
    var open by rememberSaveable { mutableIntStateOf(0) } // day number, 0 = none
    val grid = rememberLazyGridState()
    val statsList = androidx.compose.foundation.lazy.rememberLazyListState()
    val filter = rememberSaveable { mutableLongStateOf(0L) }
    val tabs = listOf("الأيام" to Icons.Default.CalendarMonth, "الإحصائيات" to Icons.Default.BarChart, "تأخيرات النوم" to Icons.Default.Bedtime, "الإعدادات" to Icons.Default.Settings)
    BackHandler(open != 0 || tab != 0) { if (open != 0) open = 0 else tab = 0 }
    Scaffold(bottomBar = {
        NavigationBar { tabs.forEachIndexed { i, (label, icon) ->
            NavigationBarItem(selected = tab == i, onClick = { tab = i; open = 0 }, icon = { Icon(icon, null) }, label = { Text(label, fontSize = 12.sp) })
        } }
    }) { pad ->
        Box(Modifier.padding(pad).fillMaxSize()) {
            val day = everyDay.find { it.number == open }
            when {
                tab == 3 -> Settings(s, vm)
                tab == 2 -> Delays(s, vm)
                tab == 1 && day == null -> Stats(s, vm, statsList, filter) { open = it }
                day != null -> key(day.id) { DayPage(day, s, vm) { open = it } }
                else -> DaysGrid(s, today, grid) { open = it }
            }
        }
    }
}

@Composable private fun Settings(s: UiState, vm: TrackerViewModel) {
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Group("البرنامج") {
            Text("تاريخ البداية: ${fmt(s.start!!)}")
            Text("الأشهر النشطة: ${s.days.distinctBy { it.monthId }.size}")
            Text("الأيام النشطة: ${s.days.size}")
        }
        Group("المظهر") {
            Row(verticalAlignment = Alignment.CenterVertically) { Text("الوضع الداكن", Modifier.weight(1f)); Switch(s.dark, { vm.setDark(it) }) }
            Text("حجم الخط")
            Row { listOf("عادي" to 1f, "كبير" to 1.15f, "أكبر" to 1.3f).forEach { (n, v) -> FilterChip(s.scale == v, { vm.setScale(v) }, { Text(n) }, Modifier.padding(end = 8.dp)) } }
        }
        Group("إدارة الأشهر والأيام") { ManageMonths(vm) }
        Group("البيانات") { BackupButtons(vm) }
        Group("عن التطبيق") { Text("المتتبع اليومي، الإصدار 5.0") }
    }
}

@Composable private fun Group(title: String, body: @Composable ColumnScope.() -> Unit) = Card(Modifier.fillMaxWidth()) {
    Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) { Text(title, style = MaterialTheme.typography.titleMedium); body() }
}
