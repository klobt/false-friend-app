package org.agh.falsefriendapp.viewmodel

import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.runTest
import org.agh.falsefriendapp.data.api.UserApi
import org.agh.falsefriendapp.data.auth.LoginError
import org.agh.falsefriendapp.data.auth.TokenStore
import org.agh.falsefriendapp.data.model.Avatar
import org.agh.falsefriendapp.data.model.ThemeMode
import org.agh.falsefriendapp.data.model.network.ChangePasswordRequest
import org.agh.falsefriendapp.data.model.network.ExerciseTypeStatsDto
import org.agh.falsefriendapp.data.model.network.NicknameRequest
import org.agh.falsefriendapp.data.model.network.PublicDataDto
import org.agh.falsefriendapp.data.model.network.PublicDataRequest
import org.agh.falsefriendapp.data.model.network.UserDto
import org.agh.falsefriendapp.data.model.network.UserStatsDto
import org.agh.falsefriendapp.data.model.network.WordsResponse
import org.agh.falsefriendapp.data.repository.LoginRepository
import org.agh.falsefriendapp.data.repository.UserRepository
import org.agh.falsefriendapp.data.settings.SettingsStore
import org.agh.falsefriendapp.fakes.FakeLoginApi
import org.agh.falsefriendapp.fakes.InMemoryPreferencesDataStore
import org.agh.falsefriendapp.fakes.httpError
import org.agh.falsefriendapp.ui.state.PasswordChangeUiState
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import java.io.IOException
import java.util.concurrent.CopyOnWriteArrayList

@OptIn(ExperimentalCoroutinesApi::class)
class SettingsViewModelTest {
    @get:Rule
    val mainDispatcherRule = MainDispatcherRule()

    @Test
    fun `profile from the repository is shown`() = runTest(mainDispatcherRule.dispatcher) {
        val state = start().viewModel.state.value

        assertEquals("Ala", state.nickname)
        assertEquals(Avatar.PETS, state.avatar)
        assertTrue(state.isProfileLoaded)
    }

    @Test
    fun `editing starts from the current nickname`() = runTest(mainDispatcherRule.dispatcher) {
        val viewModel = start().viewModel

        viewModel.onEditNickname()

        assertTrue(viewModel.state.value.isEditingNickname)
        assertEquals("Ala", viewModel.state.value.nicknameInput)
    }

    @Test
    fun `nickname is limited to 32 characters`() = runTest(mainDispatcherRule.dispatcher) {
        val viewModel = start().viewModel

        viewModel.onNicknameChange("a".repeat(40))

        assertEquals(32, viewModel.state.value.nicknameInput.length)
    }

    @Test
    fun `nickname is saved without surrounding spaces and editing closes`() =
        runTest(mainDispatcherRule.dispatcher) {
            val settings = start()
            val viewModel = settings.viewModel
            viewModel.onEditNickname()
            viewModel.onNicknameChange("  Bartek  ")

            viewModel.onSaveNickname()
            assertTrue(viewModel.state.value.isSaving)
            advanceUntilIdle()

            val state = viewModel.state.value
            assertEquals(listOf("Bartek"), settings.userApi.nicknames)
            assertEquals("Bartek", state.nickname)
            assertFalse(state.isEditingNickname)
            assertFalse(state.isSaving)
            assertFalse(state.saveFailed)
        }

    @Test
    fun `failed nickname save keeps editing open`() = runTest(mainDispatcherRule.dispatcher) {
        val settings = start()
        val viewModel = settings.viewModel
        settings.userApi.failure = IOException("offline")
        viewModel.onEditNickname()
        viewModel.onNicknameChange("Bartek")

        viewModel.onSaveNickname()
        advanceUntilIdle()

        val state = viewModel.state.value
        assertTrue(state.saveFailed)
        assertTrue(state.isEditingNickname)
        assertFalse(state.isSaving)
        assertEquals("Ala", state.nickname)
    }

