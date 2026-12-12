package com.hisokadrip.spacegoat.ui

import android.content.Intent
import android.net.Uri
import android.os.Build
import android.os.storage.StorageManager
import android.provider.Settings
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.outlined.Apps
import androidx.compose.material.icons.outlined.CleaningServices
import androidx.compose.material.icons.outlined.ContentCopy
import androidx.compose.material.icons.outlined.Leaderboard
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CheckboxDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.hisokadrip.spacegoat.AppUsage
import com.hisokadrip.spacegoat.AppViewModel
import com.hisokadrip.spacegoat.clean.AppCleaner
import com.hisokadrip.spacegoat.Tab
import com.hisokadrip.spacegoat.sortedFor
import com.hisokadrip.spacegoat.core.DupGroup
import com.hisokadrip.spacegoat.core.JunkItem
import com.hisokadrip.spacegoat.core.Kind
import com.hisokadrip.spacegoat.core.Node
import com.hisokadrip.spacegoat.core.formatBytes
import com.hisokadrip.spacegoat.core.isProtected
import com.hisokadrip.spacegoat.core.plural
import com.hisokadrip.spacegoat.core.spokenBytes

// ---------------------------------------------------------------- Home

@Composable
fun HomeScreen(vm: AppViewModel) {
    val ctx = LocalContext.current
    val st = vm.storage
    LazyColumn(Modifier.fillMaxSize()) {
        item { Title("SpaceGoat", "See what is filling up your phone, then free the space.", vm) }
        item {
            Card {
                Column(Modifier.semantics(mergeDescendants = true) {}) {
                    Text("Phone storage", color = C.muted, fontSize = 14.sp)
                    Text(
                        "${formatBytes(st.used)} used of ${formatBytes(st.total)}",
                        color = C.text, fontSize = 22.sp, fontWeight = FontWeight.Bold,
                    )
                    Spacer(Modifier.height(10.dp))
                    Bar(if (st.total > 0) st.used.toFloat() / st.total else 0f, Modifier.fillMaxWidth())
                    Spacer(Modifier.height(6.dp))
                    Text("${formatBytes(st.free)} free", color = C.good, fontSize = 14.sp)

                }
            }
        }
        if (vm.hasAccess) item { Breakdown(vm) }
        if (!vm.hasAccess) {
            item {
                Card {
                    Column {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Outlined.Lock, null, tint = C.warn)
                            Spacer(Modifier.width(8.dp))
                            Text("Allow access to your files", color = C.text, fontWeight = FontWeight.SemiBold, fontSize = 17.sp)
                        }
                        Spacer(Modifier.height(6.dp))
                        Text(
                            "SpaceGoat needs \"All files access\" to see what's taking space. Nothing leaves your phone.",
                            color = C.muted,
                        )
                        Spacer(Modifier.height(12.dp))
                        Button(onClick = { askAccess(ctx) }, modifier = Modifier.fillMaxWidth()) { Text("Allow access") }
                    }
                }
            }
        } else {
            item {
                Card {
                    Column {
                        when {
                            vm.scanning -> {
                                Text("Scanning…", color = C.text, fontSize = 18.sp, fontWeight = FontWeight.SemiBold)
                                Spacer(Modifier.height(8.dp))
                                LinearProgressIndicator(Modifier.fillMaxWidth(), color = C.accent)
                                Spacer(Modifier.height(8.dp))
                                Text(
                                    "${plural(vm.scanProgress.files.toInt(), "file")} · ${formatBytes(vm.scanProgress.bytes)}",
                                    color = C.muted,
                                )
                                Text(vm.scanProgress.current.removePrefix(vm.storageRoot.path), color = C.muted, maxLines = 1, overflow = TextOverflow.Ellipsis, fontSize = 12.sp)
                                Spacer(Modifier.height(8.dp))
                                OutlinedButton(onClick = { vm.stopScan() }) { Text("Stop") }
                            }
                            vm.root == null -> {
                                Text("Find out what's using your space.", color = C.text, fontSize = 17.sp)
                                Spacer(Modifier.height(12.dp))
                                Button(onClick = { vm.scan() }, modifier = Modifier.fillMaxWidth().height(52.dp)) {
                                    Text("Scan my phone", fontSize = 16.sp)
                                }
                            }
                            else -> {
                                val r = vm.root!!
                                Text("Scanned ${plural(r.files, "file")} in ${"%.1f".format(vm.scanMillis / 1000.0)} s", color = C.muted)
                                Spacer(Modifier.height(8.dp))
                                OutlinedButton(onClick = { vm.scan() }) { Text("Scan again") }
                            }
                        }
                    }
                }
            }
            vm.root?.let { r ->
                if (!vm.scanning) {
                    val junk = vm.junk.filter { it.safe }.sumOf { it.size }
                    item { Shortcut(Icons.Outlined.CleaningServices, "Clean up junk", "${formatBytes(junk)} of junk found") { vm.tab = Tab.Clean } }
                    item { Shortcut(Icons.Outlined.ContentCopy, "Duplicates", vm.dupes?.let { "${formatBytes(it.sumOf { g -> g.wasted })} in copies" } ?: "Find files saved twice") { vm.tab = Tab.Dupes } }
                    item { Shortcut(Icons.Outlined.Leaderboard, "Biggest files", vm.biggest.firstOrNull()?.let { "Largest: ${it.name}, ${formatBytes(it.size)}" } ?: "") { vm.tab = Tab.Biggest } }
                    item {
                        Text("Biggest folders", color = C.text, fontWeight = FontWeight.SemiBold, modifier = Modifier.padding(start = 20.dp, top = 14.dp, bottom = 4.dp))
                    }
                    items(r.children.take(6), key = { it.path }) { n ->
                        NodeRow(n, if (r.size > 0) n.size.toFloat() / r.size else 0f, false, {}, { vm.tab = Tab.Explore; vm.open(n) }, tickable = false)
                    }
                }
            }
        }
        item { Spacer(Modifier.height(24.dp)) }
    }
}

