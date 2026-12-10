package com.glasstube.app.player

import android.net.Uri
import androidx.annotation.OptIn
import androidx.media3.common.C
import androidx.media3.common.util.UnstableApi
import androidx.media3.datasource.DataSource
import androidx.media3.datasource.DataSpec
import androidx.media3.datasource.HttpDataSource
import androidx.media3.datasource.TransferListener
import java.io.IOException

/**
 * Splits unbounded HTTP reads on YouTube CDN streams into 1 MB HTTP Range chunks
 * so googlevideo.com does not apply its ~10 MB single-request bandwidth throttle.
 */
@OptIn(UnstableApi::class)
class ChunkedRangeDataSource(
    private val upstream: DataSource
) : DataSource {

    private var originalSpec: DataSpec? = null
    private var chunkingActive = false
    private var nextPosition = 0L
    private var requestedEndPosition = C.LENGTH_UNSET.toLong()
    private var currentChunkRequestedLen = 0L
    private var currentChunkBytesRead = 0L

    override fun addTransferListener(transferListener: TransferListener) {
        upstream.addTransferListener(transferListener)
    }

    override fun open(dataSpec: DataSpec): Long {
        originalSpec = dataSpec
        if (dataSpec.length != C.LENGTH_UNSET.toLong() && dataSpec.length <= CHUNK_SIZE_BYTES) {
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

        val chunkLen = computeChunkLength()
        val firstChunkSpec = dataSpec.buildUpon()
            .setPosition(nextPosition)
            .setLength(chunkLen)
            .build()

        val upstreamLen = upstream.open(firstChunkSpec)
        currentChunkRequestedLen = chunkLen
        currentChunkBytesRead = 0L

        val contentRangeTotal = parseContentRangeTotal(upstream.responseHeaders)
        if (contentRangeTotal > 0L) {
            if (requestedEndPosition == C.LENGTH_UNSET.toLong() || contentRangeTotal < requestedEndPosition) {
                requestedEndPosition = contentRangeTotal
            }
            return (requestedEndPosition - dataSpec.position).coerceAtLeast(0L)
        }

        // If the server ignored Range and returned the full body length, stream directly without chunking.
        if (upstreamLen != C.LENGTH_UNSET.toLong() && upstreamLen > chunkLen) {
            chunkingActive = false
            return upstreamLen
        }

        if (upstreamLen != C.LENGTH_UNSET.toLong() && upstreamLen < chunkLen) {
            requestedEndPosition = dataSpec.position + upstreamLen
            return upstreamLen
        }

        return dataSpec.length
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
                if (!openNextChunk()) {
                    return C.RESULT_END_OF_INPUT
                }
            }
        }
    }

    override fun getUri(): Uri? = upstream.uri ?: originalSpec?.uri

    override fun getResponseHeaders(): Map<String, List<String>> = upstream.responseHeaders

    override fun close() {
        originalSpec = null
        chunkingActive = false
        try {
            upstream.close()
        } catch (_: IOException) {
            // Safe close
        }
    }

    private fun openNextChunk(): Boolean {
        val spec = originalSpec ?: return false
        try {
            upstream.close()
        } catch (_: IOException) {
            // Ignore close failure before opening next chunk
        }

        val chunkLen = computeChunkLength()
        if (chunkLen <= 0L) return false

        val nextSpec = spec.buildUpon()
            .setPosition(nextPosition)
            .setLength(chunkLen)
            .build()

        return try {
            val len = upstream.open(nextSpec)
            currentChunkRequestedLen = chunkLen
            currentChunkBytesRead = 0L
            if (len == 0L) false else true
        } catch (e: HttpDataSource.InvalidResponseCodeException) {
            if (e.responseCode == 416) {
                false
            } else {
                throw e
            }
        }
    }

    private fun computeChunkLength(): Long {
        return if (requestedEndPosition != C.LENGTH_UNSET.toLong()) {
            minOf(CHUNK_SIZE_BYTES, (requestedEndPosition - nextPosition).coerceAtLeast(0L))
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
            return ChunkedRangeDataSource(upstreamFactory.createDataSource())
        }
    }

    companion object {
        const val CHUNK_SIZE_BYTES = 1024L * 1024L
    }
}
