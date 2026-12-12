package com.hisokadrip.spacegoat.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Apps
import androidx.compose.material.icons.outlined.Archive
import androidx.compose.material.icons.outlined.AudioFile
import androidx.compose.material.icons.outlined.Description
import androidx.compose.material.icons.outlined.Folder
import androidx.compose.material.icons.outlined.Image
import androidx.compose.material.icons.outlined.InsertDriveFile
import androidx.compose.material.icons.outlined.Movie
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CheckboxDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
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
import com.hisokadrip.spacegoat.DeleteState
import com.hisokadrip.spacegoat.core.Kind
import com.hisokadrip.spacegoat.core.Node
import com.hisokadrip.spacegoat.core.formatBytes
import com.hisokadrip.spacegoat.core.plural
import com.hisokadrip.spacegoat.core.spokenBytes
import java.text.DateFormat
import java.util.Date

@Composable
fun Title(text: String, sub: String? = null, vm: com.hisokadrip.spacegoat.AppViewModel? = null) {
    Column(Modifier.padding(start = 20.dp, end = 8.dp, top = 14.dp, bottom = 8.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(text, fontSize = 26.sp, fontWeight = FontWeight.Bold, color = C.text, modifier = Modifier.weight(1f).semantics { heading() })
            if (vm != null) RefreshButton(vm)
        }
        if (sub != null) Text(sub, color = C.muted, fontSize = 14.sp, modifier = Modifier.padding(top = 2.dp, end = 12.dp))
    }
}

/** Scans files again and reloads app sizes. Spins while working. */
@Composable
fun RefreshButton(vm: com.hisokadrip.spacegoat.AppViewModel) {
    if (vm.busy) {
        Box(Modifier.size(48.dp).semantics { contentDescription = "Refreshing" }, contentAlignment = Alignment.Center) {
            androidx.compose.material3.CircularProgressIndicator(Modifier.size(22.dp), color = C.accent, strokeWidth = 2.dp)
        }
    } else {
        androidx.compose.material3.IconButton(onClick = { vm.refresh() }) {
            Icon(androidx.compose.material.icons.Icons.Outlined.Refresh, "Refresh", tint = C.text)
        }
    }
}

@Composable
fun Card(modifier: Modifier = Modifier, content: @Composable () -> Unit) {
    Box(
        modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 6.dp)
            .clip(RoundedCornerShape(18.dp))
            .background(C.panel)
            .padding(16.dp),
    ) { content() }
}

@Composable
fun Bar(fraction: Float, modifier: Modifier = Modifier, color: Color = C.accent) {
    Box(modifier.height(6.dp).clip(RoundedCornerShape(3.dp)).background(C.line)) {
        Box(Modifier.fillMaxWidth(fraction.coerceIn(0f, 1f)).height(6.dp).clip(RoundedCornerShape(3.dp)).background(color))
    }
}

fun iconFor(n: Node): ImageVector = if (n.isDir) Icons.Outlined.Folder else when (Kind.of(n.name)) {
    Kind.Video -> Icons.Outlined.Movie
    Kind.Image -> Icons.Outlined.Image
    Kind.Audio -> Icons.Outlined.AudioFile
    Kind.Apk -> Icons.Outlined.Apps
    Kind.Archive -> Icons.Outlined.Archive
    Kind.Document -> Icons.Outlined.Description
    Kind.Other -> Icons.Outlined.InsertDriveFile
}

fun dateOf(ms: Long): String = if (ms <= 0) "" else DateFormat.getDateInstance(DateFormat.MEDIUM).format(Date(ms))

/**
 * One file or folder with a tick box. Screen readers hear the whole row as one
 * sentence; tapping the row opens a folder, tapping the box ticks it.
 */
@Composable
fun NodeRow(
    n: Node,
    share: Float,
    ticked: Boolean,
    onTick: () -> Unit,
    onOpen: (() -> Unit)?,
    subtitle: String? = null,
    tickable: Boolean = true,
) {
    val sub = subtitle ?: if (n.isDir) "${plural(n.files, "file")} · ${dateOf(n.modified)}" else dateOf(n.modified)
    val spoken = "${n.name}, ${if (n.isDir) "folder" else "file"}, ${spokenBytes(n.size)}, " +
        "${(share * 100).toInt()} percent${if (n.isDir) ", ${plural(n.files, "file")}" else ""}"
    Row(
        Modifier
            .fillMaxWidth()
            .heightIn(min = 64.dp)
            .clickable(enabled = onOpen != null || tickable, role = Role.Button, onClickLabel = if (n.isDir) "open folder" else "open file") {
                if (onOpen != null) onOpen() else onTick()
            }
            .semantics(mergeDescendants = true) { contentDescription = spoken }
            .padding(start = 8.dp, end = 16.dp, top = 6.dp, bottom = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (tickable) {
            Checkbox(
                checked = ticked,
                onCheckedChange = { onTick() },
                colors = CheckboxDefaults.colors(checkedColor = C.accent, uncheckedColor = C.muted),
                modifier = Modifier.semantics { contentDescription = "Tick ${n.name}" },
            )
        } else {
            Spacer(Modifier.width(12.dp))
        }
        Icon(iconFor(n), null, tint = if (n.isDir) C.accent else C.muted, modifier = Modifier.size(24.dp))
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(n.name, color = C.text, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f), fontSize = 15.sp)
                Spacer(Modifier.width(8.dp))
                Text(formatBytes(n.size), color = C.text, fontWeight = FontWeight.SemiBold, fontSize = 15.sp)
            }
            Spacer(Modifier.height(4.dp))
            Bar(share, Modifier.fillMaxWidth())
            Spacer(Modifier.height(3.dp))
            Text(sub, color = C.muted, fontSize = 12.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
    }
}

