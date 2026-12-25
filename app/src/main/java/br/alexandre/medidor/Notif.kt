package br.alexandre.medidor

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent

object Notif {
    const val CH = "lembrete"
    const val ID = 7

    fun channel(c: Context) {
        val nm = c.getSystemService(NotificationManager::class.java)
        val ch = NotificationChannel(CH, "Hora de registrar", NotificationManager.IMPORTANCE_HIGH)
        ch.enableVibration(false) // the service vibrates on its own, nonstop
        ch.setSound(null, null)
        ch.lockscreenVisibility = Notification.VISIBILITY_PUBLIC
        nm.createNotificationChannel(ch)
    }

    fun openPi(c: Context): PendingIntent =
        PendingIntent.getActivity(
            c, 2,
            Intent(c, MainActivity::class.java)
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

    fun buzz(c: Context): Notification =
        Notification.Builder(c, CH)
            .setSmallIcon(android.R.drawable.ic_popup_reminder)
            .setContentTitle("Hora de registrar o humor")
            .setContentText("Vai vibrar até você salvar um registro.")
            .setContentIntent(openPi(c))
            .setFullScreenIntent(openPi(c), true)
            .setOngoing(true)
            .setCategory(Notification.CATEGORY_ALARM)
            .build()
}
