package com.example.service

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.graphics.PixelFormat
import android.os.Build
import android.os.Handler
import android.os.IBinder
import android.os.Looper
import android.os.PowerManager
import android.provider.Settings
import android.view.Gravity
import android.view.MotionEvent
import android.view.View
import android.view.WindowManager
import android.widget.FrameLayout
import android.widget.ImageView
import androidx.core.app.NotificationCompat
import com.example.MainActivity
import com.example.R

/**
 * Always-On Foreground Service hosting:
 * 1) Draggable 4K Siri-style Floating Round ULTRON Orb overlay over all apps.
 * 2) Continuous Wake Word listener loop ("Ultron" -> "जी, कहिए बॉस") when enabled.
 */
class UltronOverlayService : Service() {

    private var windowManager: WindowManager? = null
    private var overlayView: View? = null
    private var wakeLock: PowerManager.WakeLock? = null
    private var voiceEngine: UltronVoiceEngine? = null
    private var wakeWordLoopActive = false
    private val mainHandler = Handler(Looper.getMainLooper())

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onCreate() {
        super.onCreate()
        createNotificationChannel()
        startForeground(NOTIFICATION_ID, buildNotification())
        acquireWakeLock()
        voiceEngine = UltronVoiceEngine(this)
        showFloatingOrbIfPermitted()
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        when (intent?.action) {
            ACTION_STOP -> {
                wakeWordLoopActive = false
                stopSelf()
                return START_NOT_STICKY
            }
            ACTION_ENABLE_WAKE_LOOP -> {
                wakeWordLoopActive = true
                scheduleWakeWordCycle()
            }
            ACTION_DISABLE_WAKE_LOOP -> {
                wakeWordLoopActive = false
                voiceEngine?.stopListening()
            }
        }
        return START_STICKY
    }

    private fun acquireWakeLock() {
        val pm = getSystemService(Context.POWER_SERVICE) as? PowerManager ?: return
        wakeLock = pm.newWakeLock(PowerManager.PARTIAL_WAKE_LOCK, "Ultron::WakeWordLock").apply {
            setReferenceCounted(false)
            runCatching { acquire(10 * 60 * 1000L) }
        }
    }

