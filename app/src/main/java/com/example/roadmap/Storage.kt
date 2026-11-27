package com.example.roadmap

import android.content.Context
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.util.UUID

data class AppSettings(
    val theme: AppThemePreset = AppThemePreset.GOLD_TERMINAL,
    val splashEnabled: Boolean = true
)

data class BackupPayload(
    val goals: List<Goal>,
    val subjects: List<SubjectMark>,
    val theme: AppThemePreset?,
    val splashEnabled: Boolean?,
    val bankBalance: Long?
)

class RoadmapStorage(private val context: Context) {

    private val goalsFile: File
        get() = File(context.filesDir, "roadmap_data.json")

    private val marksFile: File
        get() = File(context.filesDir, "marks_data.json")

    private val settingsFile: File
        get() = File(context.filesDir, "settings_data.json")

    private val currencyFile: File
        get() = File(context.filesDir, "currency_cache.json")

    private val bankFile: File
        get() = File(context.filesDir, "bank_data.json")

    fun saveGoals(goals: List<Goal>) {
        try {
            goalsFile.writeText(goalsToJsonArray(goals).toString(), Charsets.UTF_8)
        } catch (_: Exception) {
        }
    }

    fun loadGoals(): List<Goal> {
        if (!goalsFile.exists()) return emptyList()
        return try {
            parseGoalsArray(JSONArray(goalsFile.readText(Charsets.UTF_8)))
        } catch (_: Exception) {
            emptyList()
        }
    }

    fun saveSubjects(subjects: List<SubjectMark>) {
        try {
            marksFile.writeText(subjectsToJsonArray(subjects).toString(), Charsets.UTF_8)
        } catch (_: Exception) {
        }
    }

    fun loadSubjects(): List<SubjectMark> {
        if (!marksFile.exists()) return emptyList()
        return try {
            parseSubjectsArray(JSONArray(marksFile.readText(Charsets.UTF_8)))
        } catch (_: Exception) {
            emptyList()
        }
    }

    fun saveBankBalance(balance: Long) {
        try {
            val obj = JSONObject().apply {
                put("balance", balance.coerceAtLeast(0L))
            }
            bankFile.writeText(obj.toString(), Charsets.UTF_8)
        } catch (_: Exception) {
        }
    }

    fun loadBankBalance(): Long {
        if (!bankFile.exists()) return 0L
        return try {
            val obj = JSONObject(bankFile.readText(Charsets.UTF_8))
            obj.optLong("balance", 0L).coerceAtLeast(0L)
        } catch (_: Exception) {
            0L
        }
    }

    fun saveSettings(settings: AppSettings) {
        try {
            val obj = JSONObject().apply {
                put("themeId", settings.theme.id)
                put("splashEnabled", settings.splashEnabled)
            }
            settingsFile.writeText(obj.toString(), Charsets.UTF_8)
        } catch (_: Exception) {
        }
    }

    fun loadSettings(): AppSettings {
        if (!settingsFile.exists()) return AppSettings()
        return try {
            val obj = JSONObject(settingsFile.readText(Charsets.UTF_8))
            AppSettings(
                theme = AppThemePreset.fromId(obj.optString("themeId")),
                splashEnabled = obj.optBoolean("splashEnabled", true)
            )
        } catch (_: Exception) {
            AppSettings()
        }
    }

    fun saveCurrencyRates(rates: CurrencyRates) {
        try {
            val obj = JSONObject().apply {
                put("usdToRub", rates.usdToRub)
                put("eurToRub", rates.eurToRub)
                put("updatedAt", rates.updatedAt)
                put("source", rates.source)
            }
            currencyFile.writeText(obj.toString(), Charsets.UTF_8)
        } catch (_: Exception) {
        }
    }

    fun loadCurrencyRates(): CurrencyRates {
        if (!currencyFile.exists()) return CurrencyRates()
        return try {
            val obj = JSONObject(currencyFile.readText(Charsets.UTF_8))
            CurrencyRates(
                usdToRub = obj.optDouble("usdToRub", 98.5),
                eurToRub = obj.optDouble("eurToRub", 104.5),
                updatedAt = obj.optLong("updatedAt", 0L),
                source = obj.optString("source", "Кэш")
            )
        } catch (_: Exception) {
            CurrencyRates()
        }
    }

    fun exportAllToJson(
        goals: List<Goal>,
        subjects: List<SubjectMark>,
        settings: AppSettings,
        bankBalance: Long
    ): String {
        val root = JSONObject().apply {
            put("version", 5)
            put("themeId", settings.theme.id)
            put("splashEnabled", settings.splashEnabled)
            put("bankBalance", bankBalance.coerceAtLeast(0L))
            put("goals", goalsToJsonArray(goals))
            put("subjects", subjectsToJsonArray(subjects))
        }
        return root.toString()
    }

