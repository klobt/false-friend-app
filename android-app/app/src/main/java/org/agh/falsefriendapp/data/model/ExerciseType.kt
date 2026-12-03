package org.agh.falsefriendapp.data.model

enum class ExerciseType(
    val apiValue: String,
    val apiCode: Int
) {
    TRANSLATION("translation", 101),
    DEFINITION("definition", 102),
    MATCH("connect", 103);

    companion object {
        fun fromValue(value: String): ExerciseType? {
            return entries.find { it.apiValue == value }
        }

        fun fromCode(code: Int): ExerciseType? {
            return entries.find { it.apiCode == code }
        }
    }
}
