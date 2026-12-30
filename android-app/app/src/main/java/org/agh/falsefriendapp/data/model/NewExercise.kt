package org.agh.falsefriendapp.data.model

data class NewExercise(
    val type: ExerciseType,
    val word: String,
    val correctAnswer: String,
    val wrongAnswers: List<String>
)
