package com.appfitness.android.logic

import kotlin.math.roundToInt

enum class Intensity(val factor: Double) { LOW(0.85), MODERATE(1.0), HIGH(1.2) }

enum class Gait { WALK, RUN }

/** Net kcal (rest energy excluded). Shown as information, never added to the food budget. */
object Workout {
    const val KMH_PER_MPH = 1.609344
    const val KG_PER_LB = 0.45359237
    const val WALK_MET = 3.5
    const val RUN_MET = 8.0

    fun mphToKmh(mph: Double) = mph * KMH_PER_MPH
    fun lbToKg(lb: Double) = lb * KG_PER_LB

    fun machineKcal(met: Double, intensity: Intensity, bodyKg: Double, minutes: Int): Int =
        ((met * intensity.factor - 1).coerceAtLeast(0.0) * bodyKg * minutes / 60).roundToInt()

    /** speedKmh null - fixed MET for the gait. Speed is clamped to 1..25, incline to 0..30. */
    fun treadmillKcal(gait: Gait, speedKmh: Double?, inclinePct: Double?, bodyKg: Double, minutes: Int): Int {
        if (speedKmh == null) {
            val met = if (gait == Gait.WALK) WALK_MET else RUN_MET
            return machineKcal(met, Intensity.MODERATE, bodyKg, minutes)
        }
        val v = speedKmh.coerceIn(1.0, 25.0) * 1000 / 60
        val g = (inclinePct ?: 0.0).coerceIn(0.0, 30.0) / 100
        val net = if (gait == Gait.WALK) 0.1 * v + 1.8 * v * g else 0.2 * v + 0.9 * v * g
        return (net * bodyKg / 200 * minutes).roundToInt()
    }
}
