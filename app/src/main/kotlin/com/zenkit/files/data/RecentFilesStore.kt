package com.zenkit.files.data

import android.content.Context
import com.zenkit.files.domain.RecentFile
import com.zenkit.files.domain.RecentFiles

interface RecentFilesStore {
    fun load(): List<RecentFile>
    fun save(items: List<RecentFile>)
}

class SharedPreferencesRecentFilesStore(context: Context) : RecentFilesStore {
    private val prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    override fun load(): List<RecentFile> = RecentFiles.decode(prefs.getString(KEY_ITEMS, null))

    override fun save(items: List<RecentFile>) {
        prefs.edit().putString(KEY_ITEMS, RecentFiles.encode(items)).apply()
    }

    private companion object {
        const val PREFS_NAME = "recent_files"
        const val KEY_ITEMS = "items"
    }
}
