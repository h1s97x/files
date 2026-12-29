package com.zenkit.files.data

import android.content.Context
import com.zenkit.files.domain.FileManager
import com.zenkit.files.domain.FileSystem
import com.zenkit.files.domain.StorageScanner

class AppContainer(context: Context) {
    private val appContext = context.applicationContext

    val storageRoot: String = StorageAccess.storageRoot()
    val fileSystem: FileSystem = LocalFileSystem()
    val fileManager: FileManager = FileManager(fileSystem)
    val scanner: StorageScanner = StorageScanner(fileSystem)
    val opener: FileOpener = AndroidFileOpener(appContext)
    val appearanceStore: AppearanceStore = SharedPreferencesAppearanceStore(appContext)
    val recentFilesStore: RecentFilesStore = SharedPreferencesRecentFilesStore(appContext)

    fun hasAccess(): Boolean = StorageAccess.hasAccess(appContext)
}
