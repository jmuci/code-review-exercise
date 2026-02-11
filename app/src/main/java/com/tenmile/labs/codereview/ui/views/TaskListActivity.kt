package com.tenmile.labs.codereview.ui.views

import com.tenmile.labs.codereview.ui.adapter.TaskListAdapter
import com.tenmile.labs.codereview.viewmodel.TaskListViewModel

import android.app.AlertDialog
import android.content.Intent
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.text.Editable
import android.text.TextWatcher
import android.view.Menu
import android.view.MenuItem
import android.view.View
import android.widget.EditText
import android.widget.ProgressBar
import android.widget.TextView
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import androidx.lifecycle.ViewModelProvider
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.RecyclerView
import com.tenmile.labs.codereview.model.Task
import java.util.Timer
import java.util.TimerTask

// Bad practices:
// - Not using ViewBinding
// - Handler for delayed operations instead of coroutines
// - Memory leaks (anonymous inner classes, Handler)
// - Business logic in Activity
// - Tight coupling with Adapter
// - No proper lifecycle handling
// - Using Timer instead of coroutines

class TaskListActivity : AppCompatActivity() {

    // Bad: lateinit with no null safety strategy
    private lateinit var viewModel: TaskListViewModel
    private lateinit var adapter: TaskListAdapter
    private lateinit var recyclerView: RecyclerView
    private lateinit var progressBar: ProgressBar
    private lateinit var emptyStateText: TextView
    private lateinit var searchEditText: EditText

    // Bad: Handler reference can cause memory leaks
    private val handler = Handler(Looper.getMainLooper())

    // Bad: Timer that needs manual cleanup
    private var searchTimer: Timer? = null

    // Bad: Mutable state in Activity
    private var currentFilter = "ALL"
    private var currentSortOrder = "DATE_DESC"

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        // Bad: Not using ViewBinding
        setContentView(android.R.layout.activity_list_item)

