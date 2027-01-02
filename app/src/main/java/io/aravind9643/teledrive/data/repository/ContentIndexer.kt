package io.aravind9643.teledrive.data.repository

import io.aravind9643.teledrive.data.local.ContentEntity
import io.aravind9643.teledrive.data.local.DriveDao
import io.aravind9643.teledrive.data.model.DriveFile
import io.aravind9643.teledrive.data.repository.drive.DriveRepository
import io.aravind9643.teledrive.data.repository.transfer.FileFetcher
import io.aravind9643.teledrive.data.repository.transfer.TransferException
import io.aravind9643.teledrive.util.Formatters.fold
import android.graphics.Bitmap
import android.graphics.Color
import android.graphics.pdf.PdfRenderer
import android.os.Build
import android.os.ParcelFileDescriptor
import com.google.android.gms.tasks.Tasks
import com.google.mlkit.vision.common.InputImage
import com.google.mlkit.vision.text.TextRecognition
import com.google.mlkit.vision.text.TextRecognizer
import com.google.mlkit.vision.text.latin.TextRecognizerOptions
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.withContext
import java.io.File
import java.util.zip.ZipFile
import kotlin.coroutines.coroutineContext

/** Reads documents on the phone, so search finds them by what they say. Nothing is sent anywhere. */
class ContentIndexer(
    private val dao: DriveDao,
    private val repository: DriveRepository,
    private val fetcher: FileFetcher,
    private val metered: StateFlow<Boolean>,
) {
    suspend fun run() = withContext(Dispatchers.IO) {
        val read = dao.readDocuments().toHashSet()
        val waiting = repository.snapshot.value.visibleFiles.filter { it.id !in read && it.extension in READABLE && it.sizeBytes <= MAX_BYTES && it.messageId != 0L }
        for (file in waiting) {
            coroutineContext.ensureActive()
            if (metered.value) return@withContext
            val text = try {
                text(fetcher.fetch(file), file.extension)
            } catch (e: CancellationException) {
                throw e
            } catch (_: TransferException) {
                continue // Not on hand right now. The next run tries again.
            } catch (_: ReaderMissing) {
                return@withContext // Android is still fetching its text reader.
            } catch (_: Exception) {
                "" // Damaged or locked with a password. There's no use in trying again.
            }
            dao.saveContent(ContentEntity(file.id, text.fold().take(MAX_TEXT)))
            fetcher.forget(file)
        }
    }

    /** Files that hold every one of [words]. */
    suspend fun find(words: List<String>): Set<String> =
        if (words.isEmpty()) emptySet() else words.map { (dao.containing(it.fold()) + dao.containing(it.lowercase())).toSet() }.reduce { a, b -> a intersect b }

    private class ReaderMissing : Exception()

    private fun text(file: File, extension: String): String = when (extension) {
        "pdf" -> pdf(file)
        "docx" -> office(file, "word/document.xml")
        "xlsx" -> office(file, "xl/sharedStrings.xml")
        else -> file.bufferedReader().use { reader -> CharArray(MAX_TEXT).let { String(it, 0, reader.read(it).coerceAtLeast(0)) } }
    }

    private fun pdf(file: File): String = PdfRenderer(ParcelFileDescriptor.open(file, ParcelFileDescriptor.MODE_READ_ONLY)).use { pdf ->
        val reader: TextRecognizer by lazy { TextRecognition.getClient(TextRecognizerOptions.DEFAULT_OPTIONS) }
        buildString {
            for (index in 0 until minOf(pdf.pageCount, MAX_PAGES)) pdf.openPage(index).use { page ->
                val written = if (Build.VERSION.SDK_INT >= 35) page.textContents.joinToString(" ") { it.text } else ""
                if (written.isNotBlank()) append(written) else {
                    // Older phones can't hand over a page's text, and scans have none, so read the picture.
                    val width = 1400
                    val picture = Bitmap.createBitmap(width, (width.toLong() * page.height / page.width).toInt().coerceIn(1, 4000), Bitmap.Config.ARGB_8888)
                    picture.eraseColor(Color.WHITE)
                    page.render(picture, null, null, PdfRenderer.Page.RENDER_MODE_FOR_DISPLAY)
                    try {
                        append(Tasks.await(reader.process(InputImage.fromBitmap(picture, 0))).text)
                    } catch (_: java.util.concurrent.ExecutionException) {
                        throw ReaderMissing()
                    }
                }
                append(' ')
            }
        }
    }

    companion object {
        private const val MAX_BYTES = 30L * 1024 * 1024
        private const val MAX_TEXT = 300_000
        private const val MAX_PAGES = 40
        private val READABLE = setOf("pdf", "docx", "xlsx", "txt", "md", "csv", "json", "xml", "log", "html")
        private val DriveFile.extension get() = name.substringAfterLast('.', "").lowercase()

        fun office(file: File, entry: String): String = ZipFile(file).use { zip ->
            val xml = zip.getEntry(entry)?.let { zip.getInputStream(it).readBytes().decodeToString() }.orEmpty()
            xml.replace(Regex("</w:p>|</si>|<w:tab/>|<w:br/>"), " ").replace(Regex("<[^>]+>"), "")
                .replace("&lt;", "<").replace("&gt;", ">").replace("&quot;", "\"").replace("&apos;", "'").replace("&amp;", "&")
        }
    }
}
