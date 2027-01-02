package io.aravind9643.teledrive.logic

import io.aravind9643.teledrive.app.telegramLink
import io.aravind9643.teledrive.data.local.DriveDatabase
import io.aravind9643.teledrive.data.local.phone.OfflineKeeper
import io.aravind9643.teledrive.data.local.phone.PhoneShelf
import io.aravind9643.teledrive.data.local.phone.StorageCare
import io.aravind9643.teledrive.data.local.phone.TreeFile
import io.aravind9643.teledrive.data.local.phone.TreeReader
import io.aravind9643.teledrive.data.local.phone.WatchOptions
import io.aravind9643.teledrive.data.local.phone.WatchedFolders
import io.aravind9643.teledrive.data.local.phone.isSideFolder
import io.aravind9643.teledrive.data.model.*
import io.aravind9643.teledrive.data.model.DriveFile
import io.aravind9643.teledrive.data.model.DriveFolder
import io.aravind9643.teledrive.data.model.TransferItem
import io.aravind9643.teledrive.data.model.TransferOptions
import io.aravind9643.teledrive.data.model.TransferStatus
import io.aravind9643.teledrive.data.model.TransferType
import io.aravind9643.teledrive.data.local.phone.Shelf
import io.aravind9643.teledrive.data.prefs.PreferencesManager
import io.aravind9643.teledrive.data.remote.telegram.DriveRecord
import io.aravind9643.teledrive.data.remote.telegram.MessageCodec
import io.aravind9643.teledrive.data.remote.telegram.MessageSender
import io.aravind9643.teledrive.data.remote.telegram.TelegramException
import io.aravind9643.teledrive.data.repository.ContentIndexer
import io.aravind9643.teledrive.data.repository.TelegramChats
import io.aravind9643.teledrive.data.repository.backup.BackupFolders
import io.aravind9643.teledrive.data.repository.backup.BackupShelf
import io.aravind9643.teledrive.data.repository.backup.TakeoutCatalog
import io.aravind9643.teledrive.data.repository.backup.TakeoutImporter
import io.aravind9643.teledrive.data.repository.drive.ChannelPhoto
import io.aravind9643.teledrive.data.repository.drive.DriveAnchor
import io.aravind9643.teledrive.data.repository.drive.DriveRepository
import io.aravind9643.teledrive.data.repository.drive.DriveSnapshot
import io.aravind9643.teledrive.data.repository.drive.ForwardFiler
import io.aravind9643.teledrive.data.repository.drive.Outbox
import io.aravind9643.teledrive.data.repository.drive.SyncEngine
import io.aravind9643.teledrive.data.repository.network.DataRules
import io.aravind9643.teledrive.data.repository.network.MobileBackup
import io.aravind9643.teledrive.data.repository.network.ProxySpec
import io.aravind9643.teledrive.data.repository.transfer.Asker
import io.aravind9643.teledrive.data.repository.transfer.DataChoice
import io.aravind9643.teledrive.data.repository.transfer.FileFetcher
import io.aravind9643.teledrive.data.repository.transfer.NameChoice
import io.aravind9643.teledrive.data.repository.transfer.NameClash
import io.aravind9643.teledrive.data.repository.transfer.SourceInfo
import io.aravind9643.teledrive.data.repository.transfer.TransferQueue
import io.aravind9643.teledrive.data.repository.transfer.UploadDesk
import io.aravind9643.teledrive.data.repository.transfer.UploadRequest
import io.aravind9643.teledrive.data.repository.transfer.UploadSource
import io.aravind9643.teledrive.feature.search.search
import io.aravind9643.teledrive.feature.space.duplicates
import io.aravind9643.teledrive.util.Formatters
import kotlinx.coroutines.launch
import android.content.Context
import android.net.Uri
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import java.io.File
import java.time.LocalDate
import java.time.ZoneId
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream

@RunWith(RobolectricTestRunner::class)
class FeatureTest {
    @get:Rule val folder = TemporaryFolder()
    private val context = ApplicationProvider.getApplicationContext<Context>()
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
    private val preferences = PreferencesManager(context)
    private val metered = MutableStateFlow(false)
    private val rules = MutableStateFlow(DataRules())
    private lateinit var channel: FakeChannel
    private lateinit var db: DriveDatabase
    private lateinit var repository: DriveRepository
    private lateinit var queue: TransferQueue
    private lateinit var desk: UploadDesk
    private lateinit var outbox: Outbox
    private val source = UploadSource(context)
    private val dao get() = db.driveDao()

