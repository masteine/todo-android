package dev.maksym.todo.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import dev.maksym.todo.ui.theme.semantic

enum class EmptyKind { TASKS, ARCHIVE }

@Composable
fun EmptyState(kind: EmptyKind, title: String, subtitle: String, modifier: Modifier = Modifier) {
    Column(
        modifier = modifier.padding(horizontal = 40.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        EmptyIllustration(kind)
        Text(
            text = title,
            style = MaterialTheme.typography.titleLarge,
            color = MaterialTheme.colorScheme.onSurface,
            textAlign = TextAlign.Center
        )
        Text(
            text = subtitle,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center
        )
    }
}

@Composable
private fun EmptyIllustration(kind: EmptyKind) {
    val scheme = MaterialTheme.colorScheme
    val priority = MaterialTheme.semantic.priority
    Canvas(Modifier.size(168.dp, 140.dp)) {
        val s = size.width / 168f
        fun p(x: Float, y: Float) = Offset(x * s, y * s)
        fun DrawScope.stroke(w: Float) = Stroke(w * s, cap = StrokeCap.Round, join = StrokeJoin.Round)

        when (kind) {
            EmptyKind.TASKS -> {
                drawCircle(scheme.primaryContainer, 52f * s, p(84f, 74f))
                val check = Path().apply {
                    moveTo(60f * s, 76f * s)
                    lineTo(76f * s, 92f * s)
                    lineTo(110f * s, 56f * s)
                }
                drawPath(check, scheme.primary, style = stroke(10f))
                drawCircle(priority, 5f * s, p(24f, 44f))
                drawCircle(scheme.primary, 4f * s, p(146f, 30f))
                drawCircle(priority.copy(alpha = 0.5f), 6f * s, p(150f, 102f))
                drawLine(scheme.primary, p(34f, 108f), p(40f, 114f), 3.5f * s, StrokeCap.Round)
                drawLine(priority, p(132f, 58f), p(140f, 55f), 3.5f * s, StrokeCap.Round)
                drawLine(scheme.primary, p(44f, 16f), p(47f, 23f), 3.5f * s, StrokeCap.Round)
            }
            EmptyKind.ARCHIVE -> {
                drawCircle(scheme.surfaceContainerHigh, 52f * s, p(84f, 74f))
                drawRoundRect(
                    scheme.primary,
                    topLeft = p(46f, 44f),
                    size = Size(76f * s, 20f * s),
                    cornerRadius = androidx.compose.ui.geometry.CornerRadius(6f * s),
                    style = Stroke(6f * s)
                )
                val box = Path().apply {
                    moveTo(54f * s, 64f * s)
                    lineTo(54f * s, 94f * s)
                    arcTo(Rect(p(54f, 86f), p(70f, 102f)), 180f, -90f, false)
                    lineTo(106f * s, 102f * s)
                    arcTo(Rect(p(98f, 86f), p(114f, 102f)), 90f, -90f, false)
                    lineTo(114f * s, 64f * s)
                }
                drawPath(box, scheme.primary, style = stroke(6f))
                drawLine(scheme.primary, p(74f, 80f), p(94f, 80f), 6f * s, StrokeCap.Round)
                drawCircle(scheme.onSurfaceVariant.copy(alpha = 0.5f), 4f * s, p(140f, 32f))
                drawCircle(scheme.onSurfaceVariant.copy(alpha = 0.35f), 5f * s, p(28f, 100f))
            }
        }
    }
}
