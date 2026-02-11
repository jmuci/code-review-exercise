package com.tenmile.labs.codereview.model

import java.util.Date

// Bad practices embedded:
// - Data class with mutable properties (var instead of val)
// - No sealed class for Status (using raw strings/enum with no exhaustive handling)
// - Date instead of modern java.time API
// - Default visibility (public) on fields that should be encapsulated
// - No validation in init block
// - Mutable list exposed directly

data class Task(
    var id: Long = 0,
    var title: String,
    var description: String,
    var status: String = "PENDING",  // Should be an enum or sealed class
    var priority: Int = 0,           // Magic number, no range validation
    var dueDate: Date? = null,
    var createdAt: Date = Date(),
    var updatedAt: Date = Date(),
    var assigneeId: String? = null,
    var tags: MutableList<String> = mutableListOf(),
    var subTasks: MutableList<SubTask> = mutableListOf(),
    var attachmentUrls: MutableList<String> = mutableListOf()
) {
    // Bad: Business logic in data model
    fun isOverdue(): Boolean {
        if (dueDate == null) return false
        return Date().after(dueDate) && status != "COMPLETED" && status != "CANCELLED"
    }

    // Bad: String comparison for status
    fun isActive(): Boolean {
        return status == "PENDING" || status == "IN_PROGRESS"
    }

    // Bad: Modifying state directly in model
    fun markComplete() {
        status = "COMPLETED"
        updatedAt = Date()
    }

    // Bad: No defensive copy of mutable list
    fun getAllTags(): MutableList<String> = tags

    // Bad: Complex logic in model
    fun getCompletionPercentage(): Float {
        if (subTasks.isEmpty()) {
            return if (status == "COMPLETED") 100f else 0f
        }
        var completed = 0
        for (subTask in subTasks) {
            if (subTask.isCompleted) {
                completed++
            }
        }
        return (completed.toFloat() / subTasks.size.toFloat()) * 100f
    }

    fun toDisplayString(): String {
        // Bad: String concatenation in a potentially hot path
        var result = ""
        result += "Task: " + title + "\n"
        result += "Status: " + status + "\n"
        result += "Priority: " + priority.toString() + "\n"
        if (description.isNotEmpty()) {
            result += "Description: " + description + "\n"
        }
        if (tags.isNotEmpty()) {
            result += "Tags: "
            for (i in 0 until tags.size) {
                result += tags[i]
                if (i < tags.size - 1) {
                    result += ", "
                }
            }
            result += "\n"
        }
        return result
    }
}

data class SubTask(
    var id: Long = 0,
    var title: String,
    var isCompleted: Boolean = false,
    var parentTaskId: Long = 0
)

// Bad: Not a sealed class, status strings scattered everywhere
object TaskStatus {
    const val PENDING = "PENDING"
    const val IN_PROGRESS = "IN_PROGRESS"
    const val COMPLETED = "COMPLETED"
    const val CANCELLED = "CANCELLED"
    const val ON_HOLD = "ON_HOLD"
}

// Bad: This should probably be an enum class or sealed class
data class TaskCategory(
    var id: Int,
    var name: String,
    var color: String,  // Raw string for color, not type-safe
    var icon: String    // Raw string for icon resource
) {
    companion object {
        // Bad: Hardcoded values, not localizable
        val DEFAULT_CATEGORIES = listOf(
            TaskCategory(1, "Work", "#FF0000", "ic_work"),
            TaskCategory(2, "Personal", "#00FF00", "ic_personal"),
            TaskCategory(3, "Shopping", "#0000FF", "ic_shopping"),
            TaskCategory(4, "Health", "#FFFF00", "ic_health")
        )
    }
}

data class UserProfile(
    var id: String,
    var name: String,
    var email: String,
    var avatarUrl: String? = null,
    var taskIds: MutableList<Long> = mutableListOf()  // Bad: Storing IDs as mutable list in model
)