/** The bar at the bottom of a list when things are ticked. */
@Composable
fun SelectionBar(count: Int, bytes: Long, onClear: () -> Unit, onDelete: () -> Unit) {
    if (count == 0) return
    Row(
        Modifier.fillMaxWidth().background(C.panel2).padding(horizontal = 16.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Text("${plural(count, "item")} · ${formatBytes(bytes)}", color = C.text, modifier = Modifier.weight(1f))
        TextButton(onClick = onClear) { Text("Untick all") }
        Button(onClick = onDelete, colors = ButtonDefaults.buttonColors(containerColor = C.bad)) { Text("Delete") }
    }
}

@Composable
fun ConfirmDelete(count: Int, bytes: Long, onYes: () -> Unit, onNo: () -> Unit) {
    AlertDialog(
        onDismissRequest = onNo,
        title = { Text("Delete ${plural(count, "item")}?") },
        text = { Text("This frees ${formatBytes(bytes)}. Phones have no Recycle Bin for these files, so they can't be brought back.") },
        confirmButton = { Button(onClick = onYes, colors = ButtonDefaults.buttonColors(containerColor = C.bad)) { Text("Delete") } },
        dismissButton = { TextButton(onClick = onNo) { Text("Cancel") } },
        containerColor = C.panel,
    )
}

@Composable
fun DeleteDialog(state: DeleteState, onStop: () -> Unit, onClose: () -> Unit) {
    val res = state.result
    val p = state.progress
    val fraction = when {
        p.totalBytes > 0 -> p.freed.toFloat() / p.totalBytes
        p.totalFiles > 0 -> p.files.toFloat() / p.totalFiles
        else -> 0f
    }
    AlertDialog(
        onDismissRequest = { if (res != null) onClose() },
        title = {
            Text(
                when {
                    res == null -> "Deleting… ${(fraction * 100).toInt()}%"
                    res.stopped -> "Stopped. Freed ${formatBytes(res.freed)}"
                    else -> "Freed ${formatBytes(res.freed)}"
                },
            )
        },
        text = {
            Column {
                if (res == null) {
                    Bar(fraction, Modifier.fillMaxWidth().height(10.dp))
                    Spacer(Modifier.height(12.dp))
                    Text("${formatBytes(p.freed)} of ${formatBytes(p.totalBytes)}", color = C.text)
                    Text("${"%,d".format(p.files)} of ${plural(p.totalFiles, "file")}", color = C.muted)
                    if (p.current.isNotEmpty()) Text(p.current, color = C.muted, maxLines = 1, overflow = TextOverflow.Ellipsis, fontSize = 12.sp)
                } else {
                    Text("Deleted ${plural(res.deleted, "file")}.")
                    if (res.stopped) Text("You stopped it. Everything not deleted yet is still there.", color = C.muted, modifier = Modifier.padding(top = 6.dp))
                    if (res.failed.isNotEmpty()) {
                        Text(
                            "${plural(res.failed.size, "item")} couldn't be deleted (protected or in use).",
                            color = C.warn, modifier = Modifier.padding(top = 6.dp),
                        )
                    }
                }
            }
        },
        confirmButton = {
            if (res == null) TextButton(onClick = onStop) { Text("Stop") } else Button(onClick = onClose) { Text("OK") }
        },
        containerColor = C.panel,
    )
}

/** Opens a file in another app (photo viewer, video player…). */
fun viewFile(ctx: android.content.Context, n: Node) {
    val uri = androidx.core.content.FileProvider.getUriForFile(ctx, ctx.packageName + ".files", n.file)
    val ext = n.name.substringAfterLast('.', "").lowercase()
    val mime = android.webkit.MimeTypeMap.getSingleton().getMimeTypeFromExtension(ext) ?: "*/*"
    val view = android.content.Intent(android.content.Intent.ACTION_VIEW).setDataAndType(uri, mime)
        .addFlags(android.content.Intent.FLAG_GRANT_READ_URI_PERMISSION)
    try {
        ctx.startActivity(android.content.Intent.createChooser(view, "Open ${n.name}"))
    } catch (e: Exception) {
        android.widget.Toast.makeText(ctx, "No app can open this file.", android.widget.Toast.LENGTH_SHORT).show()
    }
}

/** Size / Name / Newest / Type chips. */
@Composable
fun SortChips(current: com.hisokadrip.spacegoat.Sort, onPick: (com.hisokadrip.spacegoat.Sort) -> Unit) {
    Row(
        Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).padding(horizontal = 16.dp, vertical = 4.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text("Sort:", color = C.muted, fontSize = 13.sp)
        com.hisokadrip.spacegoat.Sort.entries.forEach { o ->
            androidx.compose.material3.FilterChip(current == o, { onPick(o) }, { Text(o.label) })
        }
    }
}

@Composable
fun NeedScan(vm: com.hisokadrip.spacegoat.AppViewModel, title: String) {
    Column(Modifier.fillMaxWidth()) {
        Title(title, null, vm)
        Column(Modifier.fillMaxWidth().padding(24.dp), horizontalAlignment = Alignment.CenterHorizontally) {
            Text("Scan your storage first.", color = C.text, fontSize = 17.sp)
            Spacer(Modifier.height(12.dp))
            Button(onClick = { if (vm.hasAccess) vm.scan() else vm.tab = com.hisokadrip.spacegoat.Tab.Home }) {
                Text(if (vm.hasAccess) "Scan now" else "Go to Home")
            }
        }
    }
}

val MutedStyle @Composable get() = MaterialTheme.typography.bodyMedium.copy(color = C.muted)
