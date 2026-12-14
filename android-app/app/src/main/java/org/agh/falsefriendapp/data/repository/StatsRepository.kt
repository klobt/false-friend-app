package org.agh.falsefriendapp.data.repository

import android.util.Log
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import org.agh.falsefriendapp.data.api.ExerciseApi
import org.agh.falsefriendapp.data.api.UserApi
import org.agh.falsefriendapp.data.model.DailyAccuracy
import org.agh.falsefriendapp.data.model.SessionSummary
import org.agh.falsefriendapp.data.model.TypeAccuracy
import org.agh.falsefriendapp.data.model.UserStats
import org.agh.falsefriendapp.data.model.Word
import org.agh.falsefriendapp.data.model.network.SessionsResponse
import org.agh.falsefriendapp.data.model.network.toSessionSummary
import org.agh.falsefriendapp.data.model.network.toTypeAccuracy
import org.agh.falsefriendapp.data.model.network.toUserStats
import org.agh.falsefriendapp.data.model.network.toWord
import java.time.LocalDate
import java.time.ZoneId
import javax.inject.Inject
import javax.inject.Singleton

private const val TAG = "StatsRepository"
private const val SESSIONS_PAGE_SIZE = 100

@Singleton
class StatsRepository @Inject constructor(
    private val userApi: UserApi,
    private val exerciseApi: ExerciseApi
) {
    private val _stats = MutableStateFlow<UserStats?>(null)
    val stats = _stats.asStateFlow()

    suspend fun refreshStats() {
        _stats.value = try {
            userApi.getStats().toUserStats()
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
            null
        }
    }

    suspend fun getDailyAccuracy(
        from: LocalDate,
        to: LocalDate,
        userId: Int? = null,
        zone: ZoneId = ZoneId.systemDefault()
    ): List<DailyAccuracy> {
        return fetchSessionsSince(from, userId, zone)
            .filter { it.answers > 0 && it.date in from..to }
            .groupBy { it.date }
            .map { (date, sessions) ->
                DailyAccuracy(
                    date = date,
                    sessions = sessions.size,
                    correct = sessions.sumOf { it.correct },
                    answers = sessions.sumOf { it.answers }
                )
            }
            .sortedBy { it.date }
    }

    suspend fun getTypeAccuracy(userId: Int? = null): List<TypeAccuracy>? {
        return try {
            val stats = if (userId == null) {
                userApi.getStatsByType()
            } else {
                userApi.getUserStatsByType(userId)
            }
            stats.toTypeAccuracy()
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.w(TAG, "Failed to load stats by exercise type", e)
            null
        }
    }

    suspend fun getWords(): List<Word> {
        return userApi.getWords().data.map { it.toWord() }
    }

    private suspend fun fetchSessionsSince(
        from: LocalDate,
        userId: Int?,
        zone: ZoneId
    ): Collection<SessionSummary> {
        val sessions = mutableMapOf<Int, SessionSummary>()
        var end = fetchSessions(userId, limit = 0, offset = 0).total

        while (end > 0) {
            val offset = maxOf(0, end - SESSIONS_PAGE_SIZE)
            val page = fetchSessions(userId, limit = end - offset, offset = offset).data
                .map { it.toSessionSummary(zone) }
            page.forEach { sessions[it.id] = it }

            if (page.isEmpty() || page.first().date.isBefore(from)) {
                break
            }
            end = offset
        }

        return sessions.values
    }

    private suspend fun fetchSessions(userId: Int?, limit: Int, offset: Int): SessionsResponse {
        return if (userId == null) {
            exerciseApi.getSessions(limit, offset)
        } else {
            exerciseApi.getUserSessions(userId, limit, offset)
        }
    }
}
