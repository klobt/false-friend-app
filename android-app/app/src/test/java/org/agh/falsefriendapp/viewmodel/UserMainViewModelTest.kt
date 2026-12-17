package org.agh.falsefriendapp.viewmodel

import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.runTest
import org.agh.falsefriendapp.data.model.Avatar
import org.agh.falsefriendapp.data.model.ExerciseType
import org.agh.falsefriendapp.data.model.UserStats
import org.agh.falsefriendapp.ui.state.UserMainUiState
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import java.io.IOException

private val LOADED_STATE = UserMainUiState(
    nickname = "Ala",
    notificationsCount = 2,
    showProfileError = false,
    avatar = Avatar.PETS,
    stats = UserStats(currentStreak = 3, totalCorrect = 8, totalAnswers = 10),
    dueCounts = mapOf(ExerciseType.TRANSLATION to 2, ExerciseType.DEFINITION to 0, ExerciseType.MATCH to 1)
)

@OptIn(ExperimentalCoroutinesApi::class)
class UserMainViewModelTest {
    @get:Rule
    val mainDispatcherRule = MainDispatcherRule()

    private val repositories = SessionRepositories()
    private val userApi = repositories.userApi

    @Test
    fun `data loaded earlier is shown from the start`() = runTest(mainDispatcherRule.dispatcher) {
        loadEverything()

        val viewModel = createViewModel()

        assertEquals(LOADED_STATE, viewModel.state.value)
    }

    @Test
    fun `changes in the repositories reach the screen`() = runTest(mainDispatcherRule.dispatcher) {
        val viewModel = createViewModel()
        advanceUntilIdle()
        assertEquals(UserMainUiState(), viewModel.state.value)

        loadEverything()
        advanceUntilIdle()
        assertEquals(LOADED_STATE, viewModel.state.value)

        repositories.user.setNickname("Ola")
        repositories.user.setAvatar(Avatar.ROCKET)
        advanceUntilIdle()
        assertEquals(LOADED_STATE.copy(nickname = "Ola", avatar = Avatar.ROCKET), viewModel.state.value)
    }

    @Test
    fun `refresh loads everything`() = runTest(mainDispatcherRule.dispatcher) {
        val viewModel = createViewModel()

        viewModel.refresh()
        advanceUntilIdle()

        assertEquals(LOADED_STATE, viewModel.state.value)
    }

    @Test
    fun `refresh does not load the profile again`() = runTest(mainDispatcherRule.dispatcher) {
        repositories.user.loadProfile()
        val viewModel = createViewModel()

        viewModel.refresh()
        advanceUntilIdle()

        assertEquals(1, userApi.profileRequests.get())
        assertEquals(LOADED_STATE, viewModel.state.value)
    }

    @Test
    fun `profile error from login is shown without new requests`() = runTest(mainDispatcherRule.dispatcher) {
        val viewModel = createViewModelAfterFailedLogin()

        viewModel.refresh()
        advanceUntilIdle()

        assertTrue(viewModel.state.value.showProfileError)
        assertEquals(1, userApi.profileRequests.get())
        assertEquals(0, userApi.statsRequests.get())
    }

    @Test
    fun `refresh after the profile error tries again`() = runTest(mainDispatcherRule.dispatcher) {
        val viewModel = createViewModelAfterFailedLogin()
        viewModel.refresh()
        advanceUntilIdle()
        viewModel.onDismissProfileError()
        assertFalse(viewModel.state.value.showProfileError)

        userApi.onRequest = {}
        viewModel.refresh()
        advanceUntilIdle()

        assertEquals(LOADED_STATE, viewModel.state.value)
    }

    @Test
    fun `profile error is shown only once`() = runTest(mainDispatcherRule.dispatcher) {
        val viewModel = createViewModelAfterFailedLogin()
        viewModel.refresh()
        advanceUntilIdle()
        viewModel.onDismissProfileError()

        viewModel.refresh()
        advanceUntilIdle()

        assertEquals(2, userApi.profileRequests.get())
        assertFalse(viewModel.state.value.showProfileError)
    }

    @Test
    fun `failed profile does not stop the rest of the refresh`() = runTest(mainDispatcherRule.dispatcher) {
        userApi.onRequest = { throw IOException("offline") }
        val viewModel = createViewModel()

        viewModel.refresh()
        advanceUntilIdle()

        val state = viewModel.state.value
        assertTrue(state.showProfileError)
        assertNull(state.nickname)
        assertEquals(LOADED_STATE.notificationsCount, state.notificationsCount)
        assertEquals(LOADED_STATE.dueCounts, state.dueCounts)
    }

    @Test
    fun `second refresh while the first is running is ignored`() = runTest(mainDispatcherRule.dispatcher) {
        val response = CompletableDeferred<Unit>()
        userApi.onRequest = { response.await() }
        val viewModel = createViewModel()

        viewModel.refresh()
        advanceUntilIdle()
        viewModel.refresh()
        advanceUntilIdle()
        assertEquals(1, userApi.profileRequests.get())

        response.complete(Unit)
        advanceUntilIdle()
        assertEquals(1, userApi.statsRequests.get())

        viewModel.refresh()
        advanceUntilIdle()
        assertEquals(2, userApi.statsRequests.get())
    }

    private fun createViewModel(): UserMainViewModel {
        return UserMainViewModel(
            repositories.user,
            repositories.friends,
            repositories.stats,
            repositories.exercises
        )
    }

    private suspend fun createViewModelAfterFailedLogin(): UserMainViewModel {
        userApi.onRequest = { throw IOException("offline") }
        repositories.user.loadProfile()
        return createViewModel()
    }

    private suspend fun loadEverything() {
        repositories.user.loadProfile()
        repositories.friends.refreshRequestsCount()
        repositories.stats.refreshStats()
        repositories.exercises.refreshDueCounts()
    }
}