    private fun scheduleWakeWordCycle() {
        if (!wakeWordLoopActive) return
        mainHandler.postDelayed({
            if (!wakeWordLoopActive) return@postDelayed
            voiceEngine?.startListening(
                languageMode = com.example.model.LanguageMode.AUTO,
                onResult = { spoken ->
                    if (UltronCommandRouter.containsWakeWord(spoken)) {
                        val openIntent = Intent(this, MainActivity::class.java).apply {
                            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP)
                            putExtra(EXTRA_WAKE_TRIGGER, true)
                            putExtra(EXTRA_WAKE_TRANSCRIPT, spoken)
                        }
                        startActivity(openIntent)
                    }
                    if (wakeWordLoopActive) scheduleWakeWordCycle()
                },
                onError = {
                    if (wakeWordLoopActive) {
                        mainHandler.postDelayed({ scheduleWakeWordCycle() }, 900L)
                    }
                },
            )
        }, 450L)
    }

    private fun showFloatingOrbIfPermitted() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M && !Settings.canDrawOverlays(this)) return
        windowManager = getSystemService(Context.WINDOW_SERVICE) as? WindowManager ?: return

        val sizePx = (68 * resources.displayMetrics.density).toInt()
        val container = FrameLayout(this)

        // Render our crisp exact 4K reactor orb asset inside circular floating badge
        val orbImg = ImageView(this).apply {
            setImageResource(R.drawable.img_ultron_orb_user_exact)
            scaleType = ImageView.ScaleType.CENTER_CROP
            clipToOutline = true
            outlineProvider = android.view.ViewOutlineProvider.BACKGROUND
            background = android.graphics.drawable.GradientDrawable().apply {
                shape = android.graphics.drawable.GradientDrawable.OVAL
                setStroke((2 * resources.displayMetrics.density).toInt(), android.graphics.Color.parseColor("#CCFF334B"))
            }
        }
        container.addView(
            orbImg,
            FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT,
                FrameLayout.LayoutParams.MATCH_PARENT,
            ),
        )

        val params = WindowManager.LayoutParams(
            sizePx,
            sizePx,
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O)
                WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY
            else
                @Suppress("DEPRECATION") WindowManager.LayoutParams.TYPE_PHONE,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE,
            PixelFormat.TRANSLUCENT,
        ).apply {
            gravity = Gravity.TOP or Gravity.END
            x = 22
            y = 320
        }

        var initialX = 0
        var initialY = 0
        var initialTouchX = 0f
        var initialTouchY = 0f
        var moved = false

        container.setOnTouchListener { _, event ->
            when (event.action) {
                MotionEvent.ACTION_DOWN -> {
                    initialX = params.x
                    initialY = params.y
                    initialTouchX = event.rawX
                    initialTouchY = event.rawY
                    moved = false
                    true
                }
                MotionEvent.ACTION_MOVE -> {
                    val dx = (initialTouchX - event.rawX).toInt()
                    val dy = (event.rawY - initialTouchY).toInt()
                    if (kotlin.math.abs(dx) > 10 || kotlin.math.abs(dy) > 10) moved = true
                    params.x = initialX + dx
                    params.y = initialY + dy
                    windowManager?.updateViewLayout(container, params)
                    true
                }
                MotionEvent.ACTION_UP -> {
                    if (!moved) {
                        val openIntent = Intent(this, MainActivity::class.java).apply {
                            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP)
                            putExtra(EXTRA_WAKE_TRIGGER, true)
                        }
                        startActivity(openIntent)
                    }
                    true
                }
                else -> false
            }
        }

        runCatching {
            windowManager?.addView(container, params)
            overlayView = container
        }
    }

    private fun buildNotification(): Notification {
        val openApp = PendingIntent.getActivity(
            this,
            0,
            Intent(this, MainActivity::class.java),
            PendingIntent.FLAG_IMMUTABLE,
        )
        val stopIntent = PendingIntent.getService(
            this,
            1,
            Intent(this, UltronOverlayService::class.java).setAction(ACTION_STOP),
            PendingIntent.FLAG_IMMUTABLE,
        )
        return NotificationCompat.Builder(this, CHANNEL_ID)
            .setContentTitle("ULTRON Always-On Assistant")
            .setContentText("Say \"ULTRON\" → \"जी, कहिए बॉस\" · Tap Orb anytime")
            .setSmallIcon(R.mipmap.ic_launcher)
            .setContentIntent(openApp)
            .addAction(0, "Stop", stopIntent)
            .setOngoing(true)
            .build()
    }

    private fun createNotificationChannel() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val channel = NotificationChannel(
                CHANNEL_ID,
                "ULTRON Assistant Overlay",
                NotificationManager.IMPORTANCE_LOW,
            )
            getSystemService(NotificationManager::class.java)?.createNotificationChannel(channel)
        }
    }

    override fun onDestroy() {
        wakeWordLoopActive = false
        mainHandler.removeCallbacksAndMessages(null)
        voiceEngine?.release()
        voiceEngine = null
        wakeLock?.let { if (it.isHeld) runCatching { it.release() } }
        overlayView?.let { runCatching { windowManager?.removeView(it) } }
        overlayView = null
        super.onDestroy()
    }

    companion object {
        const val CHANNEL_ID = "ultron_overlay_channel"
        const val NOTIFICATION_ID = 707
        const val ACTION_STOP = "com.example.ultron.STOP_OVERLAY"
        const val ACTION_ENABLE_WAKE_LOOP = "com.example.ultron.ENABLE_WAKE"
        const val ACTION_DISABLE_WAKE_LOOP = "com.example.ultron.DISABLE_WAKE"
        const val EXTRA_WAKE_TRIGGER = "ultron_wake_trigger"
        const val EXTRA_WAKE_TRANSCRIPT = "ultron_wake_transcript"
    }
}
