package com.example.roadmap

import java.util.UUID

data class SubGoal(
    val id: String = UUID.randomUUID().toString(),
    val title: String,
    val guide: String = "",
    val isCompleted: Boolean = false
)

data class Goal(
    val id: String = UUID.randomUUID().toString(),
    val title: String,
    val subtitle: String = "",
    val subGoals: List<SubGoal> = emptyList()
) {
    val completedCount: Int
        get() = subGoals.count { it.isCompleted }

    val progress: Float
        get() = if (subGoals.isEmpty()) 0f else completedCount.toFloat() / subGoals.size

    val isAllCompleted: Boolean
        get() = subGoals.isNotEmpty() && completedCount == subGoals.size
}