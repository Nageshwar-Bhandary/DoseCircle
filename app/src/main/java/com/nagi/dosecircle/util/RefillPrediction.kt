package com.nagi.dosecircle.util

import java.time.LocalDate
import kotlin.math.floor

sealed class RefillPrediction {
    object OutOfStock : RefillPrediction()
    object NoSchedule : RefillPrediction()
    object CourseEndsFirst : RefillPrediction()
    data class RunsOut(val date: LocalDate, val daysLeft: Long) : RefillPrediction()
}

/**
 * Pure Kotlin function to predict when a medication will run out based on its stock count,
 * daily schedule frequency, and optional schedule end date.
 *
 * @param stockCount Current quantity of medication in stock.
 * @param timesPerDay Number of scheduled dose times per day.
 * @param daysOfWeekCount Number of days per week the medication is scheduled (e.g. 1 to 7).
 * @param today Reference current date (LocalDate).
 * @param endDate Optional end date of the schedule (LocalDate). If the schedule course ends
 *                before or on the same day the stock runs out, returns CourseEndsFirst.
 */
fun predictRunOut(
    stockCount: Int,
    timesPerDay: Int,
    daysOfWeekCount: Int,
    today: LocalDate,
    endDate: LocalDate? = null
): RefillPrediction {
    if (stockCount <= 0) {
        return RefillPrediction.OutOfStock
    }

    if (timesPerDay <= 0 || daysOfWeekCount <= 0) {
        return RefillPrediction.NoSchedule
    }

    // Doses per day = timesPerDay x daysOfWeekCount / 7.0
    val dosesPerDay = (timesPerDay.toDouble() * daysOfWeekCount.toDouble()) / 7.0
    if (dosesPerDay <= 0.0) {
        return RefillPrediction.NoSchedule
    }

    // daysLeft = floor(stockCount / dosesPerDay)
    val daysLeft = floor(stockCount.toDouble() / dosesPerDay).toLong()
    val runOutDate = today.plusDays(daysLeft)

    if (endDate != null && endDate.isBefore(runOutDate)) {
        return RefillPrediction.CourseEndsFirst
    }

    return RefillPrediction.RunsOut(
        date = runOutDate,
        daysLeft = daysLeft
    )
}
