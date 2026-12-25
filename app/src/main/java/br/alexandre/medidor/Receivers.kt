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
            Notif.channel(c)
            c.getSystemService(NotificationManager::class.java).notify(Notif.ID, Notif.buzz(c))
        }
    }
}

class BootReceiver : BroadcastReceiver() {
    override fun onReceive(c: Context, i: Intent) {
        if (Store.buzzing(c)) {
            try {
                c.startForegroundService(Intent(c, BuzzService::class.java))
            } catch (e: Exception) {
                Scheduler.schedule(c)
            }
        } else {
            Scheduler.schedule(c)
        }
    }
}
