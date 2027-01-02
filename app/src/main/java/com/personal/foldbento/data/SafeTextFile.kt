package com.personal.foldbento.data

import java.io.File
import java.io.FileOutputStream
import java.nio.file.Files
import java.nio.file.StandardCopyOption

/**
 * A file that is never half written and never silently replaced when it cannot be read.
 * `.bak` is an earlier good copy; `.damaged` keeps the unreadable content for a later rescue.
 */
internal class SafeTextFile(private val file: File, private val backupEveryMillis: Long = 60 * 60 * 1000L) {
    private fun sibling(suffix: String) = File(file.parentFile, file.name + suffix)
    private val backup get() = sibling(".bak")

    var recovered = false
        private set

    @Synchronized
    fun <T : Any> read(parse: (String) -> T?): T? {
        fun tryRead(f: File): T? = if (!f.exists()) null else runCatching { parse(f.readText()) }.getOrNull()
        tryRead(file)?.let {
            runCatching { copy(file, backup) }
            return it
        }
        if (file.exists()) runCatching { copy(file, sibling(".damaged")) }
        return tryRead(backup)?.also {
            recovered = true
            runCatching { copy(backup, file) }
        }
    }

    @Synchronized
    fun write(text: String, nowMillis: Long = System.currentTimeMillis()) {
        // Only content that was read or written successfully ever stands in `file` here.
        if (file.exists() && nowMillis - backup.lastModified() > backupEveryMillis) runCatching { copy(file, backup) }
        val tmp = sibling(".tmp")
        FileOutputStream(tmp).use {
            it.write(text.toByteArray())
            it.fd.sync()
        }
        Files.move(tmp.toPath(), file.toPath(), StandardCopyOption.REPLACE_EXISTING, StandardCopyOption.ATOMIC_MOVE)
    }

    private fun copy(from: File, to: File) {
        Files.copy(from.toPath(), to.toPath(), StandardCopyOption.REPLACE_EXISTING)
        to.setLastModified(System.currentTimeMillis())
    }
}
