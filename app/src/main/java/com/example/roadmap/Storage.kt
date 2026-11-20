package com.example.roadmap

import android.content.Context
import org.json.JSONArray
import org.json.JSONObject
import java.io.File

class RoadmapStorage(private val context: Context) {

    private val file: File
        get() = File(context.filesDir, "roadmap_data.json")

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
            file.writeText(rootArray.toString(), Charsets.UTF_8)
        } catch (_: Exception) {
        }
    }

    fun loadGoals(): List<Goal> {
        if (!file.exists()) {
            return emptyList()
        }

        return try {
            val text = file.readText(Charsets.UTF_8)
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
}