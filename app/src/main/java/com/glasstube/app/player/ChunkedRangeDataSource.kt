package com.glasstube.app.player

import android.net.Uri
import androidx.annotation.OptIn
import androidx.media3.common.C
import androidx.media3.common.util.UnstableApi
import androidx.media3.datasource.DataSource
import androidx.media3.datasource.DataSpec
import androidx.media3.datasource.HttpDataSource
import androidx.media3.datasource.TransferListener
import java.io.ByteArrayOutputStream
import java.io.IOException
import java.util.concurrent.Callable
import java.util.concurrent.Executors
import java.util.concurrent.Future

/**
 * Splits unbounded HTTP reads on YouTube CDN streams into 4 MB HTTP Range chunks with
 * asynchronous 1-chunk RAM lookahead prefetch so 4K/60fps playback never hits
 * YouTube's single-request bandwidth throttle or inter-chunk round-trip stalls.
 */
@OptIn(UnstableApi::class)
class ChunkedRangeDataSource(
    private val upstreamFactory: DataSource.Factory
) : DataSource {

    private val upstream: DataSource = upstreamFactory.createDataSource()

    private var originalSpec: DataSpec? = null
    private var chunkingActive = false
    private var nextPosition = 0L
    private var requestedEndPosition = C.LENGTH_UNSET.toLong()
    private var currentChunkRequestedLen = 0L
    private var currentChunkBytesRead = 0L

    private var inMemoryChunk: ByteArray? = null
    private var inMemoryOffset = 0
    private var prefetchFuture: Future<ByteArray?>? = null

    override fun addTransferListener(transferListener: TransferListener) {
        upstream.addTransferListener(transferListener)
    }

    override fun open(dataSpec: DataSpec): Long {
        cancelPrefetch()
        inMemoryChunk = null
        inMemoryOffset = 0
        originalSpec = dataSpec

        if (
            (dataSpec.length != C.LENGTH_UNSET.toLong() && dataSpec.length <= CHUNK_SIZE_BYTES) ||
            dataSpec.uri.getQueryParameter("range") != null
        ) {
            chunkingActive = false
            return upstream.open(dataSpec)
        }

        chunkingActive = true
        nextPosition = dataSpec.position
        requestedEndPosition = if (dataSpec.length != C.LENGTH_UNSET.toLong()) {
            dataSpec.position + dataSpec.length
        } else {
            C.LENGTH_UNSET.toLong()
        }

        val chunkLen = computeChunkLength(nextPosition)
        if (chunkLen <= 0L) {
            chunkingActive = false
            return 0L
        }
        val firstChunkSpec = dataSpec.buildUpon()
            .setPosition(nextPosition)
            .setLength(chunkLen)
            .build()

        val upstreamLen = upstream.open(firstChunkSpec)
        currentChunkRequestedLen = chunkLen
        currentChunkBytesRead = 0L

        val contentRangeTotal = parseContentRangeTotal(upstream.responseHeaders)
        val returnLength: Long = when {
            contentRangeTotal > 0L -> {
                if (requestedEndPosition == C.LENGTH_UNSET.toLong() || contentRangeTotal < requestedEndPosition) {
                    requestedEndPosition = contentRangeTotal
                }
                (requestedEndPosition - dataSpec.position).coerceAtLeast(0L)
            }

            upstreamLen != C.LENGTH_UNSET.toLong() && upstreamLen > chunkLen -> {
                chunkingActive = false
                return upstreamLen
            }

            upstreamLen != C.LENGTH_UNSET.toLong() && upstreamLen < chunkLen -> {
                requestedEndPosition = dataSpec.position + upstreamLen
                upstreamLen
            }

            else -> dataSpec.length
        }

        val prefetchStart = nextPosition + currentChunkRequestedLen
        if (chunkingActive && shouldPrefetch(prefetchStart)) {
            startPrefetch(dataSpec, prefetchStart, computeChunkLength(prefetchStart))
        }
        return returnLength
    }

    override fun read(buffer: ByteArray, offset: Int, length: Int): Int {
        if (length == 0) return 0
        if (!chunkingActive) {
            return upstream.read(buffer, offset, length)
        }

        while (true) {
            if (requestedEndPosition != C.LENGTH_UNSET.toLong() && nextPosition >= requestedEndPosition) {
                return C.RESULT_END_OF_INPUT
            }

            val mem = inMemoryChunk
            if (mem != null) {
                val available = mem.size - inMemoryOffset
                if (available > 0) {
                    val toCopy = minOf(length, available)
                    System.arraycopy(mem, inMemoryOffset, buffer, offset, toCopy)
                    inMemoryOffset += toCopy
                    nextPosition += toCopy
                    currentChunkBytesRead += toCopy
                    return toCopy
                }
                inMemoryChunk = null
                inMemoryOffset = 0
                if (!advanceToNextChunk()) {
                    return C.RESULT_END_OF_INPUT
                }
                continue
            }

            val bytesRead = upstream.read(buffer, offset, length)
            if (bytesRead > 0) {
                nextPosition += bytesRead
                currentChunkBytesRead += bytesRead
                return bytesRead
            }

            if (bytesRead == C.RESULT_END_OF_INPUT) {
                if (requestedEndPosition != C.LENGTH_UNSET.toLong() && nextPosition >= requestedEndPosition) {
                    return C.RESULT_END_OF_INPUT
                }
                if (currentChunkBytesRead < currentChunkRequestedLen) {
                    return C.RESULT_END_OF_INPUT
                }
                if (!advanceToNextChunk()) {
                    return C.RESULT_END_OF_INPUT
                }
            }
        }
    }

    override fun getUri(): Uri? = upstream.uri ?: originalSpec?.uri

    override fun getResponseHeaders(): Map<String, List<String>> = upstream.responseHeaders

    override fun close() {
        cancelPrefetch()
        inMemoryChunk = null
        inMemoryOffset = 0
        originalSpec = null
        chunkingActive = false
        try {
            upstream.close()
        } catch (_: IOException) {
            // Safe close
        }
    }

    private fun advanceToNextChunk(): Boolean {
        val spec = originalSpec ?: return false
        if (!shouldPrefetch(nextPosition)) return false

        val future = prefetchFuture
        prefetchFuture = null
        if (future != null) {
            val prefetched = runCatching { future.get() }.getOrNull()
            if (prefetched != null) {
                if (prefetched.isEmpty()) return false
                inMemoryChunk = prefetched
                inMemoryOffset = 0
                currentChunkRequestedLen = prefetched.size.toLong()
                currentChunkBytesRead = 0L
                val nextStart = nextPosition + prefetched.size
                if (shouldPrefetch(nextStart)) {
                    startPrefetch(spec, nextStart, computeChunkLength(nextStart))
                }
                return true
            }
        }

        try {
            upstream.close()
        } catch (_: IOException) {
            // Ignore close failure before opening next chunk
        }

        val chunkLen = computeChunkLength(nextPosition)
        if (chunkLen <= 0L) return false

        val nextSpec = spec.buildUpon()
            .setPosition(nextPosition)
            .setLength(chunkLen)
            .build()

        return try {
            val len = upstream.open(nextSpec)
            currentChunkRequestedLen = chunkLen
            currentChunkBytesRead = 0L
            if (len == 0L) {
                false
            } else {
                val nextStart = nextPosition + chunkLen
                if (shouldPrefetch(nextStart)) {
                    startPrefetch(spec, nextStart, computeChunkLength(nextStart))
                }
                true
            }
        } catch (e: HttpDataSource.InvalidResponseCodeException) {
            if (e.responseCode == 416) false else throw e
        }
    }

    private fun startPrefetch(spec: DataSpec, startPos: Long, len: Long) {
        if (len <= 0L) return
        val subSpec = spec.buildUpon().setPosition(startPos).setLength(len).build()
        prefetchFuture = prefetchExecutor.submit(Callable<ByteArray?> {
            val ds = upstreamFactory.createDataSource()
            try {
                ds.open(subSpec)
                val out = ByteArrayOutputStream(len.toInt().coerceAtLeast(64 * 1024))
                val buf = ByteArray(64 * 1024)
                while (!Thread.currentThread().isInterrupted) {
                    val r = ds.read(buf, 0, buf.size)
                    if (r == C.RESULT_END_OF_INPUT) break
                    if (r > 0) out.write(buf, 0, r)
                }
                if (Thread.currentThread().isInterrupted) null else out.toByteArray()
            } catch (_: Exception) {
                null
            } finally {
                runCatching { ds.close() }
            }
        })
    }

    private fun cancelPrefetch() {
        prefetchFuture?.cancel(true)
        prefetchFuture = null
    }

    private fun shouldPrefetch(position: Long): Boolean {
        return requestedEndPosition == C.LENGTH_UNSET.toLong() || position < requestedEndPosition
    }

    private fun computeChunkLength(position: Long): Long {
        return if (requestedEndPosition != C.LENGTH_UNSET.toLong()) {
            minOf(CHUNK_SIZE_BYTES, (requestedEndPosition - position).coerceAtLeast(0L))
        } else {
            CHUNK_SIZE_BYTES
        }
    }

    private fun parseContentRangeTotal(headers: Map<String, List<String>>): Long {
        val header = headers.entries.firstOrNull {
            it.key.equals("Content-Range", ignoreCase = true)
        }?.value?.firstOrNull() ?: return -1L

        val slashIndex = header.lastIndexOf('/')
        if (slashIndex == -1 || slashIndex == header.length - 1) return -1L
        val totalPart = header.substring(slashIndex + 1).trim()
        return totalPart.toLongOrNull() ?: -1L
    }

    class Factory(
        private val upstreamFactory: DataSource.Factory
    ) : DataSource.Factory {
        override fun createDataSource(): DataSource {
            return ChunkedRangeDataSource(upstreamFactory)
        }
    }

    companion object {
        const val CHUNK_SIZE_BYTES = 4L * 1024L * 1024L
        private val prefetchExecutor = Executors.newCachedThreadPool()
    }
}
