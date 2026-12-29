package com.zenkit.files.data

import android.content.Context
import com.zenkit.files.domain.TrashCodec
import com.zenkit.files.domain.TrashItem
import com.zenkit.files.domain.TrashManifestStore

class SharedPreferencesTrashManifestStore(context: Context) : TrashManifestStore {
    private val prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    override fun load(): List<TrashItem> = TrashCodec.decode(prefs.getString(KEY_ITEMS, null))

    override fun save(items: List<TrashItem>) {
        if (items.isEmpty()) {
            prefs.edit().remove(KEY_ITEMS).apply()
        } else {
            prefs.edit().putString(KEY_ITEMS, TrashCodec.encode(items)).apply()
        }
    }

    private companion object {
        const val PREFS_NAME = "trash_bin"
        const val KEY_ITEMS = "items"
    }
}