@Composable
private fun Shortcut(icon: ImageVector, title: String, sub: String, onClick: () -> Unit) {
    Row(
        Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 5.dp)
            .clip(RoundedCornerShape(16.dp))
            .background(C.panel)
            .clickable(role = Role.Button, onClick = onClick)
            .semantics(mergeDescendants = true) {}
            .padding(16.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(icon, null, tint = C.accent, modifier = Modifier.size(26.dp))
        Spacer(Modifier.width(14.dp))
        Column {
            Text(title, color = C.text, fontSize = 16.sp, fontWeight = FontWeight.SemiBold)
            if (sub.isNotEmpty()) Text(sub, color = C.muted, fontSize = 13.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
    }
}

fun askAccess(ctx: android.content.Context) {
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
        val i = Intent(Settings.ACTION_MANAGE_APP_ALL_FILES_ACCESS_PERMISSION, Uri.parse("package:${ctx.packageName}"))
        try {
            ctx.startActivity(i)
        } catch (e: Exception) {
            ctx.startActivity(Intent(Settings.ACTION_MANAGE_ALL_FILES_ACCESS_PERMISSION))
        }
    } else {
        (ctx as? android.app.Activity)?.requestPermissions(
            arrayOf(android.Manifest.permission.READ_EXTERNAL_STORAGE, android.Manifest.permission.WRITE_EXTERNAL_STORAGE), 1,
        )
    }
}

// ---------------------------------------------------------------- Explore

@Composable
fun ExploreScreen(vm: AppViewModel) {
    val ctx = LocalContext.current
    val root = vm.root ?: return NeedScan { vm.tab = Tab.Home }
    val folder = vm.current ?: root
    var confirm by remember { mutableStateOf(false) }
    @Suppress("UNUSED_VARIABLE") val v = vm.treeVersion
    BackHandler(enabled = folder !== root) { vm.up() }
    Column(Modifier.fillMaxSize()) {
        Row(Modifier.fillMaxWidth().padding(start = 4.dp, end = 16.dp, top = 12.dp), verticalAlignment = Alignment.CenterVertically) {
            if (folder !== root) {
                IconButton(onClick = { vm.up() }) { Icon(Icons.AutoMirrored.Outlined.ArrowBack, "Up one folder") }
            } else Spacer(Modifier.width(16.dp))
            Column(Modifier.weight(1f)) {
                Text(if (folder === root) "Phone storage" else folder.name, color = C.text, fontSize = 22.sp, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Text(folder.path.removePrefix(root.path).ifEmpty { "/" }, color = C.muted, fontSize = 12.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
            RefreshButton(vm)
        }
        LazyColumn(Modifier.weight(1f)) {
            item { RingChart(folder, vm.treeVersion) { vm.open(it) } }
            item {
                Text(
                    "Inner ring: what's in this folder. Outer ring: one level deeper. Tap a ring or a row to open it.",
                    color = C.muted, fontSize = 12.sp, modifier = Modifier.padding(horizontal = 20.dp),
                )
            }
            if (folder === root) item { HiddenNote(vm) }
            item { SortChips(vm.sort) { vm.sort = it } }
            if (folder === root) item { AppsEntry(vm, root.size) }
            if (folder.children.isEmpty()) item { Text("This folder is empty.", color = C.muted, modifier = Modifier.padding(20.dp)) }
            items(folder.children.sortedFor(vm.sort), key = { it.path }) { n ->
                NodeRow(
                    n,
                    if (folder.size > 0) n.size.toFloat() / folder.size else 0f,
                    n.path in vm.selected,
                    { vm.toggle(n.path) },
                    if (n.isDir) ({ vm.open(n) }) else ({ viewFile(ctx, n) }),
                    tickable = !isProtected(root, n.path),
                )
            }
        }
        val sel = folder.children.filter { it.path in vm.selected }
        SelectionBar(sel.size, sel.sumOf { it.size }, { vm.selected = emptySet() }) { confirm = true }
        if (confirm) ConfirmDelete(sel.size, sel.sumOf { it.size }, { confirm = false; vm.delete(sel) }) { confirm = false }
    }
}

// ---------------------------------------------------------------- Clean up

@Composable
fun CleanScreen(vm: AppViewModel) {
    val ctx = LocalContext.current
    var cacheMsg by remember { mutableStateOf<String?>(null) }
    val cacheLauncher = androidx.activity.compose.rememberLauncherForActivityResult(
        androidx.activity.result.contract.ActivityResultContracts.StartActivityForResult(),
    ) { r ->
        val before = vm.storage.free
        vm.checkAccess()
        cacheMsg = if (r.resultCode == android.app.Activity.RESULT_OK) {
            "Done. Android cleared other apps' caches (${formatBytes((vm.storage.free - before).coerceAtLeast(0))} freed)."
        } else {
            "Nothing was cleared. Your phone may not allow this; use Storage settings instead."
        }
    }
    vm.root ?: return NeedScan { vm.tab = Tab.Home }
    var confirm by remember { mutableStateOf(false) }
    val ticked = vm.junk.filter { it.id in vm.junkTicked }
    val total = ticked.sumOf { it.size }
    Column(Modifier.fillMaxSize()) {
        LazyColumn(Modifier.weight(1f)) {
            item { Title("Clean up", "Junk that piles up on its own, and app caches.", vm) }
            if (vm.junk.isEmpty()) item { Text("No junk found. Nice.", color = C.muted, modifier = Modifier.padding(20.dp)) }
            items(vm.junk, key = { it.id }) { j ->
                JunkRow(j, j.id in vm.junkTicked) {
                    vm.junkTicked = if (j.id in vm.junkTicked) vm.junkTicked - j.id else vm.junkTicked + j.id
                }
            }
            item { AppCachesCard(vm, cacheMsg, onSystemClear = {
                try {
                    cacheLauncher.launch(Intent(StorageManager.ACTION_CLEAR_APP_CACHE))
                } catch (e: Exception) {
                    cacheMsg = "Your phone doesn't have this. Use the button above instead."
                }
            }) }
            item { Spacer(Modifier.height(16.dp)) }
        }
        if (ticked.isNotEmpty()) {
            Row(Modifier.fillMaxWidth().background(C.panel2).padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
                Text("${formatBytes(total)} selected", color = C.text, modifier = Modifier.weight(1f))
                Button(onClick = { confirm = true }) { Text("Clean") }
            }
        }
        if (confirm) {
            val nodes = ticked.flatMap { it.nodes }
            ConfirmDelete(nodes.size, total, { confirm = false; vm.delete(nodes) }) { confirm = false }
        }
    }
}

@Composable
private fun JunkRow(j: JunkItem, ticked: Boolean, onTick: () -> Unit) {
    Row(
        Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 5.dp)
            .clip(RoundedCornerShape(16.dp))
            .background(C.panel)
            .clickable(role = Role.Checkbox, onClick = onTick)
            .semantics(mergeDescendants = true) {
                contentDescription = "${j.title}, ${spokenBytes(j.size)}, ${plural(j.nodes.size, "item")}. " +
                    (if (j.safe) "Safe to delete. " else "Check first. ") + j.explain
                stateDescription = if (ticked) "ticked" else "not ticked"
            }
            .padding(12.dp),
        verticalAlignment = Alignment.Top,
    ) {
        Checkbox(ticked, { onTick() }, colors = CheckboxDefaults.colors(checkedColor = C.accent, uncheckedColor = C.muted), modifier = Modifier.clearAndSetSemantics { })
        Spacer(Modifier.width(6.dp))
        Column(Modifier.weight(1f).padding(top = 10.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(j.title, color = C.text, fontWeight = FontWeight.SemiBold, fontSize = 16.sp, modifier = Modifier.weight(1f))
                Text(formatBytes(j.size), color = C.text, fontWeight = FontWeight.SemiBold)
            }
            Text(
                if (j.safe) "Safe to delete · ${plural(j.nodes.size, "item")}" else "Check first · ${plural(j.nodes.size, "item")}",
                color = if (j.safe) C.good else C.warn, fontSize = 12.sp,
            )
            Spacer(Modifier.height(4.dp))
            Text(j.explain, color = C.muted, fontSize = 13.sp)
        }
    }
}

// ---------------------------------------------------------------- Duplicates

@Composable
fun DupesScreen(vm: AppViewModel) {
    val ctx = LocalContext.current
    val root = vm.root ?: return NeedScan { vm.tab = Tab.Home }
    var confirm by remember { mutableStateOf(false) }
    val groups = vm.dupes
    Column(Modifier.fillMaxSize()) {
        LazyColumn(Modifier.weight(1f)) {
            item { Title("Copies", "The same file saved more than once. Files are compared by what's inside, not by name.", vm) }
            when {
                vm.dupesRunning -> item {
                    Card {
                        Column {
                            Text("Comparing files…", color = C.text)
                            Spacer(Modifier.height(8.dp))
                            LinearProgressIndicator(progress = { vm.dupesProgress }, modifier = Modifier.fillMaxWidth(), color = C.accent)
                            Spacer(Modifier.height(8.dp))
                            OutlinedButton(onClick = { vm.stopDupes() }) { Text("Stop") }
                        }
                    }
                }
                groups == null -> item {
                    Card {
                        Button(onClick = { vm.findDupes() }, modifier = Modifier.fillMaxWidth().height(52.dp)) { Text("Find duplicates") }
                    }
                }
                groups.isEmpty() -> item { Text("No duplicates found.", color = C.muted, modifier = Modifier.padding(20.dp)) }
                else -> {
                    item {
                        Row(Modifier.fillMaxWidth().padding(horizontal = 16.dp), verticalAlignment = Alignment.CenterVertically) {
                            Text(
                                "${plural(groups.size, "group")} · ${formatBytes(groups.sumOf { it.wasted })} in extra copies",
                                color = C.text, modifier = Modifier.weight(1f),
                            )
                            TextButton(onClick = { vm.tickAllButOldest() }) { Text("Tick all but oldest") }
                        }
                    }
                    groups.forEachIndexed { gi, g ->
                        item(key = "g$gi") { GroupHeader(g) }
                        items(g.files, key = { "g$gi" + it.path }) { n ->
                            NodeRow(n, 1f / g.files.size, n.path in vm.selected, { vm.toggle(n.path) }, { viewFile(ctx, n) },
                                subtitle = n.path.removePrefix(root.path) + " · " + dateOf(n.modified))
                        }
                    }
                }
            }
            item {
                Text(
                    "Apps and app data are not checked for copies. Android locks app data, so no app can look inside it.",
                    color = C.muted, fontSize = 12.sp, modifier = Modifier.padding(horizontal = 20.dp, vertical = 10.dp),
                )
            }
            item { Spacer(Modifier.height(16.dp)) }
        }
        val sel = groups.orEmpty().flatMap { it.files }.filter { it.path in vm.selected }
        SelectionBar(sel.size, sel.sumOf { it.size }, { vm.selected = emptySet() }) { confirm = true }
        if (confirm) ConfirmDelete(sel.size, sel.sumOf { it.size }, { confirm = false; vm.delete(sel) }) { confirm = false }
    }
}

@Composable
private fun GroupHeader(g: DupGroup) {
    Text(
        "${g.files.size} copies of ${formatBytes(g.size)} · ${formatBytes(g.wasted)} extra",
        color = C.accent, fontWeight = FontWeight.SemiBold, fontSize = 13.sp,
        modifier = Modifier.padding(start = 20.dp, top = 14.dp, bottom = 2.dp),
    )
}

// ---------------------------------------------------------------- Biggest files

@Composable
fun BiggestScreen(vm: AppViewModel) {
    val ctx = LocalContext.current
    val root = vm.root ?: return NeedScan { vm.tab = Tab.Home }
    // null = everything, "apps" = apps only, else a file kind
    var filter by remember { mutableStateOf<String?>(null) }
    var confirm by remember { mutableStateOf(false) }
    var sheet by remember { mutableStateOf<AppUsage?>(null) }
    val files = when (filter) {
        null -> vm.biggest
        "apps" -> emptyList()
        else -> vm.biggest.filter { Kind.of(it.name).name == filter }
    }.sortedFor(vm.sort)
    val apps = if (filter == null || filter == "apps") vm.apps.orEmpty().filter { it.total > 0 } else emptyList()
    // Apps and files in one list. Sorted by size they mix; other sorts put files first.
    val rows: List<Any> = if (vm.sort == com.hisokadrip.spacegoat.Sort.Size) {
        (files + apps).sortedByDescending { if (it is Node) it.size else (it as AppUsage).total }
    } else files + apps.sortedBy { it.label.lowercase() }
    val max = rows.maxOfOrNull { if (it is Node) it.size else (it as AppUsage).total }?.coerceAtLeast(1L) ?: 1L
    Column(Modifier.fillMaxSize()) {
        LazyColumn(Modifier.weight(1f)) {
            item { Title("Biggest", "The largest files and apps on your phone.", vm) }
            item {
                Row(Modifier.horizontalScroll(rememberScrollState()).padding(horizontal = 16.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FilterChip(filter == null, { filter = null }, { Text("All") })
                    FilterChip(filter == "apps", { filter = "apps" }, { Text("Apps") })
                    Kind.entries.filter { k -> vm.biggest.any { Kind.of(it.name) == k } }.forEach { k ->
                        FilterChip(filter == k.name, { filter = k.name }, { Text(k.label) })
                    }
                }
            }
            item { SortChips(vm.sort) { vm.sort = it } }
            if ((filter == null || filter == "apps") && !vm.usageAccess) item { UsageAccessCard() }
            items(rows, key = { if (it is Node) "f" + it.path else "a" + (it as AppUsage).pkg }) { r ->
                if (r is Node) {
                    NodeRow(r, r.size.toFloat() / max, r.path in vm.selected, { vm.toggle(r.path) }, { viewFile(ctx, r) },
                        subtitle = r.path.removePrefix(root.path).substringBeforeLast('/').ifEmpty { "/" } + " · " + dateOf(r.modified))
                } else {
                    val a = r as AppUsage
                    AppRow(a, a.total.toFloat() / max) { sheet = a }
                }
            }
            item { Spacer(Modifier.height(16.dp)) }
        }
        val sel = files.filter { it.path in vm.selected }
        SelectionBar(sel.size, sel.sumOf { it.size }, { vm.selected = emptySet() }) { confirm = true }
        if (confirm) ConfirmDelete(sel.size, sel.sumOf { it.size }, { confirm = false; vm.delete(sel) }) { confirm = false }
    }
    sheet?.let { AppSheet(vm, it) { sheet = null } }
}

@Composable
fun Centered(content: @Composable () -> Unit) {
    Box(Modifier.fillMaxSize().heightIn(min = 200.dp), contentAlignment = Alignment.Center) { content() }
}

@Composable
private fun HiddenNote(vm: AppViewModel) {
    val r = vm.root ?: return
    val hidden = (vm.storage.used - r.size).coerceAtLeast(0)
    Text(
        "These are your files (${formatBytes(r.size)}). Apps and Android itself use another ${formatBytes(hidden)}. Tap \"Apps and app data\" below to see the apps.",
        color = C.muted, fontSize = 12.sp, modifier = Modifier.padding(start = 20.dp, end = 20.dp, top = 6.dp),
    )
}

/** Where the used space goes: your files, apps, and Android itself. */
@Composable
private fun Breakdown(vm: AppViewModel) {
    val ctx = LocalContext.current
    val st = vm.storage
    val files = vm.root?.size
    val apps = vm.apps?.sumOf { it.total }
    val system = if (files != null && apps != null) (st.used - files - apps).coerceAtLeast(0) else null
    Card {
        Column {
            Text("What's using the space", color = C.text, fontWeight = FontWeight.SemiBold, fontSize = 16.sp, modifier = Modifier.semantics { heading() })
            Spacer(Modifier.height(10.dp))
            if (st.used > 0) {
                Row(Modifier.fillMaxWidth().height(10.dp).clip(RoundedCornerShape(5.dp)).background(C.line)) {
                    listOf(files to C.accent, apps to C.cyan, system to C.warn).forEach { (v, c) ->
                        if (v != null && v > 0) Box(Modifier.weight(v.toFloat().coerceAtLeast(1f)).fillMaxSize().background(c))
                    }
                    val known = (files ?: 0) + (apps ?: 0) + (system ?: 0)
                    if (st.used - known > 0) Spacer(Modifier.weight((st.used - known).toFloat()))
                }
                Spacer(Modifier.height(10.dp))
            }
            Legend(C.accent, "Your files", files?.let { formatBytes(it) } ?: "Scan to see")
            if (!vm.usageAccess) {
                Legend(C.cyan, "Apps and app data", "Needs Usage access")
                Text(
                    "Android tells SpaceGoat how big each app is only after you allow \"Usage access\" for it.",
                    color = C.muted, fontSize = 13.sp, modifier = Modifier.padding(top = 4.dp),
                )
                OutlinedButton(onClick = {
                    try {
                        ctx.startActivity(Intent(Settings.ACTION_USAGE_ACCESS_SETTINGS, Uri.parse("package:${ctx.packageName}")))
                    } catch (e: Exception) {
                        ctx.startActivity(Intent(Settings.ACTION_USAGE_ACCESS_SETTINGS))
                    }
                }, modifier = Modifier.padding(top = 6.dp)) { Text("Allow Usage access") }
            } else {
                Row(
                    Modifier.fillMaxWidth().clickable(role = Role.Button) { vm.showApps = true }.semantics(mergeDescendants = true) {},
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Box(Modifier.weight(1f)) {
                        Legend(C.cyan, "Apps and app data", apps?.let { formatBytes(it) } ?: "Working it out…")
                    }
                    Spacer(Modifier.width(8.dp))
                    Text("See apps ›", color = C.accent, fontSize = 14.sp, maxLines = 1)
                }
            }
            Legend(C.warn, "Android system and other", system?.let { formatBytes(it) } ?: "—")
            Legend(C.good, "Free", formatBytes(st.free))
        }
    }
}

@Composable
private fun Legend(color: androidx.compose.ui.graphics.Color, label: String, value: String) {
    Row(Modifier.fillMaxWidth().padding(vertical = 4.dp).semantics(mergeDescendants = true) {}, verticalAlignment = Alignment.CenterVertically) {
        Box(Modifier.size(10.dp).clip(RoundedCornerShape(3.dp)).background(color))
        Spacer(Modifier.width(10.dp))
        Text(label, color = C.text, fontSize = 14.sp, modifier = Modifier.weight(1f))
        Text(value, color = C.text, fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
    }
}

// ---------------------------------------------------------------- Apps

fun openUsageAccess(ctx: android.content.Context) {
    try {
        ctx.startActivity(Intent(Settings.ACTION_USAGE_ACCESS_SETTINGS, Uri.parse("package:${ctx.packageName}")))
    } catch (e: Exception) {
        try { ctx.startActivity(Intent(Settings.ACTION_USAGE_ACCESS_SETTINGS)) } catch (e: Exception) { }
    }
}

fun openAppInfo(ctx: android.content.Context, pkg: String) {
    try { ctx.startActivity(Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.parse("package:$pkg"))) } catch (e: Exception) { }
}

/** Starts a clean, or returns false if the helper is off. */
private fun startClean(vm: AppViewModel, apps: List<AppUsage>, mode: AppCleaner.Mode): Boolean {
    if (!AppCleaner.ready) return false
    vm.freeBeforeClean = vm.storage.free
    AppCleaner.start(apps.map { it.pkg to it.label }, mode)
    return true
}

@Composable
fun UsageAccessCard() {
    val ctx = LocalContext.current
    Card {
        Column {
            Text("See apps too", color = C.text, fontWeight = FontWeight.SemiBold, fontSize = 16.sp)
            Text(
                "Android tells SpaceGoat how big each app is only after you allow \"Usage access\".",
                color = C.muted, fontSize = 13.sp, modifier = Modifier.padding(top = 4.dp),
            )
            OutlinedButton(onClick = { openUsageAccess(ctx) }, modifier = Modifier.padding(top = 8.dp)) { Text("Allow Usage access") }
        }
    }
}

/** The "Apps and app data" row at the top of Explore. */
@Composable
fun AppsEntry(vm: AppViewModel, filesSize: Long) {
    val ctx = LocalContext.current
    val apps = vm.apps
    val total = apps?.sumOf { it.total }
    val sub = when {
        !vm.usageAccess -> "Tap to allow Usage access and see them"
        apps == null -> "Working it out…"
        else -> "${plural(apps.size, "app")} · ${formatBytes(apps.sumOf { it.cache })} of cache"
    }
    Row(
        Modifier
            .fillMaxWidth()
            .heightIn(min = 64.dp)
            .clickable(role = Role.Button) { if (vm.usageAccess) vm.showApps = true else openUsageAccess(ctx) }
            .semantics(mergeDescendants = true) {
                contentDescription = "Apps and app data, " + (total?.let { spokenBytes(it) } ?: "") + ". $sub"
            }
            .padding(horizontal = 16.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Spacer(Modifier.width(40.dp))
        Icon(Icons.Outlined.Apps, null, tint = C.cyan, modifier = Modifier.size(28.dp))
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text("Apps and app data", color = C.text, fontSize = 15.sp, modifier = Modifier.weight(1f))
                Text(total?.let { formatBytes(it) } ?: "", color = C.text, fontWeight = FontWeight.SemiBold, fontSize = 15.sp)
            }
            Spacer(Modifier.height(4.dp))
            val whole = (filesSize + (total ?: 0)).coerceAtLeast(1L)
            Bar((total ?: 0).toFloat() / whole, Modifier.fillMaxWidth(), C.cyan)
            Text(sub, color = C.muted, fontSize = 12.sp, modifier = Modifier.padding(top = 3.dp))
        }
    }
}

@Composable
fun AppRow(a: AppUsage, share: Float, onOpen: () -> Unit) {
    Row(
        Modifier
            .fillMaxWidth()
            .heightIn(min = 64.dp)
            .clickable(role = Role.Button, onClickLabel = "open", onClick = onOpen)
            .semantics(mergeDescendants = true) {
                contentDescription = "${a.label}, app, ${spokenBytes(a.total)}. Cache ${spokenBytes(a.cache)}"
            }
            .padding(horizontal = 16.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Spacer(Modifier.width(40.dp))
        Icon(Icons.Outlined.Apps, null, tint = C.cyan, modifier = Modifier.size(28.dp))
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(a.label, color = C.text, fontSize = 15.sp, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f))
                Spacer(Modifier.width(8.dp))
                Text(formatBytes(a.total), color = C.text, fontWeight = FontWeight.SemiBold, fontSize = 15.sp)
            }
            Spacer(Modifier.height(4.dp))
            Bar(share, Modifier.fillMaxWidth(), C.cyan)
            Text(
                "App ${formatBytes(a.app)} · Data ${formatBytes((a.data - a.cache).coerceAtLeast(0))} · Cache ${formatBytes(a.cache)}",
                color = C.muted, fontSize = 12.sp, modifier = Modifier.padding(top = 3.dp),
            )
        }
    }
}

@Composable
fun AppsScreen(vm: AppViewModel) {
    BackHandler { vm.showApps = false }
    var sheet by remember { mutableStateOf<AppUsage?>(null) }
    val list = vm.apps
    LazyColumn(Modifier.fillMaxSize()) {
        item {
            Row(Modifier.padding(start = 4.dp, end = 8.dp, top = 12.dp), verticalAlignment = Alignment.CenterVertically) {
                IconButton(onClick = { vm.showApps = false }) { Icon(Icons.AutoMirrored.Outlined.ArrowBack, "Back") }
                Text("Apps and app data", color = C.text, fontSize = 22.sp, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f).semantics { heading() })
                RefreshButton(vm)
            }
            Text(
                "Every app, biggest first. Tap one to clear its cache, clear its data or uninstall it.",
                color = C.muted, fontSize = 13.sp, modifier = Modifier.padding(horizontal = 20.dp, vertical = 4.dp),
            )
        }
        if (list == null) {
            item { Text("Working it out…", color = C.muted, modifier = Modifier.padding(20.dp)) }
        } else {
            item {
                Text(
                    "${plural(list.size, "app")} · ${formatBytes(list.sumOf { it.total })} · ${formatBytes(list.sumOf { it.cache })} of it is cache",
                    color = C.text, modifier = Modifier.padding(horizontal = 20.dp, vertical = 8.dp),
                )
            }
            val max = (list.firstOrNull()?.total ?: 1L).coerceAtLeast(1L)
            items(list, key = { it.pkg }) { a -> AppRow(a, a.total.toFloat() / max) { sheet = a } }
        }
        item { Spacer(Modifier.height(16.dp)) }
    }
    sheet?.let { AppSheet(vm, it) { sheet = null } }
}

