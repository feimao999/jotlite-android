@file:OptIn(ExperimentalMaterial3Api::class)

package io.github.feimao999.jotlite.ui.screens

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Alarm
import androidx.compose.material.icons.filled.AlarmAdd
import androidx.compose.material.icons.filled.CheckBox
import androidx.compose.material.icons.filled.CheckBoxOutlineBlank
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.DatePicker
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TimePicker
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.material3.rememberTimePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import io.github.feimao999.jotlite.model.NoteSummary
import io.github.feimao999.jotlite.ui.MainUiState
import io.github.feimao999.jotlite.ui.TodoFilter
import io.github.feimao999.jotlite.util.TimeFormatters
import java.time.Instant
import java.time.LocalDateTime
import java.time.ZoneId
import java.time.ZoneOffset

@Composable
fun TodosTabScreen(
    state: MainUiState,
    onSelectFilter: (TodoFilter) -> Unit,
    onToggleTodo: (String) -> Unit,
    onOpenNote: (String) -> Unit,
    onCreateTodo: () -> Unit,
    onUpdateTodoDue: (String, Long?) -> Unit,
    onSyncNow: () -> Unit,
) {
    var editingDueTodo by remember { mutableStateOf<NoteSummary?>(null) }

    val openCount = remember(state.todos) {
        state.todos.count { it.todoCompleted == null || it.todoCompleted <= 0L }
    }
    val filtered = remember(state.todos, state.todoFilter) {
        when (state.todoFilter) {
            TodoFilter.OPEN -> state.todos.filter { it.todoCompleted == null || it.todoCompleted <= 0L }
            TodoFilter.COMPLETED -> state.todos.filter { it.todoCompleted != null && it.todoCompleted > 0L }
            TodoFilter.ALL -> state.todos
        }
    }

    Box(modifier = Modifier.fillMaxSize()) {
        Column(modifier = Modifier.fillMaxSize()) {
            TopAppBar(
                title = {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text("待办事项", fontWeight = FontWeight.SemiBold)
                        Spacer(Modifier.width(8.dp))
                        Text(
                            text = "$openCount 项待完成",
                            style = MaterialTheme.typography.labelLarge,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                },
            )

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 4.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                TodoFilter.entries.forEach { f ->
                    FilterChip(
                        selected = state.todoFilter == f,
                        onClick = { onSelectFilter(f) },
                        label = { Text(f.label) },
                    )
                }
            }

            PullToRefreshBox(
                isRefreshing = state.isSyncing,
                onRefresh = onSyncNow,
                modifier = Modifier.fillMaxSize(),
            ) {
                if (filtered.isEmpty()) {
                    EmptyPlaceholder(
                        when (state.todoFilter) {
                            TodoFilter.OPEN -> "没有未完成的待办事项"
                            TodoFilter.COMPLETED -> "暂无已完成的待办事项"
                            TodoFilter.ALL -> "暂无待办事项，点击右下角 + 新建"
                        },
                    )
                } else {
                    LazyColumn(
                        modifier = Modifier.fillMaxSize(),
                        contentPadding = PaddingValues(bottom = 96.dp, top = 4.dp),
                    ) {
                        items(filtered, key = { it.id }) { todo ->
                            val isDone = todo.todoCompleted != null && todo.todoCompleted > 0L
                            val due = todo.todoDue
                            val isOverdue = !isDone && due != null && due < System.currentTimeMillis()
                            val folderPath = todo.parentId?.let { state.folderPaths[it] }

                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable { onOpenNote(todo.id) }
                                    .padding(horizontal = 16.dp, vertical = 12.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                IconButton(
                                    onClick = { onToggleTodo(todo.id) },
                                    modifier = Modifier.size(34.dp),
                                ) {
                                    Icon(
                                        imageVector = if (isDone) Icons.Default.CheckBox else Icons.Default.CheckBoxOutlineBlank,
                                        contentDescription = "勾选待办",
                                        tint = if (isDone) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                }
                                Spacer(Modifier.width(8.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = todo.title.ifBlank { "无标题待办" },
                                        style = MaterialTheme.typography.bodyLarge,
                                        fontWeight = FontWeight.Medium,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                        textDecoration = if (isDone) TextDecoration.LineThrough else TextDecoration.None,
                                        color = if (isDone) MaterialTheme.colorScheme.onSurfaceVariant else MaterialTheme.colorScheme.onSurface,
                                    )
                                    Spacer(Modifier.height(3.dp))
                                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                        if (!folderPath.isNullOrBlank()) {
                                            Text(
                                                text = folderPath,
                                                style = MaterialTheme.typography.labelSmall,
                                                color = MaterialTheme.colorScheme.primary,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis,
                                            )
                                        }
                                        if (due != null && due > 0L) {
                                            Text(
                                                text = "提醒：${TimeFormatters.formatCompact(due)}",
                                                style = MaterialTheme.typography.labelSmall,
                                                color = if (isOverdue) {
                                                    MaterialTheme.colorScheme.error
                                                } else {
                                                    MaterialTheme.colorScheme.primary
                                                },
                                            )
                                        } else {
                                            Text(
                                                text = TimeFormatters.formatCompact(todo.userUpdatedTime),
                                                style = MaterialTheme.typography.labelSmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            )
                                        }
                                    }
                                }

                                IconButton(onClick = { editingDueTodo = todo }) {
                                    Icon(
                                        imageVector = if (due != null && due > 0L) Icons.Default.Alarm else Icons.Default.AlarmAdd,
                                        contentDescription = "设置提醒时间",
                                        tint = if (due != null && due > 0L) {
                                            MaterialTheme.colorScheme.primary
                                        } else {
                                            MaterialTheme.colorScheme.onSurfaceVariant
                                        },
                                    )
                                }
                            }
                            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))
                        }
                    }
                }
            }
        }

        ExtendedFloatingActionButton(
            onClick = onCreateTodo,
            modifier = Modifier
                .align(Alignment.BottomEnd)
                .padding(16.dp),
            icon = { Icon(Icons.Default.Add, contentDescription = null) },
            text = { Text("新建待办") },
        )
    }

    editingDueTodo?.let { target ->
        TodoDueDateTimeDialog(
            initialDueMs = target.todoDue,
            onDismiss = { editingDueTodo = null },
            onClear = {
                onUpdateTodoDue(target.id, null)
                editingDueTodo = null
            },
            onConfirm = { newDueMs ->
                onUpdateTodoDue(target.id, newDueMs)
                editingDueTodo = null
            },
        )
    }
}

