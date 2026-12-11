package org.agh.falsefriendapp.data.repository

import kotlinx.coroutines.runBlocking
import okhttp3.ResponseBody.Companion.toResponseBody
import org.agh.falsefriendapp.data.api.FriendApi
import org.agh.falsefriendapp.data.api.UserApi
import org.agh.falsefriendapp.data.model.AddFriendResult
import org.agh.falsefriendapp.data.model.Avatar
import org.agh.falsefriendapp.data.model.Friend
import org.agh.falsefriendapp.data.model.FriendOverview
import org.agh.falsefriendapp.data.model.UserStats
import org.agh.falsefriendapp.data.model.network.ExerciseTypeStatsDto
import org.agh.falsefriendapp.data.model.network.FriendActionRequest
import org.agh.falsefriendapp.data.model.network.FriendRequestResponse
import org.agh.falsefriendapp.data.model.network.NicknameRequest
import org.agh.falsefriendapp.data.model.network.PublicDataDto
import org.agh.falsefriendapp.data.model.network.PublicDataRequest
import org.agh.falsefriendapp.data.model.network.UserDto
import org.agh.falsefriendapp.data.model.network.UserIdsResponse
import org.agh.falsefriendapp.data.model.network.UserStatsDto
import org.agh.falsefriendapp.data.model.network.WordsResponse
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test
import retrofit2.HttpException
import retrofit2.Response
import java.io.IOException
import java.util.concurrent.CopyOnWriteArrayList

private const val OWN_ID = 1

private val ALA = UserDto(id = 2, nickname = "Ala", publicData = PublicDataDto(avatar = "pets"))
private val NO_NICKNAME = UserDto(id = 3)
private val ALA_STATS = UserStatsDto(currentStreak = 7, totalCorrect = 40, totalAnswers = 50)
private val NO_ACTIVITY = UserStatsDto(currentStreak = 0, totalCorrect = 0, totalAnswers = 0)

class FriendRepositoryTest {
    @Test
    fun `request statuses map to results`() = runBlocking {
        val expected = mapOf(
            "pending" to AddFriendResult.REQUEST_SENT,
            "accepted" to AddFriendResult.ACCEPTED,
            "already_friends" to AddFriendResult.ALREADY_FRIENDS,
            "something_new" to AddFriendResult.UNKNOWN
        )

        for ((status, result) in expected) {
            val repository = FriendRepository(FakeFriendApi(sendStatus = status), FakeFriendUserApi())
            assertEquals(status, result, repository.sendRequest(2))
        }
    }

    @Test
    fun `request errors map to results`() = runBlocking {
        val expected = mapOf(
            httpError(400) to AddFriendResult.OWN_ID,
            httpError(404) to AddFriendResult.USER_NOT_FOUND,
            httpError(500) to AddFriendResult.UNKNOWN,
            IOException("offline") to AddFriendResult.NO_CONNECTION
        )

        for ((error, result) in expected) {
            val repository = FriendRepository(FakeFriendApi(failure = error), FakeFriendUserApi())
            assertEquals(error.toString(), result, repository.sendRequest(2))
        }
    }

    @Test
    fun `removing a friend who is already gone counts as success`() = runBlocking {
        assertTrue(FriendRepository(FakeFriendApi(), FakeFriendUserApi()).removeFriend(2))
        assertTrue(FriendRepository(FakeFriendApi(failure = httpError(404)), FakeFriendUserApi()).removeFriend(2))
        assertFalse(FriendRepository(FakeFriendApi(failure = httpError(500)), FakeFriendUserApi()).removeFriend(2))
        assertFalse(FriendRepository(FakeFriendApi(failure = IOException()), FakeFriendUserApi()).removeFriend(2))
    }

    @Test
    fun `responding to a request reports whether it worked`() = runBlocking {
        val api = FakeFriendApi()

        assertTrue(FriendRepository(api, FakeFriendUserApi()).respondToRequest(2, accept = true))
        assertEquals(listOf(2 to true), api.responses)
        assertFalse(FriendRepository(FakeFriendApi(failure = httpError(404)), FakeFriendUserApi()).respondToRequest(2, accept = false))
        assertFalse(FriendRepository(FakeFriendApi(failure = IOException()), FakeFriendUserApi()).respondToRequest(2, accept = true))
    }

