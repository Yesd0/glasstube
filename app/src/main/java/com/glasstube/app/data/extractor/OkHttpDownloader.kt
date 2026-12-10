package com.glasstube.app.data.extractor

import okhttp3.ConnectionPool
import okhttp3.MediaType.Companion.toMediaTypeOrNull
import okhttp3.OkHttpClient
import okhttp3.Protocol
import okhttp3.RequestBody.Companion.toRequestBody
import org.schabi.newpipe.extractor.downloader.Downloader
import org.schabi.newpipe.extractor.downloader.Request
import org.schabi.newpipe.extractor.downloader.Response
import org.schabi.newpipe.extractor.exceptions.ReCaptchaException
import java.io.IOException
import java.util.concurrent.TimeUnit

/**
 * Shared OkHttpClient and NewPipeExtractor Downloader using HTTP/2 connection pooling
 * so stream extraction, ExoPlayer streaming, and parallel downloads reuse warm sockets.
 */
object HttpClientProvider {
    val sharedClient: OkHttpClient by lazy {
        OkHttpClient.Builder()
            .connectionPool(ConnectionPool(12, 5, TimeUnit.MINUTES))
            .protocols(listOf(Protocol.HTTP_2, Protocol.HTTP_1_1))
            .connectTimeout(15, TimeUnit.SECONDS)
            .readTimeout(25, TimeUnit.SECONDS)
            .writeTimeout(25, TimeUnit.SECONDS)
            .followRedirects(true)
            .retryOnConnectionFailure(true)
            .build()
    }
}

class OkHttpDownloader(
    val client: OkHttpClient = HttpClientProvider.sharedClient
) : Downloader() {

    @Throws(IOException::class, ReCaptchaException::class)
    override fun execute(request: Request): Response {
        val url = request.url()
        val method = request.httpMethod()
        val headers = request.headers()
        val dataToSend = request.dataToSend()

        val okRequestBuilder = okhttp3.Request.Builder().url(url)

        var hasUserAgent = false
        for ((name, values) in headers) {
            if (name.equals("User-Agent", ignoreCase = true)) {
                hasUserAgent = true
            }
            for (value in values) {
                okRequestBuilder.addHeader(name, value)
            }
        }
        if (!hasUserAgent) {
            okRequestBuilder.header("User-Agent", DEFAULT_USER_AGENT)
        }

        val requiresBody = method.equals("POST", ignoreCase = true) ||
            method.equals("PUT", ignoreCase = true) ||
            method.equals("PATCH", ignoreCase = true)

        if (requiresBody) {
            val contentType = headers["Content-Type"]?.firstOrNull()?.toMediaTypeOrNull()
            val body = (dataToSend ?: ByteArray(0)).toRequestBody(contentType)
            okRequestBuilder.method(method, body)
        } else {
            okRequestBuilder.method(method, null)
        }

        return client.newCall(okRequestBuilder.build()).execute().use { response ->
            if (response.code == 429) {
                throw ReCaptchaException("reCAPTCHA challenge or rate limit encountered", url)
            }
            val bodyString = response.body.string()
            Response(
                response.code,
                response.message,
                response.headers.toMultimap(),
                bodyString,
                response.request.url.toString()
            )
        }
    }

    companion object {
        const val DEFAULT_USER_AGENT =
            "Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 " +
                "(KHTML, like Gecko) Chrome/131.0.0.0 Safari/537.36"
    }
}