    @Before fun open() {
        channel = FakeChannel(folder.newFolder())
        db = Room.inMemoryDatabaseBuilder(context, DriveDatabase::class.java).build()
        val sender = MessageSender(channel, scope)
        outbox = Outbox(channel, sender, db)
        repository = DriveRepository(channel, db, outbox, MemoryCheckpoints(), scope) {}
        queue = TransferQueue(
            context, channel, sender, db, FileFetcher(context, channel, dao) { FakeChannel.CHAT }, source, { FakeChannel.CHAT }, scope, 1_000_000,
            metered = metered, rules = rules, onUploaded = { item, bytes -> desk.uploaded(item, bytes) },
        )
        desk = UploadDesk(repository, queue, source, preferences, metered)
    }

    @After fun close() {
        scope.cancel()
        db.close()
    }

    private fun test(block: suspend () -> Unit) = runBlocking { withTimeout(15_000) { block() } }
    private fun file(bytes: Int, name: String, value: Byte = 1) = File(folder.newFolder(), name).apply { writeBytes(ByteArray(bytes) { value }) }
    private fun request(file: File) = UploadRequest(Uri.fromFile(file))
    private suspend fun settled() = queue.transfers.first { rows -> rows.isNotEmpty() && rows.none { it.isActive } }
    private suspend fun done(count: Int) = queue.transfers.first { rows -> rows.count { it.status == TransferStatus.COMPLETED } == count }

    private class Answers(val name: NameChoice? = null, val data: DataChoice? = null) : Asker {
        var asked = 0
        override suspend fun sameNames(names: List<String>) = name.also { asked++ }
        override suspend fun mobileData(bytes: Long) = data.also { asked++ }
    }

    // Names that are taken

    @Test fun `replacing a file puts the old one in the trash and can be taken back`() = test {
        queue.start()
        desk.submit(listOf(request(file(5, "a.txt"))), Answers())
        settled()
        repository.snapshot.first { it.files.size == 1 }
        assertEquals(1, desk.submit(listOf(request(file(9, "a.txt"))), Answers(NameChoice.REPLACE)))
        done(2)
        val drive = repository.snapshot.first { s -> s.visibleFiles.size == 1 && s.files.size == 2 }
        val now = drive.visibleFiles.single()
        assertEquals(9L, now.sizeBytes)
        val before = drive.previousVersion(now)
        assertEquals(5L, before!!.sizeBytes)
        repository.restorePrevious(now, before)
        assertEquals(5L, repository.snapshot.first { s -> s.visibleFiles.singleOrNull()?.sizeBytes == 5L }.visibleFiles.single().sizeBytes)
    }

    @Test fun `keeping both numbers the new ones apart from each other too`() {
        val there = listOf(DriveFile("1", "a.jpg"), DriveFile("2", "a (2).jpg"), DriveFile("3", "b.jpg", trashedAt = 1))
        val asked = listOf("a.jpg", "a.jpg", "b.jpg").map { UploadRequest(Uri.EMPTY, name = it) }
        assertEquals(listOf("a (3).jpg", "a (4).jpg", "b.jpg"), NameClash.settle(asked, there, NameChoice.KEEP_BOTH).map { it.name })
        assertEquals(listOf("b.jpg"), NameClash.settle(asked, there, NameChoice.SKIP).map { it.name })
    }

    // The channel's photo

    @Test fun `a channel without a photo gets the logo once`() = test {
        val photo = ChannelPhoto(channel, MemoryCheckpoints()) { ChannelPhoto.draw(context) }
        channel.failWith = { if (it is org.drinkless.tdlib.TdApi.SetChatPhoto) TelegramException(500, "no connection") else null }
        assertTrue(runCatching { photo.ensure(FakeChannel.CHAT) }.isFailure)
        channel.failWith = { null }
        photo.ensure(FakeChannel.CHAT)
        assertNotNull(channel.photo)
        channel.photo = null // Taken away in Telegram.
        photo.ensure(FakeChannel.CHAT)
        assertNull(channel.photo)
    }

    @Test fun `a photo someone chose stays`() = test {
        channel.photo = org.drinkless.tdlib.TdApi.ChatPhotoInfo()
        ChannelPhoto(channel, MemoryCheckpoints()) { error("not needed") }.ensure(FakeChannel.CHAT)
        assertEquals(0, channel.count<org.drinkless.tdlib.TdApi.SetChatPhoto>())
    }

