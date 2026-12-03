package org.agh.falsefriendapp.data.model

import kotlin.math.roundToInt

data class TypeAccuracy(
    val type: ExerciseType,
    val correct: Int,
    val answers: Int
) {
    fun percent(): Int? {
        return if (answers > 0) {
            (correct * 100f / answers).roundToInt()
        } else {
            null
        }
    }
}
