package org.agh.falsefriendapp.data.repository

import kotlinx.coroutines.runBlocking
import org.agh.falsefriendapp.data.api.ExerciseApi
import org.agh.falsefriendapp.data.api.UserApi
import org.agh.falsefriendapp.data.model.DailyAccuracy
import org.agh.falsefriendapp.data.model.ExerciseType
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
import org.agh.falsefriendapp.ui.state.StatsUiState
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate
import java.time.ZoneId

private val TODAY = LocalDate.of(2026, 12, 3)
private val FROM = TODAY.minusDays(13)
private val WARSAW = ZoneId.of("Europe/Warsaw")

class StatsRepositoryTest {
    @Test
    fun `sessions from the same day are summed into one point`() = runBlocking {
        val day1 = TODAY.minusDays(2)
        val day2 = TODAY.minusDays(1)
        val repository = repository(
            session(1, noonUtc(day1), correct = 3, answers = 4),
            session(2, noonUtc(day1), correct = 1, answers = 2),
            session(3, noonUtc(day2), correct = 5, answers = 5)
        )

        val days = repository.getDailyAccuracy(FROM, TODAY, zone = WARSAW)

        assertEquals(
            listOf(
                DailyAccuracy(day1, sessions = 2, correct = 4, answers = 6),
                DailyAccuracy(day2, sessions = 1, correct = 5, answers = 5)
            ),
            days
        )
    }

    @Test
    fun `sessions without answers are skipped`() = runBlocking {
        val repository = repository(
            session(1, noonUtc(TODAY.minusDays(1)), correct = 0, answers = 0),
            session(2, noonUtc(TODAY), correct = 2, answers = 3)
        )

        val days = repository.getDailyAccuracy(FROM, TODAY, zone = WARSAW)

        assertEquals(listOf(TODAY), days.map { it.date })
    }

    @Test
    fun `sessions outside the date range are skipped`() = runBlocking {
        val repository = repository(
            session(1, noonUtc(FROM.minusDays(1)), correct = 1, answers = 1),
            session(2, noonUtc(FROM), correct = 1, answers = 1),
            session(3, noonUtc(TODAY), correct = 1, answers = 1),
            session(4, noonUtc(TODAY.plusDays(1)), correct = 1, answers = 1)
        )

        val days = repository.getDailyAccuracy(FROM, TODAY, zone = WARSAW)

        assertEquals(listOf(FROM, TODAY), days.map { it.date })
    }

    @Test
    fun `session is assigned to the day in the local time zone`() = runBlocking {
        val repository = repository(
            session(1, "2026-11-20T23:30:00", correct = 1, answers = 1)
        )

        val days = repository.getDailyAccuracy(FROM, TODAY, zone = WARSAW)

        assertEquals(listOf(LocalDate.of(2026, 11, 21)), days.map { it.date })
    }

    @Test
    fun `period average is weighted by the number of answers`() = runBlocking {
        val repository = repository(
            session(1, noonUtc(TODAY.minusDays(1)), correct = 10, answers = 10),
            session(2, noonUtc(TODAY), correct = 5, answers = 20)
        )

        val days = repository.getDailyAccuracy(FROM, TODAY, zone = WARSAW)
        val state = StatsUiState(today = TODAY, days = days)

        assertEquals(listOf(100f, 25f), days.map { it.percent() })
        assertEquals(50, state.accuracyPercent())
    }

    @Test
    fun `fetches all pages when the whole history is in range`() = runBlocking {
        val sessions = (1..250).map { id ->
            session(id, noonUtc(FROM.plusDays(id % 14L)), correct = 1, answers = 1)
        }
        val api = FakeExerciseApi(sessions)

        val days = StatsRepository(FakeUserApi(), api)
            .getDailyAccuracy(FROM, TODAY, zone = WARSAW)

        assertEquals(250, days.sumOf { it.answers })
        assertEquals(
            listOf(
                Request(userId = null, limit = 0, offset = 0),
                Request(userId = null, limit = 100, offset = 150),
                Request(userId = null, limit = 100, offset = 50),
                Request(userId = null, limit = 50, offset = 0)
            ),
            api.requests
        )
    }

    @Test
    fun `stops fetching after reaching sessions older than the range`() = runBlocking {
        val old = FROM.minusDays(10)
        val sessions = (1..150).map { id ->
            val date = if (id <= 100) old else TODAY
            session(id, noonUtc(date), correct = 1, answers = 1)
        }
        val api = FakeExerciseApi(sessions)

        val days = StatsRepository(FakeUserApi(), api)
            .getDailyAccuracy(FROM, TODAY, zone = WARSAW)

        assertEquals(listOf(DailyAccuracy(TODAY, sessions = 50, correct = 50, answers = 50)), days)
        assertEquals(
            listOf(
                Request(userId = null, limit = 0, offset = 0),
                Request(userId = null, limit = 100, offset = 50)
            ),
            api.requests
        )
    }

