package com.stencilla.app.util

import kotlinx.serialization.json.Json
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import retrofit2.HttpException

object ApiErrorParser {
    fun parse(throwable: Throwable): String {
        return when (throwable) {
            is HttpException -> {
                val code = throwable.code()
                when (code) {
                    403, 409, 429, 502, 503 -> serverMessage(throwable) ?: general(code)
                    else -> general(code)
                }
            }
            is java.net.SocketTimeoutException -> "Request timed out. Check your connection."
            is java.net.UnknownHostException  -> "No internet connection."
            is java.io.IOException            -> "No connection to the server. Check your internet and try again."
            else -> throwable.message ?: "Something went wrong."
        }
    }

    private fun general(code: Int): String = when (code) {
        400 -> "Invalid request. Please check your input."
        401 -> "Session expired. Please sign in again."
        402 -> "Subscription required."
        403 -> "Access denied."
        404 -> "Not found."
        413 -> "Image too large. Please use an image under 10 MB."
        415 -> "Unsupported image format. Use JPEG, PNG or WebP."
        422 -> "Some values are not valid. Please check them."
        429 -> "Too many requests. Please wait a moment."
        500 -> "Server error. Please try again later."
        502, 503 -> "This did not work just now. Please try again in a minute."
        else -> "Request failed ($code)."
    }

    /** The backend explains these cases itself; the hosting provider's own error pages are not JSON. */
    private fun serverMessage(e: HttpException): String? = runCatching {
        Json.parseToJsonElement(e.response()!!.errorBody()!!.string()).jsonObject.getValue("detail").jsonPrimitive.content
    }.getOrNull()

    fun messageFor(throwable: Throwable): String = parse(throwable)
}
