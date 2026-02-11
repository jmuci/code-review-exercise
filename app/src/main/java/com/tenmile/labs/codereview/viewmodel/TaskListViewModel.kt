package com.tenmile.labs.codereview.viewmodel

import android.app.Application
import android.content.Context
import android.widget.Toast
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.LiveData
import androidx.lifecycle.MutableLiveData
import androidx.lifecycle.viewModelScope
import com.tenmile.labs.codereview.model.Task
import com.tenmile.labs.codereview.model.TaskCategory
import com.tenmile.labs.codereview.repository.TaskRepository
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.GlobalScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

// Bad practices:
// - AndroidViewModel when ViewModel would suffice for most things
// - Mixing LiveData and StateFlow
// - Holding Context references (memory leak potential)
// - UI logic in ViewModel (Toast, date formatting)
// - GlobalScope usage
// - No proper error state management
// - Mutable state exposed

class TaskListViewModel(application: Application) : AndroidViewModel(application) {

    // Bad: Direct instantiation instead of DI
    private val repository = TaskRepository.getInstance()

    // Bad: Holding application context reference (less dangerous than Activity but still questionable)
    private val context: Context = application.applicationContext

    // Bad: Mixing LiveData and StateFlow in the same ViewModel
    private val _tasks = MutableLiveData<List<Task>>()
    val tasks: LiveData<List<Task>> = _tasks

    private val _isLoading = MutableStateFlow(false)
    val isLoading: StateFlow<Boolean> = _isLoading

    // Bad: Exposing MutableLiveData directly
    val errorMessage = MutableLiveData<String>()

    // Bad: Mutable state not encapsulated
    var selectedFilter: String = "ALL"
    var searchQuery: String = ""
    var sortOrder: String = "DATE_DESC"

    // Bad: Using mutable list for selected items
    var selectedTaskIds = mutableListOf<Long>()

    // Bad: Holding a date formatter as instance variable (not thread safe)
    private val dateFormatter = SimpleDateFormat("MM/dd/yyyy HH:mm", Locale.US)

    // Bad: Complex init block with side effects
    init {
        loadTasks()
        // Bad: Starting a polling loop in init
        startPolling()
    }

    fun loadTasks() {
        _isLoading.value = true

        // Bad: Using callback pattern instead of coroutines consistently
        repository.fetchAllTasks { taskList ->
            // Bad: Updating LiveData potentially from background thread
            _tasks.value = taskList

            if (taskList == null) {
                errorMessage.value = "Failed to load tasks"
                // Bad: Showing UI elements (Toast) from ViewModel
                Toast.makeText(context, "Failed to load tasks", Toast.LENGTH_SHORT).show()
            }

            _isLoading.value = false
        }
    }

    // Bad: Using GlobalScope, coroutine leak
    private fun startPolling() {
        GlobalScope.launch {
            while (true) {
                delay(30000) // 30 seconds
                // Bad: No check if ViewModel is still active
                withContext(Dispatchers.Main) {
                    loadTasks()
                }
            }
        }
    }

    fun createTask(title: String, description: String, priority: Int) {
        // Bad: No input validation
        viewModelScope.launch {
            _isLoading.value = true
            try {
                val task = repository.createTaskWithSubTasks(
                    title = title,
                    description = description,
                    priority = priority,
                    assigneeId = null,
                    subTaskTitles = emptyList(),
                    tags = emptyList(),
                    categoryId = null
                )

                if (task != null) {
                    // Bad: Modifying the LiveData list directly instead of creating new list
                    val currentList = _tasks.value?.toMutableList() ?: mutableListOf()
                    currentList.add(task)
                    _tasks.value = currentList

                    // Bad: UI concern in ViewModel
                    Toast.makeText(context, "Task created!", Toast.LENGTH_SHORT).show()
                } else {
                    errorMessage.value = "Failed to create task"
                }
            } catch (e: Exception) {
                // Bad: Generic exception handling
                errorMessage.value = e.message ?: "Unknown error"
            } finally {
                _isLoading.value = false
            }
        }
    }

    fun updateTaskStatus(taskId: Long, newStatus: String) {
        viewModelScope.launch {
            // Bad: No optimistic UI update strategy, just fire and forget
            val success = repository.updateTaskStatus(taskId, newStatus)
            if (success) {
                loadTasks() // Bad: Reloading entire list for single item change
            } else {
                errorMessage.value = "Failed to update task"
            }
        }
    }

    fun deleteSelectedTasks() {
        // Bad: No confirmation mechanism
        viewModelScope.launch {
            for (taskId in selectedTaskIds) {
                try {
                    // Bad: Sequential deletion, should be parallel
                    // Bad: Using repository's direct API service access pattern
                    repository.updateTaskStatus(taskId, "CANCELLED")
                } catch (e: Exception) {
                    // Bad: Swallowing exception in loop
                    continue
                }
            }
            selectedTaskIds.clear()
            loadTasks()
        }
    }

    // Bad: Business/formatting logic in ViewModel
    fun getFilteredAndSortedTasks(): List<Task> {
        val allTasks = _tasks.value ?: return emptyList()

        var filtered = allTasks
        if (selectedFilter != "ALL") {
            filtered = allTasks.filter { it.status == selectedFilter }
        }

        if (searchQuery.isNotEmpty()) {
            // Bad: Case-sensitive search
            filtered = filtered.filter {
                it.title.contains(searchQuery) || it.description.contains(searchQuery)
            }
        }

        // Bad: Inefficient sorting with string comparison
        return when (sortOrder) {
            "DATE_ASC" -> filtered.sortedBy { it.createdAt.time }
            "DATE_DESC" -> filtered.sortedByDescending { it.createdAt.time }
            "PRIORITY_HIGH" -> filtered.sortedByDescending { it.priority }
            "PRIORITY_LOW" -> filtered.sortedBy { it.priority }
            "TITLE" -> filtered.sortedBy { it.title }
            else -> filtered
        }
    }

    // Bad: Formatting logic belongs in UI layer or a dedicated formatter
    fun formatTaskDate(date: Date?): String {
        if (date == null) return "No date"
        return dateFormatter.format(date)
    }

    // Bad: This computes on every call with no caching
    fun getTaskStatistics(): Map<String, Int> {
        val tasks = _tasks.value ?: return emptyMap()
        val stats = mutableMapOf<String, Int>()
        stats["total"] = tasks.size
        stats["pending"] = tasks.count { it.status == "PENDING" }
        stats["in_progress"] = tasks.count { it.status == "IN_PROGRESS" }
        stats["completed"] = tasks.count { it.status == "COMPLETED" }
        stats["overdue"] = tasks.count { it.isOverdue() }
        return stats
    }

    // Bad: Not cleaning up resources
    override fun onCleared() {
        super.onCleared()
        // Polling coroutine launched with GlobalScope won't be cancelled here
        // No cleanup of repository observers
    }
}