package com.example.remindernotes

import android.content.Context
import org.json.JSONArray
import org.json.JSONObject
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

data class Note(
    val id: Int,
    var title: String = "",        // название (показывается и в уведомлении)
    var notifText: String = "",    // описание только для уведомления (необязательно)
    var text: String = "",         // основной текст, виден только в приложении
    var eventTime: Long,
    var mode: Int = 1,              // 0 - нет, 1 - за несколько минут, 2 - в течение времени
    var beforeMinutes: Int = 30,
    var beforeCount: Int = 1,
    var beforeInterval: Int = 10,
    var daysType: Int = 0,          // 0 - каждый день, 1 - дни недели, 2 - числа месяца
    var weekdays: Int = 0,          // битовая маска: Пн = бит 0 ... Вс = бит 6
    var monthDays: String = "",
    var timeType: Int = 0,          // 0 - в определённое время, 1 - периодически
    var fixedMinutes: Int = 9 * 60,
    var everyMinutes: Int = 120,
    var windowStart: Int = 9 * 60,
    var windowEnd: Int = 21 * 60,
    var atEvent: Boolean = true,
    var done: Boolean = false
) {
    fun toJson(): JSONObject = JSONObject().apply {
        put("id", id); put("title", title); put("notifText", notifText); put("text", text); put("eventTime", eventTime); put("mode", mode)
        put("beforeMinutes", beforeMinutes); put("beforeCount", beforeCount)
        put("beforeInterval", beforeInterval); put("daysType", daysType)
        put("weekdays", weekdays); put("monthDays", monthDays); put("timeType", timeType)
        put("fixedMinutes", fixedMinutes); put("everyMinutes", everyMinutes)
        put("windowStart", windowStart); put("windowEnd", windowEnd)
        put("atEvent", atEvent); put("done", done)
    }

    fun summary(): String {
        val tail = if (atEvent && mode != 0) " + в момент события" else ""
        return when (mode) {
            0 -> "Без напоминаний"
            1 -> {
                val rep = if (beforeCount > 1) ", $beforeCount раз(а) с шагом $beforeInterval мин" else ""
                "За $beforeMinutes мин$rep$tail"
            }
            else -> {
                val names = listOf("Пн", "Вт", "Ср", "Чт", "Пт", "Сб", "Вс")
                val days = when (daysType) {
                    0 -> "каждый день"
                    1 -> names.filterIndexed { i, _ -> weekdays and (1 shl i) != 0 }.joinToString(", ")
                    else -> "числа: $monthDays"
                }
                val time = if (timeType == 0) "в ${hm(fixedMinutes)}"
                else "каждые $everyMinutes мин с ${hm(windowStart)} до ${hm(windowEnd)}"
                "$days, $time$tail"
            }
        }
    }

    companion object {
        fun fromJson(o: JSONObject) = Note(
            id = o.getInt("id"),
            title = o.optString("title", o.optString("text").take(40)),
            notifText = o.optString("notifText", ""),
            text = o.optString("text"),
            eventTime = o.getLong("eventTime"),
            mode = o.optInt("mode", 1),
            beforeMinutes = o.optInt("beforeMinutes", 30),
            beforeCount = o.optInt("beforeCount", 1),
            beforeInterval = o.optInt("beforeInterval", 10),
            daysType = o.optInt("daysType", 0),
            weekdays = o.optInt("weekdays", 0),
            monthDays = o.optString("monthDays", ""),
            timeType = o.optInt("timeType", 0),
            fixedMinutes = o.optInt("fixedMinutes", 540),
            everyMinutes = o.optInt("everyMinutes", 120),
            windowStart = o.optInt("windowStart", 540),
            windowEnd = o.optInt("windowEnd", 1260),
            atEvent = o.optBoolean("atEvent", true),
            done = o.optBoolean("done", false)
        )
    }
}

fun hm(min: Int): String = String.format(Locale.getDefault(), "%02d:%02d", min / 60, min % 60)

fun fmtDateTime(t: Long): String =
    SimpleDateFormat("d MMM yyyy, HH:mm", Locale("ru")).format(Date(t))

class NoteStore(ctx: Context) {
    private val prefs = ctx.applicationContext.getSharedPreferences("notes", Context.MODE_PRIVATE)

    fun all(): MutableList<Note> {
        val s = prefs.getString("json", "[]") ?: "[]"
        val arr = JSONArray(s)
        val list = mutableListOf<Note>()
        for (i in 0 until arr.length()) list.add(Note.fromJson(arr.getJSONObject(i)))
        return list
    }

    private fun write(list: List<Note>) {
        val arr = JSONArray()
        list.forEach { arr.put(it.toJson()) }
        prefs.edit().putString("json", arr.toString()).apply()
    }

    fun get(id: Int): Note? = all().firstOrNull { it.id == id }

    fun save(n: Note) {
        val list = all()
        val i = list.indexOfFirst { it.id == n.id }
        if (i >= 0) list[i] = n else list.add(n)
        write(list)
    }

    fun delete(id: Int) = write(all().filter { it.id != id })

    fun nextId(): Int {
        val id = prefs.getInt("nextId", 1)
        prefs.edit().putInt("nextId", id + 1).apply()
        return id
    }
}

fun relativeTime(t: Long): String {
    val d = t - System.currentTimeMillis()
    val m = Math.abs(d) / 60000
    val body = when {
        m < 1 -> return "сейчас"
        m < 60 -> "$m мин"
        m < 1440 -> "${m / 60} ч" + (if (m % 60 > 0) " ${m % 60} мин" else "")
        else -> "${m / 1440} дн" + (if ((m % 1440) / 60 > 0) " ${(m % 1440) / 60} ч" else "")
    }
    return if (d >= 0) "через $body" else "$body назад"
}
