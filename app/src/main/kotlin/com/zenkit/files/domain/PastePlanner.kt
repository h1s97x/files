package com.zenkit.files.domain

data class PasteItem(
    val source: String,
    val sourceName: String,
    val destination: String,
    val destinationName: String,
)

enum class SkipReason { INTO_ITSELF, SAME_DIRECTORY, DUPLICATE }

data class SkippedItem(
    val source: String,
    val reason: SkipReason,
)

data class PastePlan(
    val items: List<PasteItem>,
    val skipped: List<SkippedItem>,
)

object PastePlanner {
    fun plan(
        sources: List<String>,
        targetDir: String,
        existingNames: Collection<String>,
        mode: ClipboardMode,
        isDirectory: (String) -> Boolean = { false },
    ): PastePlan {
        val target = PathUtils.normalize(targetDir)
        val taken = existingNames.mapTo(HashSet()) { it.lowercase() }
        val seen = HashSet<String>()
        val items = ArrayList<PasteItem>()
        val skipped = ArrayList<SkippedItem>()

        for (raw in sources) {
            val source = PathUtils.normalize(raw)
            if (!seen.add(source)) {
                skipped += SkippedItem(source, SkipReason.DUPLICATE)
                continue
            }
            if (PathUtils.isUnderOrSelf(target, source)) {
                skipped += SkippedItem(source, SkipReason.INTO_ITSELF)
                continue
            }
            if (mode == ClipboardMode.CUT && PathUtils.parent(source) == target) {
                skipped += SkippedItem(source, SkipReason.SAME_DIRECTORY)
                continue
            }
            val sourceName = PathUtils.nameOf(source)
            val destinationName = PathUtils.uniqueName(sourceName, isDirectory(source), taken)
            taken += destinationName.lowercase()
            items += PasteItem(
                source = source,
                sourceName = sourceName,
                destination = PathUtils.join(target, destinationName),
                destinationName = destinationName,
            )
        }
        return PastePlan(items, skipped)
    }
}
