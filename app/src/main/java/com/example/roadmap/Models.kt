package com.example.roadmap

import java.util.UUID
import kotlin.math.ceil
import kotlin.math.floor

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

data class SubjectMark(
    val id: String = UUID.randomUUID().toString(),
    val name: String,
    val targetScore: Double = 4.5,
    val grades: List<Int> = emptyList()
) {
    val currentAverage: Double
        get() = if (grades.isEmpty()) 0.0 else grades.average()

    val isTargetReached: Boolean
        get() = grades.isNotEmpty() && currentAverage + 1e-9 >= targetScore

    /**
     * Оптимальный набор оценок (5 и 4) для достижения цели за минимум шагов.
     * Возвращает null, если цель недостижима (например, цель 5.0, но уже есть оценка ниже 5).
     */
    fun neededOptimalGrades(): List<Int>? {
        if (isTargetReached) return emptyList()
        if (targetScore >= 5.0) {
            return if (grades.any { it < 5 }) null else listOf(5)
        }

        val sum = grades.sum().toDouble()
        val n = grades.size
        val k = if (n == 0) {
            1
        } else {
            ceil((targetScore * n - sum) / (5.0 - targetScore) - 1e-9).toInt().coerceAtLeast(1)
        }

        val cappedK = k.coerceAtMost(12)
        val surplus = sum + 5.0 * cappedK - targetScore * (n + cappedK)
        val fours = floor(surplus + 1e-9).toInt().coerceIn(0, cappedK)
        val fives = cappedK - fours

        return List(fives) { 5 } + List(fours) { 4 }
    }

    /**
     * Альтернативный вариант — только четвёрками (работает, если желаемый балл < 4.0).
     */
    fun neededFoursOnly(): List<Int> {
        if (isTargetReached || targetScore >= 4.0) return emptyList()
        val sum = grades.sum().toDouble()
        val n = grades.size
        val m = if (n == 0) {
            1
        } else {
            ceil((targetScore * n - sum) / (4.0 - targetScore) - 1e-9).toInt().coerceAtLeast(1)
        }
        return List(m.coerceAtMost(12)) { 4 }
    }
}