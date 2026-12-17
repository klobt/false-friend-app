package org.agh.falsefriendapp.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import org.agh.falsefriendapp.data.model.BaseExercise
import org.agh.falsefriendapp.data.model.Session
import org.agh.falsefriendapp.data.model.SessionResult
import org.agh.falsefriendapp.data.repository.ExerciseRepository
import org.agh.falsefriendapp.ui.state.BaseExerciseUiState
import org.agh.falsefriendapp.ui.state.ReviewItem
import org.agh.falsefriendapp.ui.theme.ANSWER_FEEDBACK_DELAY

abstract class BaseExerciseViewModel(
    protected val repository: ExerciseRepository
) : ViewModel() {
    private val _state = MutableStateFlow<BaseExerciseUiState>(BaseExerciseUiState.Loading)
    val state = _state.asStateFlow()

    private val sessionResults = mutableListOf<SessionResult>()
    private val reviewItems = mutableListOf<ReviewItem>()
    private var totalCorrectAnswers = 0

    protected fun setSuccess(exercises: List<BaseExercise>) {
        sessionResults.clear()
        reviewItems.clear()
        totalCorrectAnswers = 0

        _state.value = BaseExerciseUiState.Success(
            exercises = exercises.map { shuffleOptions(it) },
            currentIndex = 0
        )
    }

    private fun shuffleOptions(exercise: BaseExercise): BaseExercise {
        val order = exercise.options.indices.shuffled()
        return exercise.copy(
            options = order.map { exercise.options[it] },
            correctAnswerIndex = order.indexOf(exercise.correctAnswerIndex)
        )
    }

    protected fun setError(message: String) {
        _state.value = BaseExerciseUiState.Error(message)
    }

    protected fun setEmpty() {
        _state.value = BaseExerciseUiState.Empty
    }

    fun onAnswerSelected(selectedIndex: Int) {
        val currentState = _state.value
        if (currentState !is BaseExerciseUiState.Success ||
            currentState.selectedAnswerIndex != null
        ) {
            return
        }

        _state.value = currentState.copy(selectedAnswerIndex = selectedIndex)

        viewModelScope.launch {
            delay(ANSWER_FEEDBACK_DELAY)
            recordAnswer(currentState, selectedIndex)
        }
    }

    private fun recordAnswer(
        currentState: BaseExerciseUiState.Success,
        selectedIndex: Int
    ) {
        val currentExercise = currentState.exercises[currentState.currentIndex]
        val correct = selectedIndex == currentExercise.correctAnswerIndex

        if (correct) {
            totalCorrectAnswers++
        }

        sessionResults += SessionResult(
            exerciseId = currentExercise.id,
            correct = correct,
            timeMs = 0L // TODO
        )
        reviewItems += ReviewItem.Choice(
            question = currentExercise.sentence,
            options = currentExercise.options,
            correctAnswerIndex = currentExercise.correctAnswerIndex,
            selectedAnswerIndex = selectedIndex
        )

        nextQuestion(currentState)
    }

    private fun nextQuestion(currentState: BaseExerciseUiState.Success) {
        val nextIndex = currentState.currentIndex + 1

        if (nextIndex < currentState.exercises.size) {
            _state.value = currentState.copy(
                currentIndex = nextIndex,
                selectedAnswerIndex = null
            )
        }
        else {
            finishSession(currentState)
        }
    }

    private fun finishSession(
        currentState: BaseExerciseUiState.Success
    ) {
        val session = Session(results = sessionResults.toList())
        repository.submitSession(session)

        _state.value = BaseExerciseUiState.Finished(
            correctAnswers = totalCorrectAnswers,
            totalQuestions = currentState.exercises.size,
            reviewItems = reviewItems.toList()
        )
    }
}
