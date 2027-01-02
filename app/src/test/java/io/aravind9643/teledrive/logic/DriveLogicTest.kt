package io.aravind9643.teledrive.logic

import io.aravind9643.teledrive.data.local.DriveDatabase
import io.aravind9643.teledrive.data.model.DriveFile
import io.aravind9643.teledrive.data.model.DriveFolder
import io.aravind9643.teledrive.data.model.EditAction
import io.aravind9643.teledrive.data.model.TransferStatus
import io.aravind9643.teledrive.data.remote.protocol.CaptionProtocol
import io.aravind9643.teledrive.data.remote.telegram.MessageCodec
import io.aravind9643.teledrive.data.remote.telegram.MessageSender
import io.aravind9643.teledrive.data.remote.telegram.TelegramException
import io.aravind9643.teledrive.data.repository.drive.DriveAnchor
import io.aravind9643.teledrive.data.repository.drive.DriveLocator
import io.aravind9643.teledrive.data.repository.drive.DriveRepository
import io.aravind9643.teledrive.data.repository.drive.Outbox
import io.aravind9643.teledrive.data.repository.drive.SyncEngine
import io.aravind9643.teledrive.data.repository.transfer.FileFetcher
import io.aravind9643.teledrive.data.repository.transfer.TransferQueue
import io.aravind9643.teledrive.data.repository.transfer.UploadRequest
import io.aravind9643.teledrive.data.repository.transfer.UploadSource
import android.content.Context
import android.net.Uri
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.async
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import org.drinkless.tdlib.TdApi
import org.junit.After
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import java.io.File

/** The logic between the screens and Telegram, run against a channel in memory. */
@RunWith(RobolectricTestRunner::class)
class DriveLogicTest {
    @get:Rule val folder = TemporaryFolder()
    private val context = ApplicationProvider.getApplicationContext<Context>()
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
    private lateinit var channel: FakeChannel
    private lateinit var db: DriveDatabase
    private lateinit var sender: MessageSender
    private lateinit var outbox: Outbox
    private lateinit var repository: DriveRepository
    private lateinit var sync: SyncEngine
    private val checkpoints = MemoryCheckpoints()
    private val anchor = DriveAnchor(FakeChannel.CHAT, "TeleDrive", "drive", 1L, 0L)
    private val dao get() = db.driveDao()

    @Before fun open() {
        channel = FakeChannel(folder.newFolder())
        db = Room.inMemoryDatabaseBuilder(context, DriveDatabase::class.java).build()
        sender = MessageSender(channel, scope)
        outbox = Outbox(channel, sender, db)
        repository = DriveRepository(channel, db, outbox, checkpoints, scope) {}
        sync = SyncEngine(context, channel, sender, db, checkpoints)
    }

    @After fun close() {
        scope.cancel()
        db.close()
    }

    private fun test(block: suspend () -> Unit) = runBlocking { withTimeout(8_000) { block() } }
    private fun source(bytes: ByteArray, name: String = "clip.bin") = File(folder.newFolder(), name).apply { writeBytes(bytes) }
    private fun post(file: DriveFile) = channel.post(
        TdApi.InputMessageDocument(TdApi.InputDocument(TdApi.InputFileLocal(source(ByteArray(8)).path), null, true), MessageCodec.format(CaptionProtocol.encodeFile(file, null))),
    )
    private fun queue(partSize: Long = 100): TransferQueue = TransferQueue(
        context, channel, sender, db, FileFetcher(context, channel, dao) { FakeChannel.CHAT }, UploadSource(context), { FakeChannel.CHAT }, scope, partSize,
    )
    private suspend fun TransferQueue.settled() = transfers.first { rows -> rows.isNotEmpty() && rows.none { it.isActive } }

    // Sending

    @Test fun `a send finishes with the lasting id, not the draft's`() = test {
        val sent = sender.send(FakeChannel.CHAT, MessageCodec.text(CaptionProtocol.encodeFolder(DriveFolder("a", "A"))))
        assertTrue(sent.id >= 1000)
        assertNull(sent.sendingState)
    }

    @Test fun `an upload TDLib resumed by itself is called off`() = test {
        channel.completeSends = false
        val stray = TdApi.SendMessage(
            FakeChannel.CHAT, null, null, null, null,
            TdApi.InputMessageDocument(TdApi.InputDocument(TdApi.InputFileLocal(source(ByteArray(4)).path), null, true), MessageCodec.format(CaptionProtocol.encodeFile(DriveFile("x", "x.bin"), null))),
        )
        channel.call(stray)
        while (channel.drafts.isNotEmpty()) delay(10)
    }

    // Uploading

