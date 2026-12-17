package org.agh.falsefriendapp.fakes

import org.agh.falsefriendapp.data.api.UserApi
import org.agh.falsefriendapp.data.model.network.ExerciseTypeStatsDto
import org.agh.falsefriendapp.data.model.network.NicknameRequest
import org.agh.falsefriendapp.data.model.network.PublicDataDto
import org.agh.falsefriendapp.data.model.network.PublicDataRequest
import org.agh.falsefriendapp.data.model.network.UserDto
import org.agh.falsefriendapp.data.model.network.UserStatsDto
import org.agh.falsefriendapp.data.model.network.WordsResponse
import java.util.concurrent.atomic.AtomicInteger

class FakeUserApi : UserApi {
    val profileRequests = AtomicInteger()
    val statsRequests = AtomicInteger()
    var onRequest: suspend () -> Unit = {}

    override suspend fun getMe(): UserDto {
        profileRequests.incrementAndGet()
        onRequest()
        return UserDto(id = 7, nickname = "Ala", publicData = PublicDataDto(avatar = "pets"))
    }

    override suspend fun getStats(): UserStatsDto {
        statsRequests.incrementAndGet()
        onRequest()
        return UserStatsDto(currentStreak = 3, totalCorrect = 8, totalAnswers = 10)
    }

    override suspend fun setNickname(body: NicknameRequest) = onRequest()
    override suspend fun setPublicData(body: PublicDataRequest) = onRequest()

    override suspend fun getUser(userId: Int): UserDto = notUsedInSessionTests()
    override suspend fun getUserStats(userId: Int): UserStatsDto = notUsedInSessionTests()
    override suspend fun getWords(): WordsResponse = notUsedInSessionTests()
    override suspend fun getStatsByType(): List<ExerciseTypeStatsDto> = notUsedInSessionTests()
    override suspend fun getUserStatsByType(userId: Int): List<ExerciseTypeStatsDto> = notUsedInSessionTests()
}

private fun notUsedInSessionTests(): Nothing {
    throw UnsupportedOperationException("Not used in session tests")
}
