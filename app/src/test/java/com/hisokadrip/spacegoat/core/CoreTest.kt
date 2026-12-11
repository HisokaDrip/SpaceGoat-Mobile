package com.hisokadrip.spacegoat.core

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.File
import java.nio.file.Files

class CoreTest {
    @get:Rule
    val tmp = TemporaryFolder()

    private fun write(root: File, rel: String, bytes: Int, fill: Int = 1, ageDays: Int = 0): File {
        val f = File(root, rel)
        f.parentFile!!.mkdirs()
        f.writeBytes(ByteArray(bytes) { (fill + it % 7).toByte() })
        if (ageDays > 0) f.setLastModified(System.currentTimeMillis() - ageDays * 24L * 3600 * 1000)
        return f
    }

    private fun phone(): File {
        val r = tmp.newFolder("storage")
        write(r, "DCIM/Camera/a.jpg", 300_000, 1)
        write(r, "DCIM/Camera/b.jpg", 200_000, 2)
        write(r, "DCIM/.thumbnails/t1.jpg", 5_000)
        write(r, "Download/movie.mp4", 900_000, 3)
        write(r, "Download/copy.mp4", 900_000, 3) // same as movie.mp4
        write(r, "Download/old.pdf", 10_000, 4, ageDays = 200)
        write(r, "Download/game.apk", 50_000, 5)
        write(r, "Download/app.log", 1_000)
        write(r, "Android/data/x/cache.log", 1_000, 6)
        File(r, "Empty/Inner").mkdirs()
        File(r, "Music").mkdirs()
        return r
    }

    @Test
    fun scanAddsUpSizesAndSortsBiggestFirst() {
        val r = phone()
        val root = Scanner().scan(r)
        val expected = 300_000L + 200_000 + 5_000 + 900_000 * 2 + 10_000 + 50_000 + 1_000 + 1_000
        assertEquals(expected, root.size)
        assertEquals(9, root.files)
        assertEquals("Download", root.children.first().name)
        val dl = root.children.first()
        assertTrue(dl.children.zipWithNext().all { (a, b) -> a.size >= b.size })
    }

    @Test
    fun scanSkipsLinks() {
        val r = phone()
        try {
            Files.createSymbolicLink(File(r, "loop").toPath(), r.toPath())
        } catch (e: Exception) {
            return // links not allowed here
        }
        val root = Scanner().scan(r)
        assertNull(root.children.find { it.name == "loop" })
    }

    @Test
    fun duplicatesFindsSameContentOnly() {
        val r = phone()
        write(r, "Download/same-size-different.mp4", 900_000, 9)
        val groups = DuplicateFinder(minSize = 1).find(Scanner().scan(r))
        assertEquals(1, groups.size)
        assertEquals(setOf("movie.mp4", "copy.mp4"), groups[0].files.map { it.name }.toSet())
        assertEquals(900_000L, groups[0].wasted)
    }

    @Test
    fun junkIsFoundOutsideAndroidFolder() {
        val r = phone()
        val junk = findJunk(Scanner().scan(r)).associateBy { it.id }
        assertEquals(listOf(".thumbnails"), junk["thumbs"]!!.nodes.map { it.name })
        assertEquals(listOf("game.apk"), junk["apks"]!!.nodes.map { it.name })
        assertEquals(listOf("app.log"), junk["temp"]!!.nodes.map { it.name })
        assertEquals(listOf("Empty"), junk["empty"]!!.nodes.map { it.name }) // not Music: a standard folder
        assertEquals(listOf("old.pdf"), junk["olddl"]!!.nodes.map { it.name })
        assertFalse(junk["olddl"]!!.safe)
    }

    @Test
    fun deleteFreesSpaceAndUpdatesTree() {
        val r = phone()
        val root = Scanner().scan(r)
        val before = root.size
        val movie = root.find(File(r, "Download/movie.mp4").path)!!
        val res = deleteNodes(root, listOf(movie))
        assertEquals(900_000L, res.freed)
        assertFalse(File(r, "Download/movie.mp4").exists())
        assertEquals(before - 900_000, root.size)
        assertNull(root.find(movie.path))
    }

    @Test
    fun protectedFoldersAreNeverDeleted() {
        val r = phone()
        val root = Scanner().scan(r)
        val dcim = root.find(File(r, "DCIM").path)!!
        val res = deleteNodes(root, listOf(dcim))
        assertEquals(0, res.deleted)
        assertTrue(File(r, "DCIM/Camera/a.jpg").exists())
        assertTrue(isProtected(root, root.path))
        assertTrue(isProtected(root, File(r, "Android").path))
        assertFalse(isProtected(root, File(r, "DCIM/Camera").path))
    }

    @Test
    fun biggestFilesAreLargestFirst() {
        val top = Scanner().scan(phone()).biggestFiles(3)
        assertEquals(listOf(900_000L, 900_000L, 300_000L), top.map { it.size })
    }

    @Test
    fun formats() {
        assertEquals("512 B", formatBytes(512))
        assertEquals("1.5 KB", formatBytes(1536))
        assertEquals("1.0 GB", formatBytes(1L shl 30))
        assertEquals(Kind.Video, Kind.of("Clip.MP4"))
        assertEquals(Kind.Other, Kind.of("README"))
    }

    @Test
    fun deleteReportsBytesAndStopsMidFolder() {
        val r = phone()
        for (i in 1..20) write(r, "Big/f$i.bin", 10_000, i)
        val root = Scanner().scan(r)
        val big = root.find(File(r, "Big").path)!!
        val stop = java.util.concurrent.atomic.AtomicBoolean(false)
        val seen = ArrayList<DeleteProgress>()
        val res = deleteFromDisk(root, listOf(big), stop, 0L) { p ->
            seen += p
            if (p.files >= 5) stop.set(true)
        }
        assertTrue(res.stopped)
        assertTrue(res.deleted in 5..19)
        assertEquals(200_000L, seen.first().totalBytes)
        assertEquals(20, seen.first().totalFiles)
        res.gone.forEach { it.detach() }
        assertEquals(20 - res.deleted, big.files)
        assertTrue(File(r, "Big").exists())
    }
}
