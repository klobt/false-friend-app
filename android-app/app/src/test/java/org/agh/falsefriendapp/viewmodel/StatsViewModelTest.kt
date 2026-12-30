package org.agh.falsefriendapp.viewmodel

import androidx.lifecycle.SavedStateHandle
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.runTest
import org.agh.falsefriendapp.data.api.ExerciseApi
import org.agh.falsefriendapp.data.api.UserApi
import org.agh.falsefriendapp.data.model.ExerciseType
import org.agh.falsefriendapp.data.model.Friend
import org.agh.falsefriendapp.data.model.TypeAccuracy
import org.agh.falsefriendapp.data.model.network.BaseExerciseResponse
import org.agh.falsefriendapp.data.model.network.CreateExerciseRequest
import org.agh.falsefriendapp.data.model.network.ExerciseTypeStatsDto
import org.agh.falsefriendapp.data.model.network.ExercisesIds
import org.agh.falsefriendapp.data.model.network.MatchExerciseResponse
import org.agh.falsefriendapp.data.model.network.NicknameRequest
import org.agh.falsefriendapp.data.model.network.PublicDataRequest
import org.agh.falsefriendapp.data.model.network.SessionDto
import org.agh.falsefriendapp.data.model.network.SessionRequest
import org.agh.falsefriendapp.data.model.network.SessionResultDto
import org.agh.falsefriendapp.data.model.network.SessionsResponse
import org.agh.falsefriendapp.data.model.network.UserDto
import org.agh.falsefriendapp.data.model.network.UserStatsDto
import org.agh.falsefriendapp.data.model.network.WordsResponse
import org.agh.falsefriendapp.data.repository.FriendRepository
import org.agh.falsefriendapp.data.repository.StatsRepository
import org.agh.falsefriendapp.fakes.FakeFriendApi
import org.agh.falsefriendapp.fakes.httpError
import org.agh.falsefriendapp.navigation.Routes
import org.agh.falsefriendapp.ui.state.STATS_DAYS
import org.agh.falsefriendapp.ui.state.StatsUiState
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import java.io.IOException
import java.time.LocalDate

private const val FRIEND_ID = 7
private val FRIEND = UserDto(id = FRIEND_ID, nickname = "Ewa")

class StatsViewModelTest {
    @get:Rule
    val mainDispatcherRule = MainDispatcherRule()

    private val today = LocalDate.now()

    @Test
    fun `starts in the loading state`() = runTest(mainDispatcherRule.dispatcher) {
        val viewModel = statsViewModel(StatsUserApi(), StatsExerciseApi(), userId = null)

        assertTrue(viewModel.state.value.isLoading)
    }

    @Test
    fun `days cover the last STATS_DAYS days up to today`() = runTest(mainDispatcherRule.dispatcher) {
        val firstDay = today.minusDays(STATS_DAYS - 1L)
        val exerciseApi = StatsExerciseApi(
            listOf(
                session(1, firstDay.minusDays(1)),
                session(2, firstDay),
                session(3, today)
            )
        )

        val state = load(exerciseApi = exerciseApi)

        assertEquals(today, state.today)
        assertEquals(listOf(firstDay, today), state.days.map { it.date })
    }

    @Test
    fun `own stats use the current user's endpoints`() = runTest(mainDispatcherRule.dispatcher) {
        val userApi = StatsUserApi(
            typeStats = listOf(ExerciseTypeStatsDto(exerciseType = 101, totalCorrect = 8, totalAnswers = 10))
        )
        val exerciseApi = StatsExerciseApi(listOf(session(1, today)))

        val state = load(userApi, exerciseApi)

        assertFalse(state.isLoading)
        assertFalse(state.loadFailed)
        assertNull(state.friend)
        assertEquals(1, state.totalSessions())
        assertEquals(TypeAccuracy(ExerciseType.TRANSLATION, correct = 8, answers = 10), state.typeAccuracy.first())
        assertFalse(state.typeAccuracyFailed)
        assertEquals(setOf<Int?>(null), exerciseApi.userIds.toSet())
        assertEquals(listOf<Int?>(null), userApi.typeRequests)
    }

    @Test
    fun `friend stats use the id from the route`() = runTest(mainDispatcherRule.dispatcher) {
        val userApi = StatsUserApi(users = listOf(FRIEND))
        val exerciseApi = StatsExerciseApi(listOf(session(1, today)))

        val state = load(userApi, exerciseApi, userId = FRIEND_ID.toString())

        assertFalse(state.loadFailed)
        assertEquals(Friend(FRIEND_ID, "Ewa"), state.friend)
        assertEquals(1, state.totalSessions())
        assertEquals(setOf<Int?>(FRIEND_ID), exerciseApi.userIds.toSet())
        assertEquals(listOf<Int?>(FRIEND_ID), userApi.typeRequests)
    }

    @Test
    fun `forbidden friend stats mean the user is not a friend`() = runTest(mainDispatcherRule.dispatcher) {
        val forbidden = httpError(403)

        val state = load(
            StatsUserApi(failure = forbidden),
            StatsExerciseApi(failure = forbidden),
            userId = FRIEND_ID.toString()
        )

        assertFalse(state.isLoading)
        assertTrue(state.loadFailed)
        assertTrue(state.notFriends)
    }