    @Test fun `the channel photo is a square picture`() {
        val file = ChannelPhoto.draw(context)
        val size = android.graphics.BitmapFactory.Options().apply { inJustDecodeBounds = true }.also { android.graphics.BitmapFactory.decodeFile(file.path, it) }
        assertEquals(640 to 640, size.outWidth to size.outHeight)
        file.copyTo(File("build/outputs/channel-photo.jpg"), overwrite = true)
    }

    // Mobile data

    @Test fun `large uploads on mobile data wait until someone decides`() = test {
        metered.value = true
        val big = UploadRequest(Uri.parse("file:///big"), info = io.aravind9643.teledrive.data.repository.transfer.SourceInfo("big.bin", DataRules.ASK, "x/y"))
        assertNull(desk.submit(listOf(big), Answers(data = DataChoice.CANCEL)))
        assertTrue(queue.transfers.first().isEmpty())
        desk.submit(listOf(big), Answers(data = DataChoice.WAIT_FOR_WIFI))
        assertTrue(queue.transfers.first().single().options.wifiOnly)
    }

    @Test fun `mobile data rules`() {
        fun item(bytes: Long, backup: Boolean = false, type: String = "image/jpeg", options: TransferOptions = TransferOptions()) =
            TransferItem("1", TransferType.UPLOAD, "n", "f", totalBytes = bytes, isBackup = backup, mimeType = type, options = options)
        val large = DataRules.LARGE
        assertTrue(DataRules().allows(item(large), metered = false))
        assertFalse(DataRules().allows(item(large), metered = true))
        assertTrue(DataRules().allows(item(large, options = TransferOptions(anyNetwork = true)), metered = true))
        assertFalse(DataRules().allows(item(1, options = TransferOptions(wifiOnly = true)), metered = true))
        assertFalse(DataRules().allows(item(1, backup = true), metered = true))
        val photos = DataRules(backup = MobileBackup.PHOTOS, monthlyLimit = 100, used = 90)
        assertTrue(photos.allows(item(10, backup = true), metered = true))
        assertFalse(photos.allows(item(11, backup = true), metered = true))
        assertFalse(photos.allows(item(1, backup = true, type = "video/mp4"), metered = true))
        assertEquals(LocalDate.of(2026, 2, 28), DataRules.periodStart(LocalDate.of(2026, 3, 30), 31))
        assertEquals(LocalDate.of(2026, 3, 5), DataRules.periodStart(LocalDate.of(2026, 3, 5), 5))
        assertEquals(LocalDate.of(2025, 12, 20), DataRules.periodStart(LocalDate.of(2026, 1, 3), 20))
    }

    @Test fun `what waits for Wi-Fi goes once there is some`() = test {
        metered.value = true
        queue.start()
        queue.upload(listOf(request(file(5, "a.txt")).copy(options = TransferOptions(wifiOnly = true))))
        kotlinx.coroutines.delay(300)
        assertEquals(TransferStatus.QUEUED, queue.transfers.first().single().status)
        assertTrue(queue.waitsForWifi())
        metered.value = false
        done(1)
    }

    @Test fun `an original takes the place of its small copy`() = test {
        queue.start()
        queue.upload(listOf(request(file(5, "a.jpg"))))
        settled()
        val small = repository.snapshot.first { it.files.size == 1 }.files.single()
        val original = file(900, "a.jpg", 7)
        queue.upload(listOf(request(original).copy(fileId = small.id, isBackup = true, options = TransferOptions(original = true))))
        queue.setBackupAllowed(true)
        done(2)
        val now = repository.snapshot.first { s -> s.files.single().sizeBytes == 900L }.files.single()
        assertEquals(small.id, now.id)
        assertEquals(small.messageId, now.messageId)
        assertNull(now.originalSizeBytes)
        assertEquals(1, channel.count<org.drinkless.tdlib.TdApi.SendMessage>())
        val sent = channel.messages.getValue(small.messageId).content as org.drinkless.tdlib.TdApi.MessageDocument
        assertTrue(channel.bodies.getValue(sent.document.document.id).contentEquals(original.readBytes()))
    }

