package com.appfitness.android.data

import com.appfitness.android.logic.ActiveMinute
import com.appfitness.android.logic.ActivitySource

/**
 * Walks and workouts as the screens see them: the chosen source, the state of both sources
 * and the minutes picked from them (ActivityMerge).
 */
data class ActivityData(
    val source: ActivitySource,
    val hc: HcData,
    val minutes: List<ActiveMinute>,
) {
    /** Health Connect can give data; it may still have no walks. */
    val usable: Boolean get() = hc.status == HcStatus.OK

    /** Product name, not translated. */
    val name: String get() = HC_NAME

    companion object {
        const val HC_NAME = "Health Connect"
        val NONE = ActivityData(ActivitySource.HEALTH_CONNECT, HcData(HcStatus.UNAVAILABLE), emptyList())
    }
}
