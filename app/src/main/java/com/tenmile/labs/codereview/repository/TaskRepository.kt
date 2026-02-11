package com.tenmile.labs.codereview.repository

import android.util.Log
import com.tenmile.labs.codereview.model.Task
import com.tenmile.labs.codereview.network.ApiClient
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.GlobalScope
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import retrofit2.Call
import retrofit2.Callback
import retrofit2.Response
import java.util.Date

// Bad practices:
// - Not using dependency injection (direct ApiClient reference)
// - GlobalScope usage
// - Mixing callback and coroutine patterns
// - No proper error handling strategy
// - Mutable shared state without synchronization
// - God class that does too much

class TaskRepository {

    // Bad: Direct singleton reference instead of injected dependency
    private val apiService = ApiClient.taskService

    // Bad: Mutable shared state, not thread-safe
    private var cachedTasks: MutableList<Task> = mutableListOf()
    private var lastFetchTime: Long = 0
    private var isFetching = false

    // Bad: Hardcoded cache duration
    private val CACHE_DURATION = 5 * 60 * 1000 // 5 minutes

    // Bad: Using GlobalScope - lifecycle unaware
    fun fetchAllTasks(onResult: (List<Task>?) -> Unit) {
        if (isFetching) return

        // Bad: Check if cache is valid using system time directly
        if (cachedTasks.isNotEmpty() && System.currentTimeMillis() - lastFetchTime < CACHE_DURATION) {
            onResult(cachedTasks)
            return
        }

        isFetching = true

        // Bad: Using enqueue callback instead of coroutines
        apiService.getAllTasks().enqueue(object : Callback<List<Task>> {
            override fun onResponse(call: Call<List<Task>>, response: Response<List<Task>>) {
                isFetching = false
                if (response.isSuccessful) {
                    val tasks = response.body()
                    if (tasks != null) {
                        cachedTasks.clear()
                        cachedTasks.addAll(tasks)
                        lastFetchTime = System.currentTimeMillis()
                        onResult(tasks)
                    } else {
                        onResult(null)
                    }
                } else {
                    // Bad: Swallowing error details
                    Log.e("TaskRepository", "Error: ${response.code()}")
                    onResult(null)
                }
            }

            override fun onFailure(call: Call<List<Task>>, t: Throwable) {
                isFetching = false
                // Bad: Only logging, not propagating error info
                Log.e("TaskRepository", "Network error", t)
                onResult(null)
            }
        })
    }

    // Bad: Launching coroutine in repository with GlobalScope
    fun refreshTasks() {
        GlobalScope.launch(Dispatchers.IO) {
            try {
                val response = apiService.getTaskById(0) // Bad: Fetching ID 0 to "refresh"
                // Bad: Not doing anything meaningful with response
            } catch (e: Exception) {
                // Bad: Catching generic Exception
                // Bad: Empty catch block
            }
        }
    }

    // Bad: suspend function that does too much - violates single responsibility
    suspend fun createTaskWithSubTasks(
        title: String,
        description: String,
        priority: Int,
        assigneeId: String?,
        subTaskTitles: List<String>,
        tags: List<String>,
        categoryId: Int?
    ): Task? {
        return withContext(Dispatchers.IO) {
            try {
                // Bad: Not validating input before making network call
                val response = apiService.createTask(
                    title = title,
                    description = description,
                    priority = priority,
                    status = "PENDING",
                    assigneeId = assigneeId,
                    dueDate = null
                )

                if (response.isSuccessful) {
                    val task = response.body()
                    if (task != null) {
                        // Bad: Sequential network calls that could be parallelized
                        for (subTaskTitle in subTaskTitles) {
                            // Bad: Creating subtask objects but not really sending them properly
                            val subTask = SubTask(title = subTaskTitle, parentTaskId = task.id)
                            task.subTasks.add(subTask)
                        }

                        // Bad: Modifying the task object directly
                        task.tags = tags.toMutableList()

                        // Bad: Adding to cache without thread safety
                        cachedTasks.add(task)

                        // Bad: Logging PII/sensitive data
                        Log.d("TaskRepository", "Created task: $task with assignee: $assigneeId")

                        return@withContext task
                    }
                }

                // Bad: Returning null with no error info
                null
            } catch (e: Exception) {
                Log.e("TaskRepository", "Failed to create task", e)
                null
            }
        }
    }

    // Bad: Blocking the calling thread
    suspend fun getTasksByStatus(status: String): List<Task> {
        // Bad: Filtering on main collection without defensive copy
        // Bad: Using raw string for status comparison
        return cachedTasks.filter { it.status == status }
    }

    // Bad: This function has side effects and is not obvious from the name
    fun getTaskCount(): Int {
        // Bad: Side effect - triggers a refresh when just asking for count
        if (cachedTasks.isEmpty()) {
            refreshTasks()
        }
        return cachedTasks.size
    }

    // Bad: Thread-unsafe update
    suspend fun updateTaskStatus(taskId: Long, newStatus: String): Boolean {
        return withContext(Dispatchers.IO) {
            try {
                val task = cachedTasks.find { it.id == taskId }
                if (task != null) {
                    // Bad: Modifying cached object before confirming server update
                    val oldStatus = task.status
                    task.status = newStatus
                    task.updatedAt = Date()

                    val response = apiService.updateTask(taskId, task)
                    if (!response.isSuccessful) {
                        // Bad: Rolling back local state after failed network call
                        task.status = oldStatus
                        return@withContext false
                    }
                    true
                } else {
                    false
                }
            } catch (e: Exception) {
                // Bad: Catching generic exception
                false
            }
        }
    }

    // Bad: N+1 query pattern
    suspend fun getTasksWithUserProfiles(): List<Pair<Task, String>> {
        val result = mutableListOf<Pair<Task, String>>()
        for (task in cachedTasks) {
            if (task.assigneeId != null) {
                try {
                    // Bad: Making a network call for each task (N+1 problem)
                    val userResponse = apiService.getUserProfile(task.assigneeId!!)
                    if (userResponse.isSuccessful) {
                        result.add(Pair(task, userResponse.body()?.name ?: "Unknown"))
                    } else {
                        result.add(Pair(task, "Unknown"))
                    }
                } catch (e: Exception) {
                    result.add(Pair(task, "Unknown"))
                }
            } else {
                result.add(Pair(task, "Unassigned"))
            }
        }
        return result
    }

    // Bad: Companion object creating a pseudo-singleton
    // (but class is not actually a singleton, can be instantiated multiple times)
    companion object {
        @Volatile
        private var INSTANCE: TaskRepository? = null

        fun getInstance(): TaskRepository {
            return INSTANCE ?: synchronized(this) {
                INSTANCE ?: TaskRepository().also { INSTANCE = it }
            }
        }
    }

    // Bad: Clearing cache without notifying observers
    fun clearCache() {
        cachedTasks.clear()
        lastFetchTime = 0
    }

    // Bad: Exposing mutable internal state
    fun getCachedTasks(): MutableList<Task> = cachedTasks
}