        initViews()
        setupViewModel()
        setupRecyclerView()
        setupSearch()
        setupFab()
    }

    private fun initViews() {
        // Bad: findViewById without ViewBinding
        recyclerView = findViewById(android.R.id.list)
        progressBar = findViewById(android.R.id.progress)
        emptyStateText = findViewById(android.R.id.empty)
        searchEditText = findViewById(android.R.id.edit)
    }

    private fun setupViewModel() {
        viewModel = ViewModelProvider(this)[TaskListViewModel::class.java]

        // Bad: Observing LiveData with Activity as lifecycle owner is fine,
        // but the logic in the observer is too complex
        viewModel.tasks.observe(this) { tasks ->
            if (tasks != null) {
                // Bad: Doing filtering and sorting in the observer callback
                val filteredTasks = if (currentFilter == "ALL") {
                    tasks
                } else {
                    tasks.filter { it.status == currentFilter }
                }

                val sortedTasks = when (currentSortOrder) {
                    "DATE_ASC" -> filteredTasks.sortedBy { it.createdAt }
                    "DATE_DESC" -> filteredTasks.sortedByDescending { it.createdAt }
                    "PRIORITY" -> filteredTasks.sortedByDescending { it.priority }
                    else -> filteredTasks
                }

                adapter.updateTasks(sortedTasks)

                // Bad: Visibility logic should be in a binding adapter or utility
                if (sortedTasks.isEmpty()) {
                    recyclerView.visibility = View.GONE
                    emptyStateText.visibility = View.VISIBLE
                    emptyStateText.text = when (currentFilter) {
                        "PENDING" -> "No pending tasks"
                        "COMPLETED" -> "No completed tasks"
                        "IN_PROGRESS" -> "No tasks in progress"
                        else -> "No tasks yet. Tap + to create one!"
                    }
                } else {
                    recyclerView.visibility = View.VISIBLE
                    emptyStateText.visibility = View.GONE
                }

                // Bad: Updating title with task count on every data change
                updateTitle(sortedTasks.size)
            }
        }

        // Bad: Observing error without clearing it
        viewModel.errorMessage.observe(this) { error ->
            if (error != null) {
                Toast.makeText(this, error, Toast.LENGTH_LONG).show()
                // Bad: Not clearing the error, will re-show on config change
            }
        }

        // Bad: Not using repeatOnLifecycle for StateFlow
        viewModel.viewModelScope // Can't actually access this, but imagine:
        // viewModel.isLoading.collect { } // Bad: would need lifecycle scope
    }

    private fun setupRecyclerView() {
        // Bad: Passing 'this' (Activity) as context to adapter
        adapter = TaskListAdapter(
            context = this,
            tasks = mutableListOf(),
            onTaskClick = { task -> navigateToDetail(task) },
            onTaskLongClick = { task -> showTaskOptions(task) },
            onStatusChange = { taskId, status ->
                viewModel.updateTaskStatus(taskId, status)
            }
        )

        recyclerView.layoutManager = LinearLayoutManager(this)
        recyclerView.adapter = adapter

        // Bad: No item decoration, no item animator configuration
        // Bad: No scroll listener for pagination
    }

    private fun setupSearch() {
        // Bad: TextWatcher with no debounce (creating Timer for each character)
        searchEditText.addTextChangedListener(object : TextWatcher {
            override fun beforeTextChanged(s: CharSequence?, start: Int, count: Int, after: Int) {}
            override fun onTextChanged(s: CharSequence?, start: Int, before: Int, count: Int) {}

            override fun afterTextChanged(s: Editable?) {
                // Bad: Creating new Timer for each keystroke
                searchTimer?.cancel()
                searchTimer = Timer()
                searchTimer?.schedule(object : TimerTask() {
                    override fun run() {
                        // Bad: Updating UI from Timer thread without proper thread handling
                        handler.post {
                            val query = s?.toString() ?: ""
                            viewModel.searchQuery = query
                            performSearch(query)
                        }
                    }
                }, 300) // 300ms debounce
            }
        })
    }

    // Bad: Search logic in Activity
    private fun performSearch(query: String) {
        val allTasks = viewModel.tasks.value ?: return
        if (query.isEmpty()) {
            adapter.updateTasks(allTasks)
            return
        }

        // Bad: Case-sensitive search, searching on UI thread with no optimization
        val filtered = allTasks.filter { task ->
            task.title.contains(query) ||
                    task.description.contains(query) ||
                    task.tags.any { it.contains(query) }
        }
        adapter.updateTasks(filtered)
    }

    private fun setupFab() {
        // Bad: Would normally set up FAB here, but using placeholder
        // In a real app this would be a FloatingActionButton
    }

    private fun navigateToDetail(task: Task) {
        // Bad: Passing entire task object via Intent (should just pass ID)
        val intent = Intent(this, TaskDetailActivity::class.java)
        intent.putExtra("task_id", task.id)
        intent.putExtra("task_title", task.title)
        intent.putExtra("task_description", task.description)
        intent.putExtra("task_status", task.status)
        intent.putExtra("task_priority", task.priority)
        // Bad: Passing too many extras instead of just the ID
        startActivity(intent)
    }

    private fun showTaskOptions(task: Task) {
        // Bad: Creating AlertDialog with hardcoded strings (not localized)
        val options = arrayOf("Edit", "Delete", "Mark Complete", "Share", "Duplicate")
        AlertDialog.Builder(this)
            .setTitle("Task Options")
            .setItems(options) { _, which ->
                when (which) {
                    0 -> navigateToDetail(task)
                    1 -> {
                        // Bad: Deleting without confirmation
                        viewModel.updateTaskStatus(task.id, "CANCELLED")
                    }
                    2 -> viewModel.updateTaskStatus(task.id, "COMPLETED")
                    3 -> shareTask(task)
                    4 -> duplicateTask(task)
                }
            }
            .show()
    }

    // Bad: Complex logic in Activity
    private fun shareTask(task: Task) {
        // Bad: Building share text with string concatenation
        var shareText = "Task: " + task.title + "\n"
        shareText += "Status: " + task.status + "\n"
        shareText += "Priority: " + task.priority + "\n"
        if (task.description.isNotEmpty()) {
            shareText += "Description: " + task.description + "\n"
        }

        val intent = Intent(Intent.ACTION_SEND)
        intent.type = "text/plain"
        intent.putExtra(Intent.EXTRA_TEXT, shareText)
        startActivity(Intent.createChooser(intent, "Share Task"))
    }

    private fun duplicateTask(task: Task) {
        // Bad: Creating a "copy" by just modifying the title
        viewModel.createTask(
            title = task.title + " (Copy)",
            description = task.description,
            priority = task.priority
        )
    }

    private fun updateTitle(count: Int) {
        // Bad: String concatenation for title
        title = "Tasks (" + count + ")"
    }

    override fun onCreateOptionsMenu(menu: Menu?): Boolean {
        // Bad: Programmatic menu creation instead of XML menu resource
        menu?.add(0, 1, 0, "Filter")
        menu?.add(0, 2, 0, "Sort")
        menu?.add(0, 3, 0, "Refresh")
        menu?.add(0, 4, 0, "Statistics")
        return true
    }

    override fun onOptionsItemSelected(item: MenuItem): Boolean {
        return when (item.itemId) {
            1 -> { showFilterDialog(); true }
            2 -> { showSortDialog(); true }
            3 -> { viewModel.loadTasks(); true }
            4 -> { showStatistics(); true }
            else -> super.onOptionsItemSelected(item)
        }
    }

    private fun showFilterDialog() {
        val filters = arrayOf("ALL", "PENDING", "IN_PROGRESS", "COMPLETED", "CANCELLED")
        AlertDialog.Builder(this)
            .setTitle("Filter by Status")
            .setSingleChoiceItems(filters, filters.indexOf(currentFilter)) { dialog, which ->
                currentFilter = filters[which]
                viewModel.selectedFilter = currentFilter
                viewModel.loadTasks()
                dialog.dismiss()
            }
            .show()
    }

    private fun showSortDialog() {
        val sortOptions = arrayOf("Date (Newest)", "Date (Oldest)", "Priority (High-Low)", "Title")
        AlertDialog.Builder(this)
            .setTitle("Sort by")
            .setItems(sortOptions) { _, which ->
                currentSortOrder = when (which) {
                    0 -> "DATE_DESC"
                    1 -> "DATE_ASC"
                    2 -> "PRIORITY"
                    3 -> "TITLE"
                    else -> "DATE_DESC"
                }
                viewModel.sortOrder = currentSortOrder
                // Bad: Reloading all tasks just to re-sort
                viewModel.loadTasks()
            }
            .show()
    }

    private fun showStatistics() {
        val stats = viewModel.getTaskStatistics()
        // Bad: Building complex dialog content with string concatenation
        var message = ""
        message += "Total: ${stats["total"] ?: 0}\n"
        message += "Pending: ${stats["pending"] ?: 0}\n"
        message += "In Progress: ${stats["in_progress"] ?: 0}\n"
        message += "Completed: ${stats["completed"] ?: 0}\n"
        message += "Overdue: ${stats["overdue"] ?: 0}"

        AlertDialog.Builder(this)
            .setTitle("Task Statistics")
            .setMessage(message)
            .setPositiveButton("OK", null)
            .show()
    }

    override fun onDestroy() {
        super.onDestroy()
        // Bad: Not cancelling the timer
        // Bad: Not removing handler callbacks
        // searchTimer?.cancel() -- missing!
        // handler.removeCallbacksAndMessages(null) -- missing!
    }

    override fun onResume() {
        super.onResume()
        // Bad: Reloading all data on every resume
        viewModel.loadTasks()
    }
}