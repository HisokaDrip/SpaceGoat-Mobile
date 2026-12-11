package com.hisokadrip.spacegoat.core

import java.io.File
import java.io.FileInputStream
import java.security.MessageDigest
import java.util.concurrent.atomic.AtomicBoolean

/** Files with exactly the same contents. */
class DupGroup(val size: Long, val files: List<Node>) {
    /** Space you get back by keeping just one copy. */
    val wasted: Long get() = size * (files.size - 1)
}

/**
 * Finds files with the same contents in three steps, so most files are never
 * read in full: same size, then same first 64 KB, then same whole file.
 */
class DuplicateFinder(
    private val minSize: Long = 64 * 1024,
    private val cancelled: AtomicBoolean = AtomicBoolean(false),
    private val onProgress: (done: Int, total: Int) -> Unit = { _, _ -> },
) {
    fun find(root: Node): List<DupGroup> {
        val bySize = root.allFiles().filter { it.size >= minSize }.groupBy { it.size }.values.filter { it.size > 1 }
        val total = bySize.sumOf { it.size }
        var done = 0
        val groups = ArrayList<DupGroup>()
        for (sameSize in bySize) {
            if (cancelled.get()) break
            val byHead = sameSize.groupBy { hash(it.file, HEAD) }.filterKeys { it != null }.values.filter { it.size > 1 }
            for (sameHead in byHead) {
                val byFull = if (sameHead.first().size <= HEAD) mapOf("" to sameHead)
                else sameHead.groupBy { hash(it.file, Long.MAX_VALUE) }.filterKeys { it != null }
                byFull.values.filter { it.size > 1 }.forEach { g ->
                    groups.add(DupGroup(g.first().size, g.sortedBy { it.modified }))
                }
            }
            done += sameSize.size
            onProgress(done, total)
        }
        return groups.sortedByDescending { it.wasted }
    }

    private fun hash(f: File, limit: Long): String? = try {
        val md = MessageDigest.getInstance("SHA-256")
        FileInputStream(f).use { input ->
            val buf = ByteArray(256 * 1024)
            var left = limit
            while (left > 0) {
                if (cancelled.get()) return null
                val n = input.read(buf, 0, minOf(buf.size.toLong(), left).toInt())
                if (n < 0) break
                md.update(buf, 0, n)
                left -= n
            }
        }
        md.digest().joinToString("") { "%02x".format(it) }
    } catch (e: Exception) {
        null // unreadable: leave it out rather than guess
    }

    companion object {
        const val HEAD = 64L * 1024
    }
}
