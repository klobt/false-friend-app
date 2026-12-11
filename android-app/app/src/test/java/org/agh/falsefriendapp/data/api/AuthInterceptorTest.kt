package org.agh.falsefriendapp.data.api

import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import okhttp3.Interceptor
import okhttp3.OkHttpClient
import okhttp3.Protocol
import okhttp3.Request
import okhttp3.Response
import okhttp3.ResponseBody.Companion.toResponseBody
import org.agh.falsefriendapp.data.auth.SessionEvents
import org.agh.falsefriendapp.data.auth.TokenStore
import org.agh.falsefriendapp.fakes.InMemoryPreferencesDataStore
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import java.util.concurrent.CopyOnWriteArrayList

private const val TOKEN = "abc"

class AuthInterceptorTest {
    private val tokenStore = TokenStore(InMemoryPreferencesDataStore())
    private val sessionEvents = SessionEvents()
    private val server = StubServer()
    private val client = OkHttpClient.Builder()
        .addInterceptor(AuthInterceptor(tokenStore, sessionEvents))
        .addInterceptor(server)
        .build()
    private val logouts = CopyOnWriteArrayList<Unit>()
    private lateinit var logoutCollector: Job

    @Before
    fun setUp() {
        logoutCollector = CoroutineScope(Dispatchers.Unconfined).launch {
            sessionEvents.forcedLogout.collect { logouts += it }
        }
    }

    @After
    fun tearDown() {
        logoutCollector.cancel()
    }

    @Test
    fun `saved token is added to requests`() {
        saveToken()

        val request = call("users/me")

        assertEquals("Bearer $TOKEN", request.header("Authorization"))
    }

    @Test
    fun `requests go without the header when there is no token`() {
        val request = call("users/me")

        assertNull(request.header("Authorization"))
    }

    @Test
    fun `login, registration and verification go without the token`() {
        saveToken()

        for (path in listOf("auth/login", "auth/register", "auth/verify-email")) {
            assertNull(path, call(path).header("Authorization"))
        }
    }

    @Test
    fun `password change is sent with the token`() {
        saveToken()

        val request = call("auth/password")

        assertEquals("Bearer $TOKEN", request.header("Authorization"))
    }

    @Test
    fun `401 with a saved token logs out`() {
        saveToken()

        call("users/me", code = 401)

        assertNull(readToken())
        assertEquals(1, logouts.size)
    }

    @Test
    fun `401 from login does not log out`() {
        saveToken()

        call("auth/login", code = 401)

        assertEquals(TOKEN, readToken())
        assertTrue(logouts.isEmpty())
    }

    @Test
    fun `401 without a token does not log out`() {
        call("users/me", code = 401)

        assertTrue(logouts.isEmpty())
    }

    @Test
    fun `other errors do not log out`() {
        saveToken()

        call("users/me", code = 403)
        call("users/me", code = 500)

        assertEquals(TOKEN, readToken())
        assertTrue(logouts.isEmpty())
    }

    private fun call(path: String, code: Int = 200): Request {
        server.code = code
        client.newCall(Request.Builder().url("http://localhost/$path").build()).execute().close()
        return server.requests.last()
    }

    private fun saveToken() {
        runBlocking { tokenStore.save(TOKEN) }
    }

    private fun readToken(): String? {
        return runBlocking { tokenStore.read() }
    }
}

private class StubServer : Interceptor {
    var code = 200
    val requests = CopyOnWriteArrayList<Request>()

    override fun intercept(chain: Interceptor.Chain): Response {
        requests += chain.request()
        return Response.Builder()
            .request(chain.request())
            .protocol(Protocol.HTTP_1_1)
            .code(code)
            .message("stub")
            .body("{}".toResponseBody())
            .build()
    }
}
