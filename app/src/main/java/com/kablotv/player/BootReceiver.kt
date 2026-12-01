package com.kablotv.player

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.Service
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.os.Build
import android.os.Handler
import android.os.IBinder
import android.os.Looper

class BootReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent?) {
        val action = intent?.action ?: return
        if (action == Intent.ACTION_BOOT_COMPLETED ||
            action == Intent.ACTION_LOCKED_BOOT_COMPLETED ||
            action == "android.intent.action.QUICKBOOT_POWERON" ||
            action == "com.htc.intent.action.QUICKBOOT_POWERON" ||
            action == Intent.ACTION_MY_PACKAGE_REPLACED
        ) {
            TvWakeService.start(context)
            val pendingResult = goAsync()
            Handler(Looper.getMainLooper()).postDelayed({
                try {
                    launchTvAppSafely(context)
                } finally {
                    pendingResult.finish()
                }
            }, 3500L)
        }
    }

    companion object {
        fun launchTvAppSafely(context: Context) {
            try {
                val prefs = context.getSharedPreferences("kablotv_boot_guard", Context.MODE_PRIVATE)
                val now = System.currentTimeMillis()
                val lastLaunch = prefs.getLong("last_launch", 0L)
                val burstCount = prefs.getInt("burst_count", 0)

                if (now - lastLaunch < 4000L) return

                val newBurst = if (now - lastLaunch < 15000L) burstCount + 1 else 1
                prefs.edit()
                    .putLong("last_launch", now)
                    .putInt("burst_count", newBurst)
                    .apply()

                if (newBurst > 3) return

                val launchIntent = Intent(context, MainActivity::class.java).apply {
                    addFlags(
                        Intent.FLAG_ACTIVITY_NEW_TASK or
                            Intent.FLAG_ACTIVITY_SINGLE_TOP or
                            Intent.FLAG_ACTIVITY_REORDER_TO_FRONT
                    )
                }
                context.startActivity(launchIntent)
            } catch (_: Exception) {
            }
        }
    }
}

class TvWakeService : Service() {

    private var screenReceiver: BroadcastReceiver? = null
    private val mainHandler = Handler(Looper.getMainLooper())
    private val wakeLaunchRunnable = Runnable {
        BootReceiver.launchTvAppSafely(applicationContext)
    }

    override fun onCreate() {
        super.onCreate()
        startAsLowPriorityForeground()

        val filter = IntentFilter().apply {
            addAction(Intent.ACTION_SCREEN_ON)
            addAction(Intent.ACTION_USER_PRESENT)
        }

        screenReceiver = object : BroadcastReceiver() {
            override fun onReceive(context: Context, intent: Intent?) {
                if (intent?.action == Intent.ACTION_SCREEN_ON ||
                    intent?.action == Intent.ACTION_USER_PRESENT
                ) {
                    mainHandler.removeCallbacks(wakeLaunchRunnable)
                    mainHandler.postDelayed(wakeLaunchRunnable, 3200L)
                }
            }
        }
        registerReceiver(screenReceiver, filter)
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        return START_STICKY
    }

    override fun onDestroy() {
        mainHandler.removeCallbacks(wakeLaunchRunnable)
        screenReceiver?.let {
            try {
                unregisterReceiver(it)
            } catch (_: Exception) {
            }
        }
        screenReceiver = null
        super.onDestroy()
    }

    override fun onBind(intent: Intent?): IBinder? = null

    private fun startAsLowPriorityForeground() {
        try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                val channelId = "kablotv_wake_service"
                val manager = getSystemService(NotificationManager::class.java)
                if (manager?.getNotificationChannel(channelId) == null) {
                    val channel = NotificationChannel(
                        channelId,
                        "KabloTV Hızlı Açılış",
                        NotificationManager.IMPORTANCE_MIN
                    )
                    manager?.createNotificationChannel(channel)
                }
                val notification = Notification.Builder(this, channelId)
                    .setContentTitle("KabloTV Hazır")
                    .setSmallIcon(android.R.drawable.ic_media_play)
                    .build()
                startForeground(101, notification)
            }
        } catch (_: Exception) {
        }
    }

    companion object {
        fun start(context: Context) {
            val serviceIntent = Intent(context, TvWakeService::class.java)
            try {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                    context.startForegroundService(serviceIntent)
                } else {
                    context.startService(serviceIntent)
                }
            } catch (_: Exception) {
            }
        }
    }
}