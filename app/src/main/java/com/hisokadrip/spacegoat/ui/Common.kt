package com.hisokadrip.spacegoat.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
fun Title(text: String, sub: String? = null) {
    Column(Modifier.padding(start = 20.dp, end = 20.dp, top = 20.dp, bottom = 8.dp)) {
        Text(text, fontSize = 26.sp, fontWeight = FontWeight.Bold, color = C.text, modifier = Modifier.semantics { heading() })
        if (sub != null) Text(sub, color = C.muted, fontSize = 14.sp, modifier = Modifier.padding(top = 2.dp))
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
            .clickable(enabled = onOpen != null || tickable, role = if (onOpen != null) Role.Button else Role.Checkbox) {
                if (onOpen != null) onOpen() else onTick()
            }
            .semantics(mergeDescendants = true) {
                contentDescription = spoken
                if (tickable) stateDescription = if (ticked) "ticked" else "not ticked"
            }
            .padding(start = 8.dp, end = 16.dp, top = 6.dp, bottom = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (tickable) {
            Checkbox(
                checked = ticked,
                onCheckedChange = { onTick() },
                colors = CheckboxDefaults.colors(checkedColor = C.accent, uncheckedColor = C.muted),
                modifier = Modifier.clearAndSetSemantics { },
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
    AlertDialog(
        onDismissRequest = { if (res != null) onClose() },
        title = { Text(if (res == null) "Deleting…" else "Freed ${formatBytes(res.freed)}") },
        text = {
            Column {
                if (res == null) {
                    LinearProgressIndicator(
                        progress = { if (state.total == 0) 0f else state.done.toFloat() / state.total },
                        modifier = Modifier.fillMaxWidth(),
                        color = C.accent,
                    )
                    Spacer(Modifier.height(10.dp))
                    Text("${state.done} of ${state.total} · ${formatBytes(state.freed)} freed", color = C.muted)
                    if (state.current.isNotEmpty()) Text(state.current, color = C.muted, maxLines = 1, overflow = TextOverflow.Ellipsis)
                } else {
                    Text("Deleted ${plural(res.deleted, "item")}.")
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

@Composable
fun NeedScan(onGo: () -> Unit) {
    Column(Modifier.fillMaxWidth().padding(24.dp), horizontalAlignment = Alignment.CenterHorizontally) {
        Text("Scan your storage first.", color = C.text, fontSize = 17.sp)
        Spacer(Modifier.height(12.dp))
        Button(onClick = onGo) { Text("Go to Home") }
    }
}

val MutedStyle @Composable get() = MaterialTheme.typography.bodyMedium.copy(color = C.muted)
