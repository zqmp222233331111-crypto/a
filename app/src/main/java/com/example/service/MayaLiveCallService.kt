package com.example.service

import android.annotation.SuppressLint
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.graphics.Color
import android.graphics.PixelFormat
import android.graphics.drawable.GradientDrawable
import android.os.Build
import android.os.IBinder
import android.provider.Settings
import android.util.TypedValue
import android.view.Gravity
import android.view.MotionEvent
import android.view.View
import android.view.WindowManager
import android.widget.LinearLayout
import android.widget.TextView
import androidx.core.app.NotificationCompat
import androidx.core.app.ServiceCompat
import com.example.MainActivity
import com.example.R
import com.example.model.AppLanguage
import com.example.ui.i18n.mayaStringsFor
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.launch
import kotlin.math.abs

class MayaLiveCallService : Service() {

    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private var bridgeJob: Job? = null
    private var windowManager: WindowManager? = null
    private var overlayRoot: LinearLayout? = null
    private var orbCircle: TextView? = null
    private var controlsRow: LinearLayout? = null
    private var screenBtn: TextView? = null
    private var muteBtn: TextView? = null
    private var privateBtn: TextView? = null
    private var openBtn: TextView? = null
    private var endBtn: TextView? = null
    private var layoutParams: WindowManager.LayoutParams? = null
    private var menuExpanded = false

    override fun onCreate() {
        super.onCreate()
        windowManager = getSystemService(Context.WINDOW_SERVICE) as WindowManager
        bridgeJob = serviceScope.launch {
            MayaLiveOverlayBridge.state.collectLatest { state ->
                val shouldShowOrb = state.liveActive &&
                    !state.isAppInForeground &&
                    Settings.canDrawOverlays(this@MayaLiveCallService)
                if (shouldShowOrb) {
                    ensureOverlayAttached(state)
                    updateOverlayAppearance(state)
                } else {
                    detachOverlay()
                }
            }
        }
    }

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        if (intent?.action == ACTION_STOP) {
            detachOverlay()
            ServiceCompat.stopForeground(this, ServiceCompat.STOP_FOREGROUND_REMOVE)
            stopSelf()
            return START_NOT_STICKY
        }

        val assistantName = intent?.getStringExtra(EXTRA_ASSISTANT_NAME)?.ifBlank { "Maya" } ?: "Maya"
        val language = AppLanguage.fromId(intent?.getStringExtra(EXTRA_LANGUAGE).orEmpty())
        createChannelIfNeeded()
        val notification = buildNotification(assistantName, language)

