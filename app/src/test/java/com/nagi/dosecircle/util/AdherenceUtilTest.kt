package com.nagi.dosecircle.util

import com.nagi.dosecircle.data.dao.DoseEventDao
import com.nagi.dosecircle.data.entity.DoseEvent
import com.nagi.dosecircle.data.entity.DoseStatus
import com.nagi.dosecircle.data.repository.DoseEventRepository
import com.nagi.dosecircle.viewmodel.createWeeklyAdherenceFlow
import com.nagi.dosecircle.viewmodel.localDateFlow
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.collect
import kotlinx.coroutines.flow.filter
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.take
import kotlinx.coroutines.flow.toList
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneId
import java.time.ZonedDateTime

class AdherenceUtilTest {

    private val zoneId = ZoneId.of("UTC")
    private val today = LocalDate.of(2026, 11, 29) // Sunday

    private fun createEvent(
        date: LocalDate,
        time: LocalTime = LocalTime.of(9, 0),
        status: DoseStatus = DoseStatus.TAKEN,
        medicationId: Long = 1L
    ): DoseEvent {
        val millis = date.atTime(time).atZone(zoneId).toInstant().toEpochMilli()
        return DoseEvent(
            id = 0,
            personId = 1L,
            medicationId = medicationId,
            scheduledTime = millis,
            status = status
        )
    }

    @Test
    fun `normal week returns 7 days oldest first with correct adherence and counts`() {
        // Days:
        // Day 0: 2026-11-23 (Mon) -> 2 Taken, 0 Skipped, 0 Missed => 100%
        // Day 1: 2026-11-24 (Tue) -> 1 Taken, 1 Skipped, 0 Missed => 50%
        // Day 2: 2026-11-25 (Wed) -> 0 Taken, 1 Skipped, 1 Missed => 0%
        // Day 3: 2026-11-26 (Thu) -> 2 Taken, 1 Missed => 2/3 = 67%
        // Day 4: 2026-11-27 (Fri) -> no events => 0%, hasData = false
        // Day 5: 2026-11-28 (Sat) -> 1 Taken, 0 Skipped, 0 Missed => 100%
        // Day 6: 2026-11-29 (Sun, today) -> 1 Missed => 0%
        val events = listOf(
            createEvent(today.minusDays(6), LocalTime.of(8, 0), DoseStatus.TAKEN),
            createEvent(today.minusDays(6), LocalTime.of(20, 0), DoseStatus.TAKEN),
            createEvent(today.minusDays(5), LocalTime.of(8, 0), DoseStatus.TAKEN),
            createEvent(today.minusDays(5), LocalTime.of(20, 0), DoseStatus.SKIPPED),
            createEvent(today.minusDays(4), LocalTime.of(8, 0), DoseStatus.SKIPPED),
            createEvent(today.minusDays(4), LocalTime.of(20, 0), DoseStatus.MISSED),
            createEvent(today.minusDays(3), LocalTime.of(8, 0), DoseStatus.TAKEN),
            createEvent(today.minusDays(3), LocalTime.of(12, 0), DoseStatus.TAKEN),
            createEvent(today.minusDays(3), LocalTime.of(20, 0), DoseStatus.MISSED),
            createEvent(today.minusDays(1), LocalTime.of(10, 0), DoseStatus.TAKEN),
            createEvent(today, LocalTime.of(9, 0), DoseStatus.MISSED)
        )

        val result = dailyBreakdown(events, today, days = 7, zoneId = zoneId)

        assertEquals(7, result.size)
        // Verify oldest first ordering
        assertEquals(today.minusDays(6), result[0].date)
        assertEquals(today.minusDays(5), result[1].date)
        assertEquals(today.minusDays(4), result[2].date)
        assertEquals(today.minusDays(3), result[3].date)
        assertEquals(today.minusDays(2), result[4].date)
        assertEquals(today.minusDays(1), result[5].date)
        assertEquals(today, result[6].date)

        // Day 0 (Mon)
        assertEquals(2, result[0].takenCount)
        assertEquals(0, result[0].skippedCount)
        assertEquals(0, result[0].missedCount)
        assertEquals(100, result[0].adherencePercentage)
        assertTrue(result[0].hasData)

        // Day 1 (Tue)
        assertEquals(1, result[1].takenCount)
        assertEquals(1, result[1].skippedCount)
        assertEquals(0, result[1].missedCount)
        assertEquals(50, result[1].adherencePercentage)
        assertTrue(result[1].hasData)

        // Day 2 (Wed)
        assertEquals(0, result[2].takenCount)
        assertEquals(1, result[2].skippedCount)
        assertEquals(1, result[2].missedCount)
        assertEquals(0, result[2].adherencePercentage)
        assertTrue(result[2].hasData)

        // Day 3 (Thu)
        assertEquals(2, result[3].takenCount)
        assertEquals(0, result[3].skippedCount)
        assertEquals(1, result[3].missedCount)
        assertEquals(66, result[3].adherencePercentage)
        assertTrue(result[3].hasData)

        // Day 4 (Fri) - empty
        assertEquals(0, result[4].takenCount)
        assertEquals(0, result[4].skippedCount)
        assertEquals(0, result[4].missedCount)
        assertEquals(0, result[4].adherencePercentage)
        assertFalse(result[4].hasData)

        // Day 5 (Sat)
        assertEquals(1, result[5].takenCount)
        assertEquals(100, result[5].adherencePercentage)
        assertTrue(result[5].hasData)

        // Day 6 (Sun - today)
        assertEquals(1, result[6].missedCount)
        assertEquals(0, result[6].adherencePercentage)
        assertTrue(result[6].hasData)
    }

