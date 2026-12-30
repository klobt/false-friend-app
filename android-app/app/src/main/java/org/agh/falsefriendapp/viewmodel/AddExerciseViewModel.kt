package org.agh.falsefriendapp.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import org.agh.falsefriendapp.data.model.ExerciseType
import org.agh.falsefriendapp.data.repository.ExerciseRepository
import org.agh.falsefriendapp.ui.state.AddExerciseUiState
import org.agh.falsefriendapp.ui.state.MAX_ANSWER_LENGTH
import org.agh.falsefriendapp.ui.state.MAX_WORD_LENGTH
import javax.inject.Inject

@HiltViewModel
class AddExerciseViewModel @Inject constructor(
    private val exerciseRepository: ExerciseRepository
) : ViewModel() {
    private val _state = MutableStateFlow(AddExerciseUiState())
    val state = _state.asStateFlow()

    fun onTypeChange(type: ExerciseType) {
        updateForm {
            it.copy(type = type)
        }
    }

    fun onWordChange(value: String) {
        updateForm {
            it.copy(word = limitText(value, MAX_WORD_LENGTH))
        }
    }

    fun onCorrectAnswerChange(value: String) {
        updateForm {
            it.copy(correctAnswer = limitText(value, MAX_ANSWER_LENGTH))
        }
    }

    fun onWrongAnswerChange(index: Int, value: String) {
        updateForm {
            it.copy(
                wrongAnswers = it.wrongAnswers.mapIndexed { answerIndex, answer ->
                    if (answerIndex == index) limitText(value, MAX_ANSWER_LENGTH) else answer
                }
            )
        }
    }

    fun onSave() {
        if (!_state.value.canSave()) {
            return
        }

        updateForm {
            it.copy(isConfirming = true)
        }
    }

    fun onDismissConfirmation() {
        _state.update {
            it.copy(isConfirming = false)
        }
    }

    fun onConfirm() {
        val current = _state.value
        if (!current.isConfirming || !current.canSave()) {
            return
        }

        _state.update {
            it.copy(isConfirming = false, isSaving = true)
        }

        viewModelScope.launch {
            val saved = exerciseRepository.createExercise(current.toNewExercise())
            _state.update {
                if (saved) {
                    AddExerciseUiState(type = it.type, isSaved = true)
                } else {
                    it.copy(isSaving = false, saveFailed = true)
                }
            }
        }
    }

    private fun updateForm(transform: (AddExerciseUiState) -> AddExerciseUiState) {
        _state.update { current ->
            if (current.isSaving) {
                current
            } else {
                transform(current).copy(saveFailed = false, isSaved = false)
            }
        }
    }

    private fun limitText(value: String, maxLength: Int): String {
        return value.replace('\n', ' ').take(maxLength)
    }
}
