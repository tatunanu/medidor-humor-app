package br.alexandre.medidor

import android.Manifest
import android.app.Activity
import android.app.AlarmManager
import android.app.AlertDialog
import android.app.NotificationManager
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.Color
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.os.PowerManager
import android.provider.Settings
import android.text.InputType
import android.view.View
import android.view.ViewGroup.LayoutParams.MATCH_PARENT
import android.view.ViewGroup.LayoutParams.WRAP_CONTENT
import android.widget.AdapterView
import android.widget.ArrayAdapter
import android.widget.Button
import android.widget.EditText
import android.widget.HorizontalScrollView
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.Spinner
import android.widget.Switch
import android.widget.TextView
import android.widget.Toast
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

class MainActivity : Activity() {
    private val br = Locale("pt", "BR")
    private val accent = Color.parseColor("#2B5F8A")
    private val ink = Color.parseColor("#17212B")
    private val gray = Color.parseColor("#5B6976")
    private val line = Color.parseColor("#C9D2DA")

    private val sel = HashMap<String, String>()
    private val chipViews = HashMap<String, MutableList<TextView>>()
    private lateinit var scoreEt: EditText
    private lateinit var noteEt: EditText
    private lateinit var deltaTv: TextView
    private lateinit var status: TextView
    private lateinit var extras: LinearLayout
    private lateinit var hist: LinearLayout
    private lateinit var chart: TodayChart
    private lateinit var todayInfo: TextView

