package studio.minereal.videohub

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.Service
import android.content.Intent
import android.os.Build
import android.os.IBinder
import androidx.core.app.NotificationCompat

class ServerService : Service() {
 override fun onCreate() {
  super.onCreate()
  if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
   val channel = NotificationChannel(CHANNEL, "VideoHub Server", NotificationManager.IMPORTANCE_LOW)
   getSystemService(NotificationManager::class.java).createNotificationChannel(channel)
  }
 }
 override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
  if (intent?.action == STOP) {
   ServerRuntime.stop()
   stopForeground(STOP_FOREGROUND_REMOVE)
   stopSelf()
   return START_NOT_STICKY
  }
  startForeground(ID, notification("Запуск локального сервера…"))
  ServerRuntime.start(this).onSuccess {
   getSystemService(NotificationManager::class.java).notify(ID, notification("Сайт: ${ServerRuntime.localUrl()}"))
  }.onFailure { stopSelf() }
  return START_STICKY
 }
 private fun notification(message: String): Notification =
  NotificationCompat.Builder(this, CHANNEL).setSmallIcon(android.R.drawable.stat_sys_upload_done)
   .setContentTitle("VideoHub Server").setContentText(message).setOngoing(true).setOnlyAlertOnce(true).build()
 override fun onBind(intent: Intent?): IBinder? = null
 companion object {
  const val START = "studio.minereal.videohub.START"
  const val STOP = "studio.minereal.videohub.STOP"
  private const val CHANNEL = "videohub_server"
  private const val ID = 8701
 }
}
