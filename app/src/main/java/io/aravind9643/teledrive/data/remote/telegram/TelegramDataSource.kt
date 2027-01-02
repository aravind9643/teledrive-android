package io.aravind9643.teledrive.data.remote.telegram

import io.aravind9643.teledrive.data.model.DriveFile
import io.aravind9643.teledrive.data.repository.transfer.FileFetcher
import java.io.Closeable
import android.system.OsConstants
import android.system.ErrnoException
import android.os.storage.StorageManager
import android.os.ProxyFileDescriptorCallback
import android.os.ParcelFileDescriptor
import android.os.HandlerThread
import android.os.Handler
import android.content.Context
import android.net.Uri
import androidx.annotation.OptIn
import androidx.core.net.toUri
import androidx.media3.common.C
import androidx.media3.common.util.UnstableApi
import androidx.media3.datasource.BaseDataSource
import androidx.media3.datasource.DataSource
import androidx.media3.datasource.DataSpec
import kotlinx.coroutines.runBlocking
import org.drinkless.tdlib.TdApi
import java.io.IOException
import java.io.RandomAccessFile

/** Reads any stretch of a file, fetching from Telegram only what is asked for and a little ahead. */
class RemoteReader(private val file: DriveFile, private val fetcher: FileFetcher, private val gateway: TelegramGateway) : Closeable {
    private var segments: List<FileFetcher.Segment> = emptyList()
    private var open: RandomAccessFile? = null
    private var openSegment: FileFetcher.Segment? = null
    private var remoteId = 0
    private var readyFrom = 0L
    private var readyUntil = 0L

    /** Returns how many bytes were read, or -1 at the end of the file. */
    @Synchronized
    fun read(position: Long, buffer: ByteArray, offset: Int, length: Int): Int {
        if (position >= file.sizeBytes) return -1
        if (segments.isEmpty()) segments = blocking { fetcher.segments(file) }
        val segment = segments.lastOrNull { it.start <= position } ?: return -1
        val inside = position - segment.start
        if (segment != openSegment || inside < readyFrom || inside >= readyUntil || open == null) prepare(segment, inside)
        val wanted = minOf(length.toLong(), readyUntil - inside).toInt()
        val input = open ?: throw IOException("The stream closed.")
        input.seek(inside)
        return input.read(buffer, offset, wanted)
    }

    private fun prepare(segment: FileFetcher.Segment, inside: Long) {
        if (segment != openSegment) {
            close()
            remoteId = blocking { fetcher.media(segment.messageId).file.id }
            openSegment = segment
        }
        val length = minOf(WINDOW, segment.size - inside)
        if (length <= 0) throw IOException("Read past the end of the file.")
        val local = blocking { gateway.call(TdApi.DownloadFile(remoteId, 32, inside, length, true)) }.local
        // Once a download completes TDLib moves the file, so it is opened by its latest path.
        open?.close()
        open = RandomAccessFile(local.path, "r")
        readyFrom = inside
        readyUntil = inside + length
    }

    private fun <T> blocking(block: suspend () -> T): T = try {
        runBlocking { block() }
    } catch (e: InterruptedException) {
        throw java.io.InterruptedIOException().initCause(e)
    } catch (e: IOException) {
        throw e
    } catch (e: Exception) {
        throw IOException(e.message, e)
    }

    @Synchronized
    override fun close() {
        open?.close()
        open = null
        openSegment = null
        readyFrom = 0L
        readyUntil = 0L
    }

    /** A file descriptor other apps and Android itself can seek in, backed by this reader. */
    fun descriptor(context: Context): ParcelFileDescriptor {
        val thread = HandlerThread("remote-file").apply { start() }
        val callback = object : ProxyFileDescriptorCallback() {
            override fun onGetSize() = file.sizeBytes
            override fun onRead(offset: Long, size: Int, data: ByteArray): Int {
                var done = 0
                try {
                    while (done < size) {
                        val read = read(offset + done, data, done, size - done)
                        if (read <= 0) break
                        done += read
                    }
                } catch (_: IOException) {
                    if (done == 0) throw ErrnoException("read", OsConstants.EIO)
                }
                return done
            }
            override fun onRelease() {
                close()
                thread.quitSafely()
            }
        }
        return context.getSystemService(StorageManager::class.java)
            .openProxyFileDescriptor(ParcelFileDescriptor.MODE_READ_ONLY, callback, Handler(thread.looper))
    }

    private companion object {
        const val WINDOW = 1024L * 1024
    }
}

/**
 * Plays a file while Telegram is still sending it. The player asks for bytes, and the stretch
 * they are in is fetched first, so skipping ahead doesn't wait for what was skipped.
 */
@OptIn(UnstableApi::class)
class TelegramDataSource(private val file: DriveFile, private val reader: RemoteReader) : BaseDataSource(true) {
    private var position = 0L
    private var remaining = 0L
    private var opened = false

    override fun open(dataSpec: DataSpec): Long {
        transferInitializing(dataSpec)
        position = dataSpec.position
        remaining = if (dataSpec.length == C.LENGTH_UNSET.toLong()) file.sizeBytes - position else dataSpec.length
        opened = true
        transferStarted(dataSpec)
        return remaining
    }

    override fun read(buffer: ByteArray, offset: Int, length: Int): Int {
        if (length == 0) return 0
        if (remaining <= 0) return C.RESULT_END_OF_INPUT
        val read = reader.read(position, buffer, offset, minOf(length.toLong(), remaining).toInt())
        if (read < 0) return C.RESULT_END_OF_INPUT
        position += read
        remaining -= read
        bytesTransferred(read)
        return read
    }

    override fun getUri(): Uri = "teledrive://${file.id}".toUri()

    override fun close() {
        reader.close()
        if (opened) {
            opened = false
            transferEnded()
        }
    }

    class Factory(private val file: DriveFile, private val fetcher: FileFetcher, private val gateway: TelegramGateway) : DataSource.Factory {
        override fun createDataSource() = TelegramDataSource(file, RemoteReader(file, fetcher, gateway))
    }
}
