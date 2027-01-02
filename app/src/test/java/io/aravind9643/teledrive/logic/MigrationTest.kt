package io.aravind9643.teledrive.logic

import io.aravind9643.teledrive.data.local.DriveDatabase
import android.content.Context
import android.database.sqlite.SQLiteDatabase
import androidx.test.core.app.ApplicationProvider
import kotlinx.coroutines.runBlocking
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import java.io.File

/** Opens a database as an early version left it. Room itself checks that every table comes out right. */
@RunWith(RobolectricTestRunner::class)
class MigrationTest {
    @Test fun `an old index and its waiting edits survive the update`() = runBlocking {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val path = context.getDatabasePath(DriveDatabase.NAME).apply { parentFile!!.mkdirs() }
        SQLiteDatabase.openOrCreateDatabase(path, null).use { old ->
            val schema = Json.parseToJsonElement(File("schemas/io.aravind9643.teledrive.data.local.DriveDatabase/2.json").readText())
            // Version 1 had the same tables apart from these two.
            for (entity in schema.jsonObject.getValue("database").jsonObject.getValue("entities").jsonArray.map { it.jsonObject }) {
                val table = entity.getValue("tableName").jsonPrimitive.content
                if (table == "transfers") continue
                val create = entity.getValue("createSql").jsonPrimitive.content.replace("\${TABLE_NAME}", table)
                old.execSQL(if (table == "backup_records") create.replace(Regex(",? `verified` INTEGER NOT NULL( DEFAULT \\S+?)?(?=,)"), "") else create)
                entity["indices"]?.jsonArray?.forEach { old.execSQL(it.jsonObject.getValue("createSql").jsonPrimitive.content.replace("\${TABLE_NAME}", table)) }
            }
            old.execSQL("CREATE TABLE transfers (id TEXT NOT NULL PRIMARY KEY, localUri TEXT NOT NULL)")
            old.execSQL("INSERT INTO albums (id, name, messageId, addedAt, changedAt, extraJson) VALUES ('a', 'Summer', 7, 1, 1, '{}')")
            old.execSQL("INSERT INTO pending_edits (targetType, targetId, targetName, action, payload, createdAt) VALUES ('file', 'f', 'x', 'STAR', '', 1)")
            old.execSQL("INSERT INTO backup_records (localUri, mediaStoreId, displayName, sizeBytes, dateTaken, bucketId, driveFileId, backedUpAt) VALUES ('content://1', 1, 'p', 1, 1, 'b', 'f', 1)")
            old.version = 1
        }
        val db = DriveDatabase.create(context)
        assertEquals("Summer", db.driveDao().albums().single().name)
        assertEquals("STAR", db.driveDao().pendingEdits().single().action)
        assertFalse(db.driveDao().backupRecords().single().verified)
        db.close()
    }

    @Test fun `an index in schema 2 keeps its transfers and backups`() = runBlocking {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val path = context.getDatabasePath(DriveDatabase.NAME).apply { parentFile!!.mkdirs() }
        SQLiteDatabase.openOrCreateDatabase(path, null).use { old ->
            val schema = Json.parseToJsonElement(File("schemas/io.aravind9643.teledrive.data.local.DriveDatabase/2.json").readText())
            for (entity in schema.jsonObject.getValue("database").jsonObject.getValue("entities").jsonArray.map { it.jsonObject }) {
                val table = entity.getValue("tableName").jsonPrimitive.content
                old.execSQL(entity.getValue("createSql").jsonPrimitive.content.replace("\${TABLE_NAME}", table))
                entity["indices"]?.jsonArray?.forEach { old.execSQL(it.jsonObject.getValue("createSql").jsonPrimitive.content.replace("\${TABLE_NAME}", table)) }
            }
            old.execSQL("INSERT INTO albums (id, name, messageId, addedAt, changedAt, extraJson) VALUES ('a', 'Summer', 7, 1, 1, '{}')")
            old.execSQL("INSERT INTO backup_records (localUri, mediaStoreId, displayName, sizeBytes, dateTaken, bucketId, driveFileId, backedUpAt, verified) VALUES ('content://1', 1, 'p', 1, 1, 'b', 'f', 1, 1)")
            old.version = 2
        }
        val db = DriveDatabase.create(context)
        assertEquals("Summer", db.driveDao().albums().single().name)
        assertEquals(listOf(true to false), db.driveDao().backupRecords().map { it.verified to it.smallCopy })
        db.close()
    }

    @Test fun `folders watched in the first schema go on taking in the folders inside them`() = runBlocking {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val path = context.getDatabasePath(DriveDatabase.NAME).apply { parentFile!!.mkdirs() }
        SQLiteDatabase.openOrCreateDatabase(path, null).use { old ->
            val schema = Json.parseToJsonElement(File("schemas/io.aravind9643.teledrive.data.local.DriveDatabase/3.json").readText())
            for (entity in schema.jsonObject.getValue("database").jsonObject.getValue("entities").jsonArray.map { it.jsonObject }) {
                val table = entity.getValue("tableName").jsonPrimitive.content
                old.execSQL(entity.getValue("createSql").jsonPrimitive.content.replace("\${TABLE_NAME}", table))
                entity["indices"]?.jsonArray?.forEach { old.execSQL(it.jsonObject.getValue("createSql").jsonPrimitive.content.replace("\${TABLE_NAME}", table)) }
            }
            old.execSQL("INSERT INTO watched_folders (treeUri, name, folderId, filter, checkedAt, note) VALUES ('t', 'Scans', NULL, 'ALL', 1, '')")
            old.version = 3
        }
        val db = DriveDatabase.create(context)
        assertEquals(listOf("Scans" to true), db.driveDao().watched().map { it.name to it.subfolders })
        db.close()
    }
}