    @Test
    fun `server error for a friend is not treated as not friends`() = runTest(mainDispatcherRule.dispatcher) {
        val state = load(
            StatsUserApi(users = listOf(FRIEND)),
            StatsExerciseApi(failure = httpError(500)),
            userId = FRIEND_ID.toString()
        )

        assertTrue(state.loadFailed)
        assertFalse(state.notFriends)
    }

    @Test
    fun `connection error shows the error state`() = runTest(mainDispatcherRule.dispatcher) {
        val state = load(exerciseApi = StatsExerciseApi(failure = IOException("offline")))

        assertFalse(state.isLoading)
        assertTrue(state.loadFailed)
        assertFalse(state.notFriends)
    }

    @Test
    fun `failed type accuracy keeps the rest of the stats`() = runTest(mainDispatcherRule.dispatcher) {
        val state = load(
            StatsUserApi(typeFailure = IOException("offline")),
            StatsExerciseApi(listOf(session(1, today)))
        )

        assertFalse(state.loadFailed)
        assertEquals(1, state.totalSessions())
        assertTrue(state.typeAccuracyFailed)
        assertTrue(state.typeAccuracy.isEmpty())
    }
}

private fun statsViewModel(
    userApi: StatsUserApi,
    exerciseApi: StatsExerciseApi,
    userId: String?
): StatsViewModel {
    val args: Map<String, Any?> = if (userId == null) emptyMap() else mapOf(Routes.USER_ID_ARG to userId)
    return StatsViewModel(
        SavedStateHandle(args),
        StatsRepository(userApi, exerciseApi),
        FriendRepository(FakeFriendApi(), userApi)
    )
}

@OptIn(ExperimentalCoroutinesApi::class)
private fun TestScope.load(
    userApi: StatsUserApi = StatsUserApi(),
    exerciseApi: StatsExerciseApi = StatsExerciseApi(),
    userId: String? = null
): StatsUiState {
    val viewModel = statsViewModel(userApi, exerciseApi, userId)
    advanceUntilIdle()
    return viewModel.state.value
}

private fun session(id: Int, date: LocalDate): SessionDto {
    return SessionDto(
        id = id,
        createdAt = "${date}T12:00:00",
        results = listOf(SessionResultDto(correct = true))
    )
}

private class StatsExerciseApi(
    private val sessions: List<SessionDto> = emptyList(),
    private val failure: Exception? = null
) : ExerciseApi {
    val userIds = mutableListOf<Int?>()

    override suspend fun getSessions(limit: Int, offset: Int): SessionsResponse {
        return page(userId = null, limit, offset)
    }

    override suspend fun getUserSessions(userId: Int, limit: Int, offset: Int): SessionsResponse {
        return page(userId, limit, offset)
    }

    private fun page(userId: Int?, limit: Int, offset: Int): SessionsResponse {
        userIds += userId
        failure?.let { throw it }
        return SessionsResponse(data = sessions.drop(offset).take(limit), total = sessions.size)
    }

    override suspend fun getBaseExercises(ids: List<Int>): BaseExerciseResponse = notUsedInStatsTests()
    override suspend fun getMatchExercises(ids: List<Int>): MatchExerciseResponse = notUsedInStatsTests()
    override suspend fun createExercise(body: CreateExerciseRequest) = notUsedInStatsTests()
    override suspend fun getReviews(type: String, limit: Int, offset: Int): ExercisesIds = notUsedInStatsTests()
    override suspend fun postSession(session: SessionRequest) = notUsedInStatsTests()
}

private class StatsUserApi(
    private val users: List<UserDto> = emptyList(),
    private val typeStats: List<ExerciseTypeStatsDto> = emptyList(),
    private val failure: Exception? = null,
    private val typeFailure: Exception? = failure
) : UserApi {
    val typeRequests = mutableListOf<Int?>()

    override suspend fun getUser(userId: Int): UserDto {
        failure?.let { throw it }
        return users.firstOrNull { it.id == userId } ?: throw httpError(404)
    }

    override suspend fun getStatsByType(): List<ExerciseTypeStatsDto> = typeStatsFor(userId = null)

    override suspend fun getUserStatsByType(userId: Int): List<ExerciseTypeStatsDto> = typeStatsFor(userId)

    private fun typeStatsFor(userId: Int?): List<ExerciseTypeStatsDto> {
        typeRequests += userId
        typeFailure?.let { throw it }
        return typeStats
    }

    override suspend fun getMe(): UserDto = notUsedInStatsTests()
    override suspend fun setNickname(body: NicknameRequest) = notUsedInStatsTests()
    override suspend fun setPublicData(body: PublicDataRequest) = notUsedInStatsTests()
    override suspend fun getStats(): UserStatsDto = notUsedInStatsTests()
    override suspend fun getUserStats(userId: Int): UserStatsDto = notUsedInStatsTests()
    override suspend fun getWords(): WordsResponse = notUsedInStatsTests()
}

private fun notUsedInStatsTests(): Nothing {
    throw UnsupportedOperationException("Not used in stats view model tests")
}
