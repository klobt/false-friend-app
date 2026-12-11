package org.agh.falsefriendapp.viewmodel

import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.runTest
import org.agh.falsefriendapp.data.model.AddFriendResult
import org.agh.falsefriendapp.data.model.network.UserDto
import org.agh.falsefriendapp.data.model.network.UserStatsDto
import org.agh.falsefriendapp.data.repository.FriendRepository
import org.agh.falsefriendapp.fakes.FakeFriendApi
import org.agh.falsefriendapp.fakes.FakeFriendUserApi
import org.agh.falsefriendapp.fakes.httpError
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import java.io.IOException

private val NEW_FRIEND = UserDto(id = 5, nickname = "Ewa")

@OptIn(ExperimentalCoroutinesApi::class)
class FriendsViewModelTest {
    @get:Rule
    val mainDispatcherRule = MainDispatcherRule()

    @Test
    fun `active friends come first, then inactive, then those without stats`() =
        runTest(mainDispatcherRule.dispatcher) {
            val order = sortedIds(
                withoutStats(2, "Ala"),
                friend(3, "Bartek", correct = 0, answers = 0),
                friend(4, "Celina", correct = 1, answers = 1)
            )

            assertEquals(listOf(4, 3, 2), order)
        }

    @Test
    fun `longer streak comes first`() = runTest(mainDispatcherRule.dispatcher) {
        val order = sortedIds(
            friend(2, "Ala", streak = 1, correct = 10, answers = 10),
            friend(3, "Bartek", streak = 5, correct = 1, answers = 10)
        )

        assertEquals(listOf(3, 2), order)
    }

    @Test
    fun `same streak is decided by accuracy`() = runTest(mainDispatcherRule.dispatcher) {
        val order = sortedIds(
            friend(2, "Ala", streak = 3, correct = 8, answers = 10),
            friend(3, "Bartek", streak = 3, correct = 9, answers = 10)
        )

        assertEquals(listOf(3, 2), order)
    }

    @Test
    fun `accuracy is compared after rounding`() = runTest(mainDispatcherRule.dispatcher) {
        val order = sortedIds(
            friend(2, "Ala", streak = 3, correct = 85, answers = 100),
            friend(3, "Bartek", streak = 3, correct = 849, answers = 1000)
        )

        assertEquals(listOf(3, 2), order)
    }

    @Test
    fun `same accuracy is decided by the number of answers`() = runTest(mainDispatcherRule.dispatcher) {
        val order = sortedIds(
            friend(2, "Ala", streak = 3, correct = 8, answers = 10),
            friend(3, "Bartek", streak = 3, correct = 80, answers = 100)
        )

        assertEquals(listOf(3, 2), order)
    }

    @Test
    fun `friends with a nickname come before those without`() = runTest(mainDispatcherRule.dispatcher) {
        val order = sortedIds(
            friend(2, null),
            friend(3, "Zenon")
        )

        assertEquals(listOf(3, 2), order)
    }

    @Test
    fun `nicknames are sorted in Polish alphabetical order ignoring case`() =
        runTest(mainDispatcherRule.dispatcher) {
            val order = sortedIds(
                friend(2, "Łukasz"),
                friend(3, "Lucyna"),
                friend(4, "Zenon"),
                friend(5, "ala")
            )

            assertEquals(listOf(5, 3, 2, 4), order)
        }

    @Test
    fun `same nickname is decided by id`() = runTest(mainDispatcherRule.dispatcher) {
        val order = sortedIds(
            friend(7, "Ala"),
            friend(3, "Ala")
        )

        assertEquals(listOf(3, 7), order)
    }

    @Test
    fun `failed load shows the error`() = runTest(mainDispatcherRule.dispatcher) {
        val viewModel = start(
            FakeFriendApi(friends = listOf(2)),
            FakeFriendUserApi(userErrors = mapOf(2 to httpError(500)))
        )

        assertFalse(viewModel.state.value.isLoading)
        assertTrue(viewModel.state.value.loadFailed)
    }

    @Test
    fun `friend id accepts only digits up to nine`() = runTest(mainDispatcherRule.dispatcher) {
        val viewModel = start(FakeFriendApi(), FakeFriendUserApi())

        viewModel.onFriendIdChange("12a3 4")
        assertEquals("1234", viewModel.state.value.friendIdInput)

        viewModel.onFriendIdChange("12345678901")
        assertEquals("123456789", viewModel.state.value.friendIdInput)
    }

    @Test
    fun `sent request clears the input and shows the result`() = runTest(mainDispatcherRule.dispatcher) {
        val api = FakeFriendApi()
        val viewModel = start(api, FakeFriendUserApi())
        viewModel.onFriendIdChange("5")

        viewModel.onAddFriend()
        assertTrue(viewModel.state.value.isSending)
        viewModel.onAddFriend()
        advanceUntilIdle()

        val state = viewModel.state.value
        assertEquals(AddFriendResult.REQUEST_SENT, state.addResult)
        assertEquals("", state.friendIdInput)
        assertFalse(state.isSending)
        assertEquals(listOf(5), api.sentRequests)
    }