/** One app: sizes and the Clear cache / Clear data / Uninstall buttons. */
@Composable
fun AppSheet(vm: AppViewModel, a: AppUsage, onClose: () -> Unit) {
    val ctx = LocalContext.current
    var askData by remember { mutableStateOf(false) }
    var askHelper by remember { mutableStateOf(false) }
    val canData = !AppCleaner.neverClearData(a.pkg, ctx.packageName)
    val data = (a.data - a.cache).coerceAtLeast(0)
    AlertDialog(
        onDismissRequest = onClose,
        containerColor = C.panel,
        title = { Text(a.label, color = C.text) },
        text = {
            Column {
                Text("App: ${formatBytes(a.app)}", color = C.text)
                Text("Data: ${formatBytes(data)}", color = C.text)
                Text("Cache: ${formatBytes(a.cache)}", color = C.text)
                if (a.system) Text("This is a system app.", color = C.warn, fontSize = 13.sp, modifier = Modifier.padding(top = 4.dp))
                Spacer(Modifier.height(12.dp))
                Button(
                    onClick = { if (startClean(vm, listOf(a), AppCleaner.Mode.Cache)) onClose() else askHelper = true },
                    enabled = a.cache > 0, modifier = Modifier.fillMaxWidth(),
                ) { Text(if (a.cache > 0) "Clear cache (${formatBytes(a.cache)})" else "No cache to clear") }
                if (canData) {
                    OutlinedButton(onClick = { askData = true }, modifier = Modifier.fillMaxWidth()) { Text("Clear all data") }
                }
                if (!a.system && a.pkg != ctx.packageName) {
                    OutlinedButton(onClick = {
                        try { ctx.startActivity(Intent(Intent.ACTION_DELETE, Uri.parse("package:${a.pkg}"))) } catch (e: Exception) { }
                        onClose()
                    }, modifier = Modifier.fillMaxWidth()) { Text("Uninstall") }
                }
                TextButton(onClick = { openAppInfo(ctx, a.pkg) }, modifier = Modifier.fillMaxWidth()) { Text("Open in Settings") }
            }
        },
        confirmButton = { TextButton(onClick = onClose) { Text("Close") } },
    )
    if (askData) {
        AlertDialog(
            onDismissRequest = { askData = false },
            containerColor = C.panel,
            title = { Text("Clear all data for ${a.label}?", color = C.text) },
            text = {
                Text(
                    "This wipes the app's own files, settings and logins, like it was just installed. " +
                        "You'll need to log in again. Your photos and files in phone storage stay." +
                        if (a.system) "\n\nThis is a system app: clearing it can reset some phone settings." else "",
                    color = C.text,
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        askData = false
                        if (startClean(vm, listOf(a), AppCleaner.Mode.Data)) onClose() else askHelper = true
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = C.bad),
                ) { Text("Yes, clear data") }
            },
            dismissButton = { TextButton(onClick = { askData = false }) { Text("Cancel") } },
        )
    }
    if (askHelper) HelperDialog(manual = a.pkg) { askHelper = false }
}