        val fgsType = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            ServiceInfo.FOREGROUND_SERVICE_TYPE_MICROPHONE
        } else {
            0
        }
        runCatching {
            ServiceCompat.startForeground(this, NOTIFICATION_ID, notification, fgsType)
        }
        return START_NOT_STICKY
    }

    override fun onDestroy() {
        detachOverlay()
        bridgeJob?.cancel()
        serviceScope.cancel()
        super.onDestroy()
    }

    private fun dp(value: Int): Int = TypedValue.applyDimension(
        TypedValue.COMPLEX_UNIT_DIP,
        value.toFloat(),
        resources.displayMetrics
    ).toInt()

    @SuppressLint("ClickableViewAccessibility")
    private fun ensureOverlayAttached(state: OverlayOrbState) {
        if (overlayRoot != null) return
        val wm = windowManager ?: return

        val container = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER_HORIZONTAL
        }

        val orbSize = dp(58)
        val orb = TextView(this).apply {
            text = state.assistantName.take(1).uppercase()
            setTextColor(Color.WHITE)
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 20f)
            gravity = Gravity.CENTER
            elevation = dp(8).toFloat()
        }

        val row = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER
            visibility = View.GONE
            setPadding(dp(8), dp(6), dp(8), dp(6))
            background = GradientDrawable().apply {
                cornerRadius = dp(18).toFloat()
                setColor(Color.argb(235, 16, 28, 52))
                setStroke(dp(1), Color.argb(140, 100, 175, 255))
            }
        }

        fun makeActionChip(label: String, textColor: Int = Color.WHITE, onClick: () -> Unit): TextView {
            return TextView(this).apply {
                text = label
                setTextColor(textColor)
                setTextSize(TypedValue.COMPLEX_UNIT_SP, 11f)
                setPadding(dp(8), dp(6), dp(8), dp(6))
                setOnClickListener { onClick() }
            }
        }

        val strings = mayaStringsFor(state.language)
        val screenChip = makeActionChip(strings.liveScreen) {
            MayaLiveOverlayBridge.onToggleScreenShare?.invoke()
        }
        val muteChip = makeActionChip(strings.liveMute) {
            MayaLiveOverlayBridge.onToggleMute?.invoke()
        }
        val privateChip = makeActionChip(strings.livePrivate) {
            MayaLiveOverlayBridge.onToggleSpeakerPrivate?.invoke()
        }
        val openChip = makeActionChip(strings.overlayOpen, Color.rgb(125, 211, 252)) {
            val openIntent = Intent(this, MainActivity::class.java).apply {
                flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
            }
            runCatching { startActivity(openIntent) }
            menuExpanded = false
            controlsRow?.visibility = View.GONE
        }
        val endChip = makeActionChip(strings.overlayEnd, Color.rgb(252, 165, 165)) {
            MayaLiveOverlayBridge.onEndCall?.invoke()
            menuExpanded = false
            detachOverlay()
        }

        row.addView(screenChip)
        row.addView(muteChip)
        row.addView(privateChip)
        row.addView(openChip)
        row.addView(endChip)

        val orbLp = LinearLayout.LayoutParams(orbSize, orbSize)
        val rowLp = LinearLayout.LayoutParams(
            LinearLayout.LayoutParams.WRAP_CONTENT,
            LinearLayout.LayoutParams.WRAP_CONTENT
        ).apply {
            topMargin = dp(6)
        }
        container.addView(orb, orbLp)
        container.addView(row, rowLp)

        val overlayType = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY
        } else {
            @Suppress("DEPRECATION")
            WindowManager.LayoutParams.TYPE_PHONE
        }

        val params = WindowManager.LayoutParams(
            WindowManager.LayoutParams.WRAP_CONTENT,
            WindowManager.LayoutParams.WRAP_CONTENT,
            overlayType,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN,
            PixelFormat.TRANSLUCENT
        ).apply {
            gravity = Gravity.TOP or Gravity.END
            x = dp(14)
            y = dp(180)
        }

        var downRawX = 0f
        var downRawY = 0f
        var startX = 0
        var startY = 0
        var moved = false

        orb.setOnTouchListener { _, event ->
            when (event.actionMasked) {
                MotionEvent.ACTION_DOWN -> {
                    downRawX = event.rawX
                    downRawY = event.rawY
                    startX = params.x
                    startY = params.y
                    moved = false
                    true
                }
                MotionEvent.ACTION_MOVE -> {
                    val dx = (event.rawX - downRawX).toInt()
                    val dy = (event.rawY - downRawY).toInt()
                    if (abs(dx) > 8 || abs(dy) > 8) {
                        moved = true
                    }
                    params.x = (startX - dx).coerceAtLeast(0)
                    params.y = (startY + dy).coerceAtLeast(0)
                    runCatching { wm.updateViewLayout(container, params) }
                    true
                }
                MotionEvent.ACTION_UP -> {
                    if (!moved) {
                        menuExpanded = !menuExpanded
                        controlsRow?.visibility = if (menuExpanded) View.VISIBLE else View.GONE
                    }
                    true
                }
                else -> false
            }
        }

        runCatching {
            wm.addView(container, params)
            overlayRoot = container
            orbCircle = orb
            controlsRow = row
            screenBtn = screenChip
            muteBtn = muteChip
            privateBtn = privateChip
            openBtn = openChip
            endBtn = endChip
            layoutParams = params
        }
    }

    private fun updateOverlayAppearance(state: OverlayOrbState) {
        val orb = orbCircle ?: return
        val bgColor = when {
            state.isMuted -> Color.argb(242, 127, 29, 29)
            state.isModelSpeaking -> Color.argb(242, 56, 108, 226)
            else -> Color.argb(242, 16, 30, 58)
        }
        val strokeColor = when {
            state.isScreenShareOn -> Color.rgb(52, 211, 153)
            state.isModelSpeaking -> Color.rgb(244, 114, 182)
            state.isMuted -> Color.rgb(248, 113, 113)
            else -> Color.rgb(96, 165, 250)
        }
        orb.text = if (state.isScreenShareOn) "${state.assistantName.take(1).uppercase()}•" else state.assistantName.take(1).uppercase()
        orb.background = GradientDrawable().apply {
            shape = GradientDrawable.OVAL
            setColor(bgColor)
            setStroke(dp(3), strokeColor)
        }

        val strings = mayaStringsFor(state.language)
        screenBtn?.apply {
            text = if (state.isScreenShareOn) strings.liveScreenOn else strings.liveScreen
            setTextColor(if (state.isScreenShareOn) Color.rgb(52, 211, 153) else Color.WHITE)
        }
        muteBtn?.apply {
            text = if (state.isMuted) strings.liveUnmute else strings.liveMute
            setTextColor(if (state.isMuted) Color.rgb(252, 165, 165) else Color.WHITE)
        }
        privateBtn?.apply {
            text = if (!state.isSpeakerOn) strings.livePrivateOn else strings.livePrivate
            setTextColor(if (!state.isSpeakerOn) Color.rgb(125, 211, 252) else Color.WHITE)
        }
        openBtn?.text = strings.overlayOpen
        endBtn?.text = strings.overlayEnd
    }

    private fun detachOverlay() {
        val root = overlayRoot ?: return
        runCatching { windowManager?.removeView(root) }
        overlayRoot = null
        orbCircle = null
        controlsRow = null
        screenBtn = null
        muteBtn = null
        privateBtn = null
        openBtn = null
        endBtn = null
        layoutParams = null
        menuExpanded = false
    }

    private fun createChannelIfNeeded() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val nm = getSystemService(NotificationManager::class.java)
            if (nm.getNotificationChannel(CHANNEL_ID) == null) {
                val channel = NotificationChannel(
                    CHANNEL_ID,
                    "Maya Live Voice Call",
                    NotificationManager.IMPORTANCE_LOW
                ).apply {
                    description = "Keeps live hands-free conversation active in the background."
                    setShowBadge(false)
                }
                nm.createNotificationChannel(channel)
            }
        }
    }

    private fun buildNotification(assistantName: String, language: AppLanguage): Notification {
        val strings = mayaStringsFor(language)
        val openIntent = Intent(this, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
        }
        val openPending = PendingIntent.getActivity(
            this,
            0,
            openIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        return NotificationCompat.Builder(this, CHANNEL_ID)
            .setSmallIcon(R.mipmap.ic_launcher)
            .setContentTitle(strings.liveCallNotifTitle(assistantName))
            .setContentText(strings.liveCallNotifBody)
            .setOngoing(true)
            .setOnlyAlertOnce(true)
            .setContentIntent(openPending)
            .setPriority(NotificationCompat.PRIORITY_LOW)
            .build()
    }

    companion object {
        private const val CHANNEL_ID = "maya_live_call_channel"
        private const val NOTIFICATION_ID = 4109
        private const val ACTION_STOP = "com.example.service.ACTION_STOP_LIVE_CALL"
        private const val EXTRA_ASSISTANT_NAME = "assistant_name"
        private const val EXTRA_LANGUAGE = "app_language"

        fun start(context: Context, assistantName: String, language: AppLanguage = AppLanguage.BANGLA) {
            val intent = Intent(context, MayaLiveCallService::class.java).apply {
                putExtra(EXTRA_ASSISTANT_NAME, assistantName)
                putExtra(EXTRA_LANGUAGE, language.id)
            }
            runCatching {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                    context.startForegroundService(intent)
                } else {
                    context.startService(intent)
                }
            }
        }

        fun stop(context: Context) {
            runCatching {
                context.stopService(Intent(context, MayaLiveCallService::class.java))
            }
        }
    }
}
