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
            val rootArray = JSONArray()
            for (goal in goals) {
                val goalObj = JSONObject().apply {
                    put("id", goal.id)
                    put("title", goal.title)
                    put("subtitle", goal.subtitle)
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
            goalsFile.writeText(rootArray.toString(), Charsets.UTF_8)
        } catch (_: Exception) {
        }
    }

    fun loadGoals(): List<Goal> {
        if (!goalsFile.exists()) return emptyList()
        return try {
            val text = goalsFile.readText(Charsets.UTF_8)
            val rootArray = JSONArray(text)
            val result = mutableListOf<Goal>()
            for (i in 0 until rootArray.length()) {
                val goalObj = rootArray.getJSONObject(i)
                val subArray = goalObj.optJSONArray("subGoals") ?: JSONArray()
                val subGoals = mutableListOf<SubGoal>()
                for (j in 0 until subArray.length()) {
                    val subObj = subArray.getJSONObject(j)
                    subGoals.add(
                        SubGoal(
                            id = subObj.optString("id"),
                            title = subObj.optString("title"),
                            guide = subObj.optString("guide"),
                            isCompleted = subObj.optBoolean("isCompleted", false)
                        )
                    )
                }
                result.add(
                    Goal(
                        id = goalObj.optString("id"),
                        title = goalObj.optString("title"),
                        subtitle = goalObj.optString("subtitle"),
                        subGoals = subGoals
                    )
                )
            }
            result
        } catch (_: Exception) {
            emptyList()
        }
    }

    fun saveSubjects(subjects: List<SubjectMark>) {
        try {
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
            marksFile.writeText(rootArray.toString(), Charsets.UTF_8)
        } catch (_: Exception) {
        }
    }

    fun loadSubjects(): List<SubjectMark> {
        if (!marksFile.exists()) return emptyList()
        return try {
            val text = marksFile.readText(Charsets.UTF_8)
            val rootArray = JSONArray(text)
            val result = mutableListOf<SubjectMark>()
            for (i in 0 until rootArray.length()) {
                val obj = rootArray.getJSONObject(i)
                val gradesArr = obj.optJSONArray("grades") ?: JSONArray()
                val grades = mutableListOf<Int>()
                for (j in 0 until gradesArr.length()) {
                    grades.add(gradesArr.getInt(j))
                }
                result.add(
                    SubjectMark(
                        id = obj.optString("id"),
                        name = obj.optString("name"),
                        targetScore = obj.optDouble("targetScore", 4.5),
                        grades = grades
                    )
                )
            }
            result
        } catch (_: Exception) {
            emptyList()
        }
    }
}