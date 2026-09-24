package dev.maksym.todo.ui.tasks

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.material3.Checkbox
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import dev.maksym.todo.data.Task

@Composable
fun TaskRow(
    task: Task,
    today: Long,
    onToggleDone: () -> Unit,
    onClick: () -> Unit
) {
    val overdue = task.dueDate != null && task.dueDate < today
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Checkbox(
            checked = false,
            onCheckedChange = { onToggleDone() },
            modifier = Modifier.testTag("task_checkbox_${task.id}")
        )
        Spacer(Modifier.width(8.dp))
        Column {
            Text(
                text = buildString {
                    if (task.priority == 1) append("! ")
                    append(task.title)
                },
                color = if (overdue) MaterialTheme.colorScheme.error else Color.Unspecified
            )
        }
    }
}
