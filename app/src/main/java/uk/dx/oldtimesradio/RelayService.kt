package uk.dx.oldtimesradio

import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.net.wifi.WifiManager
import android.os.IBinder
import android.os.PowerManager
import androidx.core.app.NotificationCompat
import androidx.core.app.ServiceCompat
import androidx.core.content.ContextCompat

/**
 * Keeps the phone feeding a DLNA renderer through the [Relay] while casting, with the
 * screen off: a foreground service with a notification (and a Stop button) that holds a
 * wake lock and a Wi-Fi lock. The relay itself lives in [Caster].
 */
class RelayService : Service() {
    private var wake: PowerManager.WakeLock? = null
    private var wifi: WifiManager.WifiLock? = null

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        if (intent?.action == ACTION_STOP) { Caster.stop(); stopSelf(); return START_NOT_STICKY }
        val name = intent?.getStringExtra(EXTRA_DEVICE) ?: "a speaker"
        val nm = getSystemService(NotificationManager::class.java)
        nm.createNotificationChannel(NotificationChannel(CHANNEL, "Casting", NotificationManager.IMPORTANCE_LOW)
            .apply { description = "While the set plays on a speaker on the Wi-Fi" })
        val open = PendingIntent.getActivity(this, 4, Intent(this, MainActivity::class.java),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT)
        val stop = PendingIntent.getService(this, 5, Intent(this, RelayService::class.java).setAction(ACTION_STOP),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT)
        val n = NotificationCompat.Builder(this, CHANNEL)
            .setSmallIcon(R.drawable.ic_stat)
            .setContentTitle("Playing on $name")
            .setContentText("The phone passes the station to $name")
            .setContentIntent(open)
            .setOngoing(true).setSilent(true)
            .addAction(0, "Stop", stop)
            .build()
        ServiceCompat.startForeground(this, NOTE_ID, n, ServiceInfo.FOREGROUND_SERVICE_TYPE_MEDIA_PLAYBACK)
        if (wake == null) wake = getSystemService(PowerManager::class.java)
            .newWakeLock(PowerManager.PARTIAL_WAKE_LOCK, "oldtimesradio:relay").apply { setReferenceCounted(false); acquire(6 * 60 * 60_000L) }
        if (wifi == null) wifi = runCatching {
            @Suppress("DEPRECATION")
            getSystemService(WifiManager::class.java).createWifiLock(WifiManager.WIFI_MODE_FULL_HIGH_PERF, "oldtimesradio:relay")
                .apply { setReferenceCounted(false); acquire() }
        }.getOrNull()
        return START_NOT_STICKY
    }

    override fun onDestroy() {
        runCatching { wake?.release() }; wake = null
        runCatching { wifi?.release() }; wifi = null
        super.onDestroy()
    }

    companion object {
        private const val CHANNEL = "cast"
        private const val NOTE_ID = 8
        private const val EXTRA_DEVICE = "device"
        private const val ACTION_STOP = "uk.dx.oldtimesradio.relay.STOP"

        fun start(ctx: Context, device: String) = runCatching {
            ContextCompat.startForegroundService(ctx, Intent(ctx, RelayService::class.java).putExtra(EXTRA_DEVICE, device))
        }

        fun stop(ctx: Context) = runCatching { ctx.stopService(Intent(ctx, RelayService::class.java)) }
    }
}
