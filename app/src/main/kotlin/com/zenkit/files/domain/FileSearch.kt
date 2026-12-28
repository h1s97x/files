package com.zenkit.files.domain

object FileSearch {
    private val separators = charArrayOf(' ', '\t', '\n', '\r', '\u3000')

    fun tokens(query: String): List<String> =
        query.split(*separators)
            .map { it.trim().lowercase() }
            .filter { it.isNotEmpty() }
            .distinct()

    fun matches(name: String, query: String): Boolean {
        val tokens = tokens(query)
        if (tokens.isEmpty()) return true
        val lower = name.lowercase()
        return tokens.all { lower.contains(it) }
    }

    fun filter(entries: List<FileEntry>, query: String): List<FileEntry> {
        val tokens = tokens(query)
        if (tokens.isEmpty()) return entries
        return entries.filter { entry ->
            val lower = entry.name.lowercase()
            tokens.all { lower.contains(it) }
        }
    }
}
