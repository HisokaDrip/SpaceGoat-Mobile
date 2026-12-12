package com.hisokadrip.spacegoat

import android.app.Application
import android.os.Build
import android.os.Environment
import android.os.StatFs
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.hisokadrip.spacegoat.core.DeleteResult
import com.hisokadrip.spacegoat.core.DupGroup
import com.hisokadrip.spacegoat.core.DuplicateFinder
import com.hisokadrip.spacegoat.core.JunkItem
import com.hisokadrip.spacegoat.core.Node
import com.hisokadrip.spacegoat.core.ScanProgress
import com.hisokadrip.spacegoat.core.Scanner
import com.hisokadrip.spacegoat.core.biggestFiles
import com.hisokadrip.spacegoat.core.DeleteProgress
import com.hisokadrip.spacegoat.core.deleteFromDisk
import com.hisokadrip.spacegoat.core.detach
import com.hisokadrip.spacegoat.core.findJunk
import com.hisokadrip.spacegoat.core.find
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.util.concurrent.atomic.AtomicBoolean

enum class Tab(val label: String) { Home("Home"), Explore("Explore"), Clean("Clean up"), Dupes("Copies"), Biggest("Biggest") }

/** How much one installed app uses. Data includes its cache. */
data class AppUsage(val pkg: String, val label: String, val app: Long, val data: Long, val cache: Long, val system: Boolean = false) {
    val total: Long get() = app + data
}

data class StorageInfo(val total: Long, val free: Long) {
    val used: Long get() = total - free
}

data class DeleteState(val progress: DeleteProgress, val result: DeleteResult?)

enum class Sort(val label: String) { Size("Size"), Name("Name"), Date("Newest"), Type("Type") }

fun List<Node>.sortedFor(s: Sort): List<Node> = when (s) {
    Sort.Size -> sortedByDescending { it.size }
    Sort.Name -> sortedWith(compareBy<Node>({ !it.isDir }, { it.name.lowercase() }))
    Sort.Date -> sortedByDescending { it.modified }
    Sort.Type -> sortedWith(compareBy<Node>({ !it.isDir }, { com.hisokadrip.spacegoat.core.Kind.of(it.name).ordinal }, { -it.size }))
}

class AppViewModel(app: Application) : AndroidViewModel(app) {
    val storageRoot: File = Environment.getExternalStorageDirectory()

    var tab by mutableStateOf(Tab.Home)
    var hasAccess by mutableStateOf(false)
    var storage by mutableStateOf(readStorage())

    // scan
    var root by mutableStateOf<Node?>(null)
    var scanning by mutableStateOf(false)
    var scanProgress by mutableStateOf(ScanProgress(0, 0, ""))
    var scanMillis by mutableStateOf(0L)
    private var scanCancel = AtomicBoolean(false)

    /** Bumped whenever the tree changes, so screens re-read it. */
    var treeVersion by mutableIntStateOf(0)

    var sort by mutableStateOf(Sort.Size)

    // explore
    var current by mutableStateOf<Node?>(null)

    // selection, shared by the lists
    var selected by mutableStateOf(setOf<String>())

    // derived lists
    var junk by mutableStateOf<List<JunkItem>>(emptyList())
    var junkTicked by mutableStateOf(setOf<String>())
    var biggest by mutableStateOf<List<Node>>(emptyList())

    // duplicates
    var dupes by mutableStateOf<List<DupGroup>?>(null)
    var dupesRunning by mutableStateOf(false)
    var dupesProgress by mutableStateOf(0f)
    private var dupesCancel = AtomicBoolean(false)

    // delete
    var deleting by mutableStateOf<DeleteState?>(null)
    private var deleteCancel = AtomicBoolean(false)

    // apps (needs "Usage access")
    var usageAccess by mutableStateOf(false)
    var apps by mutableStateOf<List<AppUsage>?>(null)
    var appsLoading by mutableStateOf(false)
    var showApps by mutableStateOf(false)

