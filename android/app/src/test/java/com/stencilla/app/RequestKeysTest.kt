package com.stencilla.app

import com.stencilla.app.data.remote.RequestKeys
import java.io.IOException
import okhttp3.MultipartBody
import okhttp3.OkHttpClient
import okhttp3.Protocol
import okhttp3.Request
import okhttp3.RequestBody
import okhttp3.RequestBody.Companion.toRequestBody
import okhttp3.Response
import okhttp3.ResponseBody.Companion.toResponseBody
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNull
import org.junit.Test

class RequestKeysTest {
    private val sent = mutableListOf<String?>()
    private var answer: Int? = 200   // null: the connection breaks
    private var meanwhile: () -> Unit = {}
    private val keys = RequestKeys()
    private val client = OkHttpClient.Builder()
        .addInterceptor { keys.proceed(it, it.request()) }
        .addInterceptor { chain ->
            sent += chain.request().header("Idempotency-Key")
            meanwhile.also { meanwhile = {} }()
            val code = answer ?: throw IOException("lost")
            Response.Builder().request(chain.request()).protocol(Protocol.HTTP_1_1).code(code).message("").body("".toResponseBody()).build()
        }
        .build()

    private fun post(body: RequestBody, code: Int?): String? {
        answer = code
        val request = Request.Builder().url("https://example.com/a").post(body).build()
        runCatching { client.newCall(request).execute().close() }
        return sent.last()
    }

    private fun form(photo: String) = MultipartBody.Builder().setType(MultipartBody.FORM)
        .addFormDataPart("image", "photo.jpg", photo.toRequestBody()).build()

    @Test
    fun `a request whose answer got lost keeps its key, also as a form`() {
        val first = post(form("shirt"), null)
        assertNotEquals(first, post(form("shoes"), null))
        assertEquals(first, post(form("shirt"), 503))
        assertEquals(first, post(form("shirt"), 200))
        assertNotEquals("answered: asking again is a new wish", first, post(form("shirt"), 200))
    }

    @Test
    fun `a double tap has one key`() {
        meanwhile = { post("a".toRequestBody(), 200) }
        post("a".toRequestBody(), 200)
        assertEquals(2, sent.size)
        assertEquals(sent[0], sent[1])
    }

    @Test
    fun `reading needs no key`() {
        client.newCall(Request.Builder().url("https://example.com/a").build()).execute().close()
        assertNull(sent.single())
    }
}