    @Test
    fun `no sessions give an empty list`() = runBlocking {
        val api = FakeExerciseApi(emptyList())

        val days = StatsRepository(FakeUserApi(), api)
            .getDailyAccuracy(FROM, TODAY, zone = WARSAW)

        assertTrue(days.isEmpty())
        assertEquals(listOf(Request(userId = null, limit = 0, offset = 0)), api.requests)
    }

    @Test
    fun `fetches the friend's sessions for a friend`() = runBlocking {
        val api = FakeExerciseApi(listOf(session(1, noonUtc(TODAY), correct = 1, answers = 2)))

        val days = StatsRepository(FakeUserApi(), api)
            .getDailyAccuracy(FROM, TODAY, userId = 7, zone = WARSAW)

        assertEquals(listOf(DailyAccuracy(TODAY, sessions = 1, correct = 1, answers = 2)), days)
        assertTrue(api.requests.isNotEmpty())
        assertTrue(api.requests.all { it.userId == 7 })
    }

    @Test
    fun `type accuracy fills missing exercise types with zeros`() = runBlocking {
        val userApi = FakeUserApi(
            statsByType = listOf(
                ExerciseTypeStatsDto(exerciseType = 101, totalCorrect = 8, totalAnswers = 10),
                ExerciseTypeStatsDto(exerciseType = 999, totalCorrect = 1, totalAnswers = 1)
            )
        )

        val result = StatsRepository(userApi, FakeExerciseApi(emptyList())).getTypeAccuracy()

        assertEquals(
            listOf(
                TypeAccuracy(ExerciseType.TRANSLATION, correct = 8, answers = 10),
                TypeAccuracy(ExerciseType.DEFINITION, correct = 0, answers = 0),
                TypeAccuracy(ExerciseType.MATCH, correct = 0, answers = 0)
            ),
            result
        )
    }

    @Test
    fun `type accuracy for a friend requests their id`() = runBlocking {
        val userApi = FakeUserApi()

        StatsRepository(userApi, FakeExerciseApi(emptyList())).getTypeAccuracy(userId = 7)

        assertEquals(listOf(7), userApi.statsByTypeUserIds)
    }
}

private fun repository(vararg sessions: SessionDto): StatsRepository {
    return StatsRepository(FakeUserApi(), FakeExerciseApi(sessions.toList()))
}

private fun session(id: Int, createdAt: String, correct: Int, answers: Int): SessionDto {
    return SessionDto(
        id = id,
        createdAt = createdAt,
        results = List(answers) { index -> SessionResultDto(correct = index < correct) }
    )
}

private fun noonUtc(date: LocalDate): String {
    return "${date}T12:00:00"
}

private data class Request(val userId: Int?, val limit: Int, val offset: Int)

private class FakeExerciseApi(private val sessions: List<SessionDto>) : ExerciseApi {
    val requests = mutableListOf<Request>()

    override suspend fun getSessions(limit: Int, offset: Int): SessionsResponse {
        requests += Request(userId = null, limit = limit, offset = offset)
        return page(limit, offset)
    }

    override suspend fun getUserSessions(userId: Int, limit: Int, offset: Int): SessionsResponse {
        requests += Request(userId = userId, limit = limit, offset = offset)
        return page(limit, offset)
    }

    private fun page(limit: Int, offset: Int): SessionsResponse {
        return SessionsResponse(data = sessions.drop(offset).take(limit), total = sessions.size)
    }

    override suspend fun getBaseExercises(ids: List<Int>): BaseExerciseResponse = unused()
    override suspend fun getMatchExercises(ids: List<Int>): MatchExerciseResponse = unused()
    override suspend fun createExercise(body: CreateExerciseRequest) {
        unused()
    }
    override suspend fun getReviews(type: String, limit: Int, offset: Int): ExercisesIds = unused()
    override suspend fun postSession(session: SessionRequest) {
        unused()
    }
}

private class FakeUserApi(
    private val statsByType: List<ExerciseTypeStatsDto> = emptyList()
) : UserApi {
    val statsByTypeUserIds = mutableListOf<Int>()

    override suspend fun getStatsByType(): List<ExerciseTypeStatsDto> = statsByType

    override suspend fun getUserStatsByType(userId: Int): List<ExerciseTypeStatsDto> {
        statsByTypeUserIds += userId
        return statsByType
    }

    override suspend fun getMe(): UserDto = unused()
    override suspend fun getUser(userId: Int): UserDto = unused()
    override suspend fun setNickname(body: NicknameRequest) {
        unused()
    }
    override suspend fun setPublicData(body: PublicDataRequest) {
        unused()
    }
    override suspend fun getStats(): UserStatsDto = unused()
    override suspend fun getUserStats(userId: Int): UserStatsDto = unused()
    override suspend fun getWords(): WordsResponse = unused()
}

private fun unused(): Nothing {
    throw UnsupportedOperationException("Not used in stats tests")
}
