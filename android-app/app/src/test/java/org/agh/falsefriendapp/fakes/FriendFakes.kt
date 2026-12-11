package org.agh.falsefriendapp.fakes

import org.agh.falsefriendapp.data.api.FriendApi
import org.agh.falsefriendapp.data.api.UserApi
import org.agh.falsefriendapp.data.model.network.ExerciseTypeStatsDto
import org.agh.falsefriendapp.data.model.network.FriendActionRequest
import org.agh.falsefriendapp.data.model.network.FriendRequestResponse
import org.agh.falsefriendapp.data.model.network.NicknameRequest
import org.agh.falsefriendapp.data.model.network.PublicDataRequest
import org.agh.falsefriendapp.data.model.network.UserDto
import org.agh.falsefriendapp.data.model.network.UserIdsResponse
import org.agh.falsefriendapp.data.model.network.UserStatsDto
import org.agh.falsefriendapp.data.model.network.WordsResponse
import java.util.concurrent.CopyOnWriteArrayList

class FakeFriendApi(
    var friends: List<Int> = emptyList(),
    private val requests: List<Int> = emptyList(),
    private val sendStatus: String = "pending",
    var failure: Exception? = null
) : FriendApi {
    val sentRequests = CopyOnWriteArrayList<Int>()
    val removed = CopyOnWriteArrayList<Int>()
    val responses = CopyOnWriteArrayList<Pair<Int, Boolean>>()

    override suspend fun getFriends(): UserIdsResponse = UserIdsResponse(friends)

    override suspend fun getRequests(): UserIdsResponse {
        failure?.let { throw it }
        return UserIdsResponse(requests)
    }

    override suspend fun sendRequest(userId: Int): FriendRequestResponse {
        sentRequests += userId
        failure?.let { throw it }
        return FriendRequestResponse(sendStatus)
    }

    override suspend fun respondToRequest(userId: Int, body: FriendActionRequest) {
        failure?.let { throw it }
        responses += userId to body.accept
    }

    override suspend fun removeFriend(userId: Int) {
        removed += userId
        failure?.let { throw it }
        friends = friends - userId
    }
}

class FakeFriendUserApi(
    users: List<UserDto> = emptyList(),
    private val stats: Map<Int, UserStatsDto> = emptyMap(),
    private val userErrors: Map<Int, Exception> = emptyMap(),
    private val statsErrors: Map<Int, Exception> = emptyMap(),
    private val ownId: Int = 1
) : UserApi {
    private val users = users.associateBy { it.id }
    val statsRequests = CopyOnWriteArrayList<Int>()

    override suspend fun getMe(): UserDto = UserDto(id = ownId)

    override suspend fun getUser(userId: Int): UserDto {
        userErrors[userId]?.let { throw it }
        return users[userId] ?: throw httpError(404)
    }

    override suspend fun getUserStats(userId: Int): UserStatsDto {
        statsRequests += userId
        statsErrors[userId]?.let { throw it }
        return stats[userId] ?: throw httpError(404)
    }

    override suspend fun setNickname(body: NicknameRequest) = notUsedInFriendTests()
    override suspend fun setPublicData(body: PublicDataRequest) = notUsedInFriendTests()
    override suspend fun getStats(): UserStatsDto = notUsedInFriendTests()
    override suspend fun getWords(): WordsResponse = notUsedInFriendTests()
    override suspend fun getStatsByType(): List<ExerciseTypeStatsDto> = notUsedInFriendTests()
    override suspend fun getUserStatsByType(userId: Int): List<ExerciseTypeStatsDto> = notUsedInFriendTests()
}

private fun notUsedInFriendTests(): Nothing {
    throw UnsupportedOperationException("Not used in friend tests")
}
