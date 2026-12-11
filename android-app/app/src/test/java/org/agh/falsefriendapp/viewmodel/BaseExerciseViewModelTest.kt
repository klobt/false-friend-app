package org.agh.falsefriendapp.viewmodel

import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.currentTime
import kotlinx.coroutines.test.runTest
import org.agh.falsefriendapp.data.model.BaseExercise
import org.agh.falsefriendapp.data.model.network.BaseExerciseContentDto
import org.agh.falsefriendapp.data.model.network.BaseExerciseDto
import org.agh.falsefriendapp.data.model.network.SessionRequest
import org.agh.falsefriendapp.data.model.network.SessionResultRequest
import org.agh.falsefriendapp.ui.state.BaseExerciseUiState
import org.agh.falsefriendapp.ui.state.ReviewItem
import org.agh.falsefriendapp.ui.theme.ANSWER_FEEDBACK_DELAY
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import java.io.IOException

private const val TRANSLATION_TYPE = 101

private val GIFT = translation(1, "gift", correct = 1, "trucizna", "prezent", "dar losu")
private val ACTUAL = translation(2, "actual", correct = 0, "rzeczywisty", "aktualny", "obecny")
private val FABRIC = translation(3, "fabric", correct = 2, "fabryka", "fabuła", "tkanina")

@OptIn(ExperimentalCoroutinesApi::class)
class BaseExerciseViewModelTest {
    @get:Rule
    val mainDispatcherRule = MainDispatcherRule()

    @Test
    fun `loads today's translation exercises`() = runTest(mainDispatcherRule.dispatcher) {
        val (viewModel, api) = start(GIFT, ACTUAL)

        assertEquals(
            BaseExerciseUiState.Success(
                exercises = listOf(
                    BaseExercise(1, "gift", correctAnswerIndex = 1, listOf("trucizna", "prezent", "dar losu")),
                    BaseExercise(2, "actual", correctAnswerIndex = 0, listOf("rzeczywisty", "aktualny", "obecny"))
                ),
                currentIndex = 0
            ),
            viewModel.state.value
        )
        assertEquals(listOf(ReviewRequest("translation", limit = 10, offset = 0)), api.reviewRequests)
        assertEquals(listOf(listOf(1, 2)), api.exerciseRequests)
    }

    @Test
    fun `definition exercises ask for definition reviews`() = runTest(mainDispatcherRule.dispatcher) {
        val api = FakeExerciseApi(reviewIds = mapOf("definition" to listOf(1)), baseExercises = listOf(GIFT))
        val viewModel = DefinitionExerciseViewModel(exerciseRepository(api))
        advanceUntilIdle()

        assertEquals(listOf(ReviewRequest("definition", limit = 10, offset = 0)), api.reviewRequests)
        assertEquals(1, (viewModel.state.value as BaseExerciseUiState.Success).exercises.size)
    }

    @Test
    fun `no reviews give the empty state`() = runTest(mainDispatcherRule.dispatcher) {
        val api = FakeExerciseApi(reviewIds = emptyMap())
        val viewModel = TranslationExerciseViewModel(exerciseRepository(api))
        advanceUntilIdle()

        assertEquals(BaseExerciseUiState.Empty, viewModel.state.value)
    }

    @Test
    fun `failed fetch gives the error state`() = runTest(mainDispatcherRule.dispatcher) {
        val api = FakeExerciseApi(failure = IOException("offline"))
        val viewModel = TranslationExerciseViewModel(exerciseRepository(api))
        advanceUntilIdle()

        assertEquals(BaseExerciseUiState.Error("Nie udało się pobrać ćwiczeń"), viewModel.state.value)
    }

    @Test
    fun `answer stays highlighted before the next question`() = runTest(mainDispatcherRule.dispatcher) {
        val (viewModel, _) = start(GIFT, ACTUAL)

        viewModel.onAnswerSelected(2)
        val highlighted = viewModel.success()
        assertEquals(0, highlighted.currentIndex)
        assertEquals(2, highlighted.selectedAnswerIndex)

        advanceUntilIdle()
        val next = viewModel.success()
        assertEquals(1, next.currentIndex)
        assertEquals(null, next.selectedAnswerIndex)
        assertEquals(ANSWER_FEEDBACK_DELAY.inWholeMilliseconds, currentTime)
    }

    @Test
    fun `second answer during the highlight is ignored`() = runTest(mainDispatcherRule.dispatcher) {
        val (viewModel, api) = start(GIFT, ACTUAL)

        viewModel.onAnswerSelected(1)
        viewModel.onAnswerSelected(0)
        assertEquals(1, viewModel.success().selectedAnswerIndex)
        advanceUntilIdle()
        viewModel.onAnswerSelected(0)
        advanceUntilIdle()

        val finished = viewModel.state.value as BaseExerciseUiState.Finished
        assertEquals(2, finished.correctAnswers)
        assertEquals(listOf(1, 2), api.awaitPostedSession().results.map { it.exerciseId })
    }

    @Test
    fun `finished session counts correct answers and sends all results`() =
        runTest(mainDispatcherRule.dispatcher) {
            val (viewModel, api) = start(GIFT, ACTUAL, FABRIC)

            viewModel.onAnswerSelected(1)
            advanceUntilIdle()
            viewModel.onAnswerSelected(1)
            advanceUntilIdle()
            viewModel.onAnswerSelected(2)
            advanceUntilIdle()

            assertEquals(
                BaseExerciseUiState.Finished(
                    correctAnswers = 2,
                    totalQuestions = 3,
                    reviewItems = listOf(
                        ReviewItem.Choice("gift", listOf("trucizna", "prezent", "dar losu"), 1, 1),
                        ReviewItem.Choice("actual", listOf("rzeczywisty", "aktualny", "obecny"), 0, 1),
                        ReviewItem.Choice("fabric", listOf("fabryka", "fabuła", "tkanina"), 2, 2)
                    )
                ),
                viewModel.state.value
            )
            assertEquals(
                SessionRequest(
                    listOf(
                        SessionResultRequest(exerciseId = 1, correct = true, timeMs = 0),
                        SessionResultRequest(exerciseId = 2, correct = false, timeMs = 0),
                        SessionResultRequest(exerciseId = 3, correct = true, timeMs = 0)
                    )
                ),
                api.awaitPostedSession()
            )
        }
}

@OptIn(ExperimentalCoroutinesApi::class)
private fun TestScope.start(
    vararg exercises: BaseExerciseDto
): Pair<TranslationExerciseViewModel, FakeExerciseApi> {
    val api = FakeExerciseApi(
        reviewIds = mapOf("translation" to exercises.map { it.id }),
        baseExercises = exercises.toList()
    )
    val viewModel = TranslationExerciseViewModel(exerciseRepository(api))
    advanceUntilIdle()
    return viewModel to api
}

private fun BaseExerciseViewModel.success(): BaseExerciseUiState.Success {
    return state.value as BaseExerciseUiState.Success
}

private fun translation(id: Int, word: String, correct: Int, vararg answers: String): BaseExerciseDto {
    return BaseExerciseDto(
        id = id,
        type = TRANSLATION_TYPE,
        data = BaseExerciseContentDto(word = word, answers = answers.toList(), correctIdx = correct)
    )
}