    @Test
    fun `day with no events returns 0 adherence and hasData false`() {
        val events = emptyList<DoseEvent>()
        val result = dailyBreakdown(events, today, days = 7, zoneId = zoneId)

        assertEquals(7, result.size)
        for (day in result) {
            assertEquals(0, day.takenCount)
            assertEquals(0, day.skippedCount)
            assertEquals(0, day.missedCount)
            assertEquals(0, day.adherencePercentage)
            assertFalse(day.hasData)
        }
    }

    @Test
    fun `day with only pending events excludes pending and returns hasData false`() {
        val events = listOf(
            createEvent(today.minusDays(2), LocalTime.of(8, 0), DoseStatus.PENDING),
            createEvent(today.minusDays(2), LocalTime.of(14, 0), DoseStatus.PENDING),
            createEvent(today, LocalTime.of(21, 0), DoseStatus.PENDING)
        )

        val result = dailyBreakdown(events, today, days = 7, zoneId = zoneId)

        assertEquals(7, result.size)
        // Day -2 should have hasData = false because pending events are excluded
        val dayMinus2 = result.first { it.date == today.minusDays(2) }
        assertEquals(0, dayMinus2.takenCount)
        assertEquals(0, dayMinus2.skippedCount)
        assertEquals(0, dayMinus2.missedCount)
        assertEquals(0, dayMinus2.adherencePercentage)
        assertFalse(dayMinus2.hasData)

        // Today should also have hasData = false
        val todayEntry = result.first { it.date == today }
        assertEquals(0, todayEntry.adherencePercentage)
        assertFalse(todayEntry.hasData)
    }