    @Test
    fun `blank nickname is not saved`() = runTest(mainDispatcherRule.dispatcher) {
        val settings = start()
        settings.viewModel.onEditNickname()
        settings.viewModel.onNicknameChange("   ")

        settings.viewModel.onSaveNickname()
        advanceUntilIdle()

        assertTrue(settings.userApi.nicknames.isEmpty())
    }

    @Test
    fun `choosing the current avatar saves nothing`() = runTest(mainDispatcherRule.dispatcher) {
        val settings = start()

        settings.viewModel.onAvatarSelected(Avatar.PETS)
        advanceUntilIdle()

        assertTrue(settings.userApi.avatars.isEmpty())
    }

    @Test
    fun `second avatar while the first is saving is ignored`() = runTest(mainDispatcherRule.dispatcher) {
        val settings = start()

        settings.viewModel.onAvatarSelected(Avatar.MUSIC)
        settings.viewModel.onAvatarSelected(Avatar.GAMES)
        advanceUntilIdle()

        assertEquals(listOf("music"), settings.userApi.avatars)
        assertEquals(Avatar.MUSIC, settings.viewModel.state.value.avatar)
        assertFalse(settings.viewModel.state.value.avatarSaveFailed)
    }

    @Test
    fun `failed avatar save is reported`() = runTest(mainDispatcherRule.dispatcher) {
        val settings = start()
        settings.userApi.failure = IOException("offline")

        settings.viewModel.onAvatarSelected(Avatar.MUSIC)
        advanceUntilIdle()

        assertTrue(settings.viewModel.state.value.avatarSaveFailed)
        assertEquals(Avatar.PETS, settings.viewModel.state.value.avatar)
    }

    @Test
    fun `password change waits for a valid form`() = runTest(mainDispatcherRule.dispatcher) {
        val settings = start()
        val viewModel = settings.viewModel
        viewModel.onEditPassword()
        val invalidForms = listOf(
            listOf("", "nowe12", "nowe12"),
            listOf("stare", "abc", "abc"),
            listOf("stare", "a".repeat(25), "a".repeat(25)),
            listOf("stare", "stare", "stare"),
            listOf("stare", "nowe12", "nowe13")
        )

        for ((current, new, repeat) in invalidForms) {
            viewModel.fillPassword(current, new, repeat)
            viewModel.onSavePassword()
            advanceUntilIdle()
        }

        assertTrue(settings.loginApi.passwordChanges.isEmpty())
        assertFalse(viewModel.state.value.passwordChange!!.isSaving)
    }

    @Test
    fun `successful password change closes the dialog and confirms`() = runTest(mainDispatcherRule.dispatcher) {
        val settings = start()
        val viewModel = settings.viewModel
        viewModel.onEditPassword()
        viewModel.fillPassword("stare", "nowe12", "nowe12")

        viewModel.onSavePassword()
        assertTrue(viewModel.state.value.passwordChange!!.isSaving)
        viewModel.onSavePassword()
        advanceUntilIdle()

        assertNull(viewModel.state.value.passwordChange)
        assertTrue(viewModel.state.value.passwordChanged)
        assertEquals(listOf(ChangePasswordRequest("stare", "nowe12")), settings.loginApi.passwordChanges)
    }

    @Test
    fun `wrong current password keeps the dialog open with an error`() = runTest(mainDispatcherRule.dispatcher) {
        val settings = start()
        val viewModel = settings.viewModel
        settings.loginApi.failure = httpError(400)
        viewModel.onEditPassword()
        viewModel.fillPassword("zle", "nowe12", "nowe12")

        viewModel.onSavePassword()
        advanceUntilIdle()

        val passwordChange = viewModel.state.value.passwordChange!!
        assertEquals(LoginError.INVALID_CREDENTIALS, passwordChange.error)
        assertFalse(passwordChange.isSaving)
        assertFalse(viewModel.state.value.passwordChanged)

        viewModel.onCurrentPasswordChange("stare")
        assertNull(viewModel.state.value.passwordChange!!.error)
    }

