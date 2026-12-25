package br.alexandre.medidor

import android.app.Service
import android.content.Intent
import android.content.pm.ServiceInfo
import android.media.AudioAttributes
import android.os.Build
import android.os.Handler
import android.os.IBinder
import android.os.Looper
import android.os.PowerManager
import android.os.VibrationAttributes
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager

// Runs from the moment a reminder goes off until an entry is saved.
// Instead of one long vibration (which the phone can cut off), it restarts a short one every few seconds.
class BuzzService : Service() {
    private var wl: PowerManager.WakeLock? = null
    private val h = Handler(Looper.getMainLooper())
    private val loop = object : Runnable {
        override fun run() {
            if (!Store.buzzing(this@BuzzService)) {
                stopSelf()
                return
            }
            vibrateOnce()
            h.postDelayed(this, 3_500L)
        }
    }

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        Notif.channel(this)
        val n = Notif.buzz(this)
        try {
            if (Build.VERSION.SDK_INT >= 34) {
                startForeground(Notif.ID, n, ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE)
            } else {
                startForeground(Notif.ID, n)
            }
        } catch (e: Exception) {
            Store.setError(this, "startForeground: " + e.javaClass.simpleName + " " + (e.message ?: ""))
        }
        if (!Store.buzzing(this)) {
            stopSelf()
            return START_NOT_STICKY
        }
        if (wl == null) {
            val pm = getSystemService(PowerManager::class.java)
            wl = pm.newWakeLock(PowerManager.PARTIAL_WAKE_LOCK, "medidor:buzz").also { it.acquire(8 * 3_600_000L) }
        }
        h.removeCallbacks(loop)
        h.post(loop)
        return START_STICKY
    }

    private fun vibrator(): Vibrator =
        if (Build.VERSION.SDK_INT >= 31) {
            getSystemService(VibratorManager::class.java).defaultVibrator
        } else {
            @Suppress("DEPRECATION")
            getSystemService(VIBRATOR_SERVICE) as Vibrator
        }

    @Suppress("DEPRECATION")
    private fun vibrateOnce() {
        try {
            val effect = VibrationEffect.createWaveform(longArrayOf(0, 800, 300, 800), -1)
            val v = vibrator()
            if (Build.VERSION.SDK_INT >= 33) {
                v.vibrate(effect, VibrationAttributes.createForUsage(VibrationAttributes.USAGE_ALARM))
            } else {
                v.vibrate(effect, AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_ALARM).build())
            }
        } catch (e: Exception) {
            Store.setError(this, "vibrar: " + e.javaClass.simpleName + " " + (e.message ?: ""))
        }
    }

    override fun onDestroy() {
        h.removeCallbacks(loop)
        try {
            vibrator().cancel()
        } catch (e: Exception) {
        }
        wl?.let { if (it.isHeld) it.release() }
        wl = null
        super.onDestroy()
    }
}
