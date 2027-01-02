package io.aravind9643.teledrive.data.repository.backup

import io.aravind9643.teledrive.data.local.DriveDao
import io.aravind9643.teledrive.data.local.ImportItemEntity
import io.aravind9643.teledrive.data.local.ImportPartEntity
import io.aravind9643.teledrive.data.model.DriveFile
import io.aravind9643.teledrive.data.model.DriveIds
import io.aravind9643.teledrive.data.model.EditAction
import io.aravind9643.teledrive.data.model.FileKind
import io.aravind9643.teledrive.data.model.TransferOptions
import io.aravind9643.teledrive.data.prefs.PreferencesManager
import io.aravind9643.teledrive.data.repository.drive.DriveRepository
import io.aravind9643.teledrive.data.repository.transfer.FileFetcher
import io.aravind9643.teledrive.data.repository.transfer.TransferException
import io.aravind9643.teledrive.data.repository.transfer.TransferQueue
import io.aravind9643.teledrive.data.repository.transfer.UploadRequest
import io.aravind9643.teledrive.data.repository.transfer.UploadSource
import io.aravind9643.teledrive.data.repository.transfer.hasRoomFor
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.provider.DocumentsContract
import android.webkit.MimeTypeMap
import androidx.core.net.toUri
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.booleanOrNull
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import java.io.File
import java.time.Instant
import java.time.ZoneId
import java.util.zip.CRC32
import java.util.zip.ZipInputStream
import kotlin.coroutines.coroutineContext

data class ImportStatus(val running: Boolean = false, val found: Int = 0, val alreadyThere: Int = 0, val message: String? = null)

/**
 * Brings a Google Photos export over with its dates, albums and stars. The zips stay on a list, so
 * an import that is interrupted goes on with the part it was at and sends nothing twice.
 */