/** Explains the helper and how to turn it on. */
@Composable
fun HelperDialog(manual: String? = null, onClose: () -> Unit) {
    val ctx = LocalContext.current
    AlertDialog(
        onDismissRequest = onClose,
        containerColor = C.panel,
        title = { Text("Turn on the SpaceGoat helper", color = C.text) },
        text = {
            Column {
                Text(
                    "Android doesn't let one app wipe another app's cache or data. " +
                        "The helper opens each app in Settings and presses the Clear button for you. It does nothing else.",
                    color = C.text,
                )
                Spacer(Modifier.height(8.dp))
                Text("1. Tap \"Turn on\". Find SpaceGoat helper (it may be under Downloaded apps) and switch it on.", color = C.muted, fontSize = 13.sp)
                Text(
                    "2. If Android says \"Restricted setting\": tap \"App info\" here, tap ⋮ at the top, then \"Allow restricted settings\". Then do step 1 again.",
                    color = C.muted, fontSize = 13.sp, modifier = Modifier.padding(top = 4.dp),
                )
                Spacer(Modifier.height(10.dp))
                Button(onClick = {
                    try { ctx.startActivity(Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS)) } catch (e: Exception) { }
                    onClose()
                }, modifier = Modifier.fillMaxWidth()) { Text("Turn on") }
                OutlinedButton(onClick = { openAppInfo(ctx, ctx.packageName) }, modifier = Modifier.fillMaxWidth()) { Text("App info") }
                if (manual != null) {
                    TextButton(onClick = { openAppInfo(ctx, manual); onClose() }, modifier = Modifier.fillMaxWidth()) { Text("Do it by hand instead") }
                }
            }
        },
        confirmButton = { TextButton(onClick = onClose) { Text("Close") } },
    )
}