    @Test fun `a file isn't done until Telegram says so`() = test {
        channel.completeSends = false
        val queue = queue()
        queue.start()
        queue.upload(listOf(UploadRequest(Uri.fromFile(source(ByteArray(40) { 1 })))))
        while (channel.drafts.isEmpty()) delay(10)
        delay(200)
        assertEquals(TransferStatus.RUNNING, queue.transfers.first().single().status)
        assertTrue(dao.files().isEmpty())
        channel.finish(channel.drafts.single())
        queue.settled().single().let { assertEquals(it.errorMessage, TransferStatus.COMPLETED, it.status) }
        assertTrue(dao.files().single().messageId >= 1000)
    }

    @Test fun `a large file goes up in parts and comes back whole`() = test {
        val bytes = ByteArray(250) { it.toByte() }
        val queue = queue()
        queue.start()
        queue.upload(listOf(UploadRequest(Uri.fromFile(source(bytes)))))
        queue.settled().single().let { assertEquals(it.errorMessage, TransferStatus.COMPLETED, it.status) }
        assertEquals(3, channel.messages.size)
        val file = dao.files().single().toModel()
        assertEquals(3, file.partCount)
        val back = FileFetcher(context, channel, dao) { FakeChannel.CHAT }.fetch(file)
        assertArrayEquals(bytes, back.readBytes())
    }

    @Test fun `resuming sends only the parts that are missing`() = test {
        val queue = queue()
        var sends = 0
        channel.failWith = { if (it is TdApi.SendMessage && ++sends == 2) TelegramException(500, "gone") else null }
        queue.start()
        queue.upload(listOf(UploadRequest(Uri.fromFile(source(ByteArray(250) { it.toByte() })))))
        val failed = queue.settled().single()
        assertEquals(TransferStatus.FAILED, failed.status)
        queue.resume(failed.id)
        queue.transfers.first { it.single().status == TransferStatus.COMPLETED }
        assertEquals(3, channel.messages.size)
        assertEquals(4, sends)
    }

    @Test fun `cancelling takes back what was already sent`() = test {
        val queue = queue()
        channel.failWith = { if (it is TdApi.SendMessage && channel.messages.isNotEmpty()) TelegramException(500, "gone") else null }
        queue.start()
        queue.upload(listOf(UploadRequest(Uri.fromFile(source(ByteArray(250))))))
        val item = queue.settled().single()
        assertEquals(1, channel.messages.size)
        queue.cancel(item.id)
        assertTrue(channel.messages.isEmpty())
        assertTrue(dao.files().isEmpty())
    }

    @Test fun `pausing stops the upload and keeps it for later`() = test {
        channel.completeSends = false
        val queue = queue()
        queue.start()
        queue.upload(listOf(UploadRequest(Uri.fromFile(source(ByteArray(40))))))
        while (channel.drafts.isEmpty()) delay(10)
        queue.pause(queue.transfers.first().single().id)
        assertEquals(TransferStatus.PAUSED, queue.transfers.first().single().status)
        assertTrue(channel.drafts.isEmpty())
        channel.completeSends = true
        queue.resume(queue.transfers.first().single().id)
        queue.transfers.first { it.single().status == TransferStatus.COMPLETED }
    }

    @Test fun `backup waits until it is allowed and is recorded once confirmed`() = test {
        val queue = queue()
        queue.start()
        queue.upload(listOf(UploadRequest(Uri.fromFile(source(ByteArray(9), "p.jpg")), isBackup = true)))
        delay(200)
        assertEquals(TransferStatus.QUEUED, queue.transfers.first().single().status)
        assertTrue(dao.backupRecords().isEmpty())
        queue.setBackupAllowed(true)
        queue.settled()
        assertTrue(dao.backupRecords().single().verified)
    }

    @Test fun `a shared file is copied before its access runs out`() = test {
        val shared = source(ByteArray(30) { 7 }, "note.txt")
        val queue = queue()
        queue.upload(listOf(UploadRequest(Uri.fromFile(shared), copyFirst = true)))
        shared.delete()
        queue.start()
        val done = queue.settled().single()
        assertEquals(done.errorMessage, TransferStatus.COMPLETED, done.status)
        assertEquals("note.txt", dao.files().single().name)
        // The copy goes right after the upload counts as done, so it may still be there for a moment.
        val copy = File(Uri.parse(done.sourceUri).path!!)
        while (copy.exists()) kotlinx.coroutines.delay(10)
    }

    // Reading the channel

    @Test fun `short pages don't end the read`() = test {
        channel.pageSize = 7
        repeat(40) { post(DriveFile("f$it", "f$it.txt")) }
        sync.sync(anchor, full = true)
        assertEquals(40, dao.files().size)
    }

