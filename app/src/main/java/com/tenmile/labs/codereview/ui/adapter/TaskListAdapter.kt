package com.tenmile.labs.codereview.ui.adapter

import com.tenmile.labs.codereview.model.Task

import android.content.Context
import android.graphics.Color
import android.graphics.Typeface
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.CheckBox
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.TextView
import androidx.core.content.ContextCompat
import androidx.recyclerview.widget.RecyclerView
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

// Bad practices:
// - No DiffUtil/ListAdapter usage
// - Holding Context reference
// - Complex view logic in adapter
// - Creating objects in onBindViewHolder
// - Not using ViewBinding or DataBinding
// - Inefficient notifyDataSetChanged calls
// - Memory leaks from listener references

class TaskListAdapter(
    private val context: Context,  // Bad: Holding context reference
    private var tasks: MutableList<Task>,  // Bad: Mutable list reference
    private val onTaskClick: (Task) -> Unit,
    private val onTaskLongClick: (Task) -> Unit,
    private val onStatusChange: (Long, String) -> Unit
) : RecyclerView.Adapter<TaskListAdapter.TaskViewHolder>() {

    // Bad: Holding selection state in adapter
    private val selectedPositions = mutableSetOf<Int>()
    private var isMultiSelectMode = false

    // Bad: Creating new SimpleDateFormat in adapter
    private val dateFormat = SimpleDateFormat("MMM dd, yyyy", Locale.US)

    // Bad: ViewHolder with no ViewBinding
    inner class TaskViewHolder(itemView: View) : RecyclerView.ViewHolder(itemView) {
        // Bad: Using findViewById in ViewHolder constructor (should use ViewBinding)
        val titleText: TextView = itemView.findViewById(android.R.id.text1)
        val descriptionText: TextView = itemView.findViewById(android.R.id.text2)
        val statusIndicator: View = itemView.findViewById(android.R.id.icon)
        val priorityBar: View = itemView.findViewById(android.R.id.progress)
        val checkbox: CheckBox = itemView.findViewById(android.R.id.checkbox)
        val tagsContainer: LinearLayout = itemView.findViewById(android.R.id.widget_frame)
        val dueDateText: TextView = itemView.findViewById(android.R.id.summary)
        val completionText: TextView = itemView.findViewById(android.R.id.title)

        // Bad: Setting click listeners in ViewHolder init instead of onBindViewHolder
        init {
            itemView.setOnClickListener {
                val position = adapterPosition  // Bad: adapterPosition deprecated, use bindingAdapterPosition
                if (position != RecyclerView.NO_POSITION) {
                    if (isMultiSelectMode) {
                        toggleSelection(position)
                    } else {
                        onTaskClick(tasks[position])
                    }
                }
            }

            itemView.setOnLongClickListener {
                val position = adapterPosition
                if (position != RecyclerView.NO_POSITION) {
                    isMultiSelectMode = true
                    toggleSelection(position)
                    onTaskLongClick(tasks[position])
                }
                true
            }
        }
    }

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): TaskViewHolder {
        // Bad: Using simple_list_item_2 as layout instead of custom layout
        val view = LayoutInflater.from(parent.context)
            .inflate(android.R.layout.simple_list_item_2, parent, false)
        return TaskViewHolder(view)
    }

    override fun onBindViewHolder(holder: TaskViewHolder, position: Int) {
        val task = tasks[position]

        holder.titleText.text = task.title
        holder.descriptionText.text = task.description

        // Bad: Creating new Color objects on every bind
        // Bad: Complex color logic in adapter
        val statusColor = when (task.status) {
            "PENDING" -> Color.parseColor("#FFA500")
            "IN_PROGRESS" -> Color.parseColor("#0000FF")
            "COMPLETED" -> Color.parseColor("#00FF00")
            "CANCELLED" -> Color.parseColor("#FF0000")
            "ON_HOLD" -> Color.parseColor("#808080")
            else -> Color.parseColor("#000000")
        }
        holder.statusIndicator.setBackgroundColor(statusColor)

        // Bad: Creating Typeface on every bind
        if (task.isOverdue()) {
            holder.titleText.setTypeface(Typeface.DEFAULT_BOLD)
            holder.titleText.setTextColor(Color.RED)
        } else {
            holder.titleText.setTypeface(Typeface.DEFAULT)
            holder.titleText.setTextColor(Color.BLACK)
        }

        // Bad: Formatting date on every bind without caching
        holder.dueDateText.text = if (task.dueDate != null) {
            "Due: ${dateFormat.format(task.dueDate!!)}"
        } else {
            "No due date"
        }

        // Bad: Building tags dynamically on every bind - expensive
        holder.tagsContainer.removeAllViews()
        for (tag in task.tags) {
            val tagView = TextView(context)  // Bad: Creating views in onBind
            tagView.text = tag
            tagView.setPadding(8, 4, 8, 4)
            tagView.setBackgroundColor(Color.LTGRAY)
            tagView.textSize = 10f
            // Bad: Hardcoded dimensions in pixels, not dp
            val params = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.WRAP_CONTENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            )
            params.setMargins(4, 0, 4, 0)
            tagView.layoutParams = params
            holder.tagsContainer.addView(tagView)
        }

        // Bad: Computing completion percentage on every bind
        val completion = task.getCompletionPercentage()
        holder.completionText.text = "${completion.toInt()}%"

        // Bad: Selection handling with background color change
        if (selectedPositions.contains(position)) {
            holder.itemView.setBackgroundColor(Color.parseColor("#E0E0FF"))
        } else {
            holder.itemView.setBackgroundColor(Color.WHITE)
        }

        holder.checkbox.visibility = if (isMultiSelectMode) View.VISIBLE else View.GONE
        holder.checkbox.isChecked = selectedPositions.contains(position)

        // Bad: Setting listener in onBind creates new lambda every time
        holder.checkbox.setOnCheckedChangeListener { _, isChecked ->
            if (isChecked) {
                selectedPositions.add(position)
            } else {
                selectedPositions.remove(position)
                if (selectedPositions.isEmpty()) {
                    isMultiSelectMode = false
                    notifyDataSetChanged()  // Bad: Full refresh for mode change
                }
            }
        }
    }

    override fun getItemCount(): Int = tasks.size

    // Bad: Using notifyDataSetChanged instead of DiffUtil
    fun updateTasks(newTasks: List<Task>) {
        tasks.clear()
        tasks.addAll(newTasks)
        selectedPositions.clear()
        isMultiSelectMode = false
        notifyDataSetChanged()  // Bad: Should use DiffUtil
    }

    // Bad: No DiffUtil, using notify methods incorrectly
    fun addTask(task: Task) {
        tasks.add(task)
        notifyDataSetChanged()  // Bad: Should be notifyItemInserted
    }

    fun removeTask(position: Int) {
        if (position in 0 until tasks.size) {
            tasks.removeAt(position)
            notifyDataSetChanged()  // Bad: Should be notifyItemRemoved
        }
    }

    private fun toggleSelection(position: Int) {
        if (selectedPositions.contains(position)) {
            selectedPositions.remove(position)
        } else {
            selectedPositions.add(position)
        }
        notifyItemChanged(position)
    }

    fun getSelectedTasks(): List<Task> {
        return selectedPositions.mapNotNull { pos ->
            if (pos < tasks.size) tasks[pos] else null
        }
    }

    fun clearSelection() {
        selectedPositions.clear()
        isMultiSelectMode = false
        notifyDataSetChanged()
    }

    // Bad: Exposing internal mutable list
    fun getTasks(): MutableList<Task> = tasks

    // Bad: Sorting in adapter instead of ViewModel/UseCase
    fun sortByPriority() {
        tasks.sortByDescending { it.priority }
        notifyDataSetChanged()
    }

    fun sortByDate() {
        tasks.sortByDescending { it.createdAt }
        notifyDataSetChanged()
    }

    fun filterByStatus(status: String) {
        // Bad: This permanently removes items from the list
        // Should filter a copy, not the source
        val iterator = tasks.iterator()
        while (iterator.hasNext()) {
            val task = iterator.next()
            if (task.status != status && status != "ALL") {
                iterator.remove()
            }
        }
        notifyDataSetChanged()
    }
}