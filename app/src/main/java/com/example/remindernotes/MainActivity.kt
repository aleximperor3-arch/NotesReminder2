package com.example.remindernotes

import android.Manifest
import android.app.AlarmManager
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.Paint
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.provider.Settings
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.ArrayAdapter
import android.widget.ListView
import android.widget.TextView
import androidx.appcompat.app.AlertDialog
import androidx.appcompat.app.AppCompatActivity
import com.google.android.material.color.MaterialColors
import com.google.android.material.floatingactionbutton.ExtendedFloatingActionButton

class MainActivity : AppCompatActivity() {
    private lateinit var store: NoteStore
    private lateinit var list: ListView
    private lateinit var empty: View
    private lateinit var tvCount: TextView
    private val notes = mutableListOf<Note>()
    private lateinit var adapter: ArrayAdapter<Note>
    private var askedExact = false

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_main)
        store = NoteStore(this)
        Notifier.ensureChannel(this)

        list = findViewById(R.id.list)
        empty = findViewById(R.id.empty)
        tvCount = findViewById(R.id.tvCount)

        adapter = object : ArrayAdapter<Note>(this, 0, notes) {
            override fun getView(position: Int, convertView: View?, parent: ViewGroup): View {
                val v = convertView ?: LayoutInflater.from(context)
                    .inflate(R.layout.item_note, parent, false)
                val n = getItem(position)!!
                val tvText = v.findViewById<TextView>(R.id.tvText)
                tvText.text = n.title
                tvText.paintFlags = if (n.done) tvText.paintFlags or Paint.STRIKE_THRU_TEXT_FLAG
                else tvText.paintFlags and Paint.STRIKE_THRU_TEXT_FLAG.inv()
                val tvBody = v.findViewById<TextView>(R.id.tvBody)
                tvBody.text = n.text
                tvBody.visibility = if (n.text.isBlank()) View.GONE else View.VISIBLE
                val tvDate = v.findViewById<TextView>(R.id.tvDate)
                val primary = MaterialColors.getColor(v, com.google.android.material.R.attr.colorPrimary)
                val error = MaterialColors.getColor(v, com.google.android.material.R.attr.colorError)
                when {
                    n.done -> { tvDate.text = "✓ Выполнено"; tvDate.setTextColor(primary) }
                    n.eventTime < System.currentTimeMillis() -> {
                        tvDate.text = "⏰ " + fmtDateTime(n.eventTime) + " · " + relativeTime(n.eventTime)
                        tvDate.setTextColor(error)
                    }
                    else -> {
                        tvDate.text = "📅 " + fmtDateTime(n.eventTime) + " · " + relativeTime(n.eventTime)
                        tvDate.setTextColor(primary)
                    }
                }
                v.findViewById<TextView>(R.id.tvSummary).text = "🔔 " + n.summary()
                v.alpha = if (n.done) 0.55f else 1f
                return v
            }
        }
        list.adapter = adapter

        list.setOnItemClickListener { _, _, pos, _ ->
            startActivity(Intent(this, EditActivity::class.java).putExtra("id", notes[pos].id))
        }
        list.setOnItemLongClickListener { _, _, pos, _ ->
            val n = notes[pos]
            val items = arrayOf(if (n.done) "Вернуть в активные" else "Отметить выполненной", "Удалить")
            AlertDialog.Builder(this).setItems(items) { _, which ->
                if (which == 0) {
                    n.done = !n.done
                    store.save(n)
                    Scheduler.schedule(this, n)
                } else {
                    Scheduler.cancel(this, n.id)
                    store.delete(n.id)
                }
                refresh()
            }.show()
            true
        }
        findViewById<ExtendedFloatingActionButton>(R.id.fab).setOnClickListener {
            startActivity(Intent(this, EditActivity::class.java))
        }

        if (Build.VERSION.SDK_INT >= 33 &&
            checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
        ) {
            requestPermissions(arrayOf(Manifest.permission.POST_NOTIFICATIONS), 1)
        }
    }

    override fun onResume() {
        super.onResume()
        refresh()
        checkExactAlarm()
    }

    private fun refresh() {
        notes.clear()
        notes.addAll(store.all().sortedWith(compareBy({ it.done }, { it.eventTime })))
        adapter.notifyDataSetChanged()
        empty.visibility = if (notes.isEmpty()) View.VISIBLE else View.GONE
        val active = notes.count { !it.done }
        tvCount.text = if (notes.isEmpty()) "Всё спокойно" else "Активных: $active · выполнено: ${notes.size - active}"
    }

    private fun checkExactAlarm() {
        if (askedExact || Build.VERSION.SDK_INT < 31) return
        val am = getSystemService(ALARM_SERVICE) as AlarmManager
        if (!am.canScheduleExactAlarms()) {
            askedExact = true
            AlertDialog.Builder(this)
                .setTitle("Точные напоминания")
                .setMessage("Чтобы уведомления приходили вовремя, разрешите приложению «Будильники и напоминания».")
                .setPositiveButton("Открыть настройки") { _, _ ->
                    startActivity(
                        Intent(Settings.ACTION_REQUEST_SCHEDULE_EXACT_ALARM, Uri.parse("package:$packageName"))
                    )
                }
                .setNegativeButton("Позже", null)
                .show()
        }
    }
}
