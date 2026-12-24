package com.stencilla.app.data.repository

import android.content.Context
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import com.stencilla.app.data.local.db.StencillaDatabase
import com.stencilla.app.data.remote.ApiService
import com.stencilla.app.data.remote.dto.LoginRequest
import com.stencilla.app.data.remote.dto.PasswordChangeRequest
import com.stencilla.app.data.remote.dto.PasswordConfirmRequest
import com.stencilla.app.data.remote.dto.RegisterRequest
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.withContext
import retrofit2.HttpException
import java.io.File
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class AuthRepository @Inject constructor(
    @ApplicationContext private val context: Context,
    private val api: ApiService,
    private val db: StencillaDatabase,
) {
    private val KEY_TOKEN = stringPreferencesKey("access_token")

    val tokenFlow: Flow<String?> = context.authDataStore.data.map { it[KEY_TOKEN] }

    suspend fun login(email: String, password: String): Result<Unit> = runCatching {
        val response = api.login(LoginRequest(email = email, password = password))
        context.authDataStore.edit { it[KEY_TOKEN] = response.accessToken }
    }

    suspend fun register(email: String, password: String, fullName: String?): Result<Unit> = runCatching {
        val response = api.register(RegisterRequest(email = email, password = password, fullName = fullName))
        context.authDataStore.edit { it[KEY_TOKEN] = response.accessToken }
    }

    suspend fun logout() {
        context.authDataStore.edit { it.remove(KEY_TOKEN) }
    }

    /** The server signs out every other device and answers with a new token for this one. */
    suspend fun changePassword(current: String, new: String): Result<Unit> = runCatching {
        val response = api.changePassword(PasswordChangeRequest(currentPassword = current, newPassword = new))
        context.authDataStore.edit { it[KEY_TOKEN] = response.accessToken }
    }

    /** Deletes the account on the server first; only then everything stored on this phone. */
    suspend fun deleteAccount(password: String): Result<Unit> = runCatching {
        val response = api.deleteAccount(PasswordConfirmRequest(password))
        if (!response.isSuccessful) throw HttpException(response)
        withContext(Dispatchers.IO) {
            db.clearAllTables()
            File(context.filesDir, "wardrobe").deleteRecursively()
            File(context.filesDir, "outfits").deleteRecursively()
            File(context.cacheDir, "camera_captures").deleteRecursively()
        }
        logout()
    }
}