    @Test
    fun `input stays when the request can be retried`() = runTest(mainDispatcherRule.dispatcher) {
        val expected = mapOf(
            IOException("offline") to AddFriendResult.NO_CONNECTION,
            httpError(500) to AddFriendResult.UNKNOWN
        )

        for ((error, result) in expected) {
            val viewModel = start(FakeFriendApi(failure = error), FakeFriendUserApi())
            viewModel.onFriendIdChange("5")
            viewModel.onAddFriend()
            advanceUntilIdle()

            assertEquals(result, viewModel.state.value.addResult)
            assertEquals("5", viewModel.state.value.friendIdInput)
        }
    }

    @Test
    fun `input is cleared when retrying makes no sense`() = runTest(mainDispatcherRule.dispatcher) {
        val viewModel = start(FakeFriendApi(failure = httpError(400)), FakeFriendUserApi())
        viewModel.onFriendIdChange("1")
        viewModel.onAddFriend()
        advanceUntilIdle()

        assertEquals(AddFriendResult.OWN_ID, viewModel.state.value.addResult)
        assertEquals("", viewModel.state.value.friendIdInput)
    }

    @Test
    fun `typing hides the previous result`() = runTest(mainDispatcherRule.dispatcher) {
        val viewModel = start(FakeFriendApi(), FakeFriendUserApi())
        viewModel.onFriendIdChange("5")
        viewModel.onAddFriend()
        advanceUntilIdle()

        viewModel.onFriendIdChange("6")

        assertEquals(null, viewModel.state.value.addResult)
    }

    @Test
    fun `accepted request reloads the list`() = runTest(mainDispatcherRule.dispatcher) {
        val api = FakeFriendApi(sendStatus = "accepted")
        val viewModel = start(api, FakeFriendUserApi(users = listOf(NEW_FRIEND)))
        assertTrue(viewModel.state.value.friends.isEmpty())

        api.friends = listOf(5)
        viewModel.onFriendIdChange("5")
        viewModel.onAddFriend()
        advanceUntilIdle()

        assertEquals(AddFriendResult.ACCEPTED, viewModel.state.value.addResult)
        assertEquals(listOf(5), viewModel.state.value.friends.map { it.id })
    }

    @Test
    fun `removed friend disappears from the list`() = runTest(mainDispatcherRule.dispatcher) {
        val viewModel = start(
            FakeFriendApi(friends = listOf(2, 3)),
            FakeFriendUserApi(users = listOf(UserDto(2, "Ala"), UserDto(3, "Bartek")))
        )

        viewModel.onRemoveFriend(2)
        advanceUntilIdle()

        assertEquals(listOf(3), viewModel.state.value.friends.map { it.id })
        assertFalse(viewModel.state.value.actionFailed)
    }

    @Test
    fun `second removal while the first is running is ignored`() = runTest(mainDispatcherRule.dispatcher) {
        val api = FakeFriendApi(friends = listOf(2, 3))
        val viewModel = start(api, FakeFriendUserApi(users = listOf(UserDto(2, "Ala"), UserDto(3, "Bartek"))))

        viewModel.onRemoveFriend(2)
        viewModel.onRemoveFriend(3)
        advanceUntilIdle()

        assertEquals(listOf(2), api.removed)
    }

    @Test
    fun `failed removal is reported`() = runTest(mainDispatcherRule.dispatcher) {
        val api = FakeFriendApi(friends = listOf(2))
        val viewModel = start(api, FakeFriendUserApi(users = listOf(UserDto(2, "Ala"))))

        api.failure = httpError(500)
        viewModel.onRemoveFriend(2)
        advanceUntilIdle()

        assertTrue(viewModel.state.value.actionFailed)
        assertEquals(listOf(2), viewModel.state.value.friends.map { it.id })
    }
}

private class FriendData(val user: UserDto, val stats: UserStatsDto?)

private fun friend(id: Int, nickname: String?, streak: Int = 0, correct: Int = 1, answers: Int = 1): FriendData {
    return FriendData(UserDto(id, nickname), UserStatsDto(streak, correct, answers))
}

private fun withoutStats(id: Int, nickname: String?): FriendData {
    return FriendData(UserDto(id, nickname), stats = null)
}

private fun TestScope.sortedIds(vararg friends: FriendData): List<Int> {
    val viewModel = start(
        FakeFriendApi(friends = friends.map { it.user.id }),
        FakeFriendUserApi(
            users = friends.map { it.user },
            stats = friends.mapNotNull { data -> data.stats?.let { data.user.id to it } }.toMap()
        )
    )
    return viewModel.state.value.friends.map { it.id }
}

@OptIn(ExperimentalCoroutinesApi::class)
private fun TestScope.start(api: FakeFriendApi, userApi: FakeFriendUserApi): FriendsViewModel {
    val viewModel = FriendsViewModel(FriendRepository(api, userApi))
    advanceUntilIdle()
    return viewModel
}
