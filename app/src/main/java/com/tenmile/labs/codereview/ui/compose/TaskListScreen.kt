package com.tenmile.labs.codereview.ui.compose

import android.widget.Toast
import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.livedata.observeAsState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.viewmodel.compose.viewModel
import com.taskmanager.model.Task
import com.taskmanager.model.SubTask
import com.taskmanager.viewmodel.TaskDetailViewModel
import java.text.SimpleDateFormat
import java.util.Locale

// Bad practices:
// - No state hoisting
// - No stable/immutable annotations for performance
// - Heavy computation inside composition
// - Side effects without proper effect handlers
// - No preview functions
// - No modular/reusable components
// - Hardcoded dimensions and colors everywhere

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TaskDetailScreen(
    taskId: Long,
    onNavigateBack: () -> Unit
) {
    val viewModel: TaskDetailViewModel = viewModel()
    val task by viewModel.task.observeAsState()
    val isEditing by viewModel.isEditing.observeAsState(initial = false)
    val context = LocalContext.current

    // Bad: Side effect without LaunchedEffect
    viewModel.loadTask(taskId)  // This will run on EVERY recomposition!

    // Bad: Mutable state that duplicates ViewModel state
    var editTitle by remember { mutableStateOf("") }
    var editDescription by remember { mutableStateOf("") }
    var editPriority by remember { mutableStateOf(0) }
    var showDeleteConfirmation by remember { mutableStateOf(false) }
    var showAddSubTask by remember { mutableStateOf(false) }
    var newSubTaskTitle by remember { mutableStateOf("") }

    // Bad: Updating local state from ViewModel state in composition
    task?.let {
        editTitle = it.title
        editDescription = it.description
        editPriority = it.priority
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(task?.title ?: "Loading...") },
                navigationIcon = {
                    IconButton(onClick = onNavigateBack) {
                        Icon(Icons.Default.ArrowBack, contentDescription = "Back")
                    }
                },
                actions = {
                    if (isEditing) {
                        IconButton(onClick = {
                            viewModel.editTitle = editTitle
                            viewModel.editDescription = editDescription
                            viewModel.editPriority = editPriority
                            viewModel.saveTask()
                            Toast.makeText(context, "Task saved!", Toast.LENGTH_SHORT).show()
                        }) {
                            Icon(Icons.Default.Check, contentDescription = "Save")
                        }
                    } else {
                        IconButton(onClick = {
                            viewModel.isEditing.value = true
                        }) {
                            Icon(Icons.Default.Edit, contentDescription = "Edit")
                        }
                    }
                    IconButton(onClick = { showDeleteConfirmation = true }) {
                        Icon(Icons.Default.Delete, contentDescription = "Delete")
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    // Bad: Hardcoded color based on status
                    containerColor = when (task?.status) {
                        "PENDING" -> Color(0xFFFFF3E0)
                        "IN_PROGRESS" -> Color(0xFFE3F2FD)
                        "COMPLETED" -> Color(0xFFE8F5E9)
                        "CANCELLED" -> Color(0xFFFFEBEE)
                        else -> Color.White
                    }
                )
            )
        }
    ) { paddingValues ->
        task?.let { currentTask ->
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(paddingValues)
                    .verticalScroll(rememberScrollState())
                    .padding(16.dp)
            ) {
                // Status Section
                StatusSection(task = currentTask, onStatusChange = { newStatus ->
                    // Bad: Direct manipulation without proper state management
                    currentTask.status = newStatus
                    viewModel.task.value = currentTask
                })

                Spacer(modifier = Modifier.height(16.dp))

                // Title & Description
                if (isEditing) {
                    EditableContent(
                        title = editTitle,
                        description = editDescription,
                        priority = editPriority,
                        onTitleChange = { editTitle = it },
                        onDescriptionChange = { editDescription = it },
                        onPriorityChange = { editPriority = it }
                    )
                } else {
                    ReadOnlyContent(task = currentTask)
                }

                Spacer(modifier = Modifier.height(16.dp))

                // SubTasks Section
                SubTasksSection(
                    subTasks = currentTask.subTasks,
                    onToggle = { subTaskId -> viewModel.toggleSubTask(subTaskId) },
                    onAddClick = { showAddSubTask = true }
                )

                Spacer(modifier = Modifier.height(16.dp))

                // Tags Section
                TagsSection(tags = currentTask.tags)

                Spacer(modifier = Modifier.height(16.dp))

                // Metadata
                MetadataSection(task = currentTask)
            }
        } ?: run {
            // Bad: No proper loading/error state UI
            Box(
                modifier = Modifier.fillMaxSize(),
                contentAlignment = Alignment.Center
            ) {
                CircularProgressIndicator()
            }
        }
    }

    // Delete Confirmation Dialog
    if (showDeleteConfirmation) {
        AlertDialog(
            onDismissRequest = { showDeleteConfirmation = false },
            title = { Text("Delete Task?") },
            text = { Text("Are you sure you want to delete this task? This cannot be undone.") },
            confirmButton = {
                TextButton(onClick = {
                    viewModel.deleteTask()
                    showDeleteConfirmation = false
                    onNavigateBack()
                }) {
                    Text("Delete", color = Color.Red)
                }
            },
            dismissButton = {
                TextButton(onClick = { showDeleteConfirmation = false }) {
                    Text("Cancel")
                }
            }
        )
    }

    // Add SubTask Dialog
    if (showAddSubTask) {
        AlertDialog(
            onDismissRequest = { showAddSubTask = false },
            title = { Text("Add SubTask") },
            text = {
                OutlinedTextField(
                    value = newSubTaskTitle,
                    onValueChange = { newSubTaskTitle = it },
                    label = { Text("SubTask title") },
                    singleLine = true
                )
            },
            confirmButton = {
                TextButton(onClick = {
                    if (newSubTaskTitle.isNotBlank()) {
                        viewModel.addSubTask(newSubTaskTitle)
                        newSubTaskTitle = ""
                        showAddSubTask = false
                    }
                }) {
                    Text("Add")
                }
            },
            dismissButton = {
                TextButton(onClick = { showAddSubTask = false }) {
                    Text("Cancel")
                }
            }
        )
    }
}

