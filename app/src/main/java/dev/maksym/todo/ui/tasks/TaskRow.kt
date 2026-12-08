package dev.maksym.todo.ui.tasks

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.Notes
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Flag
import androidx.compose.material.icons.filled.NotificationsOff
import androidx.compose.material.icons.outlined.ArrowDownward
import androidx.compose.material.icons.outlined.ArrowUpward
import androidx.compose.material.icons.outlined.ErrorOutline
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import dev.maksym.todo.R
import dev.maksym.todo.data.Task
import dev.maksym.todo.ui.theme.RowMetaStyle
import dev.maksym.todo.ui.theme.semantic

private val EmphasizedDecelerate = CubicBezierEasing(0.2f, 0f, 0f, 1f)

@Composable
fun TaskRow(
    task: Task,
    today: Long,
    notificationsAllowed: Boolean,
    completing: Boolean,
    onToggleDone: () -> Unit,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    onMove: ((Int) -> Unit)? = null,
    canMoveUp: Boolean = false,
    canMoveDown: Boolean = false
) {
    val scheme = MaterialTheme.colorScheme
    val semantic = MaterialTheme.semantic
    val overdue = task.dueDate != null && task.dueDate < today && !completing
    val rowColor by animateColorAsState(if (overdue) semantic.overdueContainer else Color.Transparent, label = "row")
    val titleColor by animateColorAsState(
        if (completing) scheme.onSurfaceVariant else scheme.onSurface,
        tween(200, delayMillis = 150),
        label = "title"
    )
    val strike = animateFloatAsState(
        if (completing) 1f else 0f,
        tween(240, delayMillis = 140, easing = EmphasizedDecelerate),
        label = "strike"
    )
    val strikeColor = semantic.done

    Row(
        modifier = modifier
            .fillMaxWidth()
            .clip(MaterialTheme.shapes.medium)
            .background(rowColor)
            .then(if (onMove == null) Modifier.clickable(onClick = onClick) else Modifier)
            .heightIn(min = 60.dp)
            .padding(start = if (onMove == null) 4.dp else 16.dp, end = 16.dp, top = 6.dp, bottom = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        if (onMove == null) {
            CompleteRing(
                priority = task.priority == 1,
                completing = completing,
                description = stringResource(R.string.cd_complete_task, task.title),
                onClick = onToggleDone,
                modifier = Modifier.testTag("task_checkbox_${task.id}")
            )
        }
        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                Text(
                    text = task.title,
                    style = MaterialTheme.typography.titleMedium,
                    color = titleColor,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier
                        .weight(1f, fill = false)
                        .drawWithContent {
                            drawContent()
                            val progress = strike.value
                            if (progress > 0f) {
                                val y = size.height / 2
                                drawLine(
                                    strikeColor,
                                    Offset(0f, y),
                                    Offset(size.width * progress, y),
                                    2.dp.toPx(),
                                    StrokeCap.Round
                                )
                            }
                        }
                )
                if (task.priority == 1 && !completing) {
                    Icon(
                        Icons.Filled.Flag,
                        contentDescription = null,
                        tint = semantic.priority,
                        modifier = Modifier.size(16.dp)
                    )
                }
                if (task.signalTime != null && !notificationsAllowed) {
                    Icon(
                        Icons.Filled.NotificationsOff,
                        contentDescription = stringResource(R.string.cd_notifications_off),
                        tint = semantic.overdue,
                        modifier = Modifier.size(16.dp)
                    )
                }
            }
            TaskMeta(task = task, today = today, overdue = overdue)
        }
        if (onMove != null) {
            IconButton(onClick = { onMove(-1) }, enabled = canMoveUp) {
                Icon(Icons.Outlined.ArrowUpward, contentDescription = stringResource(R.string.cd_move_up, task.title))
            }
            IconButton(onClick = { onMove(1) }, enabled = canMoveDown) {
                Icon(Icons.Outlined.ArrowDownward, contentDescription = stringResource(R.string.cd_move_down, task.title))
            }
        }
    }
}

@Composable
private fun CompleteRing(
    priority: Boolean,
    completing: Boolean,
    description: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val scheme = MaterialTheme.colorScheme
    val semantic = MaterialTheme.semantic
    val ringColor by animateColorAsState(
        when {
            completing -> semantic.done
            priority -> semantic.priority
            else -> scheme.outline
        },
        tween(160),
        label = "ring"
    )
    val fill by animateColorAsState(if (completing) semantic.done else Color.Transparent, tween(160), label = "fill")
    val scale by animateFloatAsState(
        if (completing) 1.08f else 1f,
        spring(dampingRatio = Spring.DampingRatioMediumBouncy, stiffness = Spring.StiffnessLow),
        label = "scale"
    )
    val checkAlpha by animateFloatAsState(
        if (completing) 1f else 0f,
        tween(220, delayMillis = 90, easing = EmphasizedDecelerate),
        label = "check"
    )

    Box(
        modifier = modifier
            .size(48.dp)
            .clip(CircleShape)
            .clickable(role = Role.Checkbox, onClick = onClick)
            .semantics { contentDescription = description },
        contentAlignment = Alignment.Center
    ) {
        Box(
            modifier = Modifier
                .size(26.dp)
                .scale(scale)
                .background(fill, CircleShape)
                .border(if (priority && !completing) 2.5.dp else 2.dp, ringColor, CircleShape),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                Icons.Filled.Check,
                contentDescription = null,
                tint = scheme.onPrimary,
                modifier = Modifier.size(18.dp).alpha(checkAlpha)
            )
        }
    }
}

@Composable
private fun TaskMeta(task: Task, today: Long, overdue: Boolean) {
    val date = formatDue(task.dueDate, task.dueTime, today)
    val note = task.notes?.takeIf { it.isNotBlank() }?.lineSequence()?.first()
    if (date == null && note == null) return

    val muted = MaterialTheme.colorScheme.onSurfaceVariant
    val overdueColor = MaterialTheme.semantic.overdue
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        if (date != null && overdue) {
            Icon(
                Icons.Outlined.ErrorOutline,
                contentDescription = null,
                tint = overdueColor,
                modifier = Modifier.size(14.dp)
            )
            Text(
                text = stringResource(R.string.meta_overdue, date),
                style = RowMetaStyle,
                fontWeight = FontWeight.Bold,
                color = overdueColor,
                maxLines = 1
            )
        } else if (date != null) {
            Text(text = date, style = RowMetaStyle, fontWeight = FontWeight.SemiBold, color = muted, maxLines = 1)
        } else {
            Icon(
                Icons.AutoMirrored.Outlined.Notes,
                contentDescription = null,
                tint = muted,
                modifier = Modifier.size(14.dp)
            )
        }
        if (note != null) {
            if (date != null) Text("·", style = RowMetaStyle, color = muted)
            Text(
                text = note,
                style = RowMetaStyle,
                color = muted,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f, fill = false)
            )
        }
    }
}
