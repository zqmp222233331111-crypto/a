package com.example.service

import android.Manifest
import android.app.Activity
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.ContentValues
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.content.pm.ServiceInfo
import android.hardware.display.DisplayManager
import android.hardware.display.VirtualDisplay
import android.media.MediaRecorder
import android.media.projection.MediaProjection
import android.media.projection.MediaProjectionManager
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.os.IBinder
import android.os.ParcelFileDescriptor
import android.provider.MediaStore
import android.util.Log
import androidx.core.app.NotificationCompat
import androidx.core.content.ContextCompat
import com.example.MainActivity
import com.example.R
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

data class ScreenRecordingState(
    val isRecording: Boolean = false,
    val elapsedSeconds: Int = 0,
    val lastSavedUriOrPath: String = "",
    val statusMessage: String = ""
)

class MayaScreenRecorderService : Service() {

    companion object {
        private const val TAG = "MayaRecorderSvc"
        private const val CHANNEL_ID = "maya_studio_recorder_channel"
        private const val NOTIFICATION_ID = 4208

        const val ACTION_START = "com.example.action.START_STUDIO_REC"
        const val ACTION_STOP = "com.example.action.STOP_STUDIO_REC"
        const val EXTRA_RESULT_CODE = "result_code"
        const val EXTRA_RESULT_DATA = "result_data"

        private val _state = MutableStateFlow(ScreenRecordingState())
        val state: StateFlow<ScreenRecordingState> = _state.asStateFlow()

        fun startRecording(context: Context, resultCode: Int, data: Intent) {
            val intent = Intent(context, MayaScreenRecorderService::class.java).apply {
                action = ACTION_START
                putExtra(EXTRA_RESULT_CODE, resultCode)
                putExtra(EXTRA_RESULT_DATA, data)
            }
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                context.startForegroundService(intent)
            } else {
                context.startService(intent)
            }
        }