@Composable
fun StatusSection(task: Task, onStatusChange: (String) -> Unit) {
    // Bad: Hardcoded status list, duplicated everywhere
    val statuses = listOf("PENDING", "IN_PROGRESS", "COMPLETED", "CANCELLED", "ON_HOLD")

    Column {
        Text(
            text = "Status",
            fontWeight = FontWeight.Bold,
            fontSize = 14.sp
        )
        Spacer(modifier = Modifier.height(8.dp))
        Row(
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            statuses.forEach { status ->
                // Bad: Animating color for each chip on every recomposition
                val backgroundColor by animateColorAsState(
                    targetValue = if (task.status == status) {
                        getStatusColor(status)
                    } else {
                        Color(0xFFE0E0E0)
                    },
                    label = ""
                )

                Surface(
                    modifier = Modifier
                        .clickable { onStatusChange(status) },
                    shape = RoundedCornerShape(16.dp),
                    color = backgroundColor
                ) {
                    Text(
                        text = status.replace("_", " "),
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                        fontSize = 11.sp,
                        color = if (task.status == status) Color.White else Color.DarkGray
                    )
                }
            }
        }
    }
}

@Composable
fun EditableContent(
    title: String,
    description: String,
    priority: Int,
    onTitleChange: (String) -> Unit,
    onDescriptionChange: (String) -> Unit,
    onPriorityChange: (Int) -> Unit
) {
    Column {
        OutlinedTextField(
            value = title,
            onValueChange = onTitleChange,
            label = { Text("Title") },
            modifier = Modifier.fillMaxWidth(),
            singleLine = true
        )

        Spacer(modifier = Modifier.height(8.dp))

        OutlinedTextField(
            value = description,
            onValueChange = onDescriptionChange,
            label = { Text("Description") },
            modifier = Modifier
                .fillMaxWidth()
                .height(120.dp),  // Bad: Fixed height for description
            maxLines = 5
        )

        Spacer(modifier = Modifier.height(8.dp))

        // Bad: Priority selector with magic numbers
        Text("Priority", fontWeight = FontWeight.Bold)
        Row(
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            for (i in 0..3) {
                val label = when (i) {
                    0 -> "Low"
                    1 -> "Med"
                    2 -> "High"
                    3 -> "Critical"
                    else -> ""
                }
                FilterChip(
                    selected = priority == i,
                    onClick = { onPriorityChange(i) },
                    label = { Text(label) }
                )
            }
        }
    }
}

