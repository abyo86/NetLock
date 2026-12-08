package com.abyo86.netlock

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Intent
import android.net.VpnService
import android.os.Build
import android.os.ParcelFileDescriptor
import java.io.FileInputStream
import java.util.concurrent.atomic.AtomicBoolean

class BlockVpnService : VpnService() {
    private var tunnel: ParcelFileDescriptor? = null
    private var worker: Thread? = null
    private val running = AtomicBoolean(false)

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        if (intent?.action == ACTION_STOP) {
            stopTunnel()
            stopForeground(true)
            stopSelf()
            return START_NOT_STICKY
        }

        startForeground(NOTIFICATION_ID, notification())
        val packages = intent?.getStringArrayListExtra(EXTRA_PACKAGES).orEmpty().distinct()
        if (packages.isEmpty()) {
            stopForeground(true)
            stopSelf()
            return START_NOT_STICKY
        }

        stopTunnel()
        try {
            val builder = Builder()
                .setSession("NetLock")
                .setMtu(1500)
                .addAddress("10.77.0.1", 32)
                .addRoute("0.0.0.0", 0)
                .addAddress("fd77:77:77::1", 128)
                .addRoute("::", 0)

            var added = 0
            packages.forEach { pkg ->
                try { builder.addAllowedApplication(pkg); added++ } catch (_: Exception) { }
            }
            check(added > 0) { "No selected applications" }

            val established = builder.establish() ?: error("Could not establish VPN")
            tunnel = established
            running.set(true)
            val descriptor = established.fileDescriptor
            worker = Thread {
                try {
                    FileInputStream(descriptor).use { input ->
                        val packet = ByteArray(32767)
                        while (running.get()) {
                            if (input.read(packet) < 0) break
                            // Packets are intentionally discarded: selected apps have no network access.
                        }
                    }
                } catch (_: Exception) { }
            }.apply { name = "NetLock-VPN"; start() }
        } catch (_: Exception) {
            stopTunnel()
            stopForeground(true)
            stopSelf()
        }
        return START_STICKY
    }

    private fun stopTunnel() {
        running.set(false)
        try { tunnel?.close() } catch (_: Exception) { }
        tunnel = null
        worker = null
    }

    private fun notification(): Notification {
        val channelId = "netlock_vpn"
        if (Build.VERSION.SDK_INT >= 26) {
            val channel = NotificationChannel(channelId, "NetLock", NotificationManager.IMPORTANCE_LOW)
            getSystemService(NotificationManager::class.java).createNotificationChannel(channel)
        }
        val pending = PendingIntent.getActivity(
            this, 0, Intent(this, MainActivity::class.java),
            PendingIntent.FLAG_UPDATE_CURRENT or (if (Build.VERSION.SDK_INT >= 23) PendingIntent.FLAG_IMMUTABLE else 0)
        )
        return if (Build.VERSION.SDK_INT >= 26) {
            Notification.Builder(this, channelId)
                .setContentTitle("NetLock يعمل")
                .setContentText("حظر الإنترنت عن التطبيقات المحددة")
                .setSmallIcon(android.R.drawable.ic_lock_lock)
                .setContentIntent(pending).setOngoing(true).build()
        } else {
            @Suppress("DEPRECATION")
            Notification.Builder(this)
                .setContentTitle("NetLock يعمل")
                .setContentText("حظر الإنترنت عن التطبيقات المحددة")
                .setSmallIcon(android.R.drawable.ic_lock_lock)
                .setContentIntent(pending).setOngoing(true).build()
        }
    }

    override fun onDestroy() {
        stopTunnel()
        super.onDestroy()
    }

    companion object {
        const val EXTRA_PACKAGES = "blocked_packages"
        const val ACTION_STOP = "com.abyo86.netlock.STOP"
        private const val NOTIFICATION_ID = 77
    }
}
