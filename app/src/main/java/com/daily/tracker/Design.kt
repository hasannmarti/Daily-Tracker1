@file:OptIn(ExperimentalMaterial3Api::class)
package com.daily.tracker

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.animateContentSize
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
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import java.time.LocalDate

private val INDIGO = Color(0xFF4F46E5)
private val HERO = Brush.linearGradient(listOf(INDIGO, Color(0xFF7C3AED), Color(0xFFDB2777)))
private val PALETTE = listOf(INDIGO, Color(0xFF0891B2), Color(0xFF059669), Color(0xFFD97706), Color(0xFFDB2777), Color(0xFF7C3AED))

fun appColors(dark: Boolean) = if (dark) darkColorScheme(
    primary = Color(0xFFA5B4FC), primaryContainer = Color(0xFF3730A3), secondaryContainer = Color(0xFF3730A3), onSecondaryContainer = Color.White,
    background = Color(0xFF0F1020), surface = Color(0xFF0F1020), surfaceVariant = Color(0xFF262842), surfaceContainer = Color(0xFF191A30),
    surfaceContainerLow = Color(0xFF191A30), surfaceContainerHighest = Color(0xFF23253F))
else lightColorScheme(
    primary = INDIGO, primaryContainer = Color(0xFFE0E7FF), secondaryContainer = Color(0xFFE0E7FF), onSecondaryContainer = Color(0xFF312E81),
    background = Color(0xFFF1F2FD), surface = Color(0xFFF1F2FD), surfaceVariant = Color(0xFFE8E9F6), surfaceContainer = Color.White,
    surfaceContainerLow = Color.White, surfaceContainerHighest = Color.White)

fun sectionStyle(title: String): Pair<ImageVector, Color> = when {
    title.startsWith("المهام") -> Icons.Default.TaskAlt to INDIGO
    title.startsWith("الذنوب") -> Icons.Default.Shield to Color(0xFFDB2777)
    title.startsWith("الأخطاء") -> Icons.Default.Warning to Color(0xFFD97706)
    title.startsWith("الوقت") -> Icons.Default.Schedule to Color(0xFF0891B2)
    title.startsWith("النوم") -> Icons.Default.Bedtime to Color(0xFF7C3AED)
    title.startsWith("الإنجازات") -> Icons.Default.EmojiEvents to Color(0xFF059669)
    else -> Icons.Default.Star to Color(0xFFE11D48)
}

@Composable fun Panel(content: @Composable ColumnScope.() -> Unit) {
    ElevatedCard(Modifier.fillMaxWidth().animateContentSize(), shape = RoundedCornerShape(22.dp)) {
        Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp), content = content)
    }
}

@Composable fun Tiles(values: List<Pair<String, Int>>) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        values.chunked(3).forEach { row ->
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                row.forEach { pair ->
                    Column(Modifier.weight(1f).clip(RoundedCornerShape(18.dp)).background(PALETTE[values.indexOf(pair) % PALETTE.size]).padding(12.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                        Text("${pair.second}", color = Color.White, fontSize = 26.sp, fontWeight = FontWeight.Bold)
                        Text(pair.first, color = Color.White, fontSize = 13.sp)
                    }
                }
            }
        }
    }
}

