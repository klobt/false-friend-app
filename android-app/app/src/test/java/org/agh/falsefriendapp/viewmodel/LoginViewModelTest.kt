package org.agh.falsefriendapp.viewmodel

import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.runTest
import org.agh.falsefriendapp.data.auth.LoginError
import org.agh.falsefriendapp.data.auth.TokenStore
import org.agh.falsefriendapp.data.model.ExerciseType
import org.agh.falsefriendapp.data.model.UserStats
import org.agh.falsefriendapp.data.model.network.LoginRequest
import org.agh.falsefriendapp.data.model.network.RegisterRequest
import org.agh.falsefriendapp.data.repository.LoginRepository
import org.agh.falsefriendapp.fakes.FakeFriendApi
import org.agh.falsefriendapp.fakes.FakeLoginApi
import org.agh.falsefriendapp.fakes.InMemoryPreferencesDataStore
import org.agh.falsefriendapp.fakes.httpError
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import java.io.IOException

private const val EMAIL = "ala@example.com"
private const val PASSWORD = "sekret"

@OptIn(ExperimentalCoroutinesApi::class)
class LoginViewModelTest {
    @get:Rule
    val mainDispatcherRule = MainDispatcherRule()

    private val loginApi = FakeLoginApi()
    private val tokenStore = TokenStore(InMemoryPreferencesDataStore())

    @Test
    fun `without a token the login form is shown`() = runTest(mainDispatcherRule.dispatcher) {
        val repositories = SessionRepositories()
        val viewModel = createViewModel(repositories)
        assertTrue(viewModel.state.value.isCheckingSession)

        advanceUntilIdle()

        assertFalse(viewModel.state.value.isCheckingSession)
        assertFalse(viewModel.state.value.isLoggedIn)
        assertEquals(0, repositories.userApi.profileRequests.get())
    }

    @Test
    fun `saved token logs in and loads the session data`() = runTest(mainDispatcherRule.dispatcher) {
        tokenStore.save("abc")
        val repositories = SessionRepositories()

        val viewModel = createViewModel(repositories)
        advanceUntilIdle()

        assertFalse(viewModel.state.value.isCheckingSession)
        assertTrue(viewModel.state.value.isLoggedIn)
        assertSessionLoaded(repositories)
        assertTrue(loginApi.logins.isEmpty())
    }

    @Test
    fun `expired token leaves the user on the login form`() = runTest(mainDispatcherRule.dispatcher) {
        tokenStore.save("expired")
        val repositories = SessionRepositories()
        repositories.userApi.onRequest = {
            tokenStore.clear()
            throw httpError(401)
        }

        val viewModel = createViewModel(repositories)
        advanceUntilIdle()

        assertFalse(viewModel.state.value.isCheckingSession)
        assertFalse(viewModel.state.value.isLoggedIn)
    }

    @Test
    fun `saved token logs in without a connection`() = runTest(mainDispatcherRule.dispatcher) {
        tokenStore.save("abc")
        val offline = IOException("offline")
        val repositories = SessionRepositories(
            friendApi = FakeFriendApi(failure = offline),
            exerciseApi = FakeExerciseApi(failure = offline)
        )
        repositories.userApi.onRequest = { throw offline }

        val viewModel = createViewModel(repositories)
        advanceUntilIdle()

        assertFalse(viewModel.state.value.isCheckingSession)
        assertTrue(viewModel.state.value.isLoggedIn)
    }

    @Test
    fun `login sends the trimmed email and loads the session data`() = runTest(mainDispatcherRule.dispatcher) {
        val repositories = SessionRepositories()
        val viewModel = createViewModel(repositories)
        advanceUntilIdle()
        viewModel.fillForm(email = "  $EMAIL ")

        viewModel.onSubmit()
        assertTrue(viewModel.state.value.isLoading)
        assertFalse(viewModel.state.value.isLoggedIn)
        advanceUntilIdle()

        assertEquals(listOf(LoginRequest(EMAIL, PASSWORD)), loginApi.logins)
        assertTrue(loginApi.registrations.isEmpty())
        assertFalse(viewModel.state.value.isLoading)
        assertNull(viewModel.state.value.error)
        assertTrue(viewModel.state.value.isLoggedIn)
        assertSessionLoaded(repositories)
    }

    @Test
    fun `registration creates an account and logs in`() = runTest(mainDispatcherRule.dispatcher) {
        val repositories = SessionRepositories()
        val viewModel = createViewModel(repositories)
        advanceUntilIdle()
        viewModel.onModeChange(isLoginMode = false)
        viewModel.fillForm(email = "  $EMAIL ", repeat = PASSWORD)

        viewModel.onSubmit()
        advanceUntilIdle()

        assertEquals(listOf(RegisterRequest(EMAIL, PASSWORD)), loginApi.registrations)
        assertTrue(loginApi.logins.isEmpty())
        assertTrue(viewModel.state.value.isLoggedIn)
        assertSessionLoaded(repositories)
    }

