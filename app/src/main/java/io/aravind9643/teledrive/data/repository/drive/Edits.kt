package io.aravind9643.teledrive.data.repository.drive

import io.aravind9643.teledrive.data.model.DriveFile
import io.aravind9643.teledrive.data.model.DriveFolder
import io.aravind9643.teledrive.data.model.EditAction
import io.aravind9643.teledrive.data.remote.protocol.CaptionProtocol
/** One change, applied the same way to the phone's copy and later to Telegram's. */
fun DriveFile.applying(action: EditAction, payload: String, at: Long): DriveFile = when (action) {
    EditAction.RENAME -> copy(name = payload.trim())
    EditAction.MOVE -> copy(folderId = payload.ifBlank { null })
    EditAction.STAR -> copy(starred = true)
    EditAction.UNSTAR -> copy(starred = false)
    EditAction.TRASH -> copy(trashedAt = at)
    EditAction.RESTORE -> copy(trashedAt = null, replacedBy = null)
    EditAction.REPLACE -> copy(trashedAt = at, replacedBy = payload)
    EditAction.SET_ALBUMS -> copy(albumIds = payload.split(',').filter { it.isNotBlank() })
    EditAction.SET_PRIVATE -> copy(isPrivate = payload == "1")
    EditAction.SET_NO_PHOTOS -> copy(noPhotos = payload == "1")
    EditAction.SET_ROLE, EditAction.CREATE -> this
}.copy(changedAt = at)

fun DriveFolder.applying(action: EditAction, payload: String, at: Long): DriveFolder = when (action) {
    EditAction.RENAME -> copy(name = payload.trim())
    EditAction.MOVE -> copy(parentId = payload.ifBlank { null })
    EditAction.STAR -> copy(starred = true)
    EditAction.UNSTAR -> copy(starred = false)
    EditAction.TRASH -> copy(trashedAt = at)
    EditAction.RESTORE -> copy(trashedAt = null)
    EditAction.SET_PRIVATE -> copy(isPrivate = payload == "1")
    EditAction.SET_NO_PHOTOS -> copy(noPhotos = payload == "1")
    EditAction.SET_ROLE -> copy(extra = extra + (DriveFolder.ROLE to CaptionProtocol.escapeValue(payload)))
    EditAction.SET_ALBUMS, EditAction.REPLACE, EditAction.CREATE -> this
}.copy(changedAt = at)