@Composable fun DaysGrid(s: UiState, today: Long, grid: LazyGridState, open: (Int) -> Unit) {
    val months = remember(s.days) { s.days.groupBy { it.monthId }.values.toList() }
    val now = s.days.find { it.epochDay == today }
    val done = s.days.count { it.status(today) == Status.DONE }
    val partial = s.days.count { it.status(today) == Status.PARTIAL }
    val missed = s.days.count { it.status(today) == Status.MISSED }
    Column {
        Column(Modifier.padding(12.dp).fillMaxWidth().clip(RoundedCornerShape(26.dp)).background(HERO).padding(18.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text("متتبعي اليومي", color = Color.White, fontSize = 22.sp, fontWeight = FontWeight.Bold)
            val wait = s.start!!.toEpochDay() - today
            Text(if (now != null) "يومك ${now.number} من ${s.days.size}" else if (wait > 0) "يبدأ برنامجك بعد $wait يوم (${fmt(s.start)})" else "انتهت الأيام المتاحة", color = Color.White)
            LinearProgressIndicator({ done / s.days.size.coerceAtLeast(1).toFloat() }, Modifier.fillMaxWidth().height(8.dp), color = Color.White, trackColor = Color.White.copy(alpha = .3f))
            Text("مكتمل $done  •  ناقص $partial  •  فائت $missed", color = Color.White, fontSize = 13.sp)
            if (now != null) Button({ open(now.number) }, Modifier.fillMaxWidth().height(52.dp), colors = ButtonDefaults.buttonColors(containerColor = Color.White, contentColor = INDIGO)) {
                Text("اليوم ${now.number}", fontSize = 20.sp, fontWeight = FontWeight.Bold)
                Spacer(Modifier.width(10.dp))
                Icon(Icons.AutoMirrored.Filled.ArrowForward, null)
            }
        }
        LazyVerticalGrid(GridCells.Adaptive(58.dp), state = grid, contentPadding = PaddingValues(start = 12.dp, end = 12.dp, bottom = 12.dp),
            horizontalArrangement = Arrangement.spacedBy(7.dp), verticalArrangement = Arrangement.spacedBy(7.dp)) {
            months.forEachIndexed { i, days ->
                val accent = PALETTE[i % PALETTE.size]
                item(key = "m${days[0].monthId}", span = { GridItemSpan(maxLineSpan) }) {
                    Row(Modifier.padding(top = 10.dp).clip(RoundedCornerShape(16.dp)).background(accent).padding(horizontal = 14.dp, vertical = 8.dp).fillMaxWidth(), Arrangement.SpaceBetween) {
                        Text(label(days[0].epochDay), color = Color.White, fontSize = 17.sp, fontWeight = FontWeight.Bold)
                        Text("${days.count { it.status(today) == Status.DONE }} / ${days.size}", color = Color.White)
                    }
                }
                items(days, key = { it.id }) { DayCard(it, today, accent) { open(it.number) } }
            }
        }
    }
}

@Composable private fun DayCard(day: Day, today: Long, accent: Color, onClick: () -> Unit) {
    val status = day.status(today)
    val target = when (status) {
        Status.DONE -> Color(0xFF10B981); Status.PARTIAL -> Color(0xFFFBBF24); Status.MISSED -> Color(0xFFF87171)
        Status.TODAY -> accent; Status.FUTURE -> accent.copy(alpha = .14f)
    }
    val color by animateColorAsState(target, label = "day")
    val content = when (status) { Status.FUTURE -> MaterialTheme.colorScheme.onSurface; Status.PARTIAL -> Color.Black; else -> Color.White }
    val isToday = day.epochDay == today
    Surface(onClick, Modifier.height(62.dp), color = color, contentColor = content, shape = RoundedCornerShape(16.dp),
        shadowElevation = if (isToday) 10.dp else 0.dp, border = if (isToday) BorderStroke(3.dp, INDIGO) else null) {
        Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center) {
            Text("${day.dayInMonth}" + if (status == Status.PARTIAL) " !" else "", fontSize = 19.sp, fontWeight = FontWeight.Bold)
            Text("(${day.number})", fontSize = 12.sp)
        }
    }
}

@Composable fun DayPage(day: Day, s: UiState, vm: TrackerViewModel, go: (Int) -> Unit) {
    val prev = neighbor(s.days, day, false)
    val next = neighbor(s.days, day, true)
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(12.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(26.dp)).background(HERO).padding(16.dp), horizontalAlignment = Alignment.CenterHorizontally) {
            Row(Modifier.fillMaxWidth(), Arrangement.SpaceBetween, Alignment.CenterVertically) {
                val colors = ButtonDefaults.textButtonColors(contentColor = Color.White, disabledContentColor = Color.White.copy(alpha = .4f))
                TextButton({ if (prev != null) go(prev.number) }, enabled = prev != null, colors = colors) { Text("السابق") }
                IconButton({ go(0) }) { Icon(Icons.AutoMirrored.Filled.ArrowBack, "الرجوع", tint = Color.White) }
                TextButton({ if (next != null) go(next.number) }, enabled = next != null, colors = colors) { Text("التالي") }
            }
            Text(WEEK[day.weekday - 1], color = Color.White, fontSize = 18.sp)
            Text("${day.dayInMonth} ${label(day.epochDay)}", color = Color.White, fontSize = 28.sp, fontWeight = FontWeight.Bold)
            Text("اليوم ${day.number} من البرنامج  •  ${fmt(LocalDate.ofEpochDay(day.epochDay))}", color = Color.White)
        }
        DaySections(day, s, vm)
    }
}
