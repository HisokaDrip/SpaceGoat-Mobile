package com.hisokadrip.spacegoat.core

import java.util.Locale

/** A kind of junk, with the files that belong to it. */
class JunkItem(
    val id: String,
    val title: String,
    val explain: String,
    /** True when it's safe to delete without looking. */
    val safe: Boolean,
    val nodes: List<Node>,
) {
    val size: Long get() = nodes.sumOf { it.size }
}

/** Top-level folders Android and apps expect to exist. They're never deleted themselves. */
val standardFolders = setOf(
    "Android", "DCIM", "Download", "Pictures", "Movies", "Music", "Documents", "Alarms",
    "Notifications", "Ringtones", "Podcasts", "Audiobooks", "Recordings",
)

/** Finds junk in a scanned tree. [now] is in milliseconds. */
fun findJunk(root: Node, now: Long = System.currentTimeMillis()): List<JunkItem> {
    val rootPath = root.path.trimEnd('/')
    fun under(n: Node, folder: String) = n.path.startsWith("$rootPath/$folder/")
    fun inAndroid(n: Node) = under(n, "Android")
    val items = ArrayList<JunkItem>()

    // Thumbnail caches: small copies of your photos and videos. Android makes them again.
    val thumbs = root.allDirs().filter { it.name == ".thumbnails" && !inAndroid(it) }.toList()
    items += JunkItem(
        "thumbs", "Thumbnail cache",
        "Small preview copies of your photos and videos. Your phone makes them again when needed.",
        true, thumbs,
    )

    // Installer files for apps: once an app is installed its .apk isn't needed.
    val apks = root.allFiles().filter { Kind.of(it.name) == Kind.Apk && !inAndroid(it) }.toList()
    items += JunkItem(
        "apks", "App installer files",
        "Setup files (.apk) for apps. Once an app is installed you don't need them.",
        true, apks,
    )

    // Log and temp files left behind by apps.
    val temp = root.allFiles().filter {
        val n = it.name.lowercase(Locale.ROOT)
        !inAndroid(it) && (n.endsWith(".log") || n.endsWith(".tmp") || n.endsWith(".temp") || n == ".ds_store" || n == "thumbs.db")
    }.toList()
    items += JunkItem(
        "temp", "Log and temp files",
        "Leftover log and temporary files that apps wrote and forgot.",
        true, temp,
    )

    // Empty folders (but not the standard ones Android expects).
    val empty = root.allDirs().filter {
        it !== root && it.files == 0 && it.children.none { c -> !c.isDir } && !inAndroid(it) &&
            !(it.parent === root && it.name in standardFolders)
    }.toList()
    val emptyTop = empty.filter { e -> empty.none { o -> o !== e && e.path.startsWith(o.path + "/") } }
    items += JunkItem(
        "empty", "Empty folders",
        "Folders with nothing inside. They take almost no space but make things messy.",
        true, emptyTop,
    )

    // Old downloads: not junk for sure, so they're for you to look at first.
    val cutoff = now - 90L * 24 * 3600 * 1000
    val oldDl = root.allFiles().filter { under(it, "Download") && it.modified in 1 until cutoff }.toList()
    items += JunkItem(
        "olddl", "Downloads older than 3 months",
        "Files you downloaded more than 3 months ago. Check them first: some may still be important.",
        false, oldDl,
    )

    return items.filter { it.nodes.isNotEmpty() }
}

/** Paths that must never be deleted: the storage root, Android's own folder and the standard folders. */
fun isProtected(root: Node, path: String): Boolean {
    val r = root.path.trimEnd('/')
    val p = path.trimEnd('/')
    if (p == r || !p.startsWith("$r/")) return true
    val rest = p.removePrefix("$r/")
    if (!rest.contains('/') && rest in standardFolders) return true
    return rest == "Android" || rest.startsWith("Android/data") || rest.startsWith("Android/obb")
}