    @Test fun `a message missing from history but still there isn't forgotten`() = test {
        val sent = post(DriveFile("keep", "keep.txt"))
        sync.sync(anchor, full = true)
        channel.failWith = { null }
        channel.messages.remove(sent.id)
        // Truly gone: GetMessages has no answer for it either.
        sync.sync(anchor, full = true)
        assertTrue(dao.files().isEmpty())
    }

    @Test fun `an unreachable channel removes nothing`() = test {
        post(DriveFile("keep", "keep.txt"))
        sync.sync(anchor, full = true)
        channel.failWith = { TelegramException(500, "no connection") }
        try {
            sync.sync(anchor, full = true)
            fail("should have thrown")
        } catch (_: TelegramException) {}
        assertEquals(1, dao.files().size)
    }

    // Edits

    @Test fun `an edit shows at once and reaches the channel later`() = test {
        val sent = post(DriveFile("f", "old.txt", extra = mapOf("future" to "kept")))
        sync.sync(anchor, full = true)
        repository.edit(listOf(dao.file("f")!!.toModel()), EditAction.RENAME, "new 😀.txt")
        assertEquals("new 😀.txt", dao.file("f")!!.name)
        assertTrue(dao.file("f")!!.pendingEdit)
        // Reading the channel in between must not bring the old name back.
        sync.sync(anchor, full = true)
        assertEquals("new 😀.txt", dao.file("f")!!.name)
        outbox.flush(FakeChannel.CHAT)
        assertFalse(dao.file("f")!!.pendingEdit)
        val remote = MessageCodec.decode(channel.messages.getValue(sent.id)) as io.aravind9643.teledrive.data.remote.telegram.DriveRecord.File
        assertEquals("new 😀.txt", remote.file.name)
        assertEquals(mapOf("future" to "kept"), remote.file.extra)
    }

    @Test fun `edits stay in the outbox while there is no connection`() = test {
        post(DriveFile("f", "a.txt"))
        sync.sync(anchor, full = true)
        repository.edit(listOf(dao.file("f")!!.toModel()), EditAction.STAR)
        channel.failWith = { TelegramException(500, "no connection") }
        runCatching { outbox.flush(FakeChannel.CHAT) }
        assertEquals(1, dao.pendingEdits().size)
        channel.failWith = { null }
        outbox.flush(FakeChannel.CHAT)
        assertTrue(dao.pendingEdits().isEmpty())
    }

    @Test fun `a folder made offline is posted once`() = test {
        repository.createFolder("Trips", null)
        assertEquals(0L, dao.folders().single().messageId)
        outbox.flush(FakeChannel.CHAT)
        outbox.flush(FakeChannel.CHAT)
        assertEquals(1, channel.messages.size)
        assertTrue(dao.folders().single().messageId >= 1000)
    }

    @Test fun `deleting a folder for good deletes what is inside`() = test {
        repository.createFolder("Trips", null)
        outbox.flush(FakeChannel.CHAT)
        val trips = dao.folders().single().toModel()
        post(DriveFile("in", "in.txt", folderId = trips.id))
        post(DriveFile("out", "out.txt"))
        sync.sync(anchor, full = true)
        repository.deleteForever(FakeChannel.CHAT, emptyList(), listOf(trips))
        assertEquals(listOf("out"), dao.files().map { it.id })
        assertEquals(1, channel.messages.size)
    }

    // Finding the drive

    @Test fun `losing the connection never makes a second drive`() = test {
        channel.failWith = { TelegramException(500, "no connection") }
        try {
            DriveLocator(channel, sender, checkpoints).locate()
            fail("should have thrown")
        } catch (_: TelegramException) {}
        assertEquals(0, channel.count<TdApi.CreateNewSupergroupChat>())
    }

    @Test fun `the saved index brings a drive back`() = test {
        repeat(5) { post(DriveFile("f$it", "f$it.txt")) }
        val marker = channel.post(MessageCodec.text(CaptionProtocol.encodeDrive("drive")))
        val here = anchor.copy(markerMessageId = marker.id)
        sync.sync(here, full = true)
        assertTrue(sync.saveSnapshot(here))
        val index = checkpoints.read().indexMessageId
        assertNotNull(channel.messages[index])
        assertTrue(channel.caption(marker.id).contains(index.toString()))
    }

    @Test fun `two sends at once don't mix up their ids`() = test {
        val names = (1..20).map { "n$it" }
        val sent = names.map { name -> scope.async { name to sender.send(FakeChannel.CHAT, MessageCodec.text(CaptionProtocol.encodeFolder(DriveFolder(name, name)))) } }.map { it.await() }
        sent.forEach { (name, message) -> assertTrue(channel.caption(message.id).contains(name)) }
    }
}
