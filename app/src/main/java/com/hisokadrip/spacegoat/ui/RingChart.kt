package com.hisokadrip.spacegoat.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.hisokadrip.spacegoat.core.Node
import com.hisokadrip.spacegoat.core.formatBytes
import com.hisokadrip.spacegoat.core.spokenBytes
import kotlin.math.atan2
import kotlin.math.hypot
import kotlin.math.min

private class Slice(val node: Node?, val start: Float, val sweep: Float, val color: Color, val ring: Int)

/**
 * The folder you're in, drawn as rings: the inner ring is its folders and files,
 * the outer ring what's inside each of them. Tap a slice to open that folder.
 */
@Composable
fun RingChart(folder: Node, version: Int, onOpen: (Node) -> Unit) {
    val slices = remember(folder, version) { buildSlices(folder) }
    val top = folder.children.take(3).joinToString(", ") { "${it.name} ${spokenBytes(it.size)}" }
    Box(
        Modifier
            .fillMaxWidth()
            .padding(horizontal = 40.dp, vertical = 8.dp)
            .aspectRatio(1f)
            .clearAndSetSemantics { contentDescription = "Chart of ${folder.name}. Biggest: $top" },
        contentAlignment = Alignment.Center,
    ) {
        Canvas(
            Modifier
                .matchParentSize()
                .pointerInput(slices) {
                    detectTapGestures { p ->
                        val cx = size.width / 2f
                        val cy = size.height / 2f
                        val r = min(cx, cy)
                        val d = hypot(p.x - cx, p.y - cy) / r
                        val ring = when {
                            d in 0.42f..0.70f -> 0
                            d in 0.72f..1.0f -> 1
                            else -> return@detectTapGestures
                        }
                        var a = Math.toDegrees(atan2((p.y - cy).toDouble(), (p.x - cx).toDouble())).toFloat() + 90f
                        if (a < 0) a += 360f
                        slices.firstOrNull { it.ring == ring && a >= it.start && a < it.start + it.sweep }
                            ?.node?.let { n -> if (n.isDir) onOpen(n) else n.parent?.takeIf { it !== folder }?.let(onOpen) }
                    }
                },
        ) {
            val r = min(size.width, size.height) / 2f
            val c = Offset(size.width / 2f, size.height / 2f)
            fun ring(inner: Float, outer: Float, s: Slice) {
                val w = (outer - inner) * r
                val mid = (inner + outer) / 2f * r
                drawArc(
                    color = s.color,
                    startAngle = s.start - 90f,
                    sweepAngle = (s.sweep - 0.6f).coerceAtLeast(0.2f),
                    useCenter = false,
                    topLeft = Offset(c.x - mid, c.y - mid),
                    size = Size(mid * 2, mid * 2),
                    style = Stroke(width = w),
                )
            }
            if (slices.isEmpty()) {
                drawCircle(C.line, radius = r * 0.56f, center = c, style = Stroke(r * 0.28f))
            }
            slices.forEach { s -> if (s.ring == 0) ring(0.42f, 0.70f, s) else ring(0.72f, 1.0f, s) }
        }
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Text(formatBytes(folder.size), color = C.text, fontSize = 22.sp, fontWeight = FontWeight.Bold)
            Text(folder.name, color = C.muted, fontSize = 13.sp, maxLines = 1)
        }
    }
}

private fun buildSlices(folder: Node): List<Slice> {
    val total = folder.size.toFloat()
    if (total <= 0f) return emptyList()
    val out = ArrayList<Slice>()
    var start = 0f
    folder.children.forEachIndexed { i, child ->
        val sweep = child.size / total * 360f
        if (sweep < 0.8f) return@forEachIndexed
        val color = C.slices[i % C.slices.size]
        out += Slice(child, start, sweep, color, 0)
        if (child.isDir && child.size > 0) {
            var s2 = start
            for (g in child.children) {
                val sw = g.size / total * 360f
                if (sw < 0.8f) break
                out += Slice(g, s2, sw, color.copy(alpha = 0.55f), 1)
                s2 += sw
            }
        }
        start += sweep
    }
    return out
}