    @Test
    fun `opening the dialog again starts from an empty form`() = runTest(mainDispatcherRule.dispatcher) {
        val viewModel = start().viewModel
        viewModel.onEditPassword()
        viewModel.fillPassword("stare", "nowe12", "nowe12")
        viewModel.onSavePassword()
        advanceUntilIdle()

        viewModel.onEditPassword()

        assertEquals(PasswordChangeUiState(), viewModel.state.value.passwordChange)
        assertFalse(viewModel.state.value.passwordChanged)
    }

    @Test
    fun `typing after closing the dialog changes nothing`() = runTest(mainDispatcherRule.dispatcher) {
        val viewModel = start().viewModel
        viewModel.onEditPassword()

        viewModel.onDismissPassword()
        viewModel.onNewPasswordChange("nowe12")

        assertNull(viewModel.state.value.passwordChange)
    }

    @Test
    fun `chosen theme is saved`() = runTest(mainDispatcherRule.dispatcher) {
        val settings = start()

        assertEquals(ThemeMode.LIGHT, settings.viewModel.state.value.themeMode)

        settings.viewModel.onThemeSelected(ThemeMode.DARK)
        advanceUntilIdle()

        assertEquals(ThemeMode.DARK, settings.settingsStore.themeMode.first())
        assertEquals(ThemeMode.DARK, settings.viewModel.state.value.themeMode)
    }
}

private class Settings(
    val viewModel: SettingsViewModel,
    val userApi: FakeSettingsUserApi,
    val loginApi: FakeLoginApi,
    val settingsStore: SettingsStore
)

@OptIn(ExperimentalCoroutinesApi::class)
private suspend fun TestScope.start(): Settings {
    val userApi = FakeSettingsUserApi()
    val userRepository = UserRepository(userApi)
    userRepository.loadProfile()
    val loginApi = FakeLoginApi()
    val settingsStore = SettingsStore(InMemoryPreferencesDataStore())
    val viewModel = SettingsViewModel(
        userRepository,
        LoginRepository(loginApi, TokenStore(InMemoryPreferencesDataStore())),
        settingsStore
    )
    advanceUntilIdle()
    return Settings(viewModel, userApi, loginApi, settingsStore)
}

private fun SettingsViewModel.fillPassword(current: String, new: String, repeat: String) {
    onCurrentPasswordChange(current)
    onNewPasswordChange(new)
    onRepeatPasswordChange(repeat)
}

private class FakeSettingsUserApi : UserApi {
    var failure: Exception? = null
    val nicknames = CopyOnWriteArrayList<String>()
    val avatars = CopyOnWriteArrayList<String?>()

    override suspend fun getMe(): UserDto {
        return UserDto(id = 7, nickname = "Ala", publicData = PublicDataDto(avatar = "pets"))
    }

    override suspend fun setNickname(body: NicknameRequest) {
        nicknames += body.nickname
        failure?.let { throw it }
    }

    override suspend fun setPublicData(body: PublicDataRequest) {
        avatars += body.data.avatar
        failure?.let { throw it }
    }

    override suspend fun getUser(userId: Int): UserDto = notUsedInSettingsTests()
    override suspend fun getStats(): UserStatsDto = notUsedInSettingsTests()
    override suspend fun getUserStats(userId: Int): UserStatsDto = notUsedInSettingsTests()
    override suspend fun getWords(): WordsResponse = notUsedInSettingsTests()
    override suspend fun getStatsByType(): List<ExerciseTypeStatsDto> = notUsedInSettingsTests()
    override suspend fun getUserStatsByType(userId: Int): List<ExerciseTypeStatsDto> = notUsedInSettingsTests()
}

private fun notUsedInSettingsTests(): Nothing {
    throw UnsupportedOperationException("Not used in settings tests")
}
