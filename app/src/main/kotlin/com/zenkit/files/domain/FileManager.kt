package com.zenkit.files.domain

class FileManager(private val fs: FileSystem) {

    suspend fun paste(
        clipboard: ClipboardState,
        targetDir: String,
        onProgress: (PasteProgress) -> Unit = {},
        isCancelled: () -> Boolean = { false },
    ): PasteResult {
        val target = PathUtils.normalize(targetDir)
        val existing = try {
            fs.list(target)
        } catch (e: FileOpException) {
            return PasteResult(
                succeeded = 0,
                skipped = emptyList(),
                failures = clipboard.paths.map { OpFailure(PathUtils.normalize(it), e.kind) },
                cancelled = false,
            )
        }
        val dirCache = HashMap<String, Boolean>()
        for (path in clipboard.paths) {
            val normalized = PathUtils.normalize(path)
            if (normalized !in dirCache) {
                dirCache[normalized] = try {
                    fs.stat(normalized)?.isDirectory == true
                } catch (_: Exception) {
                    false
                }
            }
        }
        val plan = PastePlanner.plan(
            sources = clipboard.paths,
            targetDir = target,
            existingNames = existing.map { it.name },
            mode = clipboard.mode,
            isDirectory = { dirCache[PathUtils.normalize(it)] == true },
        )
        val failures = ArrayList<OpFailure>()
        var succeeded = 0
        var cancelled = false
        val total = plan.items.size
        for ((index, item) in plan.items.withIndex()) {
            if (isCancelled()) {
                cancelled = true
                break
            }
            val progress: (CopyProgress) -> Unit = { copy ->
                onProgress(PasteProgress(index + 1, total, item.sourceName, copy))
            }
            try {
                when (clipboard.mode) {
                    ClipboardMode.COPY -> fs.copyTo(item.source, item.destination, progress, isCancelled)
                    ClipboardMode.CUT -> {
                        onProgress(PasteProgress(index + 1, total, item.sourceName, null))
                        fs.moveTo(item.source, item.destination)
                    }
                }
                succeeded++
            } catch (e: FileOpException) {
                if (e.kind == ErrorKind.CANCELLED) {
                    cancelled = true
                    break
                }
                failures += OpFailure(item.source, e.kind)
            } catch (_: Exception) {
                failures += OpFailure(item.source, ErrorKind.IO_ERROR)
            }
        }
        return PasteResult(succeeded, plan.skipped, failures, cancelled)
    }

    suspend fun deleteAll(
        paths: List<String>,
        onProgress: (done: Int, total: Int) -> Unit = { _, _ -> },
    ): BatchResult {
        val failures = ArrayList<OpFailure>()
        var succeeded = 0
        val total = paths.size
        for ((index, raw) in paths.withIndex()) {
            val path = PathUtils.normalize(raw)
            try {
                fs.delete(path)
                succeeded++
            } catch (e: FileOpException) {
                failures += OpFailure(path, e.kind)
            } catch (_: Exception) {
                failures += OpFailure(path, ErrorKind.IO_ERROR)
            }
            onProgress(index + 1, total)
        }
        return BatchResult(succeeded, failures)
    }
}
