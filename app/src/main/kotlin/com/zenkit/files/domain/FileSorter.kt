package com.zenkit.files.domain

object FileSorter {
    fun sort(entries: List<FileEntry>, spec: SortSpec): List<FileEntry> {
        val fieldComparator: Comparator<FileEntry> = when (spec.field) {
            SortField.NAME -> compareBy<FileEntry> { it.name.lowercase() }.thenBy { it.name }
            SortField.TIME -> compareBy<FileEntry> { it.lastModified }.thenBy { it.name.lowercase() }
            SortField.SIZE -> compareBy<FileEntry> { it.size }.thenBy { it.name.lowercase() }
            SortField.TYPE -> compareBy<FileEntry> { kindRank(it) }.thenBy { it.name.lowercase() }
        }
        val ordered = if (spec.order == SortOrder.DESC) fieldComparator.reversed() else fieldComparator
        return entries.sortedWith(compareBy<FileEntry> { if (it.isDirectory) 0 else 1 }.then(ordered))
    }

    fun kindRank(entry: FileEntry): Int = when (FileClassifier.kindOf(entry)) {
        FileKind.FOLDER -> 0
        FileKind.IMAGE -> 1
        FileKind.VIDEO -> 2
        FileKind.AUDIO -> 3
        FileKind.DOCUMENT -> 4
        FileKind.ARCHIVE -> 5
        FileKind.APK -> 6
        FileKind.OTHER -> 7
    }
}
