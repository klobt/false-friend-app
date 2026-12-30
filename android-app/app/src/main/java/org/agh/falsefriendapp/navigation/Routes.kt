package org.agh.falsefriendapp.navigation

import org.agh.falsefriendapp.data.model.ExerciseType

object Routes {
    const val USER_HOME = "userHome"
    const val TRANSLATION = "translation"
    const val DEFINITION = "definition"
    const val MATCH = "match"
    const val SETTINGS = "settings"
    const val SUMMARY = "summary/{score}/{totalQuestions}/{exerciseType}"
    const val REVIEW = "review"
    const val LOGIN = "login"
    const val FRIENDS = "friends"
    const val NOTIFICATIONS = "notifications"
    const val STATS = "stats"
    const val WORDS = "words"
    const val ADD_EXERCISE = "addExercise"
    const val USER_ID_ARG = "userId"
    const val FRIEND_STATS = "stats/{$USER_ID_ARG}"

    fun summary(score: Int, totalQuestions: Int, type: ExerciseType): String {
        return "summary/$score/$totalQuestions/${type.apiValue}"
    }

    fun friendStats(userId: Int): String {
        return "stats/$userId"
    }
}
