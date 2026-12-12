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
import androidx.compose.material.icons.outlined.CleaningServices
import androidx.compose.material.icons.outlined.ContentCopy
import androidx.compose.material.icons.outlined.Leaderboard
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material3.Button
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
import com.hisokadrip.spacegoat.AppViewModel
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
        item { Title("SpaceGoat", "See what is filling up your phone, then free the space.") }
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
            item { Title("Clean up", "Junk that piles up on its own.") }
            if (vm.junk.isEmpty()) item { Text("No junk found. Nice.", color = C.muted, modifier = Modifier.padding(20.dp)) }
            items(vm.junk, key = { it.id }) { j ->
                JunkRow(j, j.id in vm.junkTicked) {
                    vm.junkTicked = if (j.id in vm.junkTicked) vm.junkTicked - j.id else vm.junkTicked + j.id
                }
            }
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                item {
                    Card {
                        Column {
                            Text("Other apps' cache", color = C.text, fontWeight = FontWeight.SemiBold, fontSize = 16.sp)
                            Spacer(Modifier.height(4.dp))
                            Text(
                                "Apps keep temporary files you can't see from here. Android can clear them all for you; apps just load a bit slower the first time.",
                                color = C.muted, fontSize = 13.sp,
                            )
                            Spacer(Modifier.height(10.dp))
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                OutlinedButton(onClick = {
                                    try {
                                        cacheLauncher.launch(Intent(StorageManager.ACTION_CLEAR_APP_CACHE))
                                    } catch (e: Exception) {
                                        cacheMsg = "Your phone doesn't have this. Use Storage settings instead."
                                    }
                                }) { Text("Clear app caches") }
                                TextButton(onClick = {
                                    try { ctx.startActivity(Intent(Settings.ACTION_INTERNAL_STORAGE_SETTINGS)) } catch (e: Exception) { }
                                }) { Text("Storage settings") }
                            }
                            cacheMsg?.let { Text(it, color = C.warn, fontSize = 13.sp, modifier = Modifier.padding(top = 8.dp)) }
                        }
                    }
                }
            }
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
            item { Title("Duplicates", "The same file saved more than once. Files are compared by what's inside, not by name.") }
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
    var kind by remember { mutableStateOf<Kind?>(null) }
    var confirm by remember { mutableStateOf(false) }
    val list = vm.biggest.filter { kind == null || Kind.of(it.name) == kind }.sortedFor(vm.sort)
    val max = (list.maxOfOrNull { it.size } ?: 1L).coerceAtLeast(1L)
    Column(Modifier.fillMaxSize()) {
        LazyColumn(Modifier.weight(1f)) {
            item { Title("Biggest files", "The 200 largest files on your phone.") }
            item {
                Row(Modifier.horizontalScroll(rememberScrollState()).padding(horizontal = 16.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FilterChip(kind == null, { kind = null }, { Text("All") })
                    Kind.entries.filter { k -> vm.biggest.any { Kind.of(it.name) == k } }.forEach { k ->
                        FilterChip(kind == k, { kind = k }, { Text(k.label) })
                    }
                }
            }
            item { SortChips(vm.sort) { vm.sort = it } }
            items(list, key = { it.path }) { n ->
                NodeRow(n, n.size.toFloat() / max, n.path in vm.selected, { vm.toggle(n.path) }, { viewFile(ctx, n) },
                    subtitle = n.path.removePrefix(root.path).substringBeforeLast('/').ifEmpty { "/" } + " · " + dateOf(n.modified))
            }
            item { Spacer(Modifier.height(16.dp)) }
        }
        val sel = list.filter { it.path in vm.selected }
        SelectionBar(sel.size, sel.sumOf { it.size }, { vm.selected = emptySet() }) { confirm = true }
        if (confirm) ConfirmDelete(sel.size, sel.sumOf { it.size }, { confirm = false; vm.delete(sel) }) { confirm = false }
    }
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
        "These are your files (${formatBytes(r.size)}). Apps and Android itself use another ${formatBytes(hidden)}: see them on Home.",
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

@Composable
fun AppsScreen(vm: AppViewModel) {
    val ctx = LocalContext.current
    BackHandler { vm.showApps = false }
    val list = vm.apps
    LazyColumn(Modifier.fillMaxSize()) {
        item {
            Row(Modifier.padding(start = 4.dp, top = 12.dp), verticalAlignment = Alignment.CenterVertically) {
                IconButton(onClick = { vm.showApps = false }) { Icon(Icons.AutoMirrored.Outlined.ArrowBack, "Back to Home") }
                Text("Apps", color = C.text, fontSize = 24.sp, fontWeight = FontWeight.Bold, modifier = Modifier.semantics { heading() })
            }
            Text(
                "How much space each app uses, biggest first. Tap an app to open its settings, where you can clear its cache, clear its data or uninstall it.",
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
            items(list, key = { it.pkg }) { a ->
                Row(
                    Modifier
                        .fillMaxWidth()
                        .heightIn(min = 64.dp)
                        .clickable(role = Role.Button, onClickLabel = "open app settings") {
                            ctx.startActivity(Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.parse("package:${a.pkg}")))
                        }
                        .semantics(mergeDescendants = true) {
                            contentDescription = "${a.label}, ${spokenBytes(a.total)}. App ${spokenBytes(a.app)}, data ${spokenBytes(a.data - a.cache)}, cache ${spokenBytes(a.cache)}"
                        }
                        .padding(horizontal = 20.dp, vertical = 8.dp),
                ) {
                    Column(Modifier.fillMaxWidth()) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text(a.label, color = C.text, fontSize = 15.sp, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f))
                            Spacer(Modifier.width(8.dp))
                            Text(formatBytes(a.total), color = C.text, fontWeight = FontWeight.SemiBold, fontSize = 15.sp)
                        }
                        Spacer(Modifier.height(4.dp))
                        Bar(a.total.toFloat() / max, Modifier.fillMaxWidth(), C.cyan)
                        Spacer(Modifier.height(3.dp))
                        Text(
                            "App ${formatBytes(a.app)} · Data ${formatBytes((a.data - a.cache).coerceAtLeast(0))} · Cache ${formatBytes(a.cache)}",
                            color = C.muted, fontSize = 12.sp,
                        )
                    }
                }
            }
        }
        item { Spacer(Modifier.height(16.dp)) }
    }
}
