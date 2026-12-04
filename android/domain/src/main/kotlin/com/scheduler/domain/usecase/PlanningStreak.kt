package com.scheduler.domain.usecase

import java.time.LocalDate
import java.time.LocalDateTime

object PlanningStreak {

    /**
     * Consecutive planned nights ending today. If tonight is not planned yet, the streak
     * is still alive and counts back from yesterday, so it only resets after a missed night.
     */
    fun current(plannedNights: Set<LocalDate>, today: LocalDate): Int {
        var day = if (today in plannedNights) today else today.minusDays(1)
        var streak = 0
        while (day in plannedNights) {
            streak++
            day = day.minusDays(1)
        }
        return streak
    }

    /** Planning at 1 AM still belongs to the evening before. The "night" rolls over at 5 AM. */
    fun nightOf(now: LocalDateTime): LocalDate =
        if (now.hour < NIGHT_ENDS_HOUR) now.toLocalDate().minusDays(1) else now.toLocalDate()

    private const val NIGHT_ENDS_HOUR = 5
}