    @Test fun `a lost connection is tried again by itself`() = test {
        var sends = 0
        channel.failWith = { if (it is org.drinkless.tdlib.TdApi.SendMessage && ++sends == 1) TelegramException(500, "Request timeout") else null }
        queue.start()
        queue.upload(listOf(request(file(5, "a.txt"))))
        assertEquals(TransferStatus.COMPLETED, settled().single().status)
        assertEquals(2, sends)
    }

    // Google Photos

    private fun zip(vararg entries: Pair<String, ByteArray>) = File(folder.newFolder(), "takeout.zip").also { out ->
        ZipOutputStream(out.outputStream()).use { zip -> entries.forEach { (name, body) -> zip.putNextEntry(ZipEntry(name)); zip.write(body); zip.closeEntry() } }
    }

    @Test fun `an import spans zips, sends nothing twice and keeps dates, stars and albums`() = test {
        val photo = ByteArray(40) { 3 }
        val root = "Takeout/Google Photos"
        // The sidecar can be in another part than its photo, and an album holds a second copy.
        val first = zip("$root/Photos from 2020/a.jpg" to photo, "$root/Lisbon/a.jpg" to photo, "$root/Photos from 2020/b.jpg" to ByteArray(30) { 4 })
        val second = zip(
            "$root/Photos from 2020/a.jpg.supplemental-metadata.json" to """{"title":"a.jpg","photoTakenTime":{"timestamp":"1590000000"},"favorited":true}""".toByteArray(),
            "$root/Lisbon/metadata.json" to """{"title":"Lisbon trip"}""".toByteArray(),
            "$root/Photos from 2020/metadata.json" to """{"title":"Photos from 2020"}""".toByteArray(),
        )
        queue.start()
        val importer = TakeoutImporter(context, repository, queue, source, dao, preferences)
        importer.add(listOf(first, second).map(Uri::fromFile))
        importer.run()
        assertEquals(dao.importParts().toString(), setOf("DONE"), dao.importParts().map { it.state }.toSet())
        done(2)
        val a = dao.files().map { it.toModel() }.single { it.name == "a.jpg" }
        assertEquals(1_590_000_000_000, a.takenAt)
        assertTrue(a.starred)
        assertEquals(listOf(dao.albums().single { it.name == "Lisbon trip" }.id), a.albumIds)
        assertTrue(dao.albums().none { "2020" in it.name })
        assertEquals(listOf("Google Photos", "2020"), DriveSnapshot(dao.folders().map { it.toModel() }).path(a.folderId).map { it.name })
        // Adding the same export again changes nothing.
        importer.add(listOf(Uri.fromFile(first)))
        importer.run()
        assertEquals(2, dao.files().size)
    }

    @Test fun `takeout names`() {
        assertEquals("A/x(1).jpg", TakeoutCatalog.sidecarTarget("A/x.jpg.supplemental-metadata(1).json"))
        val catalog = TakeoutCatalog().apply {
            listOf("A/x.HEIC", "A/x.MP4", "A/y.jpg", "A/y-edited.jpg").forEach(::addMedia)
            addJson("A/y.jpg.json", """{"title":"y.jpg","photoTakenTime":{"timestamp":"10"}}""")
        }
        assertTrue(catalog.isShadow("A/x.MP4"))
        assertFalse(catalog.isShadow("A/x.HEIC"))
        assertTrue(catalog.isShadow("A/y.jpg"))
        assertFalse(catalog.isShadow("A/y-edited.jpg"))
        assertEquals(10_000L, catalog.details("A/y-edited.jpg").takenAt)
    }

    // Everything else that decides

    @Test fun `forward comments name folders`() {
        val folders = listOf(DriveFolder("t", "Taxes"), DriveFolder("y", "2026", "t"))
        assertEquals("y", ForwardFiler.find(listOf("taxes", "2026"), folders)!!.id)
        assertNull(ForwardFiler.find(listOf("2026", "taxes"), folders))
        assertEquals(listOf("New", "One") to true, ForwardFiler.address("#New / One"))
        assertNull(ForwardFiler.address("two\nlines"))
    }

    @Test fun `forwards go out in rising runs`() {
        assertEquals(listOf(listOf(3L, 5L), listOf(2L, 9L)), TelegramChats.rising(listOf(3, 5, 2, 9)))
        assertEquals(listOf(100, 1), TelegramChats.rising((1L..101L).toList()).map { it.size })
    }

