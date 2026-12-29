package com.zenkit.files.domain

import kotlinx.coroutines.runBlocking
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertTrue

class TrashManagerTest {
    private class MemStore : TrashManifestStore {
        var items: List<TrashItem> = emptyList()
        override fun load(): List<TrashItem> = items
        override fun save(items: List<TrashItem>) {
            this.items = items
        }
    }

    @Test
    fun movesToTrashAndUndoRestoresBatch() = runBlocking {
        val fs = FakeFileSystem()
            .dir("/storage")
            .dir("/storage/trash")
            .file("/storage/a.txt")
            .dir("/storage/docs")
            .file("/storage/docs/b.txt")
        val store = MemStore()
        val manager = TrashManager(fs, "/storage/trash", store) { 1000L }

        val result = manager.moveToTrash(listOf("/storage/a.txt", "/storage/docs"))
        assertEquals(2, result.moved)
        assertTrue(result.failures.isEmpty())
        val batchId = assertNotNull(result.batchId)
        assertFalse(fs.exists("/storage/a.txt"))
        assertFalse(fs.exists("/storage/docs"))
        assertEquals(2, manager.list().size)
        assertTrue(fs.exists("/storage/trash/b_$batchId/item_0"))
        assertTrue(fs.exists("/storage/trash/b_$batchId/item_1"))

        val restored = manager.restoreBatch(batchId)
        assertEquals(2, restored.restored)
        assertTrue(restored.failures.isEmpty())
        assertTrue(fs.exists("/storage/a.txt"))
        assertTrue(fs.exists("/storage/docs"))
        assertTrue(manager.list().isEmpty())
        assertFalse(fs.exists("/storage/trash/b_$batchId"))
    }

    @Test
    fun restoreUsesUniqueNameWhenOriginalOccupied() = runBlocking {
        val fs = FakeFileSystem()
            .dir("/storage")
            .dir("/storage/trash")
            .file("/storage/a.txt")
        val manager = TrashManager(fs, "/storage/trash", MemStore()) { 2000L }

        val batchId = assertNotNull(manager.moveToTrash(listOf("/storage/a.txt")).batchId)
        fs.file("/storage/a.txt", size = 99L)

        val restored = manager.restoreBatch(batchId)
        assertEquals(1, restored.restored)
        assertTrue(restored.failures.isEmpty())
        assertEquals(99L, fs.entry("/storage/a.txt")?.size)
        assertTrue(fs.exists("/storage/a (1).txt"))
        assertEquals(0, manager.list().size)
    }

    @Test
    fun failedMovesAreReportedAndKeptOutsideManifest() = runBlocking {
        val fs = FakeFileSystem()
            .dir("/storage")
            .dir("/storage/trash")
            .file("/storage/a.txt")
            .file("/storage/x.txt")
        fs.failMove["/storage/x.txt"] = ErrorKind.PERMISSION_DENIED
        val manager = TrashManager(fs, "/storage/trash", MemStore()) { 3000L }

        val result = manager.moveToTrash(listOf("/storage/a.txt", "/storage/x.txt", "/storage/missing.txt"))
        assertEquals(1, result.moved)
        assertEquals(2, result.failures.size)
        assertEquals(ErrorKind.PERMISSION_DENIED, result.failures[0].kind)
        assertEquals(ErrorKind.NOT_FOUND, result.failures[1].kind)
        assertTrue(fs.exists("/storage/x.txt"))
        assertEquals(1, manager.list().size)
    }

    @Test
    fun purgeExpiredRemovesOldItemsOnly() = runBlocking {
        var clock = 10_000L
        val fs = FakeFileSystem()
            .dir("/storage")
            .dir("/storage/trash")
            .file("/storage/old.txt")
            .file("/storage/new.txt")
        val manager = TrashManager(fs, "/storage/trash", MemStore()) { clock }

        val old = manager.moveToTrash(listOf("/storage/old.txt"))
        clock = 10_000L + TrashManager.RETENTION_MS + 5
        val fresh = manager.moveToTrash(listOf("/storage/new.txt"))

        val purged = manager.purgeExpired()
        assertEquals(1, purged)
        assertFalse(fs.exists(manager.storedPath(TrashItem("item_0", old.batchId!!, "/storage/old.txt", false, 10_000L))))
        assertEquals(1, manager.list().size)
        assertEquals(fresh.batchId, manager.list().first().batchId)

        val restored = manager.restoreBatch(fresh.batchId!!)
        assertEquals(1, restored.restored)
        assertTrue(fs.exists("/storage/new.txt"))
    }

