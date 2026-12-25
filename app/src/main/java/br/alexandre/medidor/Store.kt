package br.alexandre.medidor

import android.content.Context
import org.json.JSONArray
import org.json.JSONObject

data class Entry(val ts: Long, val score: Double, val f: Map<String, String>, val note: String)

// key, label, options — same as the web Medidor
val FACTORS: List<Triple<String, String, List<String>>> = listOf(
    Triple("fazendo", "Fazendo", listOf("Trabalhando", "Jogando", "Conversando", "Assistindo")),
    Triple("postura", "Postura", listOf("Deitado", "Sentado", "Sentado com a postura correta", "Em pé", "Andando")),
    Triple("sorriso", "Expressão", listOf("Sem sorrir", "Sorrindo de leve", "Lápis na boca", "Sorrindo", "Rindo")),
    Triple("companhia", "Companhia", listOf("Sozinho", "Ambiente com pessoas", "Com pessoas de quem gosto")),
    Triple("tela", "Tela", listOf("Sem tela", "No celular", "Computador / TV")),
    Triple("mente", "Pensando em algo diferente da atividade?", listOf("Não", "Sim")),
)

object Store {
    private fun prefs(c: Context) = c.getSharedPreferences("medidor", Context.MODE_PRIVATE)

    fun entries(c: Context): List<Entry> {
        val arr = try {
            JSONArray(prefs(c).getString("entries", "[]"))
        } catch (e: Exception) {
            JSONArray()
        }
        val out = ArrayList<Entry>()
        for (i in 0 until arr.length()) {
            val o = arr.optJSONObject(i) ?: continue
            val fo = o.optJSONObject("f") ?: JSONObject()
            val m = HashMap<String, String>()
            val keys = fo.keys()
            while (keys.hasNext()) {
                val k = keys.next()
                m[k] = fo.optString(k, "")
            }
            out.add(Entry(o.optLong("ts"), o.optDouble("score"), m, o.optString("note", "")))
        }
        return out.sortedBy { it.ts }
    }

    private fun saveAll(c: Context, list: List<Entry>) {
        val arr = JSONArray()
        list.forEach { e ->
            val o = JSONObject()
            o.put("ts", e.ts)
            o.put("score", e.score)
            val fo = JSONObject()
            e.f.forEach { (k, v) -> fo.put(k, v) }
            o.put("f", fo)
            o.put("note", e.note)
            arr.put(o)
        }
        prefs(c).edit().putString("entries", arr.toString()).commit()
    }

    fun add(c: Context, e: Entry) = saveAll(c, entries(c) + e)
    fun remove(c: Context, ts: Long) = saveAll(c, entries(c).filter { it.ts != ts })

    fun interval(c: Context) = prefs(c).getInt("interval", 15)
    fun setInterval(c: Context, v: Int) = prefs(c).edit().putInt("interval", v).apply()
    fun startHour(c: Context) = prefs(c).getInt("start", 6)
    fun setStartHour(c: Context, v: Int) = prefs(c).edit().putInt("start", v).apply()
    fun endHour(c: Context) = prefs(c).getInt("end", 22)
    fun setEndHour(c: Context, v: Int) = prefs(c).edit().putInt("end", v).apply()
    fun enabled(c: Context) = prefs(c).getBoolean("enabled", true)
    fun setEnabled(c: Context, v: Boolean) = prefs(c).edit().putBoolean("enabled", v).apply()
    fun next(c: Context) = prefs(c).getLong("next", 0L)
    fun setNext(c: Context, v: Long) = prefs(c).edit().putLong("next", v).apply()
    fun buzzing(c: Context) = prefs(c).getBoolean("buzzing", false)
    fun setBuzzing(c: Context, v: Boolean) = prefs(c).edit().putBoolean("buzzing", v).commit()
    fun error(c: Context) = prefs(c).getString("error", "") ?: ""
    fun setError(c: Context, v: String) = prefs(c).edit().putString("error", v).apply()
}