    private fun checkUsageAccess(): Boolean {
        val ctx = getApplication<Application>()
        val ops = ctx.getSystemService(android.app.AppOpsManager::class.java) ?: return false
        val mode = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            ops.unsafeCheckOpNoThrow(android.app.AppOpsManager.OPSTR_GET_USAGE_STATS, android.os.Process.myUid(), ctx.packageName)
        } else {
            @Suppress("DEPRECATION")
            ops.checkOpNoThrow(android.app.AppOpsManager.OPSTR_GET_USAGE_STATS, android.os.Process.myUid(), ctx.packageName)
        }
        return mode == android.app.AppOpsManager.MODE_ALLOWED
    }

    /** Asks Android how much each installed app uses (app, data and cache). */
    fun loadApps() {
        if (!usageAccess || appsLoading) return
        appsLoading = true
        viewModelScope.launch {
            val list = withContext(Dispatchers.IO) {
                val ctx = getApplication<Application>()
                val ssm = ctx.getSystemService(android.app.usage.StorageStatsManager::class.java)
                val pm = ctx.packageManager
                val user = android.os.Process.myUserHandle()
                pm.getInstalledApplications(0).mapNotNull { ai ->
                    try {
                        val st = ssm.queryStatsForPackage(android.os.storage.StorageManager.UUID_DEFAULT, ai.packageName, user)
                        AppUsage(
                            ai.packageName, pm.getApplicationLabel(ai).toString(), st.appBytes, st.dataBytes, st.cacheBytes,
                            ai.flags and android.content.pm.ApplicationInfo.FLAG_SYSTEM != 0,
                        )
                    } catch (e: Exception) {
                        null
                    }
                }.sortedByDescending { it.total }
            }
            apps = list
            appsLoading = false
            appsLoadedAt = System.currentTimeMillis()
        }
    }

    private var appsLoadedAt = 0L

    fun checkAccess() {
        usageAccess = checkUsageAccess()
        // Reload app sizes when coming back (for example after clearing an app in Settings).
        if (usageAccess && System.currentTimeMillis() - appsLoadedAt > 3000) loadApps()
        hasAccess = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            Environment.isExternalStorageManager()
        } else {
            getApplication<Application>().checkSelfPermission(android.Manifest.permission.WRITE_EXTERNAL_STORAGE) ==
                android.content.pm.PackageManager.PERMISSION_GRANTED
        }
        storage = readStorage()
    }

    private fun readStorage(): StorageInfo = try {
        val s = StatFs(Environment.getExternalStorageDirectory().path)
        StorageInfo(s.totalBytes, s.availableBytes)
    } catch (e: Exception) {
        StorageInfo(0, 0)
    }

    /** Free space before an app clean started, to show how much it freed. */
    var freeBeforeClean = 0L

    val busy: Boolean get() = scanning || appsLoading || dupesRunning

    /** The refresh button: scans files again, reloads app sizes, and redoes copies if they were shown. */
    fun refresh() {
        storage = readStorage()
        usageAccess = checkUsageAccess()
        if (usageAccess) loadApps()
        scan(redoDupes = dupes != null)
    }

    fun scan(redoDupes: Boolean = false) {
        if (scanning || !hasAccess) return
        scanning = true
        scanCancel = AtomicBoolean(false)
        val cancel = scanCancel
        val started = System.currentTimeMillis()
        viewModelScope.launch {
            val tree = withContext(Dispatchers.IO) {
                Scanner(cancel) { p -> viewModelScope.launch(Dispatchers.Main) { scanProgress = p } }.scan(storageRoot, "Phone storage")
            }
            scanning = false
            if (cancel.get()) return@launch
            scanMillis = System.currentTimeMillis() - started
            val keep = current?.path
            root = tree
            current = keep?.let { p -> tree.find(p) } ?: tree
            selected = emptySet()
            dupes = null
            refreshDerived()
            storage = readStorage()
            if (redoDupes) findDupes()
        }
    }

    fun stopScan() = scanCancel.set(true)

    private fun refreshDerived() {
        val r = root ?: return
        viewModelScope.launch {
            val (j, b) = withContext(Dispatchers.Default) { findJunk(r) to r.biggestFiles(200) }
            junk = j
            junkTicked = j.filter { it.safe }.map { it.id }.toSet()
            biggest = b
            treeVersion++
        }
    }

    fun open(n: Node) {
        if (n.isDir) {
            current = n
            selected = emptySet()
        }
    }

    fun up(): Boolean {
        val p = current?.parent ?: return false
        current = p
        selected = emptySet()
        return true
    }

    fun toggle(path: String) {
        selected = if (path in selected) selected - path else selected + path
    }

    fun findDupes() {
        val r = root ?: return
        if (dupesRunning) return
        dupesRunning = true
        dupesProgress = 0f
        dupesCancel = AtomicBoolean(false)
        val cancel = dupesCancel
        viewModelScope.launch {
            val groups = withContext(Dispatchers.IO) {
                DuplicateFinder(cancelled = cancel) { done, total ->
                    viewModelScope.launch(Dispatchers.Main) { dupesProgress = if (total == 0) 1f else done.toFloat() / total }
                }.find(r)
            }
            dupesRunning = false
            if (!cancel.get()) dupes = groups
        }
    }

    fun stopDupes() = dupesCancel.set(true)

    /** Ticks every copy except the oldest in each group. */
    fun tickAllButOldest() {
        val g = dupes ?: return
        selected = g.flatMap { it.files.drop(1) }.map { it.path }.toSet()
    }

    fun nodesFor(paths: Set<String>): List<Node> {
        val r = root ?: return emptyList()
        val wanted = paths.toHashSet()
        val out = ArrayList<Node>()
        val stack = ArrayDeque<Node>().apply { addLast(r) }
        while (stack.isNotEmpty() && out.size < wanted.size) {
            val n = stack.removeLast()
            if (n.path in wanted) out += n
            n.children.forEach { stack.addLast(it) }
        }
        return out
    }

    fun delete(nodes: List<Node>) {
        val r = root ?: return
        if (nodes.isEmpty() || deleting != null) return
        deleteCancel = AtomicBoolean(false)
        val cancel = deleteCancel
        deleting = DeleteState(DeleteProgress(0, nodes.sumOf { it.files }, 0, nodes.sumOf { it.size }, ""), null)
        viewModelScope.launch {
            val res = withContext(Dispatchers.IO) {
                deleteFromDisk(r, nodes, cancel) { p ->
                    viewModelScope.launch(Dispatchers.Main) { if (deleting?.result == null) deleting = DeleteState(p, null) }
                }
            }
            // Update the tree here, on the UI thread, so lists never see it half-changed.
            res.gone.forEach { it.detach() }
            val last = deleting?.progress ?: DeleteProgress(0, 0, 0, 0, "")
            deleting = DeleteState(last.copy(files = res.deleted, freed = res.freed, current = ""), res)
            selected = emptySet()
            dupes = dupes?.map { g -> DupGroup(g.size, g.files.filter { it.file.exists() }) }?.filter { it.files.size > 1 }
            if (current?.let { it !== r && !it.file.exists() } == true) current = r
            refreshDerived()
            storage = readStorage()
        }
    }

    fun stopDelete() = deleteCancel.set(true)
    fun closeDelete() { deleting = null }
}
