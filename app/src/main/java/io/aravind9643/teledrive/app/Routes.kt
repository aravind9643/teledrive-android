package io.aravind9643.teledrive.app

import kotlinx.serialization.Serializable

/** Every screen's place in the navigation graph. Their names are saved with the back stack. */
@Serializable object HomeRoute
@Serializable data class FolderRoute(val id: String, val highlight: String? = null)
@Serializable data class AlbumRoute(val id: String)
@Serializable data class ViewerRoute(val id: String)
@Serializable data class EditRoute(val id: String)
@Serializable object ActivityRoute
@Serializable object SettingsRoute
@Serializable data class SettingsPageRoute(val page: String)
@Serializable object BackupRoute
@Serializable object FreeUpRoute
@Serializable object ImportRoute
@Serializable data class TrashRoute(val private: Boolean = false)
@Serializable object OfflineRoute
@Serializable object PrivateRoute
@Serializable object HealthRoute
@Serializable object WaitingRoute
@Serializable object BackupQueueRoute
@Serializable object WatchedRoute
@Serializable object SpaceRoute
@Serializable object ConnectionRoute
@Serializable object ChatsRoute