class TakeoutImporter(
    private val context: Context,
    private val repository: DriveRepository,
    private val transfers: TransferQueue,
    private val source: UploadSource,
    private val dao: DriveDao,
    private val preferences: PreferencesManager,
) {
    private val _status = MutableStateFlow(ImportStatus())
    val status: StateFlow<ImportStatus> = _status.asStateFlow()
    val parts = dao.observeImportParts()
    private val working = Mutex()

    suspend fun add(zips: List<Uri>) = withContext(Dispatchers.IO) {
        for (zip in zips) {
            val flags = Intent.FLAG_GRANT_READ_URI_PERMISSION
            // Writing lets the finished zip be deleted from here. Not every place offers it.
            runCatching { context.contentResolver.takePersistableUriPermission(zip, flags or Intent.FLAG_GRANT_WRITE_URI_PERMISSION) }
                .onFailure { runCatching { context.contentResolver.takePersistableUriPermission(zip, flags) } }
            val info = source.info(zip)
            dao.saveImportPart(ImportPartEntity(zip.toString(), info.name, info.sizeBytes.coerceAtLeast(0)))
        }
    }

    suspend fun remove(part: ImportPartEntity) = dao.deleteImportPart(part.uri)

    /** Deletes a finished zip from the phone to make room for the next. */
    suspend fun deleteZip(part: ImportPartEntity) = withContext(Dispatchers.IO) {
        if (!DocumentsContract.deleteDocument(context.contentResolver, part.uri.toUri())) throw TransferException("Android didn't delete it")
        dao.deleteImportPart(part.uri)
    }

    /** Works through the parts on the list. Cancelling it is how an import is paused. */
    suspend fun run() = working.withLock {
        withContext(Dispatchers.IO) {
            val waiting = dao.importParts().filter { it.state != "DONE" }
            if (waiting.isEmpty()) return@withContext
            _status.value = ImportStatus(running = true, message = "Reading dates and albums")
            try {
                val catalog = TakeoutCatalog()
                for (part in waiting) attempt(part) { catalogue(part.uri.toUri(), catalog) }
                for (part in dao.importParts().filter { it.state == "WAITING" }) attempt(part) {
                    import(part.uri.toUri(), catalog)
                    dao.saveImportPart(part.copy(state = "DONE", message = null))
                }
                val found = _status.value
                preferences.setImportRunning(false)
                _status.value = found.copy(running = false, message = "${found.found} photos and videos queued, ${found.alreadyThere} already in your drive.")
            } catch (e: CancellationException) {
                _status.value = _status.value.copy(running = false, message = "Paused. It carries on from the same part.")
                throw e
            }
        }
    }

    private suspend fun attempt(part: ImportPartEntity, block: suspend () -> Unit) = try {
        block()
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        dao.saveImportPart(part.copy(state = "FAILED", message = e.message ?: "This zip couldn't be read. It may not have downloaded fully."))
    }

    private suspend fun catalogue(zip: Uri, catalog: TakeoutCatalog) = read(zip) { path, input ->
        if (path.endsWith(".json", ignoreCase = true)) catalog.addJson(path, input.readBytes().decodeToString())
        else if (isMedia(path.substringAfterLast('/'))) catalog.addMedia(path)
    }

    private suspend fun import(zip: Uri, catalog: TakeoutCatalog) {
        val holding = File(context.filesDir, "import").apply { mkdirs() }
        val inDrive = dao.files().filter { it.trashedAt == null }.map { it.toModel() }
        val byContent = inDrive.associateBy { it.name to it.sizeBytes }.toMutableMap()
        val byId = inDrive.associateBy { it.id }
        val root = repository.ensureFolder("Google Photos", null)
        val years = HashMap<Int, String>()
        val albums = HashMap<String, String>()
        val queued = HashMap<String, String>()
        val later = ArrayList<Pair<String, String>>()
        read(zip) { path, input ->
            val file = path.substringAfterLast('/')
            if (!isMedia(file)) return@read
            transfers.awaitRoomForImport(limit = 12)
            if (!holding.hasRoomFor(500L * 1024 * 1024)) throw TransferException("The phone is too full to unpack more. Free up some space and carry on.")
            val copy = File(holding, "${DriveIds.newId()}.${file.substringAfterLast('.')}")
            val crc = CRC32()
            try {
                copy.outputStream().use { out ->
                    val buffer = ByteArray(FileFetcher.BUFFER)
                    while (true) {
                        coroutineContext.ensureActive()
                        val count = input.read(buffer)
                        if (count < 0) break
                        crc.update(buffer, 0, count)
                        out.write(buffer, 0, count)
                    }
                }
            } catch (e: Exception) {
                copy.delete()
                throw e
            }
            val key = "${copy.length()}-${crc.value}"
            val details = catalog.details(path)
            val name = details.name
            val album = catalog.album(path)?.let { title -> albums.getOrPut(title) { repository.ensureAlbum(title).id } }
            val held = dao.imported(key)?.let { byId[it] } ?: byContent[name to copy.length()]
            when {
                held != null -> {
                    copy.delete()
                    dao.saveImportItem(ImportItemEntity(key, held.id))
                    settle(held, album, details.starred)
                    count(alreadyThere = 1)
                }
                key in queued -> { // The same photo again, in an album's folder.
                    copy.delete()
                    if (album != null) later += queued.getValue(key) to album
                }
                copy.length() > 0 -> {
                    val takenAt = details.takenAt ?: source.takenAt(copy.toUri(), FileKind.from(file, ""))
                    val folder = if (takenAt == null) root else {
                        val year = Instant.ofEpochMilli(takenAt).atZone(ZoneId.systemDefault()).year
                        years.getOrPut(year) { repository.ensureFolder("$year", root) }
                    }
                    val id = DriveIds.newId()
                    queued[key] = id
                    transfers.upload(
                        listOf(
                            UploadRequest(
                                copy.toUri(), folder, name, takenAt, ownsSource = true, fileId = id,
                                options = TransferOptions(starred = details.starred, noPhotos = catalog.isShadow(path), albumIds = listOfNotNull(album), importKey = key),
                            ),
                        ),
                    )
                    count(found = 1)
                }
                else -> copy.delete()
            }
        }
        if (later.isNotEmpty()) {
            transfers.awaitRoomForImport(limit = 1)
            for ((id, album) in later) dao.file(id)?.toModel()?.let { settle(it, album, false) }
        }
    }

    private suspend fun settle(file: DriveFile, album: String?, starred: Boolean) {
        if (album != null && album !in file.albumIds) repository.addToAlbum(listOf(file), album)
        if (starred && !file.starred) repository.edit(listOf(file), EditAction.STAR)
    }

    private fun count(found: Int = 0, alreadyThere: Int = 0) {
        val now = _status.value
        _status.value = now.copy(found = now.found + found, alreadyThere = now.alreadyThere + alreadyThere, message = null)
    }

    private suspend fun read(zip: Uri, onEntry: suspend (String, ZipInputStream) -> Unit) {
        val raw = try {
            context.contentResolver.openInputStream(zip)
        } catch (_: Exception) {
            null
        } ?: throw TransferException("Android no longer lets TeleDrive read this zip. Add it again.")
        var entries = 0
        ZipInputStream(raw.buffered(FileFetcher.BUFFER)).use { input ->
            while (true) {
                coroutineContext.ensureActive()
                val entry = input.nextEntry ?: break
                entries++
                if (!entry.isDirectory) onEntry(entry.name, input)
            }
        }
        if (entries == 0) throw TransferException("This isn't a zip file, or it didn't download fully.")
    }

    private fun isMedia(name: String): Boolean {
        val extension = name.substringAfterLast('.', "").lowercase()
        val type = MimeTypeMap.getSingleton().getMimeTypeFromExtension(extension).orEmpty()
        return type.startsWith("image/") || type.startsWith("video/") || extension in EXTRA
    }

    companion object {
        private val EXTRA = setOf("heic", "heif", "dng", "mov", "mkv", "avif", "mp", "jpg", "jpeg", "png", "mp4")
        fun sidecarTarget(path: String) = TakeoutCatalog.sidecarTarget(path)
        fun takenAt(sidecar: String) = TakeoutCatalog.parse(sidecar)?.takenAt
    }
}

