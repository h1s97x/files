package com.zenkit.files.data

import android.content.Context
import com.zenkit.files.domain.FileManager
import com.zenkit.files.domain.FileSystem
import com.zenkit.files.domain.StorageScanner
import com.zenkit.files.domain.TrashManager
import java.io.File

class AppContainer(context: Context) {
    private val appContext = context.applicationContext

    val storageRoot: String = StorageAccess.storageRoot()
    val fileSystem: FileSystem = LocalFileSystem()
    val fileManager: FileManager = FileManager(fileSystem)
    val scanner: StorageScanner = StorageScanner(fileSystem)
    val opener: FileOpener = AndroidFileOpener(appContext)
    val appearanceStore: AppearanceStore = SharedPreferencesAppearanceStore(appContext)
    val recentFilesStore: RecentFilesStore = SharedPreferencesRecentFilesStore(appContext)
    val trashManager: TrashManager = TrashManager(
        fs = fileSystem,
        trashDir = File(appContext.getExternalFilesDir(null) ?: appContext.filesDir, "trash")
            .apply { mkdirs() }
            .absolutePath,
        store = SharedPreferencesTrashManifestStore(appContext),
    )

    fun hasAccess(): Boolean = StorageAccess.hasAccess(appContext)
}
