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
            val defaults = defaultStarterGoals()
            saveGoals(defaults)
            return defaults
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

    private fun defaultStarterGoals(): List<Goal> = listOf(
        Goal(
            title = "Обучение OSINT",
            subtitle = "Поиск по открытым источникам и своя утилита",
            subGoals = listOf(
                SubGoal(
                    title = "Операторы поиска (Google Dorks)",
                    guide = "1. Разобрать site:, filetype:, intitle:, inurl:\n2. Собрать шпаргалку из 10 рабочих запросов\n3. Потренироваться на открытых доменах"
                ),
                SubGoal(
                    title = "Анализ метаданных и изображений",
                    guide = "1. Изучить структуру EXIF-тегов\n2. Попробовать ExifTool и обратный поиск по фото\n3. Записать типовые ошибки при проверке файлов"
                ),
                SubGoal(
                    title = "Написать свою утилиту в портфолио",
                    guide = "Сделать скрипт или веб-инструмент для быстрой проверки никнеймов / доменов и залить на GitHub."
                )
            )
        ),
        Goal(
            title = "Освоение P2P",
            subtitle = "Механика ордеров, спреды и риск-менеджмент",
            subGoals = listOf(
                SubGoal(
                    title = "База: стакан, спред и ликвидность",
                    guide = "1. Понять разницу мейкер / тейкер\n2. Научиться считать чистый спред с учётом всех комиссий"
                ),
                SubGoal(
                    title = "Безопасность и лимиты",
                    guide = "Разобрать основные схемы скама (треугольники, фейк-чеки) и правила проверки контрагентов."
                ),
                SubGoal(
                    title = "Калькулятор спреда и журнал сделок",
                    guide = "Сделать для себя (и портфолио) калькулятор кругов с автоподсчётом PnL."
                )
            )
        )
    )
}