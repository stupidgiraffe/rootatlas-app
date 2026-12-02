package com.vythera.modex.core.net

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.Cache
import okhttp3.OkHttpClient
import okhttp3.Request
import java.io.File
import java.io.IOException
import java.util.concurrent.TimeUnit

/**
 * Thin OkHttp wrapper shared by every [com.vythera.modex.data.source.ModuleSource].
 *
 * Scraping the catalog means a couple of hundred small GETs against hosts that
 * all send validators, so the on-disk HTTP cache does most of the heavy
 * lifting: a refresh that finds nothing changed costs a handful of 304s
 * instead of re-downloading every module.prop.
 */
class Http(cacheDir: File) {

    private val client: OkHttpClient = OkHttpClient.Builder()
        .cache(Cache(File(cacheDir, "http"), MAX_CACHE_BYTES))
        .connectTimeout(20, TimeUnit.SECONDS)
        .readTimeout(30, TimeUnit.SECONDS)
        .callTimeout(60, TimeUnit.SECONDS)
        .retryOnConnectionFailure(true)
        .build()

    /** GETs [url] as text, throwing [HttpException] on any non-2xx response. */
    suspend fun getText(url: String, headers: Map<String, String> = emptyMap()): String =
        withContext(Dispatchers.IO) {
            val builder = Request.Builder().url(url).header("User-Agent", USER_AGENT)
            headers.forEach { (k, v) -> builder.header(k, v) }
            client.newCall(builder.build()).execute().use { response ->
                val body = response.body?.string()
                if (!response.isSuccessful) {
                    throw HttpException(response.code, "GET $url failed: HTTP ${response.code}")
                }
                body ?: throw HttpException(response.code, "GET $url returned an empty body")
            }
        }

    /**
     * GETs [url], returning null instead of throwing.
     *
     * Used for best-effort enrichment (module.prop, updateJson, READMEs) where
     * one dead link should never fail a whole catalog sync.
     */
    suspend fun getTextOrNull(url: String, headers: Map<String, String> = emptyMap()): String? =
        try {
            getText(url, headers)
        } catch (e: HttpException) {
            null
        } catch (e: IOException) {
            null
        }

    /**
     * GET returning status and headers as well as the body.
     *
     * The GitHub sources need this: their rate limits are only legible from
     * `x-ratelimit-remaining` and `x-ratelimit-reset`, and a crawl that ignores
     * them gets 403d halfway through and loses the whole sync.
     */
    suspend fun get(url: String, headers: Map<String, String> = emptyMap()): HttpResult =
        withContext(Dispatchers.IO) {
            val builder = Request.Builder().url(url).header("User-Agent", USER_AGENT)
            headers.forEach { (k, v) -> builder.header(k, v) }
            try {
                client.newCall(builder.build()).execute().use { response ->
                    HttpResult(
                        code = response.code,
                        body = response.body?.string(),
                        headers = response.headers.toMultimap()
                            .mapValues { it.value.firstOrNull().orEmpty() },
                    )
                }
            } catch (e: IOException) {
                HttpResult(code = -1, body = null, headers = emptyMap(), error = e.message)
            }
        }

    /**
     * Streams [url] to [target], reporting bytes read against the total.
     *
     * Written by hand rather than handed to DownloadManager because the install
     * path needs the file at a path it can pass to `su` — DownloadManager drops
     * it in shared storage, which a root shell can read but which also leaves a
     * stray copy in the user's Downloads for something they only ever wanted
     * installed.
     *
     * A content length of -1 (chunked responses, which GitHub redirects often
     * are) reports a total of 0; callers show an indeterminate bar for that.
     */
    suspend fun download(
        url: String,
        target: File,
        onProgress: (read: Long, total: Long) -> Unit = { _, _ -> },
    ): Boolean = withContext(Dispatchers.IO) {
        val request = Request.Builder().url(url).header("User-Agent", USER_AGENT).build()
        try {
            client.newCall(request).execute().use { response ->
                val body = response.body ?: return@withContext false
                if (!response.isSuccessful) return@withContext false

                val total = body.contentLength().coerceAtLeast(0L)
                target.parentFile?.mkdirs()

                body.byteStream().use { input ->
                    target.outputStream().use { output ->
                        val buffer = ByteArray(DOWNLOAD_BUFFER)
                        var read = 0L
                        var lastReported = 0L
                        while (true) {
                            val count = input.read(buffer)
                            if (count == -1) break
                            output.write(buffer, 0, count)
                            read += count
                            // Reporting every chunk would push a state update
                            // per 32KB and swamp recomposition.
                            if (read - lastReported >= PROGRESS_STEP || read == total) {
                                lastReported = read
                                onProgress(read, total)
                            }
                        }
                        onProgress(read, total)
                    }
                }
                true
            }
        } catch (e: IOException) {
            runCatching { target.delete() }
            false
        }
    }

    /** Forces the next sync to re-validate everything rather than serve from cache. */
    fun evictCache() {
        runCatching { client.cache?.evictAll() }
    }

    fun cacheSizeBytes(): Long = runCatching { client.cache?.size() ?: 0L }.getOrDefault(0L)

    private companion object {
        const val MAX_CACHE_BYTES = 48L * 1024 * 1024
        const val USER_AGENT = "Modex/1.0 (Android; +https://github.com/NikhilKain/Modex)"
        const val DOWNLOAD_BUFFER = 32 * 1024
        const val PROGRESS_STEP = 256L * 1024
    }
}

class HttpException(val code: Int, message: String) : IOException(message)

data class HttpResult(
    val code: Int,
    val body: String?,
    val headers: Map<String, String> = emptyMap(),
    val error: String? = null,
) {
    val ok: Boolean get() = code in 200..299 && body != null

    /** Requests left in the current window, when the server says. */
    val rateRemaining: Int? get() = headers["x-ratelimit-remaining"]?.toIntOrNull()

    /** Epoch seconds at which the window resets. */
    val rateResetAt: Long? get() = headers["x-ratelimit-reset"]?.toLongOrNull()

    /**
     * GitHub answers an exhausted limit with 403 (core) or 429 (secondary), and
     * only the remaining-count header distinguishes that from a real refusal.
     */
    val rateLimited: Boolean
        get() = (code == 403 || code == 429) && (rateRemaining == 0 || headers.containsKey("retry-after"))
}