    @Test
    fun trimsOldestWhenExceedingMaxEntries() = runBlocking {
        var clock = 0L
        val fs = FakeFileSystem().dir("/storage").dir("/storage/trash")
        val files = (0 until TrashManager.MAX_ENTRIES + 3).map { i ->
            val path = "/storage/f$i.txt"
            fs.file(path)
            path
        }
        val manager = TrashManager(fs, "/storage/trash", MemStore()) { clock++ }
        var firstBatch: String? = null
        for (path in files) {
            val result = manager.moveToTrash(listOf(path))
            if (firstBatch == null) firstBatch = result.batchId
        }
        val kept = manager.list()
        assertEquals(TrashManager.MAX_ENTRIES, kept.size)
        assertTrue(kept.none { it.originalPath == files.first() })
        assertFalse(fs.exists("/storage/trash/b_$firstBatch/item_0"))
        assertFalse(fs.exists(files.first()))
    }

    @Test
    fun restoreSingleItemRestoreAllAndClearAll() = runBlocking {
        val fs = FakeFileSystem()
            .dir("/storage")
            .dir("/storage/trash")
            .file("/storage/a.txt")
            .file("/storage/b.txt")
            .file("/storage/c.txt")
        val manager = TrashManager(fs, "/storage/trash", MemStore()) { 4000L }

        manager.moveToTrash(listOf("/storage/a.txt", "/storage/b.txt", "/storage/c.txt"))
        assertEquals(3, manager.list().size)
        val single = manager.list().first { it.originalPath == "/storage/a.txt" }
        val one = manager.restoreItem(single.batchId, single.id)
        assertEquals(1, one.restored)
        assertTrue(one.failures.isEmpty())
        assertTrue(fs.exists("/storage/a.txt"))
        assertEquals(2, manager.list().size)

        val rest = manager.restoreAll()
        assertEquals(2, rest.restored)
        assertTrue(fs.exists("/storage/b.txt"))
        assertTrue(fs.exists("/storage/c.txt"))
        assertTrue(manager.list().isEmpty())

        val batch = assertNotNull(manager.moveToTrash(listOf("/storage/a.txt", "/storage/b.txt")).batchId)
        assertEquals(2, manager.clearAll())
        assertTrue(manager.list().isEmpty())
        assertFalse(fs.exists("/storage/a.txt"))
        assertFalse(fs.exists("/storage/b.txt"))
        assertFalse(fs.exists("/storage/trash/b_$batch"))
    }

    private class FlakyBatchStatFs(private val delegate: FakeFileSystem) : FileSystem by delegate {
        override suspend fun stat(path: String): FileEntry? {
            if (PathUtils.nameOf(path).startsWith("b_")) throw IllegalStateException("probe failed")
            return delegate.stat(path)
        }
    }

    @Test
    fun batchIdProbeFailureDoesNotAbortDelete() = runBlocking {
        val base = FakeFileSystem()
            .dir("/storage")
            .dir("/app/trash")
            .file("/storage/a.txt")
        val manager = TrashManager(FlakyBatchStatFs(base), "/app/trash", MemStore()) { 1000L }

        val result = manager.moveToTrash(listOf("/storage/a.txt"))
        assertEquals(1, result.moved)
        assertTrue(result.failures.isEmpty())
        assertEquals(1, manager.list().size)
        assertFalse(base.exists("/storage/a.txt"))
    }

    @Test
    fun codecRoundTripAndIgnoresBadLines() {
        val items = listOf(
            TrashItem("item_0", "123", "/storage/a\tb.txt", false, 50L),
            TrashItem("item_1", "124", "/storage/docs", true, 40L),
        )
        val decoded = TrashCodec.decode(TrashCodec.encode(items))
        assertEquals(items, decoded)
        assertEquals(items, TrashCodec.decode(TrashCodec.encode(items) + "\nbroken\n1\t2\t3\t4\t5"))
        assertTrue(TrashCodec.decode(null).isEmpty())
        assertTrue(TrashCodec.decode("").isEmpty())
    }
}
