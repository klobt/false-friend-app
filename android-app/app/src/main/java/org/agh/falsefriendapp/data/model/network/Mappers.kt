package org.agh.falsefriendapp.data.model.network

import org.agh.falsefriendapp.data.model.Avatar
import org.agh.falsefriendapp.data.model.BaseExercise
import org.agh.falsefriendapp.data.model.ExerciseType
import org.agh.falsefriendapp.data.model.Friend
import org.agh.falsefriendapp.data.model.MatchExercise
import org.agh.falsefriendapp.data.model.NewExercise
import org.agh.falsefriendapp.data.model.Session
import org.agh.falsefriendapp.data.model.SessionSummary
import org.agh.falsefriendapp.data.model.TypeAccuracy
import org.agh.falsefriendapp.data.model.UserProfile
import org.agh.falsefriendapp.data.model.UserStats
import org.agh.falsefriendapp.data.model.Word
import java.time.LocalDateTime
import java.time.OffsetDateTime
import java.time.ZoneId
import java.time.ZoneOffset
import java.time.format.DateTimeParseException

fun BaseExerciseDto.toBaseExercise(): BaseExercise {
    return BaseExercise(
        id = id,
        sentence = data.word,
        correctAnswerIndex = data.correctIdx,
        options = data.answers
    )
}

fun MatchExerciseDto.toMatchExercise(): MatchExercise {
    return MatchExercise(
        id = id,
        left = data.left,
        right = data.right
    )
}

fun NewExercise.toRequest(): CreateExerciseRequest {
    return CreateExerciseRequest(
        type = type.apiCode,
        data = BaseExerciseContentDto(
            word = word,
            answers = listOf(correctAnswer) + wrongAnswers,
            correctIdx = 0
        )
    )
}

fun Session.toRequest(): SessionRequest {
    return SessionRequest(
        results = results.map { result ->
            SessionResultRequest(
                exerciseId = result.exerciseId,
                correct = result.correct,
                timeMs = result.timeMs
            )
        }
    )
}

fun UserDto.toUserProfile(): UserProfile {
    return UserProfile(
        id = id,
        nickname = nickname,
        avatar = Avatar.fromKey(publicData.avatar)
    )
}

fun UserDto.toFriend(): Friend {
    return Friend(
        id = id,
        nickname = nickname,
        avatar = Avatar.fromKey(publicData.avatar)
    )
}

fun UserStatsDto.toUserStats(): UserStats {
    return UserStats(
        currentStreak = currentStreak,
        totalCorrect = totalCorrect,
        totalAnswers = totalAnswers
    )
}

fun List<ExerciseTypeStatsDto>.toTypeAccuracy(): List<TypeAccuracy> {
    val byType = mapNotNull { dto ->
        ExerciseType.fromCode(dto.exerciseType)?.let { type ->
            TypeAccuracy(type, dto.totalCorrect, dto.totalAnswers)
        }
    }.associateBy { it.type }

    return ExerciseType.entries.map { type ->
        byType[type] ?: TypeAccuracy(type, correct = 0, answers = 0)
    }
}

fun WordDto.toWord(): Word {
    return Word(
        id = id,
        word = word,
        isFalseFriend = isFalseFriend,
        score = score
    )
}

fun SessionDto.toSessionSummary(zone: ZoneId): SessionSummary {
    return SessionSummary(
        id = id,
        date = parseServerTime(createdAt).atZoneSameInstant(zone).toLocalDate(),
        correct = results.count { it.correct },
        answers = results.size
    )
}

private fun parseServerTime(value: String): OffsetDateTime {
    return try {
        OffsetDateTime.parse(value)
    } catch (_: DateTimeParseException) {
        LocalDateTime.parse(value).atOffset(ZoneOffset.UTC)
    }
}
