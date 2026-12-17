package org.agh.falsefriendapp.data.repository

import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.agh.falsefriendapp.data.api.ExerciseApi
import org.agh.falsefriendapp.data.model.ExerciseType
import org.agh.falsefriendapp.data.model.Session
import org.agh.falsefriendapp.data.model.SessionResult
import org.agh.falsefriendapp.data.model.UserStats
import org.agh.falsefriendapp.data.model.network.ExercisesIds
import org.agh.falsefriendapp.data.model.network.SessionRequest
import org.agh.falsefriendapp.data.model.network.SessionResultRequest
import org.agh.falsefriendapp.fakes.FakeUserApi
import org.agh.falsefriendapp.fakes.httpError
import org.agh.falsefriendapp.viewmodel.FakeExerciseApi
import org.agh.falsefriendapp.viewmodel.ReviewRequest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.IOException

private const val REJECTED_EXERCISE_ID = 99

private val REVIEW_IDS = mapOf(
    "translation" to (1..12).toList(),
    "definition" to listOf(21, 22)
)
private val DUE_COUNTS = mapOf(
    ExerciseType.TRANSLATION to 12,
    ExerciseType.DEFINITION to 2,
    ExerciseType.MATCH to 0
)

class ExerciseRepositoryTest {
    private val userApi = FakeUserApi()
    private val exerciseApi = FakeExerciseApi(reviewIds = REVIEW_IDS)
    private val faultyApi = FaultyExerciseApi(exerciseApi)
    private val statsRepository = StatsRepository(userApi, faultyApi)
    private val repository = ExerciseRepository(faultyApi, statsRepository)

    @Test
    fun `due exercises are counted separately for each type`() = runTest {
        repository.refreshDueCounts()

        assertEquals(DUE_COUNTS, repository.dueCounts.value)
        assertEquals(
            listOf(
                ReviewRequest("translation", limit = 1000, offset = 0),
                ReviewRequest("definition", limit = 1000, offset = 0),
                ReviewRequest("connect", limit = 1000, offset = 0)
            ),
            exerciseApi.reviewRequests
        )
    }

    @Test
    fun `error for one type clears all due counts`() = runTest {
        repository.refreshDueCounts()
        faultyApi.failingType = "definition"

        repository.refreshDueCounts()

        assertEquals(emptyMap<ExerciseType, Int>(), repository.dueCounts.value)
    }

    @Test
    fun `exercises are not requested when there is nothing to review`() = runTest {
        val api = FakeExerciseApi()
        val repository = ExerciseRepository(api, statsRepository)

        assertTrue(repository.getExercises(ExerciseType.TRANSLATION).isEmpty())
        assertTrue(repository.getMatchExercises().isEmpty())

        assertTrue(api.exerciseRequests.isEmpty())
    }

    @Test
    fun `sent session refreshes the stats and due counts`() = runTest {
        repository.submitSession(session(exerciseId = 1))
        repository.dueCounts.first { it.isNotEmpty() }

        assertEquals(
            SessionRequest(listOf(SessionResultRequest(exerciseId = 1, correct = true, timeMs = 0))),
            exerciseApi.awaitPostedSession()
        )
        assertEquals(UserStats(currentStreak = 3, totalCorrect = 8, totalAnswers = 10), statsRepository.stats.value)
        assertEquals(DUE_COUNTS, repository.dueCounts.value)
    }

    @Test
    fun `failed session refreshes nothing and does not block the next one`() = runTest {
        repository.submitSession(session(REJECTED_EXERCISE_ID))
        repository.submitSession(session(exerciseId = 1))
        repository.dueCounts.first { it.isNotEmpty() }

        assertEquals(listOf(1), exerciseApi.awaitPostedSession().results.map { it.exerciseId })
        assertEquals(1, userApi.statsRequests.get())
        assertEquals(ExerciseType.entries.size, exerciseApi.reviewRequests.size)
    }
}

private fun session(exerciseId: Int): Session {
    return Session(results = listOf(SessionResult(exerciseId = exerciseId, correct = true, timeMs = 0)))
}

private class FaultyExerciseApi(private val api: FakeExerciseApi) : ExerciseApi by api {
    var failingType: String? = null

    override suspend fun getReviews(type: String, limit: Int, offset: Int): ExercisesIds {
        if (type == failingType) {
            throw httpError(500)
        }
        return api.getReviews(type, limit, offset)
    }

    override suspend fun postSession(session: SessionRequest) {
        if (session.results.any { it.exerciseId == REJECTED_EXERCISE_ID }) {
            throw IOException("offline")
        }
        api.postSession(session)
    }
}
