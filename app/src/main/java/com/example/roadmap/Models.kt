package com.example.roadmap

import java.util.UUID
import kotlin.math.abs
import kotlin.math.ceil
import kotlin.math.floor

data class SubGoal(
    val id: String = UUID.randomUUID().toString(),
    val title: String,
    val guide: String = "",
    val isCompleted: Boolean = false,
    val price: Long = 0L
)

data class Goal(
    val id: String = UUID.randomUUID().toString(),
    val title: String,
    val subtitle: String = "",
    val deadline: String = "",
    val price: Long = 0L,
    val subGoals: List<SubGoal> = emptyList()
) {
    val completedCount: Int
        get() = subGoals.count { it.isCompleted }

    val progress: Float
        get() = if (subGoals.isEmpty()) 0f else completedCount.toFloat() / subGoals.size

    val isAllCompleted: Boolean
        get() = subGoals.isNotEmpty() && completedCount == subGoals.size

    val subGoalsPriceSum: Long
        get() = subGoals.sumOf { it.price.coerceAtLeast(0L) }

    val isPriceFromSubGoals: Boolean
        get() = subGoalsPriceSum > 0L

    val effectivePrice: Long
        get() = if (subGoalsPriceSum > 0L) subGoalsPriceSum else price.coerceAtLeast(0L)
}

fun formatRubles(amount: Long): String {
    val negative = amount < 0L
    val digits = abs(amount).toString()
    val sb = StringBuilder()
    for (i in digits.indices) {
        if (i > 0 && (digits.length - i) % 3 == 0) {
            sb.append(' ')
        }
        sb.append(digits[i])
    }
    val prefix = if (negative) "−" else ""
    return "$prefix$sb ₽"
}

data class GradePlan(
    val fives: Int,
    val fours: Int,
    val isImpossible: Boolean = false
) {
    val total: Int get() = fives + fours

    fun toButtonList(maxButtons: Int = 12): List<Int> {
        val full = List(fives) { 5 } + List(fours) { 4 }
        return full.take(maxButtons)
    }
}

enum class MarksSortMode(val label: String) {
    DEFAULT("ПОРЯДОК"),
    LOWEST_FIRST("ОТСТАЮЩИЕ"),
    NAME("А–Я")
}

data class SubjectMark(
    val id: String = UUID.randomUUID().toString(),
    val name: String,
    val targetScore: Double = 4.56,
    val grades: List<Int> = emptyList()
) {
    val currentAverage: Double
        get() = if (grades.isEmpty()) 0.0 else grades.average()

    val isTargetReached: Boolean
        get() = grades.isNotEmpty() && currentAverage + 1e-9 >= targetScore

    val deltaToTarget: Double
        get() = if (grades.isEmpty()) -targetScore else currentAverage - targetScore

    fun neededOptimalPlan(): GradePlan {
        if (isTargetReached) return GradePlan(0, 0)
        if (targetScore >= 5.0) {
            return if (grades.any { it < 5 }) {
                GradePlan(0, 0, isImpossible = true)
            } else {
                GradePlan(1, 0)
            }
        }

        val sum = grades.sum().toDouble()
        val n = grades.size
        val k = if (n == 0) {
            1
        } else {
            ceil((targetScore * n - sum) / (5.0 - targetScore) - 1e-9).toInt().coerceAtLeast(1)
        }

        val surplus = sum + 5.0 * k - targetScore * (n + k)
        val fours = floor(surplus + 1e-9).toInt().coerceIn(0, k)
        val fives = k - fours

        return GradePlan(fives = fives, fours = fours)
    }

    fun neededFoursOnlyCount(): Int {
        if (isTargetReached || targetScore >= 4.0) return 0
        val sum = grades.sum().toDouble()
        val n = grades.size
        return if (n == 0) {
            1
        } else {
            ceil((targetScore * n - sum) / (4.0 - targetScore) - 1e-9).toInt().coerceAtLeast(1)
        }
    }
}