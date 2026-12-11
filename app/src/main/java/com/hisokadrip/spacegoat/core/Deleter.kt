package com.hisokadrip.spacegoat.core

import java.io.File
import java.nio.file.Files
import java.util.concurrent.atomic.AtomicBoolean

data class DeleteResult(
    val freed: Long,
    /** Files deleted (a folder counts every file inside it). */
    val deleted: Int,
    val failed: List<String>,
    val stopped: Boolean,
    /** Nodes now gone from disk; take them out of the tree with [Node.detach]. */
    val gone: List<Node> = emptyList(),
)

/** How far a delete has got. Counted in files and bytes, so one big folder still moves the bar. */
data class DeleteProgress(val files: Int, val totalFiles: Int, val freed: Long, val totalBytes: Long, val current: String)

/**
 * Deletes nodes from disk one file at a time, so progress and Stop work even
 * inside a huge folder. Links are removed without following them. Protected
 * paths are skipped. The tree is not changed: detach [DeleteResult.gone]
 * afterwards (on the UI thread).
 */
fun deleteFromDisk(
    root: Node,
    nodes: List<Node>,
    cancelled: AtomicBoolean = AtomicBoolean(false),
    /** Least time between progress reports, so the screen isn't flooded. */
    minGapNanos: Long = 80_000_000L,
    onProgress: (DeleteProgress) -> Unit = {},
): DeleteResult {
    // Items inside another selected folder are covered by that folder.
    val paths = nodes.map { it.path }.toSet()
    val top = nodes.filter { n -> paths.none { p -> p != n.path && n.path.startsWith("$p/") } }
    val totalFiles = top.sumOf { it.files }
    val totalBytes = top.sumOf { it.size }
    var files = 0
    var freed = 0L
    val failed = ArrayList<String>()
    var last = 0L
    var current = ""

    fun report(force: Boolean = false) {
        val now = System.nanoTime()
        if (force || now - last >= minGapNanos) {
            last = now
            onProgress(DeleteProgress(files, totalFiles, freed, totalBytes, current))
        }
    }

    fun isLink(f: File) = try { Files.isSymbolicLink(f.toPath()) } catch (e: Exception) { false }

    fun remove(f: File) {
        if (cancelled.get()) return
        if (!isLink(f) && f.isDirectory) {
            f.listFiles()?.forEach { remove(it) }
            if (cancelled.get()) return
            f.delete()
            return
        }
        val len = if (isLink(f)) 0L else f.length()
        current = f.name
        if (f.delete() || !f.exists()) {
            freed += len
            files++
        } else {
            failed += f.path
        }
        report()
    }

    report(true)
    for (n in top) {
        if (cancelled.get()) break
        if (isProtected(root, n.path)) {
            failed += n.path
            continue
        }
        remove(n.file)
    }
    report(true)

    // Work out which nodes are gone, without touching the tree here.
    val gone = ArrayList<Node>()
    fun collect(n: Node) {
        if (!n.file.exists()) gone += n
        else if (n.isDir) n.children.forEach { collect(it) }
    }
    top.forEach { collect(it) }
    return DeleteResult(freed, files, failed, cancelled.get(), gone)
}

/** Deletes and updates the tree in one go (used by tests and simple callers). */
fun deleteNodes(root: Node, nodes: List<Node>, cancelled: AtomicBoolean = AtomicBoolean(false)): DeleteResult {
    val res = deleteFromDisk(root, nodes, cancelled)
    res.gone.forEach { it.detach() }
    return res
}
