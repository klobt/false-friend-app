package org.agh.falsefriendapp.viewmodel

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.setMain
import org.agh.falsefriendapp.data.api.ExerciseApi
import org.agh.falsefriendapp.data.api.UserApi
import org.agh.falsefriendapp.data.model.network.BaseExerciseDto
import org.agh.falsefriendapp.data.model.network.BaseExerciseResponse
import org.agh.falsefriendapp.data.model.network.CreateExerciseRequest
import org.agh.falsefriendapp.data.model.network.ExerciseTypeStatsDto
import org.agh.falsefriendapp.data.model.network.ExercisesIds
import org.agh.falsefriendapp.data.model.network.MatchExerciseDto
import org.agh.falsefriendapp.data.model.network.MatchExerciseResponse
import org.agh.falsefriendapp.data.model.network.NicknameRequest
import org.agh.falsefriendapp.data.model.network.PublicDataRequest
import org.agh.falsefriendapp.data.model.network.SessionRequest
import org.agh.falsefriendapp.data.model.network.SessionsResponse
import org.agh.falsefriendapp.data.model.network.UserDto
import org.agh.falsefriendapp.data.model.network.UserStatsDto
import org.agh.falsefriendapp.data.model.network.WordsResponse
import org.agh.falsefriendapp.data.repository.ExerciseRepository
import org.agh.falsefriendapp.data.repository.StatsRepository
import org.junit.rules.TestWatcher
import org.junit.runner.Description
import java.io.IOException
import java.util.concurrent.CopyOnWriteArrayList
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit

private const val SESSION_TIMEOUT_SECONDS = 5L

@OptIn(ExperimentalCoroutinesApi::class)
class MainDispatcherRule(
    val dispatcher: TestDispatcher = StandardTestDispatcher()
) : TestWatcher() {
    override fun starting(description: Description) {
        Dispatchers.setMain(dispatcher)
    }

    override fun finished(description: Description) {
        Dispatchers.resetMain()
    }
}

data class ReviewRequest(val type: String, val limit: Int, val offset: Int)

class FakeExerciseApi(
    private val reviewIds: Map<String, List<Int>> = emptyMap(),
    private val baseExercises: List<BaseExerciseDto> = emptyList(),
    private val matchExercises: List<MatchExerciseDto> = emptyList(),
    private val failure: Exception? = null
) : ExerciseApi {
    val reviewRequests = CopyOnWriteArrayList<ReviewRequest>()
    val exerciseRequests = CopyOnWriteArrayList<List<Int>>()
    private val postedSessions = CopyOnWriteArrayList<SessionRequest>()
    private val sessionPosted = CountDownLatch(1)

    override suspend fun getReviews(type: String, limit: Int, offset: Int): ExercisesIds {
        failure?.let { throw it }
        reviewRequests += ReviewRequest(type, limit, offset)
        return ExercisesIds(reviewIds[type].orEmpty().take(limit))
    }

    override suspend fun getBaseExercises(ids: List<Int>): BaseExerciseResponse {
        exerciseRequests += ids
        return BaseExerciseResponse(baseExercises.filter { it.id in ids })
    }

    override suspend fun getMatchExercises(ids: List<Int>): MatchExerciseResponse {
        exerciseRequests += ids
        return MatchExerciseResponse(matchExercises.filter { it.id in ids })
    }

    override suspend fun postSession(session: SessionRequest) {
        postedSessions += session
        sessionPosted.countDown()
    }

    fun awaitPostedSession(): SessionRequest {
        check(sessionPosted.await(SESSION_TIMEOUT_SECONDS, TimeUnit.SECONDS)) {
            "Session was not sent"
        }
        return postedSessions.single()
    }

    override suspend fun createExercise(body: CreateExerciseRequest) = notUsed()
    override suspend fun getSessions(limit: Int, offset: Int): SessionsResponse = notUsed()
    override suspend fun getUserSessions(userId: Int, limit: Int, offset: Int): SessionsResponse = notUsed()
}

private class OfflineUserApi : UserApi {
    override suspend fun getMe(): UserDto = offline()
    override suspend fun getUser(userId: Int): UserDto = offline()
    override suspend fun setNickname(body: NicknameRequest) = offline()
    override suspend fun setPublicData(body: PublicDataRequest) = offline()
    override suspend fun getStats(): UserStatsDto = offline()
    override suspend fun getUserStats(userId: Int): UserStatsDto = offline()
    override suspend fun getWords(): WordsResponse = offline()
    override suspend fun getStatsByType(): List<ExerciseTypeStatsDto> = offline()
    override suspend fun getUserStatsByType(userId: Int): List<ExerciseTypeStatsDto> = offline()

    private fun offline(): Nothing {
        throw IOException("offline")
    }
}

fun exerciseRepository(api: FakeExerciseApi): ExerciseRepository {
    return ExerciseRepository(api, StatsRepository(OfflineUserApi(), api))
}

private fun notUsed(): Nothing {
    throw UnsupportedOperationException("Not used in exercise tests")
}
