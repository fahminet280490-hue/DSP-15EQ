package com.example.dsp

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.os.Build
import android.os.IBinder
import androidx.core.app.NotificationCompat
import com.example.MainActivity
import com.example.R
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch

class DspForegroundService : Service() {

  private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
  private var observeJob: Job? = null

  override fun onCreate() {
    super.onCreate()
    createNotificationChannel()
    val holder = DspEngineHolder.getInstance(applicationContext)
    holder.ensureStarted()

    startForeground(NOTIFICATION_ID, buildNotification(holder.latestState.masterEnabled))

    observeJob =
      serviceScope.launch {
        holder.settingsState.collect { state ->
          val manager = getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
          manager.notify(NOTIFICATION_ID, buildNotification(state.masterEnabled))
        }
      }
  }

  override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
    when (intent?.action) {
      ACTION_TOGGLE_BYPASS -> {
        val holder = DspEngineHolder.getInstance(applicationContext)
        holder.toggleMasterEnabled()
      }
      ACTION_STOP -> {
        stopSelf()
        return START_NOT_STICKY
      }
    }
    return START_STICKY
  }

  override fun onBind(intent: Intent?): IBinder? = null

  override fun onDestroy() {
    observeJob?.cancel()
    serviceScope.cancel()
    super.onDestroy()
  }

  private fun createNotificationChannel() {
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
      val channel =
        NotificationChannel(
            CHANNEL_ID,
            getString(R.string.notification_channel_name),
            NotificationManager.IMPORTANCE_LOW,
          )
          .apply {
            description = getString(R.string.notification_channel_desc)
            setShowBadge(false)
          }
      val manager = getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
      manager.createNotificationChannel(channel)
    }
  }

  private fun buildNotification(active: Boolean): Notification {
    val openIntent =
      Intent(this, MainActivity::class.java).apply {
        flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
      }
    val openPendingIntent =
      PendingIntent.getActivity(
        this,
        0,
        openIntent,
        PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
      )

    val toggleIntent =
      Intent(this, DspForegroundService::class.java).apply { action = ACTION_TOGGLE_BYPASS }
    val togglePendingIntent =
      PendingIntent.getService(
        this,
        1,
        toggleIntent,
        PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
      )

    val title =
      if (active) getString(R.string.notification_title_active)
      else getString(R.string.notification_title_bypassed)

    val actionLabel = if (active) "Bypass" else "Enable"

    return NotificationCompat.Builder(this, CHANNEL_ID)
      .setSmallIcon(android.R.drawable.ic_lock_silent_mode_off)
      .setContentTitle(title)
      .setContentText("Session 0 • 15-Band EQ & Dynamics")
      .setContentIntent(openPendingIntent)
      .setOngoing(true)
      .setOnlyAlertOnce(true)
      .addAction(0, actionLabel, togglePendingIntent)
      .build()
  }

  companion object {
    const val CHANNEL_ID = "pulsedsp_engine_channel"
    const val NOTIFICATION_ID = 4201
    const val ACTION_TOGGLE_BYPASS = "com.example.dsp.ACTION_TOGGLE_BYPASS"
    const val ACTION_STOP = "com.example.dsp.ACTION_STOP"

    fun start(context: Context) {
      val intent = Intent(context, DspForegroundService::class.java)
      if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
        context.startForegroundService(intent)
      } else {
        context.startService(intent)
      }
    }

    fun stop(context: Context) {
      context.stopService(Intent(context, DspForegroundService::class.java))
    }
  }
}
