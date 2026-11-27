package com.example.roadmap

import android.content.Context
import org.json.JSONArray
import org.json.JSONObject
import java.io.File

class RoadmapStorage(private val context: Context) {

    private val goalsFile: File
        get() = File(context.filesDir, "roadmap_data.json")

    private val marksFile: File
        get() = File(context.filesDir, "marks_data.json")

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

    fun exportAllToJson(goals: List<Goal>, subjects: List<SubjectMark>): String {
        val root = JSONObject().apply {
            put("version", 2)
            put("goals", goalsToJsonArray(goals))
            put("subjects", subjectsToJsonArray(subjects))
        }
        return root.toString()
    }

    fun importAllFromJson(rawJson: String): Pair<List<Goal>, List<SubjectMark>>? {
        return try {
            val trimmed = rawJson.trim()
            if (trimmed.isEmpty()) return null
            val root = JSONObject(trimmed)
            if (!root.has("goals") && !root.has("subjects")) return null

            val goals = root.optJSONArray("goals")?.let { parseGoalsArray(it) } ?: emptyList()
            val subjects = root.optJSONArray("subjects")?.let { parseSubjectsArray(it) } ?: emptyList()
            Pair(goals, subjects)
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
                val subArray = JSONArray()
                for (sub in goal.subGoals) {
                    subArray.put(JSONObject().apply {
                        put("id", sub.id)
                        put("title", sub.title)
                        put("guide", sub.guide)
                        put("isCompleted", sub.isCompleted)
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
                        id = subObj.optString("id").ifBlank { java.util.UUID.randomUUID().toString() },
                        title = subObj.optString("title"),
                        guide = subObj.optString("guide"),
                        isCompleted = subObj.optBoolean("isCompleted", false)
                    )
                )
            }
            result.add(
                Goal(
                    id = goalObj.optString("id").ifBlank { java.util.UUID.randomUUID().toString() },
                    title = goalObj.optString("title"),
                    subtitle = goalObj.optString("subtitle"),
                    deadline = goalObj.optString("deadline", ""),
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
                    id = obj.optString("id").ifBlank { java.util.UUID.randomUUID().toString() },
                    name = obj.optString("name"),
                    targetScore = obj.optDouble("targetScore", 4.56).coerceIn(2.1, 5.0),
                    grades = grades
                )
            )
        }
        return result
    }
}