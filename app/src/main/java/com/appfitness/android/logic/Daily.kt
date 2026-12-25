package com.appfitness.android.logic

import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime
import java.time.temporal.ChronoUnit
import kotlin.math.max
import kotlin.math.roundToInt

data class Macros(val proteinG: Int, val fatG: Int, val carbsG: Int)

object Daily {
    const val SUGAR_DEFAULT_G = 90

    /** kg per week to reach goalKg on goalDate; null - the date is today or past, ask again. */
    fun rateFor(weightKg: Double, goalKg: Double, today: LocalDate, goalDate: LocalDate): Double? {
        val weeks = ChronoUnit.DAYS.between(today, goalDate) / 7.0
        if (weeks <= 0) return null
        return ((weightKg - goalKg) / weeks).coerceAtLeast(0.0)
    }

    /** Fat 30% of kcal, lowered to 20% when protein leaves no room. Carbs get the rest. */
    fun macros(kcal: Int, proteinG: Int): Macros {
        var fat = (kcal * 0.30 / 9).roundToInt()
        if (4 * proteinG + 9 * fat > kcal) fat = (kcal * 0.20 / 9).roundToInt()
        val carbs = max(0, ((kcal - 4 * proteinG - 9 * fat) / 4.0).roundToInt())
        return Macros(proteinG, fat, carbs)
    }

    /** 33 ml per kg, rounded to 250, within 1500..3500. */
    fun waterGoalMl(weightKg: Double): Int = ((weightKg * 33 / 250).roundToInt() * 250).coerceIn(1500, 3500)

    /** Next reminder after now inside start..end. end before start - the window crosses midnight. */
    fun nextReminder(now: LocalDateTime, start: LocalTime, end: LocalTime, everyMin: Long): LocalDateTime {
        fun inside(t: LocalTime) = if (start <= end) t >= start && t <= end else t >= start || t <= end
        val next = now.plusMinutes(everyMin)
        if (inside(next.toLocalTime())) return next
        val today = next.toLocalDate().atTime(start)
        return if (today.isAfter(next)) today else today.plusDays(1)
    }
}