        fun stopRecording(context: Context) {
            val intent = Intent(context, MayaScreenRecorderService::class.java).apply {
                action = ACTION_STOP
            }
            context.startService(intent)
        }
    }

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private var timerJob: Job? = null
    private var mediaProjection: MediaProjection? = null
    private var virtualDisplay: VirtualDisplay? = null
    private var mediaRecorder: MediaRecorder? = null
    private var outputPfd: ParcelFileDescriptor? = null
    private var pendingMediaUri: Uri? = null
    private var legacyFilePath: String = ""

    private val projectionCallback = object : MediaProjection.Callback() {
        override fun onStop() {
            stopRecordingInternal(savedOk = true)
            stopSelf()
        }
    }

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        when (intent?.action) {
            ACTION_STOP -> {
                stopRecordingInternal(savedOk = true)
                stopSelf()
                return START_NOT_STICKY
            }
            ACTION_START -> {
                val resultCode = intent.getIntExtra(EXTRA_RESULT_CODE, Activity.RESULT_CANCELED)
                @Suppress("DEPRECATION")
                val data = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                    intent.getParcelableExtra(EXTRA_RESULT_DATA, Intent::class.java)
                } else {
                    intent.getParcelableExtra(EXTRA_RESULT_DATA)
                }
                if (resultCode != Activity.RESULT_OK || data == null) {
                    _state.value = _state.value.copy(
                        isRecording = false,
                        statusMessage = "Screen recording permission was canceled."
                    )
                    stopSelf()
                    return START_NOT_STICKY
                }
                startForegroundNotification()
                beginMediaProjection(resultCode, data)
            }
        }
        return START_NOT_STICKY
    }

    private fun startForegroundNotification() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val nm = getSystemService(NotificationManager::class.java)
            if (nm.getNotificationChannel(CHANNEL_ID) == null) {
                nm.createNotificationChannel(
                    NotificationChannel(
                        CHANNEL_ID,
                        "Maya YouTube Video Recorder",
                        NotificationManager.IMPORTANCE_LOW
                    )
                )
            }
        }
        val tapIntent = PendingIntent.getActivity(
            this,
            0,
            Intent(this, MainActivity::class.java),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        )
        val stopIntent = PendingIntent.getService(
            this,
            1,
            Intent(this, MayaScreenRecorderService::class.java).apply { action = ACTION_STOP },
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        )
        val notification = NotificationCompat.Builder(this, CHANNEL_ID)
            .setSmallIcon(R.mipmap.ic_launcher)
            .setContentTitle("Maya 3D Studio Recording")
            .setContentText("Recording YouTube video · Tap Stop when done")
            .setOngoing(true)
            .setContentIntent(tapIntent)
            .addAction(0, "Stop", stopIntent)
            .build()

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            startForeground(
                NOTIFICATION_ID,
                notification,
                ServiceInfo.FOREGROUND_SERVICE_TYPE_MEDIA_PROJECTION
            )
        } else {
            startForeground(NOTIFICATION_ID, notification)
        }
    }

    private fun beginMediaProjection(resultCode: Int, data: Intent) {
        try {
            val mpm = getSystemService(Context.MEDIA_PROJECTION_SERVICE) as MediaProjectionManager
            val proj = mpm.getMediaProjection(resultCode, data)
            if (proj == null) {
                _state.value = _state.value.copy(isRecording = false, statusMessage = "Failed to initialize MediaProjection.")
                stopSelf()
                return
            }
            mediaProjection = proj
            proj.registerCallback(projectionCallback, null)

            val metrics = resources.displayMetrics
            val width = 720
            val height = ((metrics.heightPixels.toFloat() / metrics.widthPixels.coerceAtLeast(1)) * width)
                .toInt().coerceIn(720, 1440).let { it - (it % 2) }
            val density = metrics.densityDpi

            val hasMic = ContextCompat.checkSelfPermission(this, Manifest.permission.RECORD_AUDIO) ==
                PackageManager.PERMISSION_GRANTED

            val stamp = SimpleDateFormat("yyyyMMdd_HHmmss", Locale.US).format(Date())
            val fileName = "MayaStudio_$stamp.mp4"

            val recorder = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                MediaRecorder(this)
            } else {
                @Suppress("DEPRECATION")
                MediaRecorder()
            }

            if (hasMic) {
                recorder.setAudioSource(MediaRecorder.AudioSource.MIC)
            }
            recorder.setVideoSource(MediaRecorder.VideoSource.SURFACE)
            recorder.setOutputFormat(MediaRecorder.OutputFormat.MPEG_4)

            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                val values = ContentValues().apply {
                    put(MediaStore.Video.Media.DISPLAY_NAME, fileName)
                    put(MediaStore.Video.Media.MIME_TYPE, "video/mp4")
                    put(MediaStore.Video.Media.RELATIVE_PATH, "${Environment.DIRECTORY_MOVIES}/MayaStudio")
                    put(MediaStore.Video.Media.IS_PENDING, 1)
                }
                val uri = contentResolver.insert(MediaStore.Video.Media.EXTERNAL_CONTENT_URI, values)
                    ?: error("Could not create MediaStore video entry")
                pendingMediaUri = uri
                val pfd = contentResolver.openFileDescriptor(uri, "w") ?: error("Could not open video descriptor")
                outputPfd = pfd
                recorder.setOutputFile(pfd.fileDescriptor)
            } else {
                val dir = getExternalFilesDir(Environment.DIRECTORY_MOVIES) ?: filesDir
                dir.mkdirs()
                val outFile = File(dir, fileName)
                legacyFilePath = outFile.absolutePath
                recorder.setOutputFile(legacyFilePath)
            }

            recorder.setVideoEncoder(MediaRecorder.VideoEncoder.H264)
            if (hasMic) {
                recorder.setAudioEncoder(MediaRecorder.AudioEncoder.AAC)
                recorder.setAudioEncodingBitRate(128_000)
                recorder.setAudioSamplingRate(44_100)
            }
            recorder.setVideoSize(width, height)
            recorder.setVideoFrameRate(30)
            recorder.setVideoEncodingBitRate(4_500_000)
            recorder.prepare()

            virtualDisplay = proj.createVirtualDisplay(
                "MayaStudioDisplay",
                width,
                height,
                density,
                DisplayManager.VIRTUAL_DISPLAY_FLAG_AUTO_MIRROR,
                recorder.surface,
                null,
                null
            )

            recorder.start()
            mediaRecorder = recorder

            _state.value = ScreenRecordingState(
                isRecording = true,
                elapsedSeconds = 0,
                statusMessage = "Recording started..."
            )
            timerJob?.cancel()
            timerJob = scope.launch {
                while (isActive && _state.value.isRecording) {
                    delay(1000L)
                    _state.value = _state.value.copy(elapsedSeconds = _state.value.elapsedSeconds + 1)
                }
            }
        } catch (e: Exception) {
            Log.e(TAG, "Failed to start screen recorder", e)
            _state.value = ScreenRecordingState(
                isRecording = false,
                statusMessage = "Recording failed: ${e.localizedMessage}"
            )
            stopRecordingInternal(savedOk = false)
            stopSelf()
        }
    }

    private fun stopRecordingInternal(savedOk: Boolean) {
        timerJob?.cancel()
        timerJob = null
        runCatching { virtualDisplay?.release() }; virtualDisplay = null
        runCatching { mediaRecorder?.stop() }
        runCatching { mediaRecorder?.release() }; mediaRecorder = null
        runCatching { outputPfd?.close() }; outputPfd = null
        runCatching {
            mediaProjection?.unregisterCallback(projectionCallback)
            mediaProjection?.stop()
        }; mediaProjection = null

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            pendingMediaUri?.let { uri ->
                if (savedOk) {
                    val cv = ContentValues().apply { put(MediaStore.Video.Media.IS_PENDING, 0) }
                    runCatching { contentResolver.update(uri, cv, null, null) }
                    _state.value = ScreenRecordingState(
                        isRecording = false,
                        lastSavedUriOrPath = uri.toString(),
                        statusMessage = "Saved to Movies/MayaStudio!"
                    )
                } else {
                    runCatching { contentResolver.delete(uri, null, null) }
                }
                pendingMediaUri = null
            }
        } else if (savedOk && legacyFilePath.isNotBlank()) {
            _state.value = ScreenRecordingState(
                isRecording = false,
                lastSavedUriOrPath = legacyFilePath,
                statusMessage = "Saved: $legacyFilePath"
            )
        }
    }

    override fun onDestroy() {
        stopRecordingInternal(savedOk = false)
        scope.cancel()
        super.onDestroy()
    }
}
