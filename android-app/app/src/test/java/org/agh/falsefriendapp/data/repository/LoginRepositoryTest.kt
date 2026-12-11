package org.agh.falsefriendapp.data.repository

import kotlinx.coroutines.runBlocking
import org.agh.falsefriendapp.data.auth.LoginError
import org.agh.falsefriendapp.data.auth.TokenStore
import org.agh.falsefriendapp.data.model.network.ChangePasswordRequest
import org.agh.falsefriendapp.data.model.network.LoginRequest
import org.agh.falsefriendapp.data.model.network.RegisterRequest
import org.agh.falsefriendapp.fakes.FakeLoginApi
import org.agh.falsefriendapp.fakes.InMemoryPreferencesDataStore
import org.agh.falsefriendapp.fakes.httpError
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.IOException

private const val EMAIL = "ala@example.com"
private const val PASSWORD = "sekret"

class LoginRepositoryTest {
    @Test
    fun `successful login saves the token`() = runBlocking {
        val api = FakeLoginApi(token = "abc")
        val tokenStore = TokenStore(InMemoryPreferencesDataStore())
        val repository = LoginRepository(api, tokenStore)

        assertNull(repository.login(EMAIL, PASSWORD))

        assertEquals(listOf(LoginRequest(EMAIL, PASSWORD)), api.logins)
        assertEquals("abc", tokenStore.read())
        assertTrue(repository.hasToken())
    }

    @Test
    fun `login errors map to messages and save no token`() = runBlocking {
        val expected = mapOf(
            httpError(400) to LoginError.INVALID_CREDENTIALS,
            httpError(401) to LoginError.INVALID_CREDENTIALS,
            httpError(409) to LoginError.EMAIL_TAKEN,
            httpError(422) to LoginError.INVALID_EMAIL,
            httpError(500) to LoginError.UNKNOWN,
            IOException("offline") to LoginError.NO_CONNECTION,
            IllegalStateException("broken response") to LoginError.UNKNOWN
        )

        for ((error, result) in expected) {
            val tokenStore = TokenStore(InMemoryPreferencesDataStore())
            val repository = LoginRepository(FakeLoginApi(failure = error), tokenStore)

            assertEquals(error.toString(), result, repository.login(EMAIL, PASSWORD))
            assertNull(error.toString(), tokenStore.read())
        }
    }

    @Test
    fun `successful registration saves the token`() = runBlocking {
        val api = FakeLoginApi(token = "new")
        val tokenStore = TokenStore(InMemoryPreferencesDataStore())
        val repository = LoginRepository(api, tokenStore)

        assertNull(repository.register(EMAIL, PASSWORD))

        assertEquals(listOf(RegisterRequest(EMAIL, PASSWORD)), api.registrations)
        assertEquals("new", tokenStore.read())
    }

    @Test
    fun `taken email at registration saves no token`() = runBlocking {
        val tokenStore = TokenStore(InMemoryPreferencesDataStore())
        val repository = LoginRepository(FakeLoginApi(failure = httpError(409)), tokenStore)

        assertEquals(LoginError.EMAIL_TAKEN, repository.register(EMAIL, PASSWORD))
        assertNull(tokenStore.read())
    }

    @Test
    fun `password change sends both passwords and keeps the token`() = runBlocking {
        val api = FakeLoginApi()
        val tokenStore = TokenStore(InMemoryPreferencesDataStore())
        tokenStore.save("abc")
        val repository = LoginRepository(api, tokenStore)

        assertNull(repository.changePassword("stare", "nowe12"))

        assertEquals(listOf(ChangePasswordRequest("stare", "nowe12")), api.passwordChanges)
        assertEquals("abc", tokenStore.read())
    }

    @Test
    fun `password change errors map to messages`() = runBlocking {
        val expected = mapOf(
            httpError(400) to LoginError.INVALID_CREDENTIALS,
            IOException("offline") to LoginError.NO_CONNECTION,
            httpError(500) to LoginError.UNKNOWN
        )

        for ((error, result) in expected) {
            val repository = LoginRepository(FakeLoginApi(failure = error), TokenStore(InMemoryPreferencesDataStore()))

            assertEquals(error.toString(), result, repository.changePassword("stare", "nowe12"))
        }
    }

    @Test
    fun `logout clears the token`() = runBlocking {
        val tokenStore = TokenStore(InMemoryPreferencesDataStore())
        tokenStore.save("abc")
        val repository = LoginRepository(FakeLoginApi(), tokenStore)

        repository.logout()

        assertFalse(repository.hasToken())
    }
}