    @Test
    fun `failed login shows the error and can be retried`() = runTest(mainDispatcherRule.dispatcher) {
        loginApi.failure = httpError(401)
        val repositories = SessionRepositories()
        val viewModel = createViewModel(repositories)
        advanceUntilIdle()
        viewModel.fillForm()

        viewModel.onSubmit()
        advanceUntilIdle()

        assertEquals(LoginError.INVALID_CREDENTIALS, viewModel.state.value.error)
        assertFalse(viewModel.state.value.isLoading)
        assertFalse(viewModel.state.value.isLoggedIn)
        assertEquals(0, repositories.userApi.profileRequests.get())

        loginApi.failure = null
        viewModel.onSubmit()
        assertNull(viewModel.state.value.error)
        advanceUntilIdle()

        assertTrue(viewModel.state.value.isLoggedIn)
    }

    @Test
    fun `every change in the form hides the error`() = runTest(mainDispatcherRule.dispatcher) {
        loginApi.failure = httpError(401)
        val viewModel = createViewModel()
        advanceUntilIdle()
        val changes = mapOf<String, () -> Unit>(
            "email" to { viewModel.onEmailChange(EMAIL) },
            "password" to { viewModel.onPasswordChange(PASSWORD) },
            "repeated password" to { viewModel.onPasswordRepeatChange(PASSWORD) },
            "mode" to { viewModel.onModeChange(isLoginMode = false) }
        )

        for ((field, change) in changes) {
            viewModel.fillForm()
            viewModel.onSubmit()
            advanceUntilIdle()
            assertEquals(field, LoginError.INVALID_CREDENTIALS, viewModel.state.value.error)

            change()

            assertNull(field, viewModel.state.value.error)
        }
    }

    @Test
    fun `second submit while the first is running is ignored`() = runTest(mainDispatcherRule.dispatcher) {
        val viewModel = createViewModel()
        advanceUntilIdle()
        viewModel.fillForm()

        viewModel.onSubmit()
        viewModel.onSubmit()
        advanceUntilIdle()

        assertEquals(1, loginApi.logins.size)
    }

    @Test
    fun `invalid login form is not sent`() = runTest(mainDispatcherRule.dispatcher) {
        val viewModel = createViewModel()
        advanceUntilIdle()
        val forms = listOf(
            "" to PASSWORD,
            "ala" to PASSWORD,
            "ala@example" to PASSWORD,
            "ala kot@example.com" to PASSWORD,
            EMAIL to "",
            EMAIL to "   ",
            EMAIL to "a".repeat(25)
        )

        for ((email, password) in forms) {
            viewModel.fillForm(email, password)
            viewModel.onSubmit()
            assertFalse("$email / $password", viewModel.state.value.isLoading)
        }
        advanceUntilIdle()

        assertTrue(loginApi.logins.isEmpty())
    }

    @Test
    fun `registration checks the password length and the repeated password`() =
        runTest(mainDispatcherRule.dispatcher) {
            val viewModel = createViewModel()
            advanceUntilIdle()
            viewModel.onModeChange(isLoginMode = false)

            viewModel.fillForm(password = "abc", repeat = "abc")
            assertFalse(viewModel.state.value.canSubmit())
            viewModel.fillForm(password = "abcd", repeat = "abcd")
            assertTrue(viewModel.state.value.canSubmit())
            viewModel.fillForm(password = "a".repeat(24), repeat = "a".repeat(24))
            assertTrue(viewModel.state.value.canSubmit())
            viewModel.fillForm(password = "a".repeat(25), repeat = "a".repeat(25))
            assertFalse(viewModel.state.value.canSubmit())

            viewModel.fillForm(password = PASSWORD, repeat = "inne")
            viewModel.onSubmit()
            advanceUntilIdle()
            assertTrue(loginApi.registrations.isEmpty())
        }

    private fun createViewModel(repositories: SessionRepositories = SessionRepositories()): LoginViewModel {
        return LoginViewModel(
            LoginRepository(loginApi, tokenStore),
            repositories.user,
            repositories.friends,
            repositories.stats,
            repositories.exercises
        )
    }
}

private fun LoginViewModel.fillForm(email: String = EMAIL, password: String = PASSWORD, repeat: String = "") {
    onEmailChange(email)
    onPasswordChange(password)
    onPasswordRepeatChange(repeat)
}

private fun assertSessionLoaded(repositories: SessionRepositories) {
    assertEquals("Ala", repositories.user.profile.value?.nickname)
    assertEquals(2, repositories.friends.requestsCount.value)
    assertEquals(UserStats(currentStreak = 3, totalCorrect = 8, totalAnswers = 10), repositories.stats.stats.value)
    assertEquals(
        mapOf(ExerciseType.TRANSLATION to 2, ExerciseType.DEFINITION to 0, ExerciseType.MATCH to 1),
        repositories.exercises.dueCounts.value
    )
}
