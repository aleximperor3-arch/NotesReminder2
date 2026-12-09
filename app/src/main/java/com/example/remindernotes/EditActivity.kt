package com.example.remindernotes

import android.app.DatePickerDialog
import android.app.TimePickerDialog
import android.os.Bundle
import android.view.View
import android.widget.Button
import android.widget.CheckBox
import android.widget.EditText
import android.widget.RadioButton
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import com.google.android.material.chip.Chip
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Locale

class EditActivity : AppCompatActivity() {
    private lateinit var store: NoteStore
    private lateinit var note: Note
    private val ev = Calendar.getInstance()

    private lateinit var etTitle: EditText
    private lateinit var etNotifText: EditText
    private lateinit var etText: EditText
    private lateinit var btnDate: Button
    private lateinit var btnTime: Button
    private lateinit var rbNone: RadioButton
    private lateinit var rbBefore: RadioButton
    private lateinit var rbPeriod: RadioButton
    private lateinit var panelBefore: View
    private lateinit var panelPeriod: View
    private lateinit var etBeforeMin: EditText
    private lateinit var etBeforeCount: EditText
    private lateinit var etBeforeInterval: EditText
    private lateinit var rbDaysEvery: RadioButton
    private lateinit var rbDaysWeek: RadioButton
    private lateinit var rbDaysMonth: RadioButton
    private lateinit var chipsWeek: View
    private lateinit var chips: List<Chip>
    private lateinit var etMonthDays: EditText
    private lateinit var rbTimeFixed: RadioButton
    private lateinit var rbTimePeriodic: RadioButton
    private lateinit var btnFixed: Button
    private lateinit var panelPeriodic: View
    private lateinit var etEvery: EditText
    private lateinit var btnWinStart: Button
    private lateinit var btnWinEnd: Button
    private lateinit var cbAtEvent: CheckBox

