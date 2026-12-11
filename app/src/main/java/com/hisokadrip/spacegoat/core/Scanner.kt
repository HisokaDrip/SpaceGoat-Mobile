package com.hisokadrip.spacegoat.core

import java.io.File
import java.nio.file.Files
import java.util.concurrent.ForkJoinPool
import java.util.concurrent.RecursiveAction
import java.util.concurrent.atomic.AtomicBoolean
import java.util.concurrent.atomic.AtomicLong

/** One file or folder in the scanned tree. Folder sizes are the sum of everything inside. */
class Node(
    val name: String,
    val path: String,
    val isDir: Boolean,
    var size: Long,
    val modified: Long,
    var parent: Node?,
) {
    /** Number of files inside (1 for a file). */
    var files: Int = if (isDir) 0 else 1
    val children: MutableList<Node> = ArrayList()

    val file: File get() = File(path)
}

/** What a scan has done so far. */
data class ScanProgress(val files: Long, val bytes: Long, val current: String)

/**
 * Reads every folder under a root, several folders at a time, and builds a tree
 * of [Node]s sorted biggest first. Links to other folders are skipped so nothing
 * is counted twice.
 */
class Scanner(
    private val cancelled: AtomicBoolean = AtomicBoolean(false),
    private val threads: Int = 4,
    private val onProgress: (ScanProgress) -> Unit = {},
) {
    private val filesSeen = AtomicLong()
    private val bytesSeen = AtomicLong()

    fun scan(root: File, name: String = root.name.ifEmpty { root.path }): Node {
        val node = Node(name, root.path, true, 0, root.lastModified(), null)
        val pool = ForkJoinPool(threads)
        try {
            pool.invoke(DirTask(root, node))
        } finally {
            pool.shutdown()
        }
        onProgress(ScanProgress(filesSeen.get(), bytesSeen.get(), ""))
        return node
    }

    private inner class DirTask(private val dir: File, private val node: Node) : RecursiveAction() {
        override fun compute() {
            if (cancelled.get()) return
            val entries = dir.listFiles() ?: return
            val subtasks = ArrayList<DirTask>()
            for (f in entries) {
                if (isLink(f)) continue
                if (f.isDirectory) {
                    val child = Node(f.name, f.path, true, 0, f.lastModified(), node)
                    node.children.add(child)
                    subtasks.add(DirTask(f, child))
                } else {
                    val len = f.length()
                    node.children.add(Node(f.name, f.path, false, len, f.lastModified(), node))
                    bytesSeen.addAndGet(len)
                    if (filesSeen.incrementAndGet() % 2000 == 0L) {
                        onProgress(ScanProgress(filesSeen.get(), bytesSeen.get(), dir.path))
                    }
                }
            }
            if (subtasks.isNotEmpty()) invokeAll(subtasks)
            var size = 0L
            var files = 0
            for (c in node.children) {
                size += c.size
                files += c.files
            }
            node.size = size
            node.files = files
            node.children.sortByDescending { it.size }
        }
    }

    private fun isLink(f: File): Boolean = try {
        Files.isSymbolicLink(f.toPath())
    } catch (e: Exception) {
        false
    }
}

/** Every file in the tree. */
fun Node.allFiles(): Sequence<Node> = sequence {
    val stack = ArrayDeque<Node>()
    stack.addLast(this@allFiles)
    while (stack.isNotEmpty()) {
        val n = stack.removeLast()
        if (n.isDir) n.children.forEach { stack.addLast(it) } else yield(n)
    }
}

/** Every folder in the tree, this one included. */
fun Node.allDirs(): Sequence<Node> = sequence {
    val stack = ArrayDeque<Node>()
    stack.addLast(this@allDirs)
    while (stack.isNotEmpty()) {
        val n = stack.removeLast()
        if (n.isDir) {
            yield(n)
            n.children.forEach { if (it.isDir) stack.addLast(it) }
        }
    }
}

/** Finds the node for a path, or null. */
fun Node.find(path: String): Node? {
    if (this.path == path) return this
    if (!path.startsWith(this.path.trimEnd('/') + "/")) return null
    for (c in children) c.find(path)?.let { return it }
    return null
}

/** Takes a node out of the tree and lowers the folder sizes above it. */
fun Node.detach() {
    val p = parent ?: return
    p.children.remove(this)
    var up: Node? = p
    while (up != null) {
        up.size -= size
        up.files -= files
        up = up.parent
    }
    parent = null
}

/** The biggest files, largest first. */
fun Node.biggestFiles(limit: Int = 200): List<Node> {
    val heap = java.util.PriorityQueue<Node>(compareBy { it.size })
    for (f in allFiles()) {
        if (heap.size < limit) heap.add(f)
        else if (f.size > heap.peek()!!.size) {
            heap.poll()
            heap.add(f)
        }
    }
    return heap.sortedByDescending { it.size }
}
