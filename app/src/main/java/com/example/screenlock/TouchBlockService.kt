package com.example.screenlock

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.Service
import android.content.Context
import android.content.Intent
import android.graphics.Color
import android.graphics.drawable.GradientDrawable
import android.os.Build
import android.os.Handler
import android.os.IBinder
import android.os.Looper
import android.view.Gravity
import android.view.MotionEvent
import android.view.WindowManager
import android.widget.FrameLayout
import android.widget.ImageView

/**
 * Foreground-служба, которая держит полноэкранный прозрачный оверлей и
 * поглощает все касания (чтобы случайные тапы не мешали фоновому видео).
 * Разблокировка: долгое нажатие (2 с) на круглый значок в правом нижнем углу.
 * Кнопки питания и громкости не перехватываются (FLAG_NOT_FOCUSABLE).
 */
class TouchBlockService : Service() {

    private lateinit var windowManager: WindowManager
    private var overlayView: FrameLayout? = null
    private val handler = Handler(Looper.getMainLooper())
    private var unlockRunnable: Runnable? = null

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onCreate() {
        super.onCreate()
        windowManager = getSystemService(WINDOW_SERVICE) as WindowManager
        startForegroundWithNotification()
        showOverlay()
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        // Служба уже запущена; если система пересоздала её — оверлей снова на месте.
        return START_STICKY
    }

    private fun startForegroundWithNotification() {
        val manager = getSystemService(NotificationManager::class.java)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val channel = NotificationChannel(
                CHANNEL_ID,
                "Блокировка экрана",
                NotificationManager.IMPORTANCE_LOW
            )
            manager.createNotificationChannel(channel)
        }

        val builder = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            Notification.Builder(this, CHANNEL_ID)
        } else {
            @Suppress("DEPRECATION")
            Notification.Builder(this)
        }
        builder.setContentTitle("Блокировка экрана")
            .setContentText("Экран заблокирован. Снять: плитка в шторке или удержание значка 2 с")
            .setSmallIcon(R.drawable.ic_lock)
            .setOngoing(true)

        val notification = builder.build()

        when {
            Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE ->
                startForeground(
                    NOTIFICATION_ID, notification,
                    android.content.pm.ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE
                )
            Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q ->
                startForeground(NOTIFICATION_ID, notification, 0)
            else ->
                startForeground(NOTIFICATION_ID, notification)
        }
    }

    private fun dp(value: Int): Int =
        (value * resources.displayMetrics.density + 0.5f).toInt()

    private fun showOverlay() {
        val overlay = FrameLayout(this)
        overlay.setBackgroundColor(Color.TRANSPARENT)
        // Поглощаем все касания: ни одно событие не доходит до нижнего приложения.
        overlay.setOnTouchListener { _, _ -> true }

        // Круглый значок разблокировки в правом нижнем углу.
        val bg = GradientDrawable().apply {
            shape = GradientDrawable.OVAL
            setColor(0x66000000)
        }
        val handle = ImageView(this).apply {
            setImageResource(R.drawable.ic_lock)
            background = bg
            scaleType = ImageView.ScaleType.FIT_CENTER
            setPadding(dp(14), dp(14), dp(14), dp(14))
        }

        val handleParams = FrameLayout.LayoutParams(dp(52), dp(52))
        handleParams.gravity = Gravity.BOTTOM or Gravity.END
        handleParams.rightMargin = dp(16)
        handleParams.bottomMargin = dp(24)

        handle.setOnTouchListener { v, event ->
            when (event.actionMasked) {
                MotionEvent.ACTION_DOWN -> {
                    val r = Runnable { TouchBlockService.stop(this) }
                    unlockRunnable = r
                    handler.postDelayed(r, HOLD_MS)
                    v.scaleX = 1.4f
                    v.scaleY = 1.4f
                    bg.setColor(0xAAEF4444.toInt())
                    true
                }
                MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> {
                    unlockRunnable?.let { handler.removeCallbacks(it) }
                    unlockRunnable = null
                    v.scaleX = 1f
                    v.scaleY = 1f
                    bg.setColor(0x66000000)
                    true
                }
                else -> true
            }
        }

        overlay.addView(handle, handleParams)

        val windowParams = WindowManager.LayoutParams(
            WindowManager.LayoutParams.MATCH_PARENT,
            WindowManager.LayoutParams.MATCH_PARENT,
            windowType(),
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
                WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN or
                WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS,
            android.graphics.PixelFormat.TRANSLUCENT
        )

        try {
            windowManager.addView(overlay, windowParams)
            overlayView = overlay
        } catch (e: Exception) {
            // Оверлей мог быть уже добавлен или окно недоступно — не падаем.
            stopSelf()
        }
    }

    private fun windowType(): Int =
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O)
            WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY
        else
            @Suppress("DEPRECATION")
            WindowManager.LayoutParams.TYPE_PHONE

    override fun onDestroy() {
        super.onDestroy()
        overlayView?.let {
            try {
                windowManager.removeView(it)
            } catch (_: Exception) {
            }
        }
        overlayView = null
        unlockRunnable?.let { handler.removeCallbacks(it) }
        unlockRunnable = null
        LockState.setLocked(this, false)
        LockTileService.requestUpdate(this)
    }

    companion object {
        private const val CHANNEL_ID = "screen_lock_channel"
        private const val NOTIFICATION_ID = 1
        private const val HOLD_MS = 2000L

        fun start(context: Context) {
            LockState.setLocked(context, true)
            val intent = Intent(context, TouchBlockService::class.java)
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                context.startForegroundService(intent)
            } else {
                context.startService(intent)
            }
        }

        fun stop(context: Context) {
            LockState.setLocked(context, false)
            context.stopService(Intent(context, TouchBlockService::class.java))
            LockTileService.requestUpdate(context)
        }
    }
}
