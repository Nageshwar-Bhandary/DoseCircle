package com.nagi.dosecircle.util

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate

class RefillPredictionTest {

    private val today = LocalDate.of(2026, 11, 29)

    @Test
    fun testNormalCase() {
        // Stock: 24, timesPerDay: 2, daysOfWeek: 7 (every day)
        // Doses per day = 2 * 7 / 7 = 2
        // daysLeft = floor(24 / 2) = 12
        val result = predictRunOut(
            stockCount = 24,
            timesPerDay = 2,
            daysOfWeekCount = 7,
            today = today
        )
        assertTrue(result is RefillPrediction.RunsOut)
        val runsOut = result as RefillPrediction.RunsOut
        assertEquals(12L, runsOut.daysLeft)
        assertEquals(LocalDate.of(2026, 12, 11), runsOut.date)
    }

    @Test
    fun testOutOfStock() {
        val result = predictRunOut(
            stockCount = 0,
            timesPerDay = 2,
            daysOfWeekCount = 7,
            today = today
        )
        assertEquals(RefillPrediction.OutOfStock, result)
    }

    @Test
    fun testNoSchedule() {
        // Zero times per day
        val resultTimesZero = predictRunOut(
            stockCount = 20,
            timesPerDay = 0,
            daysOfWeekCount = 7,
            today = today
        )
        assertEquals(RefillPrediction.NoSchedule, resultTimesZero)

        // Zero selected days of week
        val resultDaysZero = predictRunOut(
            stockCount = 20,
            timesPerDay = 2,
            daysOfWeekCount = 0,
            today = today
        )
        assertEquals(RefillPrediction.NoSchedule, resultDaysZero)
    }

    @Test
    fun testOneDayPerWeek() {
        // Stock: 12, timesPerDay: 1, daysOfWeek: 1 (e.g., only Sunday)
        // Doses per day = 1 * 1 / 7 = 0.142857...
        // daysLeft = floor(12 / (1/7)) = floor(84) = 84
        val result = predictRunOut(
            stockCount = 12,
            timesPerDay = 1,
            daysOfWeekCount = 1,
            today = today
        )
        assertTrue(result is RefillPrediction.RunsOut)
        val runsOut = result as RefillPrediction.RunsOut
        assertEquals(84L, runsOut.daysLeft)
        assertEquals(today.plusDays(84L), runsOut.date)
    }

    @Test
    fun testCourseEndsFirst() {
        // Stock: 30, timesPerDay: 2, daysOfWeek: 7, endDate = today + 5 days
        // Doses per day = 2
        // daysLeft = floor(30 / 2) = 15
        // Run-out date would be today + 15, which is after the end date
        val courseEndDate = today.plusDays(5)
        val result = predictRunOut(
            stockCount = 30,
            timesPerDay = 2,
            daysOfWeekCount = 7,
            today = today,
            endDate = courseEndDate
        )
        assertEquals(RefillPrediction.CourseEndsFirst, result)
    }

    @Test
    fun testLargeStock() {
        // Stock: 10000, timesPerDay: 4, daysOfWeek: 7
        // Doses per day = 4
        // daysLeft = floor(10000 / 4) = 2500
        val result = predictRunOut(
            stockCount = 10000,
            timesPerDay = 4,
            daysOfWeekCount = 7,
            today = today
        )
        assertTrue(result is RefillPrediction.RunsOut)
        val runsOut = result as RefillPrediction.RunsOut
        assertEquals(2500L, runsOut.daysLeft)
        assertEquals(today.plusDays(2500L), runsOut.date)
    }
}
