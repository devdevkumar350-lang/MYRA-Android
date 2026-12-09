package com.optomaster.myra

import ai.picovoice.porcupine.PorcupineManager
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.Service
import android.content.Intent
import android.os.Build
import android.os.IBinder
import android.speech.RecognizerIntent
import android.util.Log

/**
 * User-started foreground wake-word service.
 * Requires a custom "Hey Myra" .ppn file in app/src/main/assets and a Picovoice AccessKey.
 * Microphone is active only while this visible foreground service is running.
 */
class WakeWordService : Service() {
    private var manager: PorcupineManager? = null

    override fun onCreate() {
        super.onCreate()
        val channelId = "myra_wake_word"
        val nm = getSystemService(NotificationManager::class.java)
        if (Build.VERSION.SDK_INT >= 26) {
            nm.createNotificationChannel(NotificationChannel(channelId, "MYRA Wake Word", NotificationManager.IMPORTANCE_LOW))
        }
        val notification: Notification = if (Build.VERSION.SDK_INT >= 26) {
            Notification.Builder(this, channelId)
                .setSmallIcon(android.R.drawable.ic_btn_speak_now)
                .setContentTitle("MYRA wake word is on")
                .setContentText("Microphone is listening for your chosen wake phrase. Tap MYRA to stop.")
                .setOngoing(true).build()
        } else {
            @Suppress("DEPRECATION")
            Notification.Builder(this).setSmallIcon(android.R.drawable.ic_btn_speak_now)
                .setContentTitle("MYRA wake word is on").setContentText("Microphone listening is active.")
                .setOngoing(true).build()
        }
        startForeground(2001, notification)
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        val accessKey = intent?.getStringExtra("access_key").orEmpty()
        if (accessKey.isBlank()) {
            stopSelf()
            return START_NOT_STICKY
        }
        try {
            manager?.delete()
            manager = PorcupineManager.Builder()
                .setAccessKey(accessKey)
                .setKeywordPaths(arrayOf("hey_myra.ppn"))
                .build(this) {
                    // Wake word detected. Bring MYRA forward through a notification;
                    // do not start speech recognition invisibly from the background.
                    val launch = packageManager.getLaunchIntentForPackage(packageName)
                    launch?.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP)
                    if (launch != null) startActivity(launch)
                }
            manager?.start()
        } catch (e: Exception) {
            Log.e("MYRA_WAKE", "Wake word initialization failed", e)
            stopSelf()
        }
        return START_NOT_STICKY
    }

    override fun onDestroy() {
        runCatching { manager?.stop() }
        manager?.delete()
        manager = null
        super.onDestroy()
    }
    override fun onBind(intent: Intent?): IBinder? = null
}
