package dev.clean.play

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.os.IBinder

/**
 * Runs while this phone hosts a game (proposed with W1, needs the owner's approval of
 * two permissions). Android cuts an app off from other phones about 15 seconds after it
 * leaves the screen; a foreground service, shown as an ongoing notification, keeps
 * browser players connected when the host locks the phone or switches apps. It does no
 * work itself: the game and the web server stay in PlayViewModel.
 */
class HostService : Service() {
    override fun onBind(intent: Intent?): IBinder? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        val manager = getSystemService(NotificationManager::class.java)
        manager.createNotificationChannel(NotificationChannel(CHANNEL, "Hosting a game", NotificationManager.IMPORTANCE_LOW))
        val open = PendingIntent.getActivity(
            this, 0,
            Intent(this, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP),
            PendingIntent.FLAG_IMMUTABLE,
        )
        val notification = Notification.Builder(this, CHANNEL)
            .setSmallIcon(R.drawable.ic_launcher_play)
            .setContentTitle("Hosting a CLEAN Play game")
            .setContentText("Players can join until you close the game.")
            .setContentIntent(open)
            .setOngoing(true)
            .build()
        startForeground(ID, notification, ServiceInfo.FOREGROUND_SERVICE_TYPE_CONNECTED_DEVICE)
        return START_NOT_STICKY
    }

    companion object {
        private const val CHANNEL = "hosting"
        private const val ID = 1

        fun start(context: Context) {
            try {
                context.startForegroundService(Intent(context, HostService::class.java))
            } catch (_: RuntimeException) {
                // Not allowed right now (e.g. started from the background): hosting still
                // works while the app is on screen.
            }
        }

        fun stop(context: Context) = context.stopService(Intent(context, HostService::class.java))
    }
}
