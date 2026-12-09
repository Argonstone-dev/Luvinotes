package com.example.notes

import android.content.Context
import java.io.File

data class Note(val title: String, val content: String, val modified: Long)

class NoteStore(context: Context) {
    val dir: File = File(context.filesDir, "notes").apply { mkdirs() }

    fun sanitize(raw: String): String {
        val cleaned = raw.trim().map { c ->
            if (c.code < 32 || c == '/' || c == ':' || c == '*' || c == '?' || c == '"' || c == '<' || c == '>' || c == '|') '_' else c
        }.joinToString("").trim()
        return cleaned.ifBlank { "Untitled" }
    }

    private fun fileFor(title: String): File = File(dir, sanitize(title) + ".md")

    fun listNotes(): List<Note> {
        val files = dir.listFiles { f -> f.isFile && f.extension.equals("md", true) } ?: return emptyList()
        return files.map { f ->
            Note(title = f.nameWithoutExtension, content = runCatching { f.readText() }.getOrDefault(""), modified = f.lastModified())
        }.sortedByDescending { it.modified }
    }

    fun findTitle(query: String): String? {
        val q = sanitize(query)
        return dir.listFiles()?.firstOrNull { it.nameWithoutExtension.equals(q, ignoreCase = true) }?.nameWithoutExtension
    }

    fun exists(query: String): Boolean = findTitle(query) != null

    fun read(title: String): String {
        val actual = findTitle(title) ?: return ""
        return runCatching { fileFor(actual).readText() }.getOrDefault("")
    }

    fun save(oldTitle: String?, newTitleRaw: String, content: String): String {
        var finalTitle = sanitize(newTitleRaw)
        val actualOld = oldTitle?.let { findTitle(it) }
        val colliding = findTitle(finalTitle)
        if (colliding != null && (actualOld == null || !colliding.equals(actualOld, ignoreCase = true))) {
            var i = 1
            var candidate = finalTitle + " " + i
            while (findTitle(candidate) != null && !candidate.equals(actualOld, ignoreCase = true)) {
                i++
                candidate = finalTitle + " " + i
            }
            finalTitle = candidate
        }
        if (actualOld != null && !actualOld.equals(finalTitle, ignoreCase = true)) {
            fileFor(actualOld).delete()
        } else if (actualOld != null && actualOld != finalTitle) {
            val oldFile = fileFor(actualOld)
            val newFile = fileFor(finalTitle)
            if (oldFile.exists() && oldFile.absolutePath != newFile.absolutePath) oldFile.delete()
        }
        fileFor(finalTitle).writeText(content)
        return finalTitle
    }

    fun createNewNote(): String {
        var title = "Untitled"
        var counter = 1
        while (exists(title)) {
            title = "Untitled " + counter
            counter++
        }
        fileFor(title).writeText("")
        return title
    }

    fun ensureNote(titleRaw: String): String {
        val existing = findTitle(titleRaw)
        if (existing != null) return existing
        val t = sanitize(titleRaw)
        fileFor(t).writeText("")
        return t
    }

    fun delete(title: String) {
        val actual = findTitle(title) ?: return
        fileFor(actual).delete()
    }

    fun extractWikilinks(content: String): List<String> {
        val result = mutableListOf<String>()
        var idx = 0
        while (true) {
            val start = content.indexOf("[[", idx)
            if (start == -1) break
            val end = content.indexOf("]]", start + 2)
            if (end == -1) break
            val inside = content.substring(start + 2, end).trim()
            val dest = inside.split("|").firstOrNull()?.trim().orEmpty()
            if (dest.isNotEmpty()) result.add(dest)
            idx = end + 2
        }
        return result
    }

    fun backlinks(targetTitle: String): List<Note> {
        val target = sanitize(targetTitle)
        return listNotes().filter { note ->
            !note.title.equals(target, ignoreCase = true) && extractWikilinks(note.content).any { it.equals(target, ignoreCase = true) }
        }
    }
}
