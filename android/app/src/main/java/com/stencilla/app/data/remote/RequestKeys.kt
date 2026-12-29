package com.stencilla.app.data.remote

import java.io.IOException
import java.util.UUID
import okhttp3.Interceptor
import okhttp3.MultipartBody
import okhttp3.Request
import okhttp3.Response
import okio.HashingSink
import okio.blackholeSink
import okio.buffer

/**
 * Gives every POST a key, so the server does it only once. The same request gets the same key while the first one is still
 * running or after its answer got lost: a double tap, a resend, "Try again". After an answer the next one gets a new key,
 * because asking for another outfit is a new wish.
 */
class RequestKeys {
    private val open = object : LinkedHashMap<String, String>() {
        override fun removeEldestEntry(eldest: MutableMap.MutableEntry<String, String>) = size > 50
    }

    @Throws(IOException::class)
    fun proceed(chain: Interceptor.Chain, request: Request): Response {
        val content = contentOf(request) ?: return chain.proceed(request)
        val key = synchronized(open) { open.getOrPut(content) { UUID.randomUUID().toString() } }
        val response = chain.proceed(request.newBuilder().header("Idempotency-Key", key).build())
        if (response.code < 500) synchronized(open) { if (open[content] == key) open.remove(content) }
        return response
    }

    private fun contentOf(request: Request): String? {
        val body = request.body
        if (request.method != "POST" || body == null || body.isOneShot()) return null
        val hash = HashingSink.sha256(blackholeSink())
        hash.buffer().use { sink ->
            sink.writeUtf8("${request.header("Authorization")}\n${request.url}\n")
            // the line between the parts of a form is different every time
            if (body is MultipartBody) body.parts.forEach { sink.writeUtf8("\n${it.headers}\n"); it.body.writeTo(sink) } else body.writeTo(sink)
        }
        return hash.hash.hex()
    }
}
