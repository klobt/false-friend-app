package org.agh.falsefriendapp.viewmodel

import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.currentTime
import kotlinx.coroutines.test.runTest
import org.agh.falsefriendapp.data.model.network.MatchExerciseContentDto
import org.agh.falsefriendapp.data.model.network.MatchExerciseDto
import org.agh.falsefriendapp.data.model.network.SessionRequest
import org.agh.falsefriendapp.data.model.network.SessionResultRequest
import org.agh.falsefriendapp.ui.state.MatchConnection
import org.agh.falsefriendapp.ui.state.MatchExerciseUiState
import org.agh.falsefriendapp.ui.state.MatchOption
import org.agh.falsefriendapp.ui.state.MatchPairResult
import org.agh.falsefriendapp.ui.state.ReviewItem
import org.agh.falsefriendapp.ui.theme.ANSWER_FEEDBACK_DELAY
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import java.io.IOException

private const val MATCH_TYPE = 103

private val FIRST = match(1, "gift" to "prezent", "actual" to "rzeczywisty", "fabric" to "tkanina")
private val SECOND = match(2, "lunatic" to "szaleniec", "eventually" to "w końcu", "sympathy" to "współczucie")

@OptIn(ExperimentalCoroutinesApi::class)
class MatchExerciseViewModelTest {
    @get:Rule
    val mainDispatcherRule = MainDispatcherRule()

    @Test
    fun `loads today's match exercises`() = runTest(mainDispatcherRule.dispatcher) {
        val (viewModel, api) = start(FIRST, SECOND)

        val state = viewModel.success()
        assertEquals(listOf(1, 2), state.exercises.map { it.id })
        assertEquals(listOf("gift", "actual", "fabric"), state.exercises[0].left)
        assertEquals(
            listOf(MatchOption(0, "prezent"), MatchOption(1, "rzeczywisty"), MatchOption(2, "tkanina")),
            state.exercises[0].right.sortedBy { it.originalIndex }
        )
        assertEquals(listOf(ReviewRequest("connect", limit = 3, offset = 0)), api.reviewRequests)
        assertEquals(listOf(listOf(1, 2)), api.exerciseRequests)
    }

    @Test
    fun `no reviews give the empty state`() = runTest(mainDispatcherRule.dispatcher) {
        val api = FakeExerciseApi(reviewIds = emptyMap())
        val viewModel = MatchExerciseViewModel(exerciseRepository(api))
        advanceUntilIdle()

        assertEquals(MatchExerciseUiState.Empty, viewModel.state.value)
        assertTrue(api.exerciseRequests.isEmpty())
    }

    @Test
    fun `failed fetch gives the error state`() = runTest(mainDispatcherRule.dispatcher) {
        val api = FakeExerciseApi(failure = IOException("offline"))
        val viewModel = MatchExerciseViewModel(exerciseRepository(api))
        advanceUntilIdle()

        assertEquals(MatchExerciseUiState.Error("Nie udało się pobrać ćwiczeń"), viewModel.state.value)
    }

    @Test
    fun `right option without a selected left one is ignored`() = runTest(mainDispatcherRule.dispatcher) {
        val (viewModel, _) = start(FIRST)

        viewModel.selectRight(0)

        assertTrue(viewModel.success().connections.isEmpty())
    }

    @Test
    fun `items that already have a pair cannot be chosen again`() = runTest(mainDispatcherRule.dispatcher) {
        val (viewModel, _) = start(FIRST)
        viewModel.connect(0, 1)

        viewModel.selectLeft(0)
        assertNull(viewModel.success().selectedLeft)

        viewModel.selectLeft(1)
        viewModel.selectRight(1)
        val state = viewModel.success()
        assertEquals(listOf(MatchConnection(0, 1)), state.connections)
        assertEquals(1, state.selectedLeft)
    }

    @Test
    fun `clear removes the selection first and then the last pair`() = runTest(mainDispatcherRule.dispatcher) {
        val (viewModel, _) = start(FIRST)
        viewModel.connect(0, 0)
        viewModel.connect(1, 2)
        viewModel.selectLeft(2)

        viewModel.clearConnections()
        assertNull(viewModel.success().selectedLeft)
        assertEquals(listOf(MatchConnection(0, 0), MatchConnection(1, 2)), viewModel.success().connections)

        viewModel.clearConnections()
        assertEquals(listOf(MatchConnection(0, 0)), viewModel.success().connections)

        viewModel.clearConnections()
        viewModel.clearConnections()
        assertTrue(viewModel.success().connections.isEmpty())
    }

