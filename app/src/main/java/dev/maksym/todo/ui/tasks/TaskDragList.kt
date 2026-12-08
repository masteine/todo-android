package dev.maksym.todo.ui.tasks

import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.awaitLongPressOrCancellation
import androidx.compose.foundation.gestures.scrollBy
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListLayoutInfo
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameMillis
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import dev.maksym.todo.data.Task
import kotlin.math.abs
import kotlin.math.roundToInt

private class TaskDrag(val id: Long, val grabOffset: Float, val height: Int, initialY: Float) {
    var pointerY by mutableFloatStateOf(initialY)
    var moved by mutableStateOf(false)
    val top: Float get() = pointerY - grabOffset

    fun target(layout: LazyListLayoutInfo): Long? {
        val center = top + height / 2f
        return layout.visibleItemsInfo.minByOrNull { abs(center - it.offset - it.size / 2f) }?.key as? Long
    }
}

private data class DropViewport(val before: List<Task>, val index: Int, val offset: Int)

@Composable
internal fun TaskDragList(
    tasks: List<Task>,
    enabled: Boolean,
    onDrop: (Long, Long) -> Unit,
    row: @Composable (Int, Task, Modifier) -> Unit
) {
    val list = rememberLazyListState()
    var drag by remember { mutableStateOf<TaskDrag?>(null) }
    var viewport by remember { mutableStateOf<DropViewport?>(null) }
    val currentTasks by rememberUpdatedState(tasks)
    val targetId by remember { derivedStateOf { drag?.target(list.layoutInfo) } }
    val currentDrop by rememberUpdatedState(onDrop)
    val haptics = LocalHapticFeedback.current
    val canDrag = enabled && tasks.size > 1
    val sourceIndex = drag?.let { held -> tasks.indexOfFirst { it.id == held.id } } ?: -1
    val density = LocalDensity.current
    val edgePx = with(density) { 56.dp.toPx() }
    val maxSpeed = with(density) { 800.dp.toPx() }

    val anchor = viewport
    if (anchor != null && tasks != anchor.before) {
        // A keyed LazyColumn otherwise follows the first visible task when that task is moved.
        SideEffect {
            if (tasks.isNotEmpty()) list.requestScrollToItem(anchor.index.coerceAtMost(tasks.lastIndex), anchor.offset)
            viewport = null
        }
    }

    // Keep scrolling when the finger is held still at an edge. Layout offsets update on each scroll.
    LaunchedEffect(drag, drag?.moved) {
        val held = drag ?: return@LaunchedEffect
        if (!held.moved) return@LaunchedEffect
        var lastFrame = withFrameMillis { it }
        while (true) {
            val frame = withFrameMillis { it }
            val elapsed = (frame - lastFrame).coerceIn(0, 40) / 1000f
            lastFrame = frame
            val height = list.layoutInfo.viewportSize.height
            val edge = edgePx.coerceAtMost(height / 2f)
            if (edge <= 0f) continue
            val y = held.pointerY
            val rate = when {
                y < edge -> (y - edge) / edge
                y > height - edge -> (y - height + edge) / edge
                else -> 0f
            }.coerceIn(-1f, 1f)
            if (rate != 0f) list.scrollBy(rate * maxSpeed * elapsed)
        }
    }

    Box(
        Modifier.fillMaxSize().clipToBounds().pointerInput(list, canDrag) {
            if (!canDrag) return@pointerInput
            awaitEachGesture {
                val down = awaitFirstDown(requireUnconsumed = false)
                viewport = null
                val item = list.layoutInfo.visibleItemsInfo.firstOrNull {
                    down.position.y >= it.offset && down.position.y < it.offset + it.size
                } ?: return@awaitEachGesture
                val id = item.key as? Long ?: return@awaitEachGesture
                val press = awaitLongPressOrCancellation(down.id) ?: return@awaitEachGesture
                val current = list.layoutInfo.visibleItemsInfo.firstOrNull { it.key == id } ?: return@awaitEachGesture
                val held = TaskDrag(id, press.position.y - current.offset, current.size, press.position.y)
                drag = held
                try {
                    haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                    // Own the release before nested row and checkbox clicks can receive it.
                    while (true) {
                        val event = awaitPointerEvent(PointerEventPass.Initial)
                        val change = event.changes.singleOrNull() ?: break
                        if (change.id != press.id || change.isConsumed) break
                        change.consume()
                        held.pointerY = change.position.y
                        if (abs(change.position.y - press.position.y) > viewConfiguration.touchSlop) held.moved = true
                        if (!change.pressed) {
                            val target = held.target(list.layoutInfo)
                            if (held.moved && target != null && target != id) {
                                viewport = DropViewport(currentTasks, list.firstVisibleItemIndex, list.firstVisibleItemScrollOffset)
                                currentDrop(id, target)
                            }
                            break
                        }
                    }
                } finally {
                    drag = null
                }
            }
        }
    ) {
        val indicator = MaterialTheme.colorScheme.primary
        LazyColumn(
            state = list,
            modifier = Modifier.fillMaxSize().testTag("task_list"),
            contentPadding = PaddingValues(start = 12.dp, end = 12.dp, bottom = 96.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            itemsIndexed(tasks, key = { _, task -> task.id }) { index, task ->
                val modifier = when {
                    drag?.id == task.id -> Modifier.alpha(0.2f)
                    targetId == task.id && sourceIndex >= 0 -> Modifier.drawWithContent {
                        drawContent()
                        val stroke = 3.dp.toPx()
                        val y = if (index < sourceIndex) stroke / 2 else size.height - stroke / 2
                        drawLine(indicator, Offset(0f, y), Offset(size.width, y), stroke)
                    }
                    else -> Modifier.animateItem()
                }
                row(index, task, modifier)
            }
        }
        val held = drag
        if (held != null && sourceIndex >= 0) {
            Box(
                Modifier.fillMaxWidth()
                    .offset { IntOffset(0, held.top.roundToInt()) }
                    .padding(horizontal = 12.dp)
                    .shadow(6.dp, MaterialTheme.shapes.medium)
                    .background(MaterialTheme.colorScheme.surfaceContainerHigh, MaterialTheme.shapes.medium)
                    .clearAndSetSemantics {}
            ) {
                row(sourceIndex, tasks[sourceIndex], Modifier)
            }
        }
    }
}