/** Clean up: all app caches at once. */
@Composable
fun AppCachesCard(vm: AppViewModel, msg: String?, onSystemClear: () -> Unit) {
    val ctx = LocalContext.current
    var askHelper by remember { mutableStateOf(false) }
    Card {
        Column {
            Text("App caches", color = C.text, fontWeight = FontWeight.SemiBold, fontSize = 16.sp, modifier = Modifier.semantics { heading() })
            Spacer(Modifier.height(4.dp))
            val apps = vm.apps
            if (!vm.usageAccess) {
                Text("Allow Usage access to see how much cache each app keeps.", color = C.muted, fontSize = 13.sp)
                OutlinedButton(onClick = { openUsageAccess(ctx) }, modifier = Modifier.padding(top = 8.dp)) { Text("Allow Usage access") }
            } else if (apps == null) {
                Text("Working it out…", color = C.muted, fontSize = 13.sp)
            } else {
                val withCache = apps.filter { it.cache >= 100 * 1024 && it.pkg != ctx.packageName }.sortedByDescending { it.cache }
                val sum = withCache.sumOf { it.cache }
                Text("${formatBytes(sum)} of cache in ${plural(withCache.size, "app")}", color = C.text, fontSize = 18.sp, fontWeight = FontWeight.SemiBold)
                Text(
                    "Cache is temporary. Clearing it is safe; apps just load a bit slower the first time.",
                    color = C.muted, fontSize = 13.sp, modifier = Modifier.padding(top = 2.dp),
                )
                if (withCache.isNotEmpty()) {
                    Text(
                        "Most: " + withCache.take(3).joinToString(", ") { "${it.label} ${formatBytes(it.cache)}" },
                        color = C.muted, fontSize = 13.sp, modifier = Modifier.padding(top = 4.dp),
                    )
                    Spacer(Modifier.height(10.dp))
                    Button(onClick = { if (!startClean(vm, withCache, AppCleaner.Mode.Cache)) askHelper = true }, modifier = Modifier.fillMaxWidth()) {
                        Text("Clear all app caches")
                    }
                }
            }
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                TextButton(onClick = onSystemClear) { Text("Or let Android clear them") }
            }
            msg?.let { Text(it, color = C.warn, fontSize = 13.sp, modifier = Modifier.padding(top = 4.dp)) }
            Text(
                "To clear one app's data, open Apps and tap the app.",
                color = C.muted, fontSize = 13.sp, modifier = Modifier.padding(top = 6.dp),
            )
            if (vm.usageAccess) TextButton(onClick = { vm.showApps = true }) { Text("Open Apps") }
        }
    }
    if (askHelper) HelperDialog { askHelper = false }
}

/** Shown when the helper finishes. */
@Composable
fun CleanResultDialog(vm: AppViewModel, st: AppCleaner.Status) {
    val freed = (vm.storage.free - vm.freeBeforeClean).coerceAtLeast(0)
    val what = if (st.mode == AppCleaner.Mode.Cache) "cache" else "data"
    AlertDialog(
        onDismissRequest = { AppCleaner.dismiss() },
        containerColor = C.panel,
        title = { Text(if (st.stopped) "Stopped" else "Cleared $what", color = C.text) },
        text = {
            Column {
                Text("Done for ${st.ok} of ${plural(st.total, "app")}. Freed about ${formatBytes(freed)}.", color = C.text)
                if (st.failed.isNotEmpty()) {
                    Text(
                        "Couldn't do: ${st.failed.take(5).joinToString(", ")}${if (st.failed.size > 5) " and ${st.failed.size - 5} more" else ""}. " +
                            "Tap the app and use Open in Settings to do it by hand.",
                        color = C.warn, fontSize = 13.sp, modifier = Modifier.padding(top = 6.dp),
                    )
                }
            }
        },
        confirmButton = { TextButton(onClick = { AppCleaner.dismiss() }) { Text("OK") } },
    )
}
