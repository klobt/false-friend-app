package org.agh.falsefriendapp.viewmodel

import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.currentTime
import kotlinx.coroutines.test.runTest
import org.agh.falsefriendapp.data.model.network.BaseExerciseContentDto
import org.agh.falsefriendapp.data.model.network.BaseExerciseDto
import org.agh.falsefriendapp.data.model.network.SessionRequest
import org.agh.falsefriendapp.data.model.network.SessionResultRequest
import org.agh.falsefriendapp.ui.state.BaseExerciseUiState
import org.agh.falsefriendapp.ui.state.ReviewItem
import org.agh.falsefriendapp.ui.theme.ANSWER_FEEDBACK_DELAY
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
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

        val loaded = viewModel.success()
        assertEquals(0, loaded.currentIndex)
        assertEquals(null, loaded.selectedAnswerIndex)
        assertEquals(listOf(1 to "gift", 2 to "actual"), loaded.exercises.map { it.id to it.sentence })
        assertEquals(
            listOf(
                listOf("dar losu", "prezent", "trucizna"),
                listOf("aktualny", "obecny", "rzeczywisty")
            ),
            loaded.exercises.map { it.options.sorted() }
        )
        assertEquals(
            listOf("prezent", "rzeczywisty"),
            loaded.exercises.map { it.options[it.correctAnswerIndex] }
        )
        assertEquals(listOf(ReviewRequest("translation", limit = 10, offset = 0)), api.reviewRequests)
        assertEquals(listOf(listOf(1, 2)), api.exerciseRequests)
    }

    @Test
    fun `correct answer does not always stay first`() = runTest(mainDispatcherRule.dispatcher) {
        val exercises = (1..10).map { id ->
            translation(id, "word $id", correct = 0, "dobra", "zła 1", "zła 2", "zła 3")
        }
        val (viewModel, _) = start(*exercises.toTypedArray())

        val loaded = viewModel.success().exercises
        assertEquals(10, loaded.size)
        assertTrue(loaded.all { it.options[it.correctAnswerIndex] == "dobra" })
        assertTrue(loaded.any { it.correctAnswerIndex != 0 })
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

        viewModel.answer("prezent")
        val highlighted = viewModel.success()
        viewModel.answer("trucizna")
        assertEquals(highlighted, viewModel.success())
        advanceUntilIdle()
        viewModel.answer("rzeczywisty")
        advanceUntilIdle()

        val finished = viewModel.state.value as BaseExerciseUiState.Finished
        assertEquals(2, finished.correctAnswers)
        assertEquals(listOf(1, 2), api.awaitPostedSession().results.map { it.exerciseId })
    }

    @Test
    fun `finished session counts correct answers and sends all results`() =
        runTest(mainDispatcherRule.dispatcher) {
            val (viewModel, api) = start(GIFT, ACTUAL, FABRIC)

            viewModel.answer("prezent")
            advanceUntilIdle()
            viewModel.answer("aktualny")
            advanceUntilIdle()
            viewModel.answer("tkanina")
            advanceUntilIdle()

            val finished = viewModel.state.value as BaseExerciseUiState.Finished
            assertEquals(2, finished.correctAnswers)
            assertEquals(3, finished.totalQuestions)
            assertEquals(
                listOf(
                    Triple("gift", "prezent", "prezent"),
                    Triple("actual", "rzeczywisty", "aktualny"),
                    Triple("fabric", "tkanina", "tkanina")
                ),
                finished.reviewItems.map { item ->
                    val choice = item as ReviewItem.Choice
                    Triple(
                        choice.question,
                        choice.options[choice.correctAnswerIndex],
                        choice.options[choice.selectedAnswerIndex]
                    )
                }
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

private fun BaseExerciseViewModel.answer(text: String) {
    val current = success()
    onAnswerSelected(current.exercises[current.currentIndex].options.indexOf(text))
}

private fun translation(id: Int, word: String, correct: Int, vararg answers: String): BaseExerciseDto {
    return BaseExerciseDto(
        id = id,
        type = TRANSLATION_TYPE,
        data = BaseExerciseContentDto(word = word, answers = answers.toList(), correctIdx = correct)
    )
}