    @Test fun `proxy links`() {
        assertEquals(ProxySpec("a.b", 443, "ee+f"), ProxySpec.parse("https://t.me/proxy?server=a.b&port=443&secret=ee+f"))
        assertEquals(ProxySpec("1.2.3.4", 1080, null, "u", "p"), ProxySpec.parse("tg://socks?server=1.2.3.4&port=1080&user=u&pass=p"))
        for (bad in listOf("tg://proxy?server=a&port=443", "tg://socks?server=a&port=99999", "https://evil.me/proxy?server=a&port=1&secret=x", "hello")) assertNull(bad, ProxySpec.parse(bad))
    }

    @Test fun `search joins words, times and what documents say`() {
        val year = LocalDate.now().year - 1
        fun at(y: Int) = LocalDate.of(y, 6, 1).atStartOfDay(ZoneId.systemDefault()).toInstant().toEpochMilli()
        val drive = DriveSnapshot(files = listOf(DriveFile("1", "lisbon.jpg", takenAt = at(year)), DriveFile("2", "lisbon.jpg", takenAt = at(year - 1)), DriveFile("3", "scan.pdf", takenAt = at(year))))
        fun ids(text: String, inside: Set<String> = emptySet()) = search(drive, text, null, inside).second.map { it.id }.toSet()
        assertEquals(setOf("1"), ids("lisbon last year"))
        assertEquals(setOf("1", "2"), ids("lisbon"))
        assertEquals(setOf("3"), ids("invoice", setOf("3")))
        assertEquals(setOf("3"), ids("invoice last year", setOf("3")))
        assertTrue(ids("invoice ${year - 1}", setOf("3")).isEmpty())
        assertNotNull(Formatters.parseDateRange("this week"))
    }

    @Test fun `duplicates look past the number in a name`() {
        val files = listOf(DriveFile("new", "a (2).jpg", sizeBytes = 5, addedAt = 2), DriveFile("old", "a.jpg", sizeBytes = 5, addedAt = 1), DriveFile("other", "a.jpg", sizeBytes = 6))
        assertEquals(listOf(listOf("old", "new")), duplicates(files).map { g -> g.map { it.id } })
    }

    @Test fun `a word document gives up its words`() {
        val docx = File(folder.newFolder(), "a.docx")
        ZipOutputStream(docx.outputStream()).use { it.putNextEntry(ZipEntry("word/document.xml")); it.write("<w:p><w:t>Rent</w:t></w:p><w:p><w:t>R&amp;D</w:t></w:p>".toByteArray()); it.closeEntry() }
        assertEquals("Rent R&D", ContentIndexer.office(docx, "word/document.xml").trim())
    }

    @Test fun `storage limits and side folders`() {
        val mb = 1024L * 1024
        assertEquals(1024 * mb, StorageCare.limit(128_000 * mb, 64_000 * mb))
        assertEquals(100 * mb, StorageCare.limit(128_000 * mb, 30 * mb))
        assertTrue(isSideFolder("Screenshots") && isSideFolder("WhatsApp Images"))
        assertFalse(isSideFolder("Camera"))
    }

    // Saving to the phone

    private fun shelfQueue(shelf: Shelf) = TransferQueue(
        context, channel, MessageSender(channel, scope), db, FileFetcher(context, channel, dao) { FakeChannel.CHAT }, source, { FakeChannel.CHAT }, scope, 1_000_000,
        metered = metered, rules = rules, shelf = shelf,
    )

    @Test fun `files saved to the phone keep their folders and stay out of offline copies`() = test {
        queue.start()
        desk.submit(listOf(request(file(5, "a.txt"))), Answers())
        settled()
        val stored = repository.snapshot.first { it.files.size == 1 }.files.single()
        val saved = java.util.concurrent.ConcurrentHashMap<String, Int>()
        val phone = shelfQueue { file, body, path -> saved["$path/${file.name}"] = body.readBytes().size }
        phone.saveToPhone(listOf(stored to "House/2025"))
        phone.start()
        phone.transfers.first { rows -> rows.count { it.status == TransferStatus.COMPLETED } == 2 }
        assertEquals(mapOf("House/2025/a.txt" to 5), saved.toMap())
        assertFalse(dao.files().single().isOffline)
    }

