package com.zenkit.files

import android.app.Application
import com.zenkit.files.data.AppContainer

class FilesApplication : Application() {
    val container: AppContainer by lazy { AppContainer(this) }
}
