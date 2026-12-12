package org.agh.falsefriendapp.ui.state

import org.agh.falsefriendapp.data.model.DailyAccuracy
import org.agh.falsefriendapp.data.model.Friend
import org.agh.falsefriendapp.data.model.TypeAccuracy
import java.time.LocalDate
import kotlin.math.roundToInt

const val STATS_DAYS = 14

data class StatsUiState(
    val isLoading: Boolean = false,
    val loadFailed: Boolean = false,
    val notFriends: Boolean = false,
    val today: LocalDate = LocalDate.now(),
    val days: List<DailyAccuracy> = emptyList(),
    val friend: Friend? = null,
    val typeAccuracy: List<TypeAccuracy> = emptyList(),
    val typeAccuracyFailed: Boolean = false
) {
    fun firstDay(): LocalDate {
        return today.minusDays(STATS_DAYS - 1L)
    }

    fun totalSessions(): Int {
        return days.sumOf { it.sessions }
    }

    fun totalAnswers(): Int {
        return days.sumOf { it.answers }
    }

    fun accuracyPercent(): Int? {
        val answers = totalAnswers()
        return if (answers > 0) {
            (days.sumOf { it.correct } * 100f / answers).roundToInt()
        } else {
            null
        }
    }

    fun hasTypeAnswers(): Boolean {
        return typeAccuracy.any { it.answers > 0 }
    }
}
