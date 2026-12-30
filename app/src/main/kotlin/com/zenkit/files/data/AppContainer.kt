package com.zenkit.files.data

import android.content.Context
import com.zenkit.files.domain.FileManager
import com.zenkit.files.domain.FileSystem
import com.zenkit.files.domain.StorageScanner
import com.zenkit.files.domain.TrashManager
import java.io.File

/** ViewModel 依赖的容器能力抽象，便于在 JVM 单测中替换为内存实现。 */
interface AppDependencies {
    val storageRoot: String
    val fileSystem: FileSystem
    val fileManager: FileManager
    val scanner: StorageScanner
    val opener: FileOpener
    val previewLoader: PreviewLoader
    val appearanceStore: AppearanceStore
    val recentFilesStore: RecentFilesStore
    val trashManager: TrashManager

    fun hasAccess(): Boolean
}

class AppContainer(context: Context) : AppDependencies {
    private val appContext = context.applicationContext

    override val storageRoot: String = StorageAccess.storageRoot()
    override val fileSystem: FileSystem = LocalFileSystem()
    override val fileManager: FileManager = FileManager(fileSystem)
    override val scanner: StorageScanner = StorageScanner(fileSystem)
    override val opener: FileOpener = AndroidFileOpener(appContext)
    override val previewLoader: PreviewLoader = AndroidPreviewLoader()
    override val appearanceStore: AppearanceStore = SharedPreferencesAppearanceStore(appContext)
    override val recentFilesStore: RecentFilesStore = SharedPreferencesRecentFilesStore(appContext)
    override val trashManager: TrashManager = TrashManager(
        fs = fileSystem,
        trashDir = File(appContext.getExternalFilesDir(null) ?: appContext.filesDir, "trash")
            .apply { mkdirs() }
            .absolutePath,
        store = SharedPreferencesTrashManifestStore(appContext),
    )

    override fun hasAccess(): Boolean = StorageAccess.hasAccess(appContext)
}
