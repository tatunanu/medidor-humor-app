package br.alexandre.medidor

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.os.Build
import java.util.Calendar

object Scheduler {
    private fun alarmPi(c: Context): PendingIntent =
        PendingIntent.getBroadcast(
            c, 1, Intent(c, AlarmReceiver::class.java),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

    // Moves a time into the active hours (start..end); outside them, to the next start.
    private fun window(c: Context, t: Long): Long {
        val sh = Store.startHour(c)
        val eh = Store.endHour(c)
        if (eh <= sh) return t
        val cal = Calendar.getInstance()
        cal.timeInMillis = t
        cal.set(Calendar.HOUR_OF_DAY, 0)
        cal.set(Calendar.MINUTE, 0)
        cal.set(Calendar.SECOND, 0)
        cal.set(Calendar.MILLISECOND, 0)
        val start = cal.timeInMillis + sh * 3_600_000L
        val end = cal.timeInMillis + eh * 3_600_000L
        return when {
            t < start -> start
            t <= end -> t
            else -> {
                cal.add(Calendar.DAY_OF_MONTH, 1)
                cal.timeInMillis + sh * 3_600_000L
            }
        }
    }

    // First clock slot strictly after `from`: with 15 min, the next :00, :15, :30 or :45.
    private fun nextSlot(c: Context, from: Long): Long {
        val iv = Store.interval(c)
        val cal = Calendar.getInstance()
        cal.timeInMillis = from
        val m = cal.get(Calendar.HOUR_OF_DAY) * 60 + cal.get(Calendar.MINUTE)
        cal.set(Calendar.HOUR_OF_DAY, 0)
        cal.set(Calendar.MINUTE, 0)
        cal.set(Calendar.SECOND, 0)
        cal.set(Calendar.MILLISECOND, 0)
        val next = (m / iv + 1) * iv
        return cal.timeInMillis + next * 60_000L
    }

    // Next reminder = next fixed clock slot, inside the active hours.
    fun schedule(c: Context) {
        val am = c.getSystemService(AlarmManager::class.java)
        val pi = alarmPi(c)
        am.cancel(pi)
        if (!Store.enabled(c)) {
            Store.setNext(c, 0L)
            return
        }
        val now = System.currentTimeMillis()
        val t = window(c, nextSlot(c, now))
        set(c, t)
    }

    // For testing: ring once in a few seconds.
    fun testIn(c: Context, ms: Long) = set(c, System.currentTimeMillis() + ms)

    private fun set(c: Context, t: Long) {
        val am = c.getSystemService(AlarmManager::class.java)
        val pi = alarmPi(c)
        val exact = Build.VERSION.SDK_INT < 31 || am.canScheduleExactAlarms()
        if (exact) {
            am.setAlarmClock(AlarmManager.AlarmClockInfo(t, Notif.openPi(c)), pi)
        } else {
            am.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, t, pi)
        }
        Store.setNext(c, t)
    }
}