@Composable
fun ReadOnlyContent(task: Task) {
    Column {
        Text(
            text = task.title,
            fontSize = 24.sp,
            fontWeight = FontWeight.Bold,
            textDecoration = if (task.status == "COMPLETED") TextDecoration.LineThrough else null
        )

        Spacer(modifier = Modifier.height(8.dp))

        if (task.description.isNotEmpty()) {
            Text(
                text = task.description,
                fontSize = 16.sp,
                color = Color(0xFF666666),  // Bad: Hardcoded color
                lineHeight = 24.sp
            )
        }

        Spacer(modifier = Modifier.height(8.dp))

        // Bad: Inlined priority display logic
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text("Priority: ", fontWeight = FontWeight.Bold, fontSize = 14.sp)
            // Bad: Computing every recomposition
            val priorityColor = when (task.priority) {
                0 -> Color(0xFF4CAF50)
                1 -> Color(0xFFFFC107)
                2 -> Color(0xFFFF9800)
                3 -> Color(0xFFF44336)
                else -> Color.Gray
            }
            Box(
                modifier = Modifier
                    .size(16.dp)
                    .clip(CircleShape)
                    .background(priorityColor)
            )
            Spacer(modifier = Modifier.width(4.dp))
            Text(
                when (task.priority) {
                    0 -> "Low"
                    1 -> "Medium"
                    2 -> "High"
                    3 -> "Critical"
                    else -> "Unknown"
                },
                fontSize = 14.sp
            )
        }
    }
}

@Composable
fun SubTasksSection(
    subTasks: MutableList<SubTask>,  // Bad: Accepting mutable list
    onToggle: (Long) -> Unit,
    onAddClick: () -> Unit
) {
    Column {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "SubTasks (${subTasks.size})",
                fontWeight = FontWeight.Bold,
                fontSize = 16.sp
            )
            IconButton(onClick = onAddClick) {
                Icon(Icons.Default.Add, contentDescription = "Add SubTask")
            }
        }

        // Bad: Computing progress on every recomposition without remember
        val completedCount = subTasks.count { it.isCompleted }
        if (subTasks.isNotEmpty()) {
            LinearProgressIndicator(
                progress = { completedCount.toFloat() / subTasks.size.toFloat() },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(8.dp)
                    .clip(RoundedCornerShape(4.dp)),
            )
            Spacer(modifier = Modifier.height(8.dp))
        }

        subTasks.forEach { subTask ->
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable { onToggle(subTask.id) }
                    .padding(vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Checkbox(
                    checked = subTask.isCompleted,
                    onCheckedChange = { onToggle(subTask.id) }
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = subTask.title,
                    textDecoration = if (subTask.isCompleted) TextDecoration.LineThrough else null,
                    color = if (subTask.isCompleted) Color.Gray else Color.Unspecified
                )
            }
        }
    }
}

@Composable
fun TagsSection(tags: MutableList<String>) {  // Bad: Accepting mutable list
    if (tags.isEmpty()) return

    Column {
        Text(
            text = "Tags",
            fontWeight = FontWeight.Bold,
            fontSize = 16.sp
        )
        Spacer(modifier = Modifier.height(8.dp))
        // Bad: Not using FlowRow for wrapping tags
        Row(
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            tags.forEach { tag ->
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = Color(0xFFE8EAF6)
                ) {
                    Text(
                        text = tag,
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                        fontSize = 12.sp
                    )
                }
            }
        }
    }
}

@Composable
fun MetadataSection(task: Task) {
    // Bad: Creating formatter on every recomposition
    val formatter = SimpleDateFormat("MMM dd, yyyy 'at' HH:mm", Locale.US)

    Column {
        Text(
            text = "Details",
            fontWeight = FontWeight.Bold,
            fontSize = 16.sp
        )
        Spac