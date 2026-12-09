package com.example.remindernotes

import android.annotation.SuppressLint
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat

object Notifier {
    const val CHANNEL = "reminders"

    fun ensureChannel(ctx: Context) {
        if (Build.VERSION.SDK_INT >= 26) {
            val ch = NotificationChannel(CHANNEL, "Напоминания", NotificationManager.IMPORTANCE_LOW)
            ch.description = "Напоминания о заметках (без звука)"
            ctx.getSystemService(NotificationManager::class.java).createNotificationChannel(ch)
        }
    }

    @SuppressLint("MissingPermission")
    fun show(ctx: Context, n: Note) {
        ensureChannel(ctx)
        val open = PendingIntent.getActivity(
            ctx, n.id, Intent(ctx, MainActivity::class.java),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        val nb = NotificationCompat.Builder(ctx, CHANNEL)
            .setSmallIcon(R.drawable.ic_notif)
            .setContentTitle(n.title)
            .setContentText(if (n.notifText.isBlank()) "Событие: " + fmtDateTime(n.eventTime) else n.notifText)
            .setSubText(fmtDateTime(n.eventTime))
            .setStyle(
                NotificationCompat.BigTextStyle().bigText(
                    if (n.notifText.isBlank()) "Событие: " + fmtDateTime(n.eventTime) else n.notifText
                )
            )
            .setContentIntent(open)
            .setAutoCancel(true)
            .setPriority(NotificationCompat.PRIORITY_LOW)
        try {
            NotificationManagerCompat.from(ctx).notify(n.id, nb.build())
        } catch (_: SecurityException) { }
    }
}

class ReminderReceiver : BroadcastReceiver() {
    override fun onReceive(ctx: Context, intent: Intent) {
        val id = intent.getIntExtra("id", -1)
        val n = NoteStore(ctx).get(id) ?: return
        if (!n.done) Notifier.show(ctx, n)
        Scheduler.schedule(ctx, n) // планируем следующее
    }
}

class BootReceiver : BroadcastReceiver() {
    override fun onReceive(ctx: Context, intent: Intent) {
        Scheduler.scheduleAll(ctx)
    }
}