    fun importAllFromJson(rawJson: String): BackupPayload? {
        return try {
            val trimmed = rawJson.trim()
            if (trimmed.isEmpty()) return null
            val root = JSONObject(trimmed)
            if (!root.has("goals") && !root.has("subjects") && !root.has("bankBalance")) return null

            val goals = root.optJSONArray("goals")?.let { parseGoalsArray(it) } ?: emptyList()
            val subjects = root.optJSONArray("subjects")?.let { parseSubjectsArray(it) } ?: emptyList()
            val theme = if (root.has("themeId")) AppThemePreset.fromId(root.optString("themeId")) else null
            val splash = if (root.has("splashEnabled")) root.optBoolean("splashEnabled", true) else null
            val bankBalance = if (root.has("bankBalance")) root.optLong("bankBalance", 0L).coerceAtLeast(0L) else null
            BackupPayload(goals, subjects, theme, splash, bankBalance)
        } catch (_: Exception) {
            null
        }
    }

    private fun goalsToJsonArray(goals: List<Goal>): JSONArray {
        val rootArray = JSONArray()
        for (goal in goals) {
            val goalObj = JSONObject().apply {
                put("id", goal.id)
                put("title", goal.title)
                put("subtitle", goal.subtitle)
                put("deadline", goal.deadline)
                put("price", goal.price.coerceAtLeast(0L))
                val subArray = JSONArray()
                for (sub in goal.subGoals) {
                    subArray.put(JSONObject().apply {
                        put("id", sub.id)
                        put("title", sub.title)
                        put("guide", sub.guide)
                        put("isCompleted", sub.isCompleted)
                        put("price", sub.price.coerceAtLeast(0L))
                    })
                }
                put("subGoals", subArray)
            }
            rootArray.put(goalObj)
        }
        return rootArray
    }

    private fun parseGoalsArray(rootArray: JSONArray): List<Goal> {
        val result = mutableListOf<Goal>()
        for (i in 0 until rootArray.length()) {
            val goalObj = rootArray.getJSONObject(i)
            val subArray = goalObj.optJSONArray("subGoals") ?: JSONArray()
            val subGoals = mutableListOf<SubGoal>()
            for (j in 0 until subArray.length()) {
                val subObj = subArray.getJSONObject(j)
                subGoals.add(
                    SubGoal(
                        id = subObj.optString("id").ifBlank { UUID.randomUUID().toString() },
                        title = subObj.optString("title"),
                        guide = subObj.optString("guide"),
                        isCompleted = subObj.optBoolean("isCompleted", false),
                        price = subObj.optLong("price", 0L).coerceAtLeast(0L)
                    )
                )
            }
            result.add(
                Goal(
                    id = goalObj.optString("id").ifBlank { UUID.randomUUID().toString() },
                    title = goalObj.optString("title"),
                    subtitle = goalObj.optString("subtitle"),
                    deadline = goalObj.optString("deadline", ""),
                    price = goalObj.optLong("price", 0L).coerceAtLeast(0L),
                    subGoals = subGoals
                )
            )
        }
        return result
    }

    private fun subjectsToJsonArray(subjects: List<SubjectMark>): JSONArray {
        val rootArray = JSONArray()
        for (subject in subjects) {
            val obj = JSONObject().apply {
                put("id", subject.id)
                put("name", subject.name)
                put("targetScore", subject.targetScore)
                val gradesArr = JSONArray()
                for (g in subject.grades) {
                    gradesArr.put(g)
                }
                put("grades", gradesArr)
            }
            rootArray.put(obj)
        }
        return rootArray
    }

    private fun parseSubjectsArray(rootArray: JSONArray): List<SubjectMark> {
        val result = mutableListOf<SubjectMark>()
        for (i in 0 until rootArray.length()) {
            val obj = rootArray.getJSONObject(i)
            val gradesArr = obj.optJSONArray("grades") ?: JSONArray()
            val grades = mutableListOf<Int>()
            for (j in 0 until gradesArr.length()) {
                val g = gradesArr.getInt(j)
                if (g in 2..5) grades.add(g)
            }
            result.add(
                SubjectMark(
                    id = obj.optString("id").ifBlank { UUID.randomUUID().toString() },
                    name = obj.optString("name"),
                    targetScore = obj.optDouble("targetScore", 4.56).coerceIn(2.1, 5.0),
                    grades = grades
                )
            )
        }
        return result
    }
}