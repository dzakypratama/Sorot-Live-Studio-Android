package com.sorot.studio.core.media.service

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.media.AudioAttributes
import android.media.AudioFocusRequest
import android.media.AudioManager
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.lifecycle.LifecycleService
import com.sorot.studio.core.common.SorotFormatters
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.asSharedFlow

object BroadcastServiceBus {
    private val _endRequested = MutableSharedFlow<Unit>(extraBufferCapacity = 4)
    val endRequested: SharedFlow<Unit> = _endRequested.asSharedFlow()

    private val _audioFocusChanged = MutableSharedFlow<Boolean>(extraBufferCapacity = 4)
    val audioFocusChanged: SharedFlow<Boolean> = _audioFocusChanged.asSharedFlow()

    fun emitEndRequest() {
        _endRequested.tryEmit(Unit)
    }

    fun emitAudioFocus(hasFocus: Boolean) {
        _audioFocusChanged.tryEmit(hasFocus)
    }
}

class BroadcastForegroundService : LifecycleService() {

    private var audioManager: AudioManager? = null
    private var audioFocusRequest: AudioFocusRequest? = null

    private val audioFocusListener = AudioManager.OnAudioFocusChangeListener { change ->
        when (change) {
            AudioManager.AUDIOFOCUS_LOSS,
            AudioManager.AUDIOFOCUS_LOSS_TRANSIENT,
            AudioManager.AUDIOFOCUS_LOSS_TRANSIENT_CAN_DUCK,
            -> BroadcastServiceBus.emitAudioFocus(false)

            AudioManager.AUDIOFOCUS_GAIN -> BroadcastServiceBus.emitAudioFocus(true)
        }
    }

    override fun onCreate() {
        super.onCreate()
        createNotificationChannel()
        audioManager = getSystemService(Context.AUDIO_SERVICE) as? AudioManager
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        super.onStartCommand(intent, flags, startId)
        when (intent?.action) {
            ACTION_END_FROM_NOTIFICATION -> {
                BroadcastServiceBus.emitEndRequest()
                stopBroadcastForeground()
            }
            ACTION_STOP -> {
                stopBroadcastForeground()
            }
            else -> {
                val destination = intent?.getStringExtra(EXTRA_DESTINATION) ?: "TikTok"
                val elapsedSec = intent?.getLongExtra(EXTRA_ELAPSED_SEC, 0L) ?: 0L
                val notification = buildNotification(destination, elapsedSec)
                requestAudioFocus()
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                    startForeground(
                        NOTIFICATION_ID,
                        notification,
                        ServiceInfo.FOREGROUND_SERVICE_TYPE_CAMERA or ServiceInfo.FOREGROUND_SERVICE_TYPE_MICROPHONE,
                    )
                } else {
                    startForeground(NOTIFICATION_ID, notification)
                }
            }
        }
        return START_NOT_STICKY
    }

    override fun onDestroy() {
        abandonAudioFocus()
        super.onDestroy()
    }

    private fun stopBroadcastForeground() {
        abandonAudioFocus()
        stopForeground(STOP_FOREGROUND_REMOVE)
        stopSelf()
    }

    private fun requestAudioFocus() {
        val am = audioManager ?: return
        val req = AudioFocusRequest.Builder(AudioManager.AUDIOFOCUS_GAIN)
            .setAudioAttributes(
                AudioAttributes.Builder()
                    .setUsage(AudioAttributes.USAGE_VOICE_COMMUNICATION)
                    .setContentType(AudioAttributes.CONTENT_TYPE_SPEECH)
                    .build(),
            )
            .setOnAudioFocusChangeListener(audioFocusListener)
            .build()
        audioFocusRequest = req
        am.requestAudioFocus(req)
    }

    private fun abandonAudioFocus() {
        audioFocusRequest?.let { audioManager?.abandonAudioFocusRequest(it) }
        audioFocusRequest = null
    }

    private fun buildNotification(destination: String, elapsedSec: Long): Notification {
        val stopIntent = Intent(this, BroadcastForegroundService::class.java).apply {
            action = ACTION_END_FROM_NOTIFICATION
        }
        val stopPendingIntent = PendingIntent.getService(
            this,
            101,
            stopIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )

        return NotificationCompat.Builder(this, CHANNEL_ID)
            .setContentTitle("LIVE • $destination")
            .setContentText("Sedang siaran • ${SorotFormatters.formatDuration(elapsedSec)}")
            .setSmallIcon(android.R.drawable.presence_video_online)
            .setOngoing(true)
            .setOnlyAlertOnce(true)
            .addAction(0, "Akhiri Siaran", stopPendingIntent)
            .build()
    }

    private fun createNotificationChannel() {
        val manager = getSystemService(NotificationManager::class.java) ?: return
        val channel = NotificationChannel(
            CHANNEL_ID,
            "Siaran Langsung Sorot Studio",
            NotificationManager.IMPORTANCE_LOW,
        ).apply {
            description = "Menjaga kamera, mikrofon, dan koneksi siaran TikTok LIVE tetap aktif"
        }
        manager.createNotificationChannel(channel)
    }

    companion object {
        private const val CHANNEL_ID = "sorot_live_broadcast_channel"
        private const val NOTIFICATION_ID = 7001
        const val ACTION_START_OR_UPDATE = "com.sorot.studio.action.START_OR_UPDATE"
        const val ACTION_STOP = "com.sorot.studio.action.STOP"
        const val ACTION_END_FROM_NOTIFICATION = "com.sorot.studio.action.END_FROM_NOTIFICATION"
        const val EXTRA_DESTINATION = "extra_destination"
        const val EXTRA_ELAPSED_SEC = "extra_elapsed_sec"

        fun startOrUpdate(context: Context, destination: String, elapsedSec: Long) {
            val intent = Intent(context, BroadcastForegroundService::class.java).apply {
                action = ACTION_START_OR_UPDATE
                putExtra(EXTRA_DESTINATION, destination)
                putExtra(EXTRA_ELAPSED_SEC, elapsedSec)
            }
            context.startForegroundService(intent)
        }

        fun stop(context: Context) {
            val intent = Intent(context, BroadcastForegroundService::class.java).apply {
                action = ACTION_STOP
            }
            context.startService(intent)
        }
    }
}
