package br.alexandre.medidor

import android.app.NotificationManager
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent

class AlarmReceiver : BroadcastReceiver() {
    override fun onReceive(c: Context, i: Intent) {
        if (!Store.enabled(c)) return
        Store.setBuzzing(c, true)
        try {
            c.startForegroundService(Intent(c, BuzzService::class.java))
        } catch (e: Exception) {
            // The phone did not let the service start: keep nagging with a vibrating notification every minute.
            Store.setError(c, "iniciar: " + e.javaClass.simpleName + " " + (e.message ?: ""))
            Notif.channel(c)
            val nm = c.getSystemService(NotificationManager::class.java)
            nm.cancel(Notif.ID)
            nm.notify(Notif.ID, Notif.nag(c))
            Scheduler.testIn(c, 60_000L)
        }
    }
}

class BootReceiver : BroadcastReceiver() {
    override fun onReceive(c: Context, i: Intent) {
        if (Store.buzzing(c)) {
            try {
                c.startForegroundService(Intent(c, BuzzService::class.java))
            } catch (e: Exception) {
                Scheduler.testIn(c, 30_000L)
            }
        } else {
            Scheduler.schedule(c)
        }
    }
}