    private var fixedMin = 540
    private var winStart = 540
    private var winEnd = 1260

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_edit)
        store = NoteStore(this)

        val id = intent.getIntExtra("id", -1)
        val existing = if (id >= 0) store.get(id) else null
        val toolbar = findViewById<com.google.android.material.appbar.MaterialToolbar>(R.id.toolbar)
        toolbar.title = if (existing == null) "Новая заметка" else "Редактирование"
        toolbar.setNavigationOnClickListener { finish() }
        note = existing ?: Note(
            id = store.nextId(),
            eventTime = System.currentTimeMillis() + 2 * 3600_000L
        )

        etTitle = findViewById(R.id.etTitle)
        etNotifText = findViewById(R.id.etNotifText)
        etText = findViewById(R.id.etText)
        btnDate = findViewById(R.id.btnDate)
        btnTime = findViewById(R.id.btnTime)
        rbNone = findViewById(R.id.rbNone)
        rbBefore = findViewById(R.id.rbBefore)
        rbPeriod = findViewById(R.id.rbPeriod)
        panelBefore = findViewById(R.id.panelBefore)
        panelPeriod = findViewById(R.id.panelPeriod)
        etBeforeMin = findViewById(R.id.etBeforeMin)
        etBeforeCount = findViewById(R.id.etBeforeCount)
        etBeforeInterval = findViewById(R.id.etBeforeInterval)
        rbDaysEvery = findViewById(R.id.rbDaysEvery)
        rbDaysWeek = findViewById(R.id.rbDaysWeek)
        rbDaysMonth = findViewById(R.id.rbDaysMonth)
        chipsWeek = findViewById(R.id.chipsWeek)
        chips = listOf(
            R.id.chipMon, R.id.chipTue, R.id.chipWed, R.id.chipThu,
            R.id.chipFri, R.id.chipSat, R.id.chipSun
        ).map { findViewById<Chip>(it) }
        etMonthDays = findViewById(R.id.etMonthDays)
        rbTimeFixed = findViewById(R.id.rbTimeFixed)
        rbTimePeriodic = findViewById(R.id.rbTimePeriodic)
        btnFixed = findViewById(R.id.btnFixed)
        panelPeriodic = findViewById(R.id.panelPeriodic)
        etEvery = findViewById(R.id.etEvery)
        btnWinStart = findViewById(R.id.btnWinStart)
        btnWinEnd = findViewById(R.id.btnWinEnd)
        cbAtEvent = findViewById(R.id.cbAtEvent)

        // заполнить поля
        etTitle.setText(note.title)
        etNotifText.setText(note.notifText)
        etText.setText(note.text)
        ev.timeInMillis = note.eventTime
        when (note.mode) { 0 -> rbNone.isChecked = true; 1 -> rbBefore.isChecked = true; else -> rbPeriod.isChecked = true }
        etBeforeMin.setText(note.beforeMinutes.toString())
        etBeforeCount.setText(note.beforeCount.toString())
        etBeforeInterval.setText(note.beforeInterval.toString())
        when (note.daysType) { 0 -> rbDaysEvery.isChecked = true; 1 -> rbDaysWeek.isChecked = true; else -> rbDaysMonth.isChecked = true }
        chips.forEachIndexed { i, c -> c.isChecked = note.weekdays and (1 shl i) != 0 }
        etMonthDays.setText(note.monthDays)
        if (note.timeType == 0) rbTimeFixed.isChecked = true else rbTimePeriodic.isChecked = true
        fixedMin = note.fixedMinutes; winStart = note.windowStart; winEnd = note.windowEnd
        etEvery.setText(note.everyMinutes.toString())
        cbAtEvent.isChecked = note.atEvent

        updateButtons()
        updatePanels()

        val upd = View.OnClickListener { updatePanels() }
        listOf(rbNone, rbBefore, rbPeriod, rbDaysEvery, rbDaysWeek, rbDaysMonth, rbTimeFixed, rbTimePeriodic)
            .forEach { it.setOnClickListener(upd) }

        btnDate.setOnClickListener {
            DatePickerDialog(this, { _, y, m, d ->
                ev.set(y, m, d); updateButtons()
            }, ev.get(Calendar.YEAR), ev.get(Calendar.MONTH), ev.get(Calendar.DAY_OF_MONTH)).show()
        }
        btnTime.setOnClickListener {
            TimePickerDialog(this, { _, h, m ->
                ev.set(Calendar.HOUR_OF_DAY, h); ev.set(Calendar.MINUTE, m); updateButtons()
            }, ev.get(Calendar.HOUR_OF_DAY), ev.get(Calendar.MINUTE), true).show()
        }
        btnFixed.setOnClickListener { pickTime(fixedMin) { fixedMin = it; updateButtons() } }
        btnWinStart.setOnClickListener { pickTime(winStart) { winStart = it; updateButtons() } }
        btnWinEnd.setOnClickListener { pickTime(winEnd) { winEnd = it; updateButtons() } }
        findViewById<Button>(R.id.btnSave).setOnClickListener { save() }
    }

    private fun pickTime(init: Int, cb: (Int) -> Unit) {
        TimePickerDialog(this, { _, h, m -> cb(h * 60 + m) }, init / 60, init % 60, true).show()
    }

    private fun updateButtons() {
        ev.set(Calendar.SECOND, 0); ev.set(Calendar.MILLISECOND, 0)
        btnDate.text = "📅 " + SimpleDateFormat("d MMM yyyy", Locale("ru")).format(ev.time)
        btnTime.text = "🕒 " + hm(ev.get(Calendar.HOUR_OF_DAY) * 60 + ev.get(Calendar.MINUTE))
        btnFixed.text = "🕒 Время: " + hm(fixedMin)
        btnWinStart.text = "С " + hm(winStart)
        btnWinEnd.text = "До " + hm(winEnd)
    }

    private fun updatePanels() {
        panelBefore.visibility = if (rbBefore.isChecked) View.VISIBLE else View.GONE
        panelPeriod.visibility = if (rbPeriod.isChecked) View.VISIBLE else View.GONE
        chipsWeek.visibility = if (rbDaysWeek.isChecked) View.VISIBLE else View.GONE
        etMonthDays.visibility = if (rbDaysMonth.isChecked) View.VISIBLE else View.GONE
        btnFixed.visibility = if (rbTimeFixed.isChecked) View.VISIBLE else View.GONE
        panelPeriodic.visibility = if (rbTimePeriodic.isChecked) View.VISIBLE else View.GONE
        cbAtEvent.visibility = if (rbNone.isChecked) View.GONE else View.VISIBLE
    }

    private fun num(e: EditText, def: Int) = e.text.toString().trim().toIntOrNull() ?: def

    private fun save() {
        val title = etTitle.text.toString().trim()
        if (title.isEmpty()) { toast("Введите название заметки"); return }

        note.title = title
        note.notifText = etNotifText.text.toString().trim()
        note.text = etText.text.toString().trim()
        note.eventTime = ev.timeInMillis
        note.mode = if (rbNone.isChecked) 0 else if (rbBefore.isChecked) 1 else 2
        note.beforeMinutes = num(etBeforeMin, 30).coerceAtLeast(0)
        note.beforeCount = num(etBeforeCount, 1).coerceIn(1, 100)
        note.beforeInterval = num(etBeforeInterval, 10).coerceAtLeast(1)
        note.daysType = if (rbDaysEvery.isChecked) 0 else if (rbDaysWeek.isChecked) 1 else 2
        var mask = 0
        chips.forEachIndexed { i, c -> if (c.isChecked) mask = mask or (1 shl i) }
        note.weekdays = mask
        note.monthDays = etMonthDays.text.toString().trim()
        note.timeType = if (rbTimeFixed.isChecked) 0 else 1
        note.fixedMinutes = fixedMin
        note.everyMinutes = num(etEvery, 120).coerceAtLeast(5)
        note.windowStart = winStart
        note.windowEnd = winEnd
        note.atEvent = cbAtEvent.isChecked
        note.done = false

        if (note.mode == 2) {
            if (note.daysType == 1 && note.weekdays == 0) { toast("Выберите хотя бы один день недели"); return }
            if (note.daysType == 2 && note.monthDays.isEmpty()) { toast("Укажите числа месяца"); return }
            if (note.timeType == 1 && note.windowEnd < note.windowStart) { toast("Конец периода раньше начала"); return }
        }

        store.save(note)
        Scheduler.schedule(this, note)

        val next = Scheduler.nextTrigger(note, System.currentTimeMillis())
        toast(if (note.mode == 0) "Сохранено" else if (next == null) "Сохранено, но напоминаний в будущем нет" else "Сохранено. Ближайшее: " + fmtDateTime(next))
        finish()
    }

    private fun toast(s: String) = Toast.makeText(this, s, Toast.LENGTH_LONG).show()
}
