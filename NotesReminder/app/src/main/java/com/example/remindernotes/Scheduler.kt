package com.example.remindernotes

import android.annotation.SuppressLint
import android.app.AlarmManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.os.Build
import java.util.Calendar

object Scheduler {

    /** Ближайшее время уведомления строго после [after], либо null. */
    fun nextTrigger(n: Note, after: Long): Long? {
        if (n.done || n.mode == 0) return null
        val ev = n.eventTime
        val c = mutableListOf<Long>()
        if (n.atEvent) c.add(ev)

        if (n.mode == 1) {
            val count = n.beforeCount.coerceAtLeast(1)
            val step = n.beforeInterval.coerceAtLeast(1)
            for (k in 0 until count) {
                c.add(ev - n.beforeMinutes * 60_000L + k * step * 60_000L)
            }
        } else {
            val monthSet = n.monthDays.split(",", ";", " ")
                .mapNotNull { it.trim().toIntOrNull() }.toSet()
            val times = mutableListOf<Int>()
            if (n.timeType == 0) times.add(n.fixedMinutes)
            else {
                val step = n.everyMinutes.coerceAtLeast(5)
                var m = n.windowStart
                while (m <= n.windowEnd) { times.add(m); m += step }
            }
            val day = Calendar.getInstance().apply { timeInMillis = after }
            val last = Calendar.getInstance().apply { timeInMillis = ev }
            var guard = 0
            while (guard++ < 800) {
                val dayKey = day.get(Calendar.YEAR) * 1000 + day.get(Calendar.DAY_OF_YEAR)
                val lastKey = last.get(Calendar.YEAR) * 1000 + last.get(Calendar.DAY_OF_YEAR)
                if (dayKey > lastKey) break
                val match = when (n.daysType) {
                    0 -> true
                    1 -> {
                        val idx = (day.get(Calendar.DAY_OF_WEEK) + 5) % 7 // Пн = 0
                        n.weekdays and (1 shl idx) != 0
                    }
                    else -> day.get(Calendar.DAY_OF_MONTH) in monthSet
                }
                if (match) {
                    for (m in times) {
                        val t = (day.clone() as Calendar).apply {
                            set(Calendar.HOUR_OF_DAY, m / 60); set(Calendar.MINUTE, m % 60)
                            set(Calendar.SECOND, 0); set(Calendar.MILLISECOND, 0)
                        }.timeInMillis
                        if (t > after && t <= ev) c.add(t)
                    }
                    // если уже нашли что-то в этот день — дальше искать не нужно
                    if (c.any { it > after }) break
                }
                day.add(Calendar.DAY_OF_YEAR, 1)
            }
        }
        return c.filter { it > after }.minOrNull()
    }

    private fun pending(ctx: Context, id: Int): PendingIntent {
        val i = Intent(ctx, ReminderReceiver::class.java).putExtra("id", id)
        return PendingIntent.getBroadcast(
            ctx, id, i, PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
    }

    fun cancel(ctx: Context, id: Int) {
        val am = ctx.getSystemService(Context.ALARM_SERVICE) as AlarmManager
        am.cancel(pending(ctx, id))
    }

    @SuppressLint("ScheduleExactAlarm")
    fun schedule(ctx: Context, n: Note) {
        val am = ctx.getSystemService(Context.ALARM_SERVICE) as AlarmManager
        val pi = pending(ctx, n.id)
        am.cancel(pi)
        val t = nextTrigger(n, System.currentTimeMillis()) ?: return
        val exactOk = Build.VERSION.SDK_INT < 31 || am.canScheduleExactAlarms()
        if (exactOk) am.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, t, pi)
        else am.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, t, pi)
    }

    fun scheduleAll(ctx: Context) {
        NoteStore(ctx).all().forEach { schedule(ctx, it) }
    }
}