    @Test
    fun `last pair shows feedback and blocks input until the next exercise`() =
        runTest(mainDispatcherRule.dispatcher) {
            val (viewModel, _) = start(FIRST, SECOND)
            viewModel.connect(0, 0)
            viewModel.connect(1, 1)
            viewModel.connect(2, 2)

            assertEquals(true, viewModel.success().feedback)
            viewModel.selectLeft(0)
            viewModel.clearConnections()
            assertNull(viewModel.success().selectedLeft)
            assertEquals(3, viewModel.success().connections.size)

            advanceUntilIdle()

            val state = viewModel.success()
            assertEquals(1, state.currentIndex)
            assertTrue(state.connections.isEmpty())
            assertNull(state.feedback)
            assertEquals(ANSWER_FEEDBACK_DELAY.inWholeMilliseconds, currentTime)
        }

    @Test
    fun `wrong pair gives negative feedback`() = runTest(mainDispatcherRule.dispatcher) {
        val (viewModel, _) = start(FIRST)
        viewModel.connect(0, 0)
        viewModel.connect(1, 2)
        viewModel.connect(2, 1)

        assertEquals(false, viewModel.success().feedback)
    }

    @Test
    fun `finished session counts pairs and sends one result per exercise`() =
        runTest(mainDispatcherRule.dispatcher) {
            val (viewModel, api) = start(FIRST, SECOND)
            viewModel.connect(0, 0)
            viewModel.connect(1, 1)
            viewModel.connect(2, 2)
            advanceUntilIdle()
            viewModel.connect(0, 0)
            viewModel.connect(1, 2)
            viewModel.connect(2, 1)
            advanceUntilIdle()

            val finished = viewModel.state.value as MatchExerciseUiState.Finished
            assertEquals(4, finished.correctAnswers)
            assertEquals(6, finished.totalQuestions)
            assertEquals(
                SessionRequest(
                    listOf(
                        SessionResultRequest(exerciseId = 1, correct = true, timeMs = 0),
                        SessionResultRequest(exerciseId = 2, correct = false, timeMs = 0)
                    )
                ),
                api.awaitPostedSession()
            )
        }

    @Test
    fun `shorter column decides how many pairs are needed`() = runTest(mainDispatcherRule.dispatcher) {
        val uneven = MatchExerciseDto(
            id = 3,
            type = MATCH_TYPE,
            data = MatchExerciseContentDto(
                left = listOf("gift", "actual", "fabric"),
                right = listOf("prezent", "rzeczywisty")
            )
        )
        val (viewModel, api) = start(uneven)
        viewModel.connect(0, 0)
        viewModel.connect(1, 1)
        advanceUntilIdle()

        val finished = viewModel.state.value as MatchExerciseUiState.Finished
        assertEquals(2, finished.correctAnswers)
        assertEquals(2, finished.totalQuestions)
        assertEquals(listOf(true), api.awaitPostedSession().results.map { it.correct })
    }

    @Test
    fun `review shows the chosen and the correct translations`() = runTest(mainDispatcherRule.dispatcher) {
        val (viewModel, _) = start(FIRST)
        viewModel.connect(0, 1)
        viewModel.connect(1, 0)
        viewModel.connect(2, 2)
        advanceUntilIdle()

        val finished = viewModel.state.value as MatchExerciseUiState.Finished
        assertEquals(
            listOf(
                ReviewItem.Match(
                    listOf(
                        MatchPairResult("gift", "rzeczywisty", "prezent", correct = false),
                        MatchPairResult("actual", "prezent", "rzeczywisty", correct = false),
                        MatchPairResult("fabric", "tkanina", "tkanina", correct = true)
                    )
                )
            ),
            finished.reviewItems
        )
    }
}

@OptIn(ExperimentalCoroutinesApi::class)
private fun TestScope.start(vararg exercises: MatchExerciseDto): Pair<MatchExerciseViewModel, FakeExerciseApi> {
    val api = FakeExerciseApi(
        reviewIds = mapOf("connect" to exercises.map { it.id }),
        matchExercises = exercises.toList()
    )
    val viewModel = MatchExerciseViewModel(exerciseRepository(api))
    advanceUntilIdle()
    return viewModel to api
}

private fun MatchExerciseViewModel.success(): MatchExerciseUiState.Success {
    return state.value as MatchExerciseUiState.Success
}

private fun MatchExerciseViewModel.connect(left: Int, right: Int) {
    selectLeft(left)
    selectRight(right)
}

private fun match(id: Int, vararg pairs: Pair<String, String>): MatchExerciseDto {
    return MatchExerciseDto(
        id = id,
        type = MATCH_TYPE,
        data = MatchExerciseContentDto(
            left = pairs.map { it.first },
            right = pairs.map { it.second }
        )
    )
}
