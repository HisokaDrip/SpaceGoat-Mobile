package com.hisokadrip.spacegoat.core

import java.io.File
import java.util.concurrent.atomic.AtomicBoolean

data class DeleteResult(val freed: Long, val deleted: Int, val failed: List<String>, val stopped: Boolean)

/**
 * Deletes nodes from disk and from the tree. Protected paths are skipped.
 * [onProgress] gets (items done, bytes freed, current name).
 */
fun deleteNodes(
    root: Node,
    nodes: List<Node>,
    cancelled: AtomicBoolean = AtomicBoolean(false),
    onProgress: (Int, Long, String) -> Unit = { _, _, _ -> },
): DeleteResult {
    // Drop items that sit inside another selected folder: deleting the folder covers them.
    val paths = nodes.map { it.path }.toSet()
    val top = nodes.filter { n -> paths.none { p -> p != n.path && n.path.startsWith("$p/") } }
    var freed = 0L
    var done = 0
    val failed = ArrayList<String>()
    for (n in top) {
        if (cancelled.get()) return DeleteResult(freed, done, failed, true)
        if (isProtected(root, n.path)) {
            failed += n.path
            continue
        }
        onProgress(done, freed, n.name)
        val f = File(n.path)
        val ok = if (n.isDir) f.deleteRecursively() else f.delete() || !f.exists()
        if (ok) {
            freed += n.size
            done++
            n.detach()
        } else {
            failed += n.path
        }
    }
    onProgress(done, freed, "")
    return DeleteResult(freed, done, failed, false)
}