    @Test fun `a save that fails says so and doesn't count as done`() = test {
        queue.start()
        desk.submit(listOf(request(file(5, "a.txt"))), Answers())
        settled()
        val stored = repository.snapshot.first { it.files.size == 1 }.files.single()
        val phone = shelfQueue { _, _, _ -> throw io.aravind9643.teledrive.data.repository.transfer.TransferException("No room") }
        phone.saveToPhone(listOf(stored to ""))
        phone.start()
        // The row can turn FAILED a moment before its reason is written, so wait for the reason.
        val failed = phone.transfers.first { rows -> rows.any { it.status == TransferStatus.FAILED && it.errorMessage != null } }.single { it.status == TransferStatus.FAILED }
        assertEquals("No room", failed.errorMessage)
    }

    @Test fun `folders on the phone can't climb out or hold odd characters`() {
        assertEquals("Download/TeleDrive", PhoneShelf.place("Download", ""))
        assertEquals("Download/TeleDrive/A_B/2025", PhoneShelf.place("Download", "A:B/../2025"))
    }

    @Test fun `offline copies wait for Wi-Fi while saves go ahead`() {
        val offline = TransferItem("1", TransferType.DOWNLOAD, "a", "f")
        val save = offline.copy(options = TransferOptions(saveTo = ""))
        val careful = DataRules(offlineOnWifi = true)
        assertFalse(careful.allows(offline, metered = true))
        assertTrue(careful.allows(offline, metered = false))
        assertTrue(careful.allows(save, metered = true))
        assertTrue(DataRules().allows(offline, metered = true))
    }

    @Test fun `search looks past accents and can stay in a folder`() {
        val drive = DriveSnapshot(
            listOf(DriveFolder("in", "Work"), DriveFolder("deep", "Deep", parentId = "in"), DriveFolder("secret", "Secret", isPrivate = true)),
            listOf(DriveFile("1", "R\u00e9sum\u00e9.pdf", folderId = "deep"), DriveFile("2", "resume.pdf"), DriveFile("3", "resume.pdf", folderId = "secret")), loaded = true,
        )
        fun ids(text: String, scope: String? = null) = search(drive, text, null, scope = scope?.let(drive::folder)).second.map { it.id }.toSet()
        assertEquals(setOf("1", "2"), ids("resume"))
        assertEquals(setOf("1", "2"), ids("R\u00c9SUM\u00c9"))
        assertEquals(setOf("1"), ids("resume", "in"))
        assertEquals(setOf("3"), ids("resume", "secret"))
    }

    @Test fun `links to a message use the numbers Telegram's apps use`() {
        assertEquals("tg://privatepost?channel=1234567890&post=42", telegramLink(-1001234567890L, 42L shl 20))
        assertNull(telegramLink(-1001234567890L, 0))
    }

    @Test fun `keeping everything leaves private files out`() = test {
        repository.snapshot.first { it.loaded }
        val open = file(5, "open.txt"); val hidden = file(6, "hidden.txt")
        queue.start()
        desk.submit(listOf(request(open), request(hidden)), Answers())
        done(2)
        val secret = repository.ensureFolder("Secret", null)
        val drive = repository.snapshot.first { it.files.size == 2 && it.folder(secret) != null }
        repository.edit(drive.folder(secret)!!, EditAction.SET_PRIVATE, "1")
        repository.edit(listOf(drive.files.single { it.name == "hidden.txt" }), EditAction.MOVE, secret)
        repository.snapshot.first { d -> d.files.any { it.name == "hidden.txt" && d.isPrivate(it) } }
        val keeper = OfflineKeeper(repository, dao, queue)
        keeper.keep(OfflineKeeper.EVERYTHING)
        val job = scope.launch { keeper.run() }
        done(3)
        job.cancel()
        assertEquals(listOf("open.txt"), dao.files().filter { it.isOffline }.map { it.name })
    }

    @Test fun `an upload that is paused halfway is never called broken`() = test {
        repository.snapshot.first { it.loaded }
        queue.start()
        desk.submit(listOf(request(file(2_500_000, "film.bin"))), Answers())
        done(1)
        val row = dao.files().single()
        assertEquals(3, row.partCount)
        assertTrue(repository.broken().isEmpty())
        dao.deleteParts(listOf(row.id))
        assertEquals(listOf(row.id), repository.broken().map { it.id })
        val upload = dao.transfers(listOf(TransferStatus.COMPLETED.name)).single()
        dao.setTransferStatus(upload.id, TransferStatus.PAUSED.name, null)
        assertTrue(repository.broken().isEmpty())
    }

    // Where backup puts things

