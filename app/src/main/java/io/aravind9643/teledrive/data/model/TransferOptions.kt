package io.aravind9643.teledrive.data.model

import kotlinx.serialization.Serializable

/** What an upload should become once it's in the drive, and the rules it travels under. */
@Serializable
data class TransferOptions(
    val starred: Boolean = false,
    val noPhotos: Boolean = false,
    val albumIds: List<String> = emptyList(),
    /** The file this one takes the place of. It goes to the trash once the upload is in. */
    val replaces: String? = null,
    /** Size of the original, when a small copy is sent ahead of it. */
    val smallCopyOf: Long? = null,
    /** Puts the original in the message that holds its small copy. */
    val original: Boolean = false,
    /** The person said mobile data is fine for this one. */
    val anyNetwork: Boolean = false,
    val wifiOnly: Boolean = false,
    val attempts: Int = 0,
    /** The watched folder it came from. */
    val watched: String? = null,
    /** Its entry in a Google Photos import. */
    val importKey: String? = null,
    /** Folders under TeleDrive on the phone to save a download in. Null keeps it inside the app, for offline. */
    val saveTo: String? = null,
)