    @Test
    fun `overview has own id and friends with their stats`() = runBlocking {
        val repository = FriendRepository(
            FakeFriendApi(friends = listOf(2, 3)),
            FakeFriendUserApi(
                users = listOf(ALA, NO_NICKNAME),
                stats = mapOf(2 to ALA_STATS, 3 to NO_ACTIVITY)
            )
        )

        assertEquals(
            FriendOverview(
                ownId = OWN_ID,
                friends = listOf(
                    Friend(2, "Ala", Avatar.PETS, UserStats(currentStreak = 7, totalCorrect = 40, totalAnswers = 50)),
                    Friend(3, null, Avatar.DEFAULT, UserStats(currentStreak = 0, totalCorrect = 0, totalAnswers = 0))
                )
            ),
            repository.getOverview()
        )
    }

    @Test
    fun `friend whose stats cannot be loaded stays on the list without stats`() = runBlocking {
        val repository = FriendRepository(
            FakeFriendApi(friends = listOf(2, 3)),
            FakeFriendUserApi(
                users = listOf(ALA, NO_NICKNAME),
                stats = mapOf(2 to ALA_STATS),
                statsErrors = mapOf(3 to IOException("offline"))
            )
        )

        val friends = repository.getOverview().friends

        assertEquals(listOf(2, 3), friends.map { it.id })
        assertEquals(UserStats(currentStreak = 7, totalCorrect = 40, totalAnswers = 50), friends[0].stats)
        assertEquals(null, friends[1].stats)
    }

    @Test
    fun `deleted account is shown as a placeholder`() = runBlocking {
        val repository = FriendRepository(
            FakeFriendApi(friends = listOf(2, 4)),
            FakeFriendUserApi(users = listOf(ALA), stats = mapOf(2 to ALA_STATS))
        )

        val friends = repository.getOverview().friends

        assertEquals(Friend(4, null), friends[1])
        assertEquals(Friend(4, null), repository.getFriend(4))
    }

    @Test
    fun `other profile errors fail the whole overview`() {
        val repository = FriendRepository(
            FakeFriendApi(friends = listOf(2, 3)),
            FakeFriendUserApi(users = listOf(ALA, NO_NICKNAME), userErrors = mapOf(3 to httpError(500)))
        )

        val error = assertThrows(HttpException::class.java) {
            runBlocking { repository.getOverview() }
        }
        assertEquals(500, error.code())
    }

    @Test
    fun `requests are loaded without stats and update the badge count`() = runBlocking {
        val userApi = FakeFriendUserApi(users = listOf(ALA, NO_NICKNAME))
        val repository = FriendRepository(FakeFriendApi(requests = listOf(2, 3)), userApi)

        val requests = repository.getRequests()

        assertEquals(listOf(Friend(2, "Ala", Avatar.PETS), Friend(3, null)), requests)
        assertTrue(userApi.statsRequests.isEmpty())
        assertEquals(2, repository.requestsCount.value)
    }

    @Test
    fun `failed badge refresh resets the count to zero`() = runBlocking {
        val api = FakeFriendApi(requests = listOf(2, 3))
        val repository = FriendRepository(api, FakeFriendUserApi())

        repository.refreshRequestsCount()
        assertEquals(2, repository.requestsCount.value)

        api.failure = IOException("offline")
        repository.refreshRequestsCount()
        assertEquals(0, repository.requestsCount.value)
    }
}

private class FakeFriendApi(
    private val friends: List<Int> = emptyList(),
    private val requests: List<Int> = emptyList(),
    private val sendStatus: String = "pending",
    var failure: Exception? = null
) : FriendApi {
    val responses = CopyOnWriteArrayList<Pair<Int, Boolean>>()

    override suspend fun getFriends(): UserIdsResponse = UserIdsResponse(friends)

    override suspend fun getRequests(): UserIdsResponse {
        failure?.let { throw it }
        return UserIdsResponse(requests)
    }

    override suspend fun sendRequest(userId: Int): FriendRequestResponse {
        failure?.let { throw it }
        return FriendRequestResponse(sendStatus)
    }

    override suspend fun respondToRequest(userId: Int, body: FriendActionRequest) {
        failure?.let { throw it }
        responses += userId to body.accept
    }

    override suspend fun removeFriend(userId: Int) {
        failure?.let { throw it }
    }
}

private class FakeFriendUserApi(
    users: List<UserDto> = emptyList(),
    private val stats: Map<Int, UserStatsDto> = emptyMap(),
    private val userErrors: Map<Int, Exception> = emptyMap(),
    private val statsErrors: Map<Int, Exception> = emptyMap()
) : UserApi {
    private val users = users.associateBy { it.id }
    val statsRequests = CopyOnWriteArrayList<Int>()

    override suspend fun getMe(): UserDto = UserDto(id = OWN_ID)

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

private fun httpError(code: Int): HttpException {
    return HttpException(Response.error<Any>(code, "".toResponseBody()))
}

private fun notUsedInFriendTests(): Nothing {
    throw UnsupportedOperationException("Not used in friend tests")
}