@Composable
fun TodoDueDateTimeDialog(
    initialDueMs: Long?,
    onDismiss: () -> Unit,
    onClear: () -> Unit,
    onConfirm: (Long) -> Unit,
) {
    val zone = ZoneId.systemDefault()
    val initLdt = remember(initialDueMs) {
        if (initialDueMs != null && initialDueMs > 0L) {
            Instant.ofEpochMilli(initialDueMs).atZone(zone).toLocalDateTime()
        } else {
            LocalDateTime.now(zone).plusHours(1).withSecond(0).withNano(0)
        }
    }

    var step by remember { mutableStateOf(0) } // 0 = Date, 1 = Time
    val initDateUtcMs = remember(initLdt) {
        initLdt.toLocalDate().atStartOfDay().toInstant(ZoneOffset.UTC).toEpochMilli()
    }
    val dateState = rememberDatePickerState(initialSelectedDateMillis = initDateUtcMs)
    val timeState = rememberTimePickerState(
        initialHour = initLdt.hour,
        initialMinute = initLdt.minute,
        is24Hour = true,
    )

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (step == 0) "选择提醒日期" else "选择提醒时间") },
        text = {
            if (step == 0) {
                DatePicker(state = dateState, showModeToggle = false)
            } else {
                Box(modifier = Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
                    TimePicker(state = timeState)
                }
            }
        },
        confirmButton = {
            if (step == 0) {
                TextButton(onClick = { step = 1 }) { Text("下一步") }
            } else {
                TextButton(
                    onClick = {
                        val utcMs = dateState.selectedDateMillis ?: initDateUtcMs
                        val pickedDate = Instant.ofEpochMilli(utcMs).atZone(ZoneOffset.UTC).toLocalDate()
                        val ldt = pickedDate.atTime(timeState.hour, timeState.minute)
                        val epochMs = ldt.atZone(zone).toInstant().toEpochMilli()
                        onConfirm(epochMs)
                    },
                ) { Text("保存提醒") }
            }
        },
        dismissButton = {
            Row {
                if (initialDueMs != null && initialDueMs > 0L) {
                    TextButton(onClick = onClear) {
                        Text("清除提醒", color = MaterialTheme.colorScheme.error)
                    }
                }
                TextButton(onClick = onDismiss) { Text("取消") }
            }
        },
    )
}
