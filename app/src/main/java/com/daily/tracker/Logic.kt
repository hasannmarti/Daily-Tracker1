package com.daily.tracker

import kotlin.math.roundToInt

// Index 0 = Monday (java.time.DayOfWeek value - 1)
val TASKS = listOf(
    "التسويق،تمارين الظهر،المشروع الإعلامي،جم،القدرات الذهنية،التجويد،حفظ القرآن",
    "التسويق،المشروع،تمارين الظهر،المشروع الإعلامي،القضاء،التجويد،حفظ القرآن",
    "التسويق،المشروع،القضاء،القدرات الذهنية،جم،حفظ القرآن",
    "المشروع،المشروع الإعلامي،تمارين الظهر،القدرات الذهنية،القضاء،جم،حفظ القرآن،التجويد",
    "التسويق،المشروع،تمارين الظهر،المشروع الإعلامي،القدرات الذهنية،القضاء،التجويد،حفظ القرآن",
    "التسويق،المشروع،تمارين الظهر،القدرات الذهنية،القضاء،التجويد،حفظ القرآن",
    "التسويق،المشروع،تمارين الظهر،المشروع الإعلامي،جم،القدرات الذهنية،القضاء،مراجعة الحفظ"
).map { it.split("،") }

data class Score(val tasks: Int, val sins: Int, val errors: Int, val late: Int, val wins: Int, val percent: Int) {
    val total get() = (tasks - sins - errors - late + wins).coerceIn(0, 100)
}
fun score(done: Int, all: Int, sins: Int, errors: Int, late: Boolean, wins: Int) =
    Score((done * 60.0 / all).roundToInt(), sins * 10, errors * 5, if (late) 10 else 0, wins * 10, (done * 100.0 / all).roundToInt())

fun minutes(amount: String, hours: Boolean) = (amount.toIntOrNull() ?: 0) * if (hours) 60 else 1
fun duration(total: Int): String {
    val h = total / 60; val m = total % 60
    val hs = when (h) { 0 -> null; 1 -> "ساعة"; 2 -> "ساعتان"; in 3..10 -> "$h ساعات"; else -> "$h ساعة" }
    return listOfNotNull(hs, if (m > 0 || h == 0) "$m دقيقة" else null).joinToString(" و")
}

fun scoreOf(day: Day, log: DayLog?, items: List<Item>, tasks: List<Task>): Score {
    val names = TASKS[day.weekday - 1]
    fun count(k: Int) = items.count { it.kind == k && it.text.isNotBlank() }
    return score(tasks.count { it.state == 1 && it.name in names }, names.size, count(SIN), count(ERR), log?.late == true, count(WIN))
}
private val MONTH_NAMES = "يناير،فبراير،مارس،أبريل،مايو،يونيو،يوليو،أغسطس،سبتمبر،أكتوبر،نوفمبر،ديسمبر".split("،")
fun label(epoch: Long) = java.time.LocalDate.ofEpochDay(epoch).let { "${MONTH_NAMES[it.monthValue - 1]} ${it.year}" }

/** Dates from [from] to the end of its calendar month. */
fun monthDates(from: java.time.LocalDate) = List(from.lengthOfMonth() - from.dayOfMonth + 1) { from.plusDays(it.toLong()) }
fun neighbor(days: List<Day>, current: Day, forward: Boolean) =
    if (forward) days.filter { it.epochDay > current.epochDay }.minByOrNull { it.epochDay }
    else days.filter { it.epochDay < current.epochDay }.maxByOrNull { it.epochDay }