    private suspend fun where(id: String) = DriveSnapshot(dao.folders().map { it.toModel() }, loaded = true).path(id).joinToString("/") { it.name }

    @Test fun `backup keeps photos and videos apart`() = test {
        val home = BackupFolders(repository)
        assertEquals("Backup/Photos/Camera", where(home.place("Camera", BackupShelf.PHOTOS)))
        assertEquals("Backup/Videos/Camera", where(home.place("Camera", BackupShelf.VIDEOS)))
        val side = home.place("Screenshots", BackupShelf.PHOTOS)
        assertTrue(dao.folder(side)!!.toModel().noPhotos)
        assertEquals(side, home.place("Screenshots", BackupShelf.PHOTOS))
        assertEquals(6, dao.folders().size)
    }

    @Test fun `backup follows its folders when they are renamed, moved or read again from Telegram`() = test {
        val home = BackupFolders(repository)
        val camera = home.place("Camera", BackupShelf.PHOTOS)
        val top = dao.folders().single { it.name == "Backup" }.id
        val mine = repository.ensureFolder("Mine", null)
        outbox.editFolder(top, EditAction.RENAME, "Pixel")
        outbox.editFolder(camera, EditAction.MOVE, mine)
        assertEquals(camera, home.place("Camera", BackupShelf.PHOTOS))
        outbox.flush(FakeChannel.CHAT)
        // As a newly installed phone would read it.
        val read = channel.messages.values.mapNotNull { (MessageCodec.decode(it) as? DriveRecord.Folder)?.folder }
        assertEquals(setOf("backup", "backup/photos", "backup/photos/Camera"), read.mapNotNull { it.role }.toSet())
        assertEquals("Pixel", read.single { it.role == "backup" }.name)
    }

    @Test fun `odd folder names survive as roles`() = test {
        val home = BackupFolders(repository)
        val odd = home.place("A;b=c %", BackupShelf.VIDEOS)
        outbox.flush(FakeChannel.CHAT)
        assertEquals("backup/videos/A;b=c %", channel.messages.values.mapNotNull { (MessageCodec.decode(it) as? DriveRecord.Folder)?.folder }.single { it.id == odd }.role)
        assertEquals(odd, home.place("A;b=c %", BackupShelf.VIDEOS))
    }

    @Test fun `backup never fills a folder in the trash`() = test {
        val home = BackupFolders(repository)
        val old = home.place("Camera", BackupShelf.PHOTOS)
        outbox.editFolder(dao.folders().single { it.name == "Backup" }.id, EditAction.TRASH)
        val fresh = home.place("Camera", BackupShelf.PHOTOS)
        assertTrue(old != fresh)
        assertEquals("Backup/Photos/Camera", where(fresh))
    }

    @Test fun `a folder with the usual name is used and takes the role on`() = test {
        val mine = repository.ensureFolder("Phone backup", null)
        val old = repository.ensureFolder("Phone photos", null)
        BackupFolders(repository).place("Camera", BackupShelf.PHOTOS)
        assertEquals("backup", dao.folder(mine)!!.toModel().role)
        assertNull(dao.folder(old)!!.toModel().role)
        assertEquals("Backup", dao.folder(mine)!!.name)
        outbox.flush(FakeChannel.CHAT)
        assertEquals("backup", dao.folder(mine)!!.toModel().role)
    }

    @Test fun `someone's own Backup folder is left alone`() = test {
        val own = repository.ensureFolder("Backup", null)
        val camera = BackupFolders(repository).place("Camera", BackupShelf.PHOTOS)
        assertNull(dao.folder(own)!!.toModel().role)
        assertEquals("Phone backup/Photos/Camera", where(camera))
        // And it stays that way the next time round.
        assertEquals(camera, BackupFolders(repository).place("Camera", BackupShelf.PHOTOS))
        assertEquals("Phone backup/Photos/Camera", where(camera))
    }

    @Test fun `the backup folder from before gets the shorter name and keeps its files`() = test {
        val old = repository.ensureRole("backup", "Phone backup", null)
        val camera = BackupFolders(repository).place("Camera", BackupShelf.PHOTOS)
        assertEquals("Backup/Photos/Camera", where(camera))
        assertEquals("Backup", dao.folder(old)!!.name)
        outbox.flush(FakeChannel.CHAT)
        assertEquals("Backup", channel.messages.values.mapNotNull { (MessageCodec.decode(it) as? DriveRecord.Folder)?.folder }.single { it.id == old }.name)
    }