    private fun dp(v: Int) = (v * resources.displayMetrics.density).toInt()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        if (Build.VERSION.SDK_INT >= 27) {
            setShowWhenLocked(true)
            setTurnScreenOn(true)
        }
        if (Build.VERSION.SDK_INT >= 33 &&
            checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
        ) {
            requestPermissions(arrayOf(Manifest.permission.POST_NOTIFICATIONS), 1)
        }
        Notif.channel(this)
        setContentView(build())
        prefill()
    }

    override fun onResume() {
        super.onResume()
        if (Store.buzzing(this)) {
            try {
                startForegroundService(Intent(this, BuzzService::class.java))
            } catch (e: Exception) {
                Store.setError(this, "abrir: " + e.javaClass.simpleName + " " + (e.message ?: ""))
            }
        } else {
            Scheduler.schedule(this)
        }
        refresh()
    }

    /* ---------- Layout ---------- */
    private fun build(): View {
        val sv = ScrollView(this)
        sv.setBackgroundColor(Color.WHITE)
        val root = LinearLayout(this)
        root.orientation = LinearLayout.VERTICAL
        root.setPadding(dp(18), dp(28), dp(18), dp(48))
        sv.addView(root)

        root.addView(TextView(this).apply {
            text = "Medidor de Humor"
            textSize = 26f
            setTypeface(null, Typeface.BOLD)
            setTextColor(ink)
        })
        status = TextView(this).apply {
            textSize = 15f
            setPadding(0, dp(6), 0, dp(8))
        }
        root.addView(status)

        root.addView(label("Como você está agora? (0 a 10)"))
        scoreEt = EditText(this).apply {
            inputType = InputType.TYPE_CLASS_NUMBER or InputType.TYPE_NUMBER_FLAG_DECIMAL
            keyListener = android.text.method.DigitsKeyListener.getInstance("0123456789.,")
            hint = "ex.: 7,25"
            textSize = 30f
            typeface = Typeface.MONOSPACE
            setTextColor(ink)
        }
        root.addView(scoreEt)
        deltaTv = TextView(this).apply {
            textSize = 15f
            setTextColor(gray)
            setPadding(dp(4), dp(2), 0, 0)
        }
        root.addView(deltaTv)
        scoreEt.addTextChangedListener(object : android.text.TextWatcher {
            override fun beforeTextChanged(t: CharSequence?, a: Int, b: Int, c: Int) {}
            override fun onTextChanged(t: CharSequence?, a: Int, b: Int, c: Int) {}
            override fun afterTextChanged(e: android.text.Editable?) { showDelta() }
        })

        FACTORS.forEach { (key, lab, opts) ->
            root.addView(label(lab))
            root.addView(chips(key, opts))
        }

        root.addView(label("Nota escrita (opcional)"))
        noteEt = EditText(this).apply {
            hint = "Ex.: depois da reunião"
            inputType = InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_FLAG_CAP_SENTENCES
            setTextColor(ink)
        }
        root.addView(noteEt)

        val saveBtn = Button(this).apply {
            text = "Salvar registro"
            isAllCaps = false
            textSize = 18f
            setTextColor(Color.WHITE)
            background = round(accent)
            setPadding(0, dp(14), 0, dp(14))
            setOnClickListener { save() }
        }
        root.addView(saveBtn, LinearLayout.LayoutParams(MATCH_PARENT, WRAP_CONTENT).apply { topMargin = dp(18) })
        root.addView(TextView(this).apply {
            text = "As opções já vêm preenchidas com o último registro. A nota começa em branco: dê a sua do zero e veja embaixo dela a comparação com a anterior."
            textSize = 13f
            setTextColor(gray)
            setPadding(0, dp(8), 0, 0)
        })

        root.addView(section("Hoje"))
        todayInfo = TextView(this).apply {
            textSize = 14f
            setTextColor(gray)
            setPadding(0, 0, 0, dp(6))
        }
        root.addView(todayInfo)
        chart = TodayChart(this)
        root.addView(chart)
        root.addView(TextView(this).apply {
            text = "Pinça para aproximar (de lado ou para cima), arraste para mover e toque duas vezes para voltar."
            textSize = 12f
            setTextColor(gray)
            setPadding(0, dp(4), 0, 0)
        })

        root.addView(section("Lembretes"))
        root.addView(Switch(this).apply {
            text = "Lembretes ligados"
            textSize = 16f
            setTextColor(ink)
            isChecked = Store.enabled(this@MainActivity)
            setOnCheckedChangeListener { _, on ->
                Store.setEnabled(this@MainActivity, on)
                if (!on) stopBuzz()
                Scheduler.schedule(this@MainActivity)
                refresh()
            }
        })
        root.addView(row("A cada (minutos)", spinner(listOf(10, 15, 20, 30, 60), Store.interval(this)) { v ->
            Store.setInterval(this, v); afterSettings()
        }))
        root.addView(row("Começa às (hora)", spinner((0..23).toList(), Store.startHour(this)) { v ->
            Store.setStartHour(this, v); afterSettings()
        }))
        root.addView(row("Termina às (hora)", spinner((0..23).toList(), Store.endHour(this)) { v ->
            Store.setEndHour(this, v); afterSettings()
        }))
        root.addView(TextView(this).apply {
            text = "Toca nos horários cheios do relógio: com 15 minutos, às :00, :15, :30 e :45."
            textSize = 13f
            setTextColor(gray)
        })
        extras = LinearLayout(this)
        extras.orientation = LinearLayout.VERTICAL
        root.addView(extras)
        root.addView(plainButton("Testar: vibrar daqui a 10 segundos") {
            Store.setEnabled(this, true)
            Scheduler.testIn(this, 10_000L)
            Toast.makeText(this, "Bloqueie a tela e espere 10 segundos. Para parar, salve um registro.", Toast.LENGTH_LONG).show()
            refresh()
        })

        root.addView(section("Histórico"))
        root.addView(plainButton("Exportar registros (CSV)") { export() })
        root.addView(TextView(this).apply {
            text = "Toque e segure um registro para excluir."
            textSize = 13f
            setTextColor(gray)
        })
        hist = LinearLayout(this)
        hist.orientation = LinearLayout.VERTICAL
        root.addView(hist)
        return sv
    }

    private fun afterSettings() {
        if (!Store.buzzing(this)) Scheduler.schedule(this)
        refresh()
    }

    private fun label(t: String) = TextView(this).apply {
        text = t
        textSize = 13f
        setTextColor(gray)
        setTypeface(null, Typeface.BOLD)
        setPadding(0, dp(16), 0, dp(6))
    }

    private fun section(t: String) = TextView(this).apply {
        text = t
        textSize = 20f
        setTextColor(ink)
        setTypeface(null, Typeface.BOLD)
        setPadding(0, dp(32), 0, dp(8))
    }

    private fun plainButton(t: String, onClick: () -> Unit) = Button(this).apply {
        text = t
        isAllCaps = false
        setOnClickListener { onClick() }
    }

    private fun row(t: String, v: View): View {
        val ll = LinearLayout(this)
        ll.orientation = LinearLayout.HORIZONTAL
        ll.setPadding(0, dp(6), 0, dp(6))
        ll.addView(TextView(this).apply {
            text = t
            textSize = 16f
            setTextColor(ink)
        }, LinearLayout.LayoutParams(0, WRAP_CONTENT, 1f))
        ll.addView(v)
        return ll
    }

    private fun spinner(values: List<Int>, cur: Int, onPick: (Int) -> Unit): Spinner {
        val sp = Spinner(this)
        sp.adapter = ArrayAdapter(this, android.R.layout.simple_spinner_dropdown_item, values.map { it.toString() })
        val idx = values.indexOf(cur)
        if (idx >= 0) sp.setSelection(idx)
        sp.onItemSelectedListener = object : AdapterView.OnItemSelectedListener {
            override fun onItemSelected(p: AdapterView<*>?, v: View?, pos: Int, id: Long) {
                onPick(values[pos])
            }

            override fun onNothingSelected(p: AdapterView<*>?) {}
        }
        return sp
    }

    private fun round(fill: Int, stroke: Int = fill) = GradientDrawable().apply {
        cornerRadius = dp(10).toFloat()
        setColor(fill)
        setStroke(dp(1), stroke)
    }

    private fun chips(key: String, opts: List<String>): View {
        val hs = HorizontalScrollView(this)
        hs.isHorizontalScrollBarEnabled = false
        val ll = LinearLayout(this)
        ll.orientation = LinearLayout.HORIZONTAL
        hs.addView(ll)
        val list = ArrayList<TextView>()
        opts.forEach { o ->
            val tv = TextView(this)
            tv.text = o
            tv.textSize = 15f
            tv.tag = o
            tv.setPadding(dp(12), dp(9), dp(12), dp(9))
            tv.setOnClickListener {
                if (sel[key] == o) sel.remove(key) else sel[key] = o
                paintChips(key)
            }
            ll.addView(tv, LinearLayout.LayoutParams(WRAP_CONTENT, WRAP_CONTENT).apply { rightMargin = dp(6) })
            list.add(tv)
        }
        chipViews[key] = list
        paintChips(key)
        return hs
    }

    private fun paintChips(key: String) {
        chipViews[key]?.forEach { tv ->
            val on = sel[key] == tv.tag
            tv.background = round(if (on) accent else Color.TRANSPARENT, if (on) accent else line)
            tv.setTextColor(if (on) Color.WHITE else ink)
        }
    }

    /* ---------- Data ---------- */
    private fun fmt(v: Double): String =
        String.format(br, "%.4f", v).trimEnd('0').trimEnd(',')

    private fun prefill() {
        val last = Store.entries(this).lastOrNull() ?: return
        sel.clear()
        last.f.forEach { (k, v) -> if (FACTORS.any { it.first == k }) sel[k] = v }
        chipViews.keys.forEach { paintChips(it) }
    }

    private fun parseScore(): Double? {
        val s = scoreEt.text.toString().trim().replace(',', '.')
        if (!Regex("^\\d{1,2}(\\.\\d{1,4})?$").matches(s)) return null
        val v = s.toDouble()
        return if (v in 0.0..10.0) v else null
    }

    // After you type, shows how the new score compares with the last one.
    private fun showDelta() {
        val last = Store.entries(this).lastOrNull()
        if (last == null) { deltaTv.text = ""; return }
        val ref = fmt(last.score) + " às " + SimpleDateFormat("HH:mm", br).format(Date(last.ts))
        val v = parseScore()
        if (v == null) {
            deltaTv.text = "Dê a nota para ver a comparação com o último registro."
            deltaTv.setTextColor(gray)
            return
        }
        val d = Math.round((v - last.score) * 10000) / 10000.0
        when {
            d > 0 -> { deltaTv.text = "↑ +" + fmt(d) + " desde o último (" + ref + ")"; deltaTv.setTextColor(Color.parseColor("#1D8566")) }
            d < 0 -> { deltaTv.text = "↓ −" + fmt(-d) + " desde o último (" + ref + ")"; deltaTv.setTextColor(Color.parseColor("#BF3F38")) }
            else -> { deltaTv.text = "= igual ao último (" + ref + ")"; deltaTv.setTextColor(gray) }
        }
    }

    private fun save() {
        val s = scoreEt.text.toString().trim().replace(',', '.')
        val v = if (Regex("^\\d{1,2}(\\.\\d{1,4})?$").matches(s)) s.toDouble() else -1.0
        if (v < 0 || v > 10) {
            scoreEt.error = "Digite um número de 0 a 10, com até 4 casas decimais"
            scoreEt.requestFocus()
            return
        }
        Store.add(this, Entry(System.currentTimeMillis(), v, HashMap(sel), noteEt.text.toString().trim()))
        noteEt.setText("")
        scoreEt.setText("")
        stopBuzz()
        Scheduler.schedule(this)
        Toast.makeText(this, "Registro salvo: " + fmt(v), Toast.LENGTH_SHORT).show()
        refresh()
    }

    private fun stopBuzz() {
        Store.setBuzzing(this, false)
        Store.setError(this, "")
        stopService(Intent(this, BuzzService::class.java))
        getSystemService(NotificationManager::class.java).cancel(Notif.ID)
    }

    private fun sameDay(a: Long, b: Long): Boolean {
        val f = SimpleDateFormat("yyyyMMdd", br)
        return f.format(Date(a)) == f.format(Date(b))
    }

    private fun refresh() {
        val buzzing = Store.buzzing(this)
        showDelta()
        status.text = when {
            buzzing -> "Vibrando: salve um registro para parar."
            !Store.enabled(this) -> "Lembretes desligados."
            else -> {
                val n = Store.next(this)
                if (n <= 0L) ""
                else if (sameDay(n, System.currentTimeMillis())) "Próximo lembrete: hoje às " + SimpleDateFormat("HH:mm", br).format(Date(n))
                else "Próximo lembrete: " + SimpleDateFormat("dd/MM 'às' HH:mm", br).format(Date(n))
            }
        }
        val err = Store.error(this)
        if (err.isNotEmpty()) status.text = status.text.toString() + "\n\nÚltimo erro: " + err
        status.setTextColor(if (buzzing) Color.parseColor("#BF3F38") else gray)

        extras.removeAllViews()
        val pm = getSystemService(PowerManager::class.java)
        if (!pm.isIgnoringBatteryOptimizations(packageName)) {
            extras.addView(plainButton("Tirar o app da economia de bateria (recomendado)") {
                tryOpen(Intent(Settings.ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS, Uri.parse("package:$packageName")))
            })
        }
        val am = getSystemService(AlarmManager::class.java)
        if (Build.VERSION.SDK_INT >= 31 && !am.canScheduleExactAlarms()) {
            extras.addView(plainButton("Permitir alarmes no horário exato") {
                tryOpen(Intent(Settings.ACTION_REQUEST_SCHEDULE_EXACT_ALARM, Uri.parse("package:$packageName")))
            })
        }
        if (Build.VERSION.SDK_INT >= 34 && !getSystemService(NotificationManager::class.java).canUseFullScreenIntent()) {
            extras.addView(plainButton("Permitir abrir por cima da tela bloqueada") {
                tryOpen(Intent(Settings.ACTION_MANAGE_APP_USE_FULL_SCREEN_INTENT, Uri.parse("package:$packageName")))
            })
        }
        if (Build.VERSION.SDK_INT >= 33 &&
            checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
        ) {
            extras.addView(plainButton("Permitir notificações") {
                requestPermissions(arrayOf(Manifest.permission.POST_NOTIFICATIONS), 1)
            })
        }

        val now = System.currentTimeMillis()
        val today = Store.entries(this).filter { sameDay(it.ts, now) }
        chart.startHour = Store.startHour(this)
        chart.endHour = Store.endHour(this)
        chart.points = today.map { Pair(it.ts, it.score) }
        todayInfo.text = if (today.isEmpty()) "Seus registros de hoje aparecem aqui."
        else today.size.toString() + (if (today.size == 1) " registro" else " registros") +
            " · média " + fmt(today.map { it.score }.average()) +
            " · de " + fmt(today.minOf { it.score }) + " a " + fmt(today.maxOf { it.score })

        hist.removeAllViews()
        val es = Store.entries(this).reversed().take(50)
        if (es.isEmpty()) {
            hist.addView(TextView(this).apply {
                text = "Nenhum registro ainda."
                setTextColor(gray)
                setPadding(0, dp(10), 0, 0)
            })
        }
        val dfh = SimpleDateFormat("dd/MM HH:mm", br)
        es.forEach { e ->
            val tags = FACTORS.mapNotNull { e.f[it.first] }.joinToString(" · ")
            hist.addView(TextView(this).apply {
                text = dfh.format(Date(e.ts)) + "   " + fmt(e.score) +
                    (if (tags.isNotEmpty()) "\n" + tags else "") +
                    (if (e.note.isNotEmpty()) "\n“" + e.note + "”" else "")
                textSize = 14f
                setTextColor(ink)
                setPadding(0, dp(10), 0, dp(10))
                setOnLongClickListener {
                    confirmDelete(e)
                    true
                }
            })
        }
    }

    private fun tryOpen(i: Intent) {
        try {
            startActivity(i)
        } catch (e: Exception) {
            Toast.makeText(this, "Não deu para abrir essa configuração.", Toast.LENGTH_SHORT).show()
        }
    }

    private fun confirmDelete(e: Entry) {
        AlertDialog.Builder(this)
            .setMessage("Excluir o registro de " + SimpleDateFormat("dd/MM 'às' HH:mm", br).format(Date(e.ts)) + "?")
            .setPositiveButton("Excluir") { _, _ ->
                Store.remove(this, e.ts)
                if (!Store.buzzing(this)) Scheduler.schedule(this)
                refresh()
            }
            .setNegativeButton("Cancelar", null)
            .show()
    }

    private fun export() {
        val df = SimpleDateFormat("yyyy-MM-dd HH:mm", Locale.US)
        val sb = StringBuilder()
        sb.append("quando;nota;").append(FACTORS.joinToString(";") { it.second }).append(";nota escrita\n")
        Store.entries(this).forEach { e ->
            sb.append(df.format(Date(e.ts))).append(';')
                .append(fmt(e.score)).append(';')
                .append(FACTORS.joinToString(";") { e.f[it.first] ?: "" }).append(';')
                .append(e.note.replace(";", ",").replace("\n", " ")).append('\n')
        }
        val send = Intent(Intent.ACTION_SEND).apply {
            type = "text/plain"
            putExtra(Intent.EXTRA_SUBJECT, "Medidor de Humor")
            putExtra(Intent.EXTRA_TEXT, sb.toString())
        }
        startActivity(Intent.createChooser(send, "Exportar registros"))
    }
}