/** What the JSON files in an export say about the photos beside them. */
class TakeoutCatalog {
    class Sidecar(val title: String?, val takenAt: Long?, val starred: Boolean)
    class Details(val name: String, val takenAt: Long?, val starred: Boolean)

    private val sidecars = HashMap<String, Sidecar>()
    private val titles = HashMap<String, String>()
    private val media = HashSet<String>()

    fun addMedia(path: String) { media += path }

    fun addJson(path: String, json: String) {
        val parsed = parse(json) ?: return
        // An album's folder has a metadata file of its own, with a title and no photo beside it.
        if (parsed.takenAt == null) parsed.title?.takeIf { it.isNotBlank() }?.let { titles[path.substringBeforeLast('/', "")] = it }
        else sidecars[sidecarTarget(path)] = parsed
    }

    /** Google translates the folders it makes per year, but only albums come with a title. */
    fun album(path: String): String? {
        val folder = path.substringBeforeLast('/', "")
        return titles[folder]?.takeIf { !YEAR_FOLDER.containsMatchIn(folder.substringAfterLast('/')) }
    }

    fun details(path: String): Details {
        val file = path.substringAfterLast('/')
        val sidecar = sidecars[path] ?: sidecars[original(path)] ?: shortened(path) ?: photoOf(path)?.let { sidecars[it] }
        return Details(file, sidecar?.takenAt ?: dateIn(file), sidecar?.starred == true)
    }

    /** Goes in the drive without a tile of its own: a Live Photo's video, or the original beside an edited copy. */
    fun isShadow(path: String): Boolean {
        val stem = path.substringBeforeLast('.')
        return photoOf(path) != null || media.any { it.startsWith("$stem-edited") }
    }

    private fun photoOf(path: String): String? {
        if (path.substringAfterLast('.').lowercase() !in setOf("mp4", "mov", "mp")) return null
        val stem = path.substringBeforeLast('.')
        return listOf("heic", "HEIC", "jpg", "JPG", "jpeg", "JPEG").map { "$stem.$it" }.firstOrNull { it in media }
    }

    private fun original(path: String) = path.replace(Regex("-edited(?=(\\(\\d+\\))?\\.[^.]+$)"), "")

    /** A long name is cut to 46 characters in the sidecar's own name. */
    private fun shortened(path: String): Sidecar? {
        val file = path.substringAfterLast('/')
        if (file.length <= 46) return null
        return sidecars[path.substringBeforeLast('/') + "/" + file.take(46)]
    }

    companion object {
        private val json = Json { ignoreUnknownKeys = true }
        private val YEAR_FOLDER = Regex("\\b(19|20)\\d{2}$")
        private val COUNTER = Regex("\\((\\d+)\\)$")

        /**
         * The photo a sidecar describes. Google names them `a.jpg.json` or
         * `a.jpg.supplemental-metadata.json`, cutting that word short when the name is long, and
         * writes the sidecar of `a(1).jpg` as `a.jpg.supplemental-metadata(1).json`.
         */
        fun sidecarTarget(path: String): String {
            var base = path.dropLast(".json".length)
            val counter = COUNTER.find(base)?.value.orEmpty()
            base = base.removeSuffix(counter)
            val suffix = base.substringAfterLast('.', "")
            if (suffix.isNotEmpty() && "supplemental-metadata".startsWith(suffix)) base = base.substringBeforeLast('.')
            if (counter.isEmpty()) return base
            val dot = base.lastIndexOf('.')
            return if (dot > base.lastIndexOf('/')) base.substring(0, dot) + counter + base.substring(dot) else base + counter
        }

        fun parse(text: String): Sidecar? = runCatching {
            val root = json.parseToJsonElement(text).jsonObject
            Sidecar(
                root["title"]?.jsonPrimitive?.content,
                root["photoTakenTime"]?.jsonObject?.get("timestamp")?.jsonPrimitive?.content?.toLong()?.times(1000),
                root["favorited"]?.jsonPrimitive?.booleanOrNull == true,
            )
        }.getOrNull()

        /** `IMG_20240309_182011.jpg` says when it was taken. */
        fun dateIn(name: String): Long? = Regex("(20\\d{2})(\\d{2})(\\d{2})[_-](\\d{2})(\\d{2})(\\d{2})").find(name)?.let { m ->
            val (y, mo, d, h, mi, s) = m.destructured
            runCatching { java.time.LocalDateTime.of(y.toInt(), mo.toInt(), d.toInt(), h.toInt(), mi.toInt(), s.toInt()).atZone(ZoneId.systemDefault()).toInstant().toEpochMilli() }.getOrNull()
        }
    }
}
