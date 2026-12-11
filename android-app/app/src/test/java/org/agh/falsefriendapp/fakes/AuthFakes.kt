package org.agh.falsefriendapp.fakes

import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.emptyPreferences
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import org.agh.falsefriendapp.data.api.LoginApi
import org.agh.falsefriendapp.data.model.network.ChangePasswordRequest
import org.agh.falsefriendapp.data.model.network.LoginRequest
import org.agh.falsefriendapp.data.model.network.RegisterRequest
import org.agh.falsefriendapp.data.model.network.TokenResponse
import java.util.concurrent.CopyOnWriteArrayList

// DataStore na plikach nie nadpisuje pliku na Windows i odzywa się z wątku IO po końcu testu
class InMemoryPreferencesDataStore : DataStore<Preferences> {
    private val preferences = MutableStateFlow(emptyPreferences())

    override val data: Flow<Preferences> = preferences

    override suspend fun updateData(transform: suspend (t: Preferences) -> Preferences): Preferences {
        val updated = transform(preferences.value)
        preferences.value = updated
        return updated
    }
}

class FakeLoginApi(
    private val token: String = "abc",
    var failure: Exception? = null
) : LoginApi {
    val logins = CopyOnWriteArrayList<LoginRequest>()
    val registrations = CopyOnWriteArrayList<RegisterRequest>()
    val passwordChanges = CopyOnWriteArrayList<ChangePasswordRequest>()

    override suspend fun login(body: LoginRequest): TokenResponse {
        logins += body
        failure?.let { throw it }
        return TokenResponse(token)
    }

    override suspend fun register(body: RegisterRequest): TokenResponse {
        registrations += body
        failure?.let { throw it }
        return TokenResponse(token)
    }

    override suspend fun changePassword(body: ChangePasswordRequest) {
        passwordChanges += body
        failure?.let { throw it }
    }
}