    @Test
    fun `events at midnight boundaries are assigned to the correct day`() {
        val yesterday = today.minusDays(1)

        // Boundary 1: Exactly at 23:59:59.999 on yesterday
        val yesterdayEndMillis = yesterday.atTime(LocalTime.MAX).atZone(zoneId).toInstant().toEpochMilli()
        val eventYesterdayEnd = DoseEvent(
            id = 1,
            personId = 1L,
            medicationId = 1L,
            scheduledTime = yesterdayEndMillis,
            status = DoseStatus.TAKEN
        )

        // Boundary 2: Exactly at 00:00:00.000 on today
        val todayStartMillis = today.atStartOfDay(zoneId).toInstant().toEpochMilli()
        val eventTodayStart = DoseEvent(
            id = 2,
            personId = 1L,
            medicationId = 1L,
            scheduledTime = todayStartMillis,
            status = DoseStatus.MISSED
        )

        val result = dailyBreakdown(listOf(eventYesterdayEnd, eventTodayStart), today, days = 7, zoneId = zoneId)

        val yesterdayResult = result.first { it.date == yesterday }
        assertEquals(1, yesterdayResult.takenCount)
        assertEquals(0, yesterdayResult.missedCount)
        assertEquals(100, yesterdayResult.adherencePercentage)
        assertTrue(yesterdayResult.hasData)

        val todayResult = result.first { it.date == today }
        assertEquals(0, todayResult.takenCount)
        assertEquals(1, todayResult.missedCount)
        assertEquals(0, todayResult.adherencePercentage)
        assertTrue(todayResult.hasData)
    }

    @Test
    fun `events outside the requested 7-day period are excluded`() {
        val event8DaysAgo = createEvent(today.minusDays(7), LocalTime.of(12, 0), DoseStatus.TAKEN)
        val event30DaysAgo = createEvent(today.minusDays(30), LocalTime.of(12, 0), DoseStatus.TAKEN)
        val eventTomorrow = createEvent(today.plusDays(1), LocalTime.of(12, 0), DoseStatus.TAKEN)
        val eventToday = createEvent(today, LocalTime.of(12, 0), DoseStatus.TAKEN)

        val result = dailyBreakdown(
            listOf(event8DaysAgo, event30DaysAgo, eventTomorrow, eventToday),
            today,
            days = 7,
            zoneId = zoneId
        )

        assertEquals(7, result.size)
        assertEquals(today.minusDays(6), result.first().date)
        assertEquals(today, result.last().date)

        // Only eventToday should be in the breakdown
        val totalTakenAcrossWeek = result.sumOf { it.takenCount }
        assertEquals(1, totalTakenAcrossWeek)
        assertTrue(result.last().hasData)
        assertEquals(100, result.last().adherencePercentage)

        // Days 0 through 5 should have no data
        for (i in 0..5) {
            assertFalse("Day $i should not have data", result[i].hasData)
            assertEquals(0, result[i].takenCount)
        }
    }

    @Test
    fun `fractional percentage matches History integer truncation for 2 taken out of 3 logged events`() {
        val events = listOf(
            createEvent(today, LocalTime.of(8, 0), DoseStatus.TAKEN),
            createEvent(today, LocalTime.of(12, 0), DoseStatus.TAKEN),
            createEvent(today, LocalTime.of(20, 0), DoseStatus.MISSED)
        )

        val result = dailyBreakdown(events, today, days = 7, zoneId = zoneId)
        val todayEntry = result.first { it.date == today }

        assertEquals(2, todayEntry.takenCount)
        assertEquals(0, todayEntry.skippedCount)
        assertEquals(1, todayEntry.missedCount)
        // Parity with HistoryViewModel integer division: (2 * 100) / 3 = 66%
        assertEquals(66, todayEntry.adherencePercentage)
        assertTrue(todayEntry.hasData)
    }

    @Test
    fun `localDateFlow emits initial date and advances on next midnight`() = runBlocking {
        var currentZoned = ZonedDateTime.of(2026, 11, 29, 23, 59, 58, 0, zoneId)
        var delayCallCount = 0
        var recordedDelayMillis = 0L

        val flow = localDateFlow(
            zoneId = zoneId,
            timeSource = { currentZoned },
            delayProvider = { delayMillis ->
                delayCallCount++
                recordedDelayMillis = delayMillis
                // Advance time past midnight
                currentZoned = currentZoned.plusSeconds(3)
            }
        )

        val emittedDates = flow.take(2).toList()
        assertEquals(listOf(LocalDate.of(2026, 11, 29), LocalDate.of(2026, 11, 30)), emittedDates)
        assertEquals(1, delayCallCount)
        // 2026-11-29 23:59:58 to 2026-11-30 00:00:00 is 2 seconds (2000ms) + 50ms = 2050ms
        assertEquals(2050L, recordedDelayMillis)
    }

