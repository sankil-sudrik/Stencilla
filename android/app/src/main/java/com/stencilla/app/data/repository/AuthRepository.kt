package com.stencilla.app.data.repository

import android.content.Context
import android.util.Base64
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import com.stencilla.app.data.remote.ApiService
import com.stencilla.app.data.remote.dto.CodeRequest
import com.stencilla.app.data.remote.dto.EmailRequest
import com.stencilla.app.data.remote.dto.LoginRequest
import com.stencilla.app.data.remote.dto.PasswordChangeRequest
import com.stencilla.app.data.remote.dto.PasswordConfirmRequest
import com.stencilla.app.data.remote.dto.PasswordResetRequest
import com.stencilla.app.data.remote.dto.RegisterRequest
import com.stencilla.app.data.remote.dto.TokenResponse
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import retrofit2.HttpException
import retrofit2.Response
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class AuthRepository @Inject constructor(
    @ApplicationContext private val context: Context,
    private val api: ApiService,
    private val backup: ClosetBackup,
) {
    private val KEY_TOKEN = stringPreferencesKey("access_token")

    val tokenFlow: Flow<String?> = context.authDataStore.data.map { it[KEY_TOKEN] }

    /** Email of whoever is signed in; the server puts it in the token. */
    val accountFlow: Flow<String?> = tokenFlow.map { token -> token?.let(::emailIn) }

    private fun emailIn(token: String): String? = runCatching {
        val payload = String(Base64.decode(token.split(".")[1], Base64.URL_SAFE))
        Json.parseToJsonElement(payload).jsonObject["sub"]?.jsonPrimitive?.contentOrNull
    }.getOrNull()

    /** The token is stored last: with it the backup starts, and by then this phone must belong to that account. */
    private suspend fun signIn(email: String, request: suspend () -> TokenResponse) {
        backup.checkSwitch(email)
        val token = request().accessToken
        backup.prepareFor(emailIn(token) ?: email)
        context.authDataStore.edit { it[KEY_TOKEN] = token }
    }

    suspend fun login(email: String, password: String): Result<Unit> = runCatching {
        signIn(email) { api.login(LoginRequest(email = email, password = password)) }
    }

    suspend fun register(email: String, password: String, fullName: String?): Result<Unit> = runCatching {
        signIn(email) { api.register(RegisterRequest(email = email, password = password, fullName = fullName)) }
    }

    suspend fun sendResetCode(email: String): Result<Unit> = runCatching { api.sendResetCode(EmailRequest(email)).orThrow() }

    /** Also signs in here, and signs out every other device. */
    suspend fun resetPassword(email: String, code: String, new: String): Result<Unit> = runCatching {
        signIn(email) { api.resetPassword(PasswordResetRequest(email, code, new)) }
    }

    suspend fun sendEmailCode(): Result<Unit> = runCatching { api.sendEmailCode().orThrow() }

    suspend fun confirmEmail(code: String): Result<Unit> = runCatching { api.confirmEmail(CodeRequest(code)).orThrow() }

    private fun Response<Unit>.orThrow() {
        if (!isSuccessful) throw HttpException(this)
    }

    suspend fun logout() {
        context.authDataStore.edit { it.remove(KEY_TOKEN); it.remove(KEY_TIP) }
    }

    /** The server signs out every other device and answers with a new token for this one. */
    suspend fun changePassword(current: String, new: String): Result<Unit> = runCatching {
        val response = api.changePassword(PasswordChangeRequest(currentPassword = current, newPassword = new))
        context.authDataStore.edit { it[KEY_TOKEN] = response.accessToken }
    }

    /** Deletes the account on the server first; only then everything stored on this phone. */
    suspend fun deleteAccount(password: String): Result<Unit> = runCatching {
        api.deleteAccount(PasswordConfirmRequest(password)).orThrow()
        withContext(NonCancellable) {   // signing out may close the screen that asked for this
            logout()   // stops the backup
            backup.wipe(alsoPhotoFolder = true)
        }
    }
}
