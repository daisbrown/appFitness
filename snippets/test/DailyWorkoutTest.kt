package com.appfitness.android.logic

import com.appfitness.android.ai.InFlight
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class DailyWorkoutTest {
    @Test
    fun treadmillVectors() {
        assertEquals(88, Workout.treadmillKcal(Gait.WALK, 5.0, 0.0, 70.0, 30))
        assertEquals(245, Workout.treadmillKcal(Gait.WALK, 5.0, 10.0, 70.0, 30))
        assertEquals(194, Workout.treadmillKcal(Gait.WALK, 3.0, 15.0, 70.0, 30))
        assertEquals(350, Workout.treadmillKcal(Gait.RUN, 10.0, 0.0, 70.0, 30))
        assertEquals(84, Workout.treadmillKcal(Gait.WALK, Workout.mphToKmh(3.0), null, 70.0, 30))
        assertEquals(88, Workout.treadmillKcal(Gait.WALK, null, null, 70.0, 30))
    }

    @Test
    fun machine() = assertEquals(175, Workout.machineKcal(6.0, Intensity.MODERATE, 70.0, 30))

    @Test
    fun goalRate() {
        val today = LocalDate.of(2027, 1, 1)
        assertEquals(0.5, Daily.rateFor(75.0, 70.0, today, today.plusWeeks(10))!!, 1e-9)
        assertNull(Daily.rateFor(75.0, 70.0, today, today))
    }

    @Test
    fun macrosAndWater() {
        assertEquals(Macros(100, 50, 163), Daily.macros(1500, 100))
        assertEquals(0, Daily.macros(800, 200).carbsG)
        assertEquals(2250, Daily.waterGoalMl(70.0))
        assertEquals(1500, Daily.waterGoalMl(30.0))
        assertEquals(3500, Daily.waterGoalMl(150.0))
    }

    @Test
    fun reminders() {
        val s = LocalTime.of(8, 0)
        val e = LocalTime.of(22, 0)
        fun at(d: Int, h: Int, m: Int = 0) = LocalDateTime.of(2027, 1, d, h, m)
        assertEquals(at(1, 12), Daily.nextReminder(at(1, 10), s, e, 120))
        assertEquals(at(2, 8), Daily.nextReminder(at(1, 21), s, e, 120))
        assertEquals(at(1, 8), Daily.nextReminder(at(1, 3), s, e, 120))
        // Window over midnight: 20:00..02:00
        assertEquals(at(2, 1), Daily.nextReminder(at(1, 23), LocalTime.of(20, 0), LocalTime.of(2, 0), 120))
        assertEquals(at(2, 20), Daily.nextReminder(at(2, 1), LocalTime.of(20, 0), LocalTime.of(2, 0), 120))
    }

    @Test
    fun cancelledCallerDoesNotStartASecondRequest() = runBlocking {
        val inFlight = InFlight<Int>(CoroutineScope(SupervisorJob() + Dispatchers.IO))
        val gate = CompletableDeferred<Unit>()
        var calls = 0
        val block: suspend () -> Int = { calls++; gate.await(); 7 }
        val first = launch { inFlight.run("k", block).await() }
        delay(100)
        first.cancelAndJoin()
        val second = inFlight.run("k", block)
        gate.complete(Unit)
        assertEquals(7, second.await())
        assertEquals(1, calls)
    }
}