    private fun watching(name: String, files: List<TreeFile>) = object : TreeReader(context) {
        override fun keepAccess(tree: Uri) = Result.success(Unit)
        override fun name(tree: Uri) = name
        override fun files(tree: Uri, subfolders: Boolean) = files.filter { subfolders || it.path.isEmpty() }
    }
    private fun found(name: String, mime: String, path: List<String> = emptyList()) = file(5 + name.length, name).let { TreeFile(Uri.fromFile(it), path, SourceInfo(name, it.length(), mime), 0L) }

    @Test fun `each type of file in a watched folder gets its own place`() = test {
        repository.snapshot.first { it.loaded }
        val files = listOf(
            found("a.pdf", "application/pdf"), found("song.mp3", "audio/mpeg"), found("pic.jpg", "image/jpeg"), found("clip.mp4", "video/mp4"),
            found("old.zip", "application/zip"), found("app.apk", "application/vnd.android.package-archive"), found("deep.pdf", "application/pdf", listOf("2025")),
        )
        queue.start()
        val watched = WatchedFolders(watching("Stuff", files), dao, { repository }, { queue })
        watched.add(Uri.parse("content://tree"), WatchOptions())
        done(7)
        assertEquals(
            mapOf(
                "a.pdf" to "Backup/Documents/Stuff", "song.mp3" to "Backup/Audio/Stuff", "pic.jpg" to "Backup/Photos/Stuff", "clip.mp4" to "Backup/Videos/Stuff",
                "old.zip" to "Backup/Other files/Stuff", "app.apk" to "Backup/Other files/Stuff", "deep.pdf" to "Backup/Documents/Stuff/2025",
            ),
            dao.files().associate { it.name to where(it.folderId!!) },
        )
        watched.check()
        assertEquals(7, dao.transfers(TransferStatus.entries.map { it.name }).size)
    }

    @Test fun `a watched folder sent to a chosen place stays together`() = test {
        repository.snapshot.first { it.loaded }
        val mine = repository.ensureFolder("Work", null)
        queue.start()
        WatchedFolders(watching("Stuff", listOf(found("a.pdf", "application/pdf"), found("pic.jpg", "image/jpeg"))), dao, { repository }, { queue })
            .add(Uri.parse("content://tree"), WatchOptions(folderId = mine))
        done(2)
        assertEquals(setOf<String?>(mine), dao.files().map { it.folderId }.toSet())
    }

    @Test fun `hiding a watched folder from Timeline hides its photos and can be undone`() = test {
        repository.snapshot.first { it.loaded }
        val watched = WatchedFolders(watching("Stuff", emptyList()), dao, { repository }, { queue })
        watched.add(Uri.parse("content://tree"), WatchOptions(inTimeline = false))
        fun hidden() = runBlocking { dao.folders().filter { it.name == "Stuff" }.map { it.noPhotos } }
        assertEquals(listOf(true, true), hidden())
        watched.change(dao.watched().single(), WatchOptions(inTimeline = true))
        assertEquals(listOf(false, false), hidden())
    }

    @Test fun `backup uses the folder someone chose until it is gone`() = test {
        val home = BackupFolders(repository)
        val trips = repository.ensureFolder("Trips", null)
        val mine = repository.ensureFolder("Lisbon", trips)
        assertEquals(mine, home.place("Camera", BackupShelf.PHOTOS, mine))
        assertEquals(mine, home.place("Camera", BackupShelf.VIDEOS, mine))
        assertEquals(2, dao.folders().size)
        outbox.editFolder(trips, EditAction.TRASH)
        assertEquals("Backup/Photos/Camera", where(home.place("Camera", BackupShelf.PHOTOS, mine)))
        assertEquals("Backup/Photos/Camera", where(home.place("Camera", BackupShelf.PHOTOS, "gone")))
    }

    @Test fun `chosen places are remembered for each phone folder`() = test {
        preferences.setBackupPlace("a|1", "f1")
        preferences.setBackupPlace("b", "f2")
        preferences.setBackupPlace("b", "f3")
        assertEquals(mapOf("a|1" to "f1", "b" to "f3"), preferences.current().backupPlaces)
        preferences.setBackupPlace("a|1", null)
        preferences.setBackupPlace("b", null)
        assertTrue(preferences.current().backupPlaces.isEmpty())
    }
}
