package com.nagi.dosecircle.viewmodel

import com.nagi.dosecircle.data.repository.DoseEventRepository
import com.nagi.dosecircle.util.DailyAdherence
import com.nagi.dosecircle.util.dailyBreakdown
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import java.time.Duration
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneId
import java.time.ZonedDateTime

/**
 * Emits the current local date and delays until next local midnight before emitting again.
 *
 * Distinct emissions only occur when the date actually advances, preventing unnecessary
 * polling and queries.
 */
fun localDateFlow(
    zoneId: ZoneId = ZoneId.systemDefault(),
    timeSource: () -> ZonedDateTime = { ZonedDateTime.now(zoneId) },
    delayProvider: suspend (Long) -> Unit = { delay(it) }
): Flow<LocalDate> = flow {
    while (true) {
        val now = timeSource()
        val today = now.toLocalDate()
        emit(today)
        val nextMidnight = today.plusDays(1).atStartOfDay(zoneId)
        val delayMillis = Duration.between(now, nextMidnight).toMillis() + 50L
        delayProvider(if (delayMillis > 0) delayMillis else 1000L)
    }
}.distinctUntilChanged()

/**
 * Creates an independent StateFlow for the last seven days of adherence ending on today.
 *
 * Automatically recalculates query bounds and updates when the local date rolls over at midnight.
 * Scoped to [scope] with [SharingStarted.WhileSubscribed(5000)].
 * Operates independently of HistoryViewModel's rangeType / selectedDate logic
 * and safely handles empty data, account switching, and logged-out users.
 */
@OptIn(ExperimentalCoroutinesApi::class)
fun createWeeklyAdherenceFlow(
    currentPersonIdFlow: StateFlow<Long?>,
    doseEventRepository: DoseEventRepository,
    scope: CoroutineScope,
    zoneId: ZoneId = ZoneId.systemDefault(),
    dateFlow: Flow<LocalDate> = localDateFlow(zoneId)
): StateFlow<List<DailyAdherence>> {
    return combine(currentPersonIdFlow, dateFlow) { personId, today ->
        personId to today
    }.flatMapLatest { (personId, today) ->
        if (personId == null) {
            flowOf(dailyBreakdown(emptyList(), today, 7, zoneId))
        } else {
            val start = today.minusDays(6).atStartOfDay(zoneId).toInstant().toEpochMilli()
            val end = today.atTime(LocalTime.MAX).atZone(zoneId).toInstant().toEpochMilli()

            doseEventRepository.getDoseEventsForPersonBetween(personId, start, end).map { events ->
                dailyBreakdown(events, today, days = 7, zoneId = zoneId)
            }
        }
    }.stateIn(
        scope = scope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = dailyBreakdown(emptyList(), LocalDate.now(zoneId), 7, zoneId)
    )
}