    @Test
    fun `createWeeklyAdherenceFlow recalculates 7-day query bounds when date rolls over`() = runBlocking {
        data class QueryCall(val personId: Long, val start: Long, val end: Long)
        val query1Deferred = CompletableDeferred<QueryCall>()
        val query2Deferred = CompletableDeferred<QueryCall>()
        var queryCount = 0

        val fakeDao = FakeDoseEventDao { personId, start, end ->
            val call = QueryCall(personId, start, end)
            queryCount++
            if (queryCount == 1) query1Deferred.complete(call)
            if (queryCount == 2) query2Deferred.complete(call)
            flowOf(emptyList())
        }
        val repository = DoseEventRepository(fakeDao)
        val personIdFlow = MutableStateFlow<Long?>(1L)
        val dateFlow = MutableSharedFlow<LocalDate>(replay = 1)

        val day1 = LocalDate.of(2026, 11, 29)
        val day2 = LocalDate.of(2026, 11, 30)
        dateFlow.emit(day1)

        val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
        val adherenceFlow = createWeeklyAdherenceFlow(
            currentPersonIdFlow = personIdFlow,
            doseEventRepository = repository,
            scope = scope,
            zoneId = zoneId,
            dateFlow = dateFlow
        )

        val collectJob = scope.launch {
            adherenceFlow.collect()
        }

        // Wait for initial query for day1
        val q1 = query1Deferred.await()
        val expectedStartDay1 = day1.minusDays(6).atStartOfDay(zoneId).toInstant().toEpochMilli()
        val expectedEndDay1 = day1.atTime(LocalTime.MAX).atZone(zoneId).toInstant().toEpochMilli()
        assertEquals(1L, q1.personId)
        assertEquals(expectedStartDay1, q1.start)
        assertEquals(expectedEndDay1, q1.end)

        // Date rolls over across midnight to day2
        dateFlow.emit(day2)

        // Wait for recalculated query for day2
        val q2 = query2Deferred.await()
        val expectedStartDay2 = day2.minusDays(6).atStartOfDay(zoneId).toInstant().toEpochMilli()
        val expectedEndDay2 = day2.atTime(LocalTime.MAX).atZone(zoneId).toInstant().toEpochMilli()
        assertEquals(1L, q2.personId)
        assertEquals(expectedStartDay2, q2.start)
        assertEquals(expectedEndDay2, q2.end)

        collectJob.cancel()
        scope.cancel()
    }

    private class FakeDoseEventDao(
        private val queryHandler: (personId: Long, start: Long, end: Long) -> Flow<List<DoseEvent>> = { _, _, _ -> flowOf(emptyList()) }
    ) : DoseEventDao {
        override suspend fun insertDoseEvent(doseEvent: DoseEvent): Long = 1L
        override suspend fun updateDoseStatus(id: Long, status: DoseStatus, actionTime: Long?): Int = 1
        override suspend fun updateCloudId(id: Long, cloudId: String) {}
        override fun getDoseEventsForPersonBetween(personId: Long, startTime: Long, endTime: Long): Flow<List<DoseEvent>> =
            queryHandler(personId, startTime, endTime)
        override suspend fun getPendingDosesBefore(timestamp: Long): List<DoseEvent> = emptyList()
        override suspend fun getDoseEventById(id: Long): DoseEvent? = null
        override suspend fun getDoseEventByCloudId(personId: Long, cloudId: String): DoseEvent? = null
    }
}

