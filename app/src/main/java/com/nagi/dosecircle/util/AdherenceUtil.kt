package com.nagi.dosecircle.util

import com.nagi.dosecircle.data.entity.DoseEvent
import com.nagi.dosecircle.data.entity.DoseStatus
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId

data class DailyAdherence(
    val date: LocalDate,
    val takenCount: Int = 0,
    val skippedCount: Int = 0,
    val missedCount: Int = 0,
    val adherencePercentage: Int = 0,
    val hasData: Boolean = false
)

/**
 * Computes a daily adherence breakdown for the specified period ending on [today], oldest first.
 *
 * Adherence percentage is calculated as taken / (taken + skipped + missed).
 * PENDING events are excluded. Days with no counted events return adherence 0% and hasData = false.
 */
fun dailyBreakdown(
    events: List<DoseEvent>,
    today: LocalDate,
    days: Int = 7,
    zoneId: ZoneId = ZoneId.systemDefault()
): List<DailyAdherence> {
    if (days <= 0) return emptyList()

    val startDate = today.minusDays((days - 1).toLong())

    val eventsByDate = events.groupBy { event ->
        Instant.ofEpochMilli(event.scheduledTime).atZone(zoneId).toLocalDate()
    }

    return (0 until days).map { offset ->
        val date = startDate.plusDays(offset.toLong())
        val dayEvents = eventsByDate[date].orEmpty()

        var taken = 0
        var skipped = 0
        var missed = 0

        for (event in dayEvents) {
            when (event.status) {
                DoseStatus.TAKEN -> taken++
                DoseStatus.SKIPPED -> skipped++
                DoseStatus.MISSED -> missed++
                DoseStatus.PENDING -> { /* Excluded from adherence counts */ }
            }
        }

        val totalCounted = taken + skipped + missed
        if (totalCounted > 0) {
            val adherence = (taken * 100) / totalCounted
            DailyAdherence(
                date = date,
                takenCount = taken,
                skippedCount = skipped,
                missedCount = missed,
                adherencePercentage = adherence,
                hasData = true
            )
        } else {
            DailyAdherence(
                date = date,
                takenCount = 0,
                skippedCount = 0,
                missedCount = 0,
                adherencePercentage = 0,
                hasData = false
            )
        }
    }
}

