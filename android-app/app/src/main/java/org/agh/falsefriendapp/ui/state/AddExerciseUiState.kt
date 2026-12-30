package org.agh.falsefriendapp.ui.state

import org.agh.falsefriendapp.data.model.ExerciseType
import org.agh.falsefriendapp.data.model.NewExercise

const val MAX_WORD_LENGTH = 30
const val MAX_ANSWER_LENGTH = 55
private const val TRANSLATION_WRONG_ANSWERS = 3
private const val DEFINITION_WRONG_ANSWERS = 2

data class AddExerciseUiState(
    val type: ExerciseType = ExerciseType.TRANSLATION,
    val word: String = "",
    val correctAnswer: String = "",
    val wrongAnswers: List<String> = List(TRANSLATION_WRONG_ANSWERS) { "" },
    val isConfirming: Boolean = false,
    val isSaving: Boolean = false,
    val saveFailed: Boolean = false,
    val isSaved: Boolean = false
) {
    fun visibleWrongAnswers(): List<String> {
        val count = if (type == ExerciseType.DEFINITION) {
            DEFINITION_WRONG_ANSWERS
        } else {
            TRANSLATION_WRONG_ANSWERS
        }
        return wrongAnswers.take(count)
    }

    fun isWrongAnswerRepeated(index: Int): Boolean {
        val answer = normalize(wrongAnswers[index])
        val previousAnswers = listOf(correctAnswer) + wrongAnswers.take(index)
        return answer.isNotEmpty() && previousAnswers.any { normalize(it) == answer }
    }

    fun canSave(): Boolean {
        val visibleAnswers = visibleWrongAnswers()
        return !isSaving &&
            word.isNotBlank() &&
            correctAnswer.isNotBlank() &&
            visibleAnswers.all { it.isNotBlank() } &&
            visibleAnswers.indices.none { isWrongAnswerRepeated(it) }
    }

    fun toNewExercise(): NewExercise {
        return NewExercise(
            type = type,
            word = word.trim(),
            correctAnswer = correctAnswer.trim(),
            wrongAnswers = visibleWrongAnswers().map { it.trim() }
        )
    }

    private fun normalize(answer: String): String {
        return answer.trim().lowercase()
    }
}
