package com.example.drawer

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.ContentValues
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.graphics.Color
import android.graphics.PixelFormat
import android.graphics.drawable.GradientDrawable
import android.hardware.display.DisplayManager
import android.hardware.display.VirtualDisplay
import android.media.MediaRecorder
import android.media.projection.MediaProjection
import android.media.projection.MediaProjectionManager
import android.os.Build
import android.os.Handler
import android.os.IBinder
import android.os.Looper
import android.provider.MediaStore
import android.view.Gravity
import android.view.View
import android.view.WindowManager
import android.widget.TextView
import androidx.core.app.NotificationCompat
import androidx.core.app.ServiceCompat
import java.io.File
import java.io.FileInputStream

class ScreenRecordService : Service() {
    private val mainHandler = Handler(Looper.getMainLooper())
    private var projection: MediaProjection? = null
    private var recorder: MediaRecorder? = null
    private var display: VirtualDisplay? = null
    private var overlay: View? = null
    private var outputFile: File? = null
    private var savedName: String? = null

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        if (intent?.action == ACTION_STOP) {
            stopRecording()
            return START_NOT_STICKY
        }
        val resultCode = intent?.getIntExtra(EXTRA_RESULT_CODE, 0) ?: 0
        val data = if (Build.VERSION.SDK_INT >= 33) {
            intent?.getParcelableExtra(EXTRA_DATA, Intent::class.java)
        } else {
            @Suppress("DEPRECATION")
            intent?.getParcelableExtra(EXTRA_DATA)
        }
        if (resultCode == 0 || data == null) {
            stopSelf()
            return START_NOT_STICKY
        }
        startAsForeground()
        startRecording(resultCode, data)
        return START_STICKY
    }

    override fun onDestroy() {
        releaseCapture()
        hideOverlay()
        running = false
        super.onDestroy()
    }

    private fun startAsForeground() {
        createChannel()
        val stop = PendingIntent.getService(
            this,
            1,
            Intent(this, ScreenRecordService::class.java).setAction(ACTION_STOP),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        val notification = NotificationCompat.Builder(this, CHANNEL_ID)
            .setSmallIcon(android.R.drawable.presence_video_online)
            .setContentTitle("Keith is recording")
            .setContentText("Tap Stop, REC, or Recorder to finish")
            .setOngoing(true)
            .setCategory(Notification.CATEGORY_SERVICE)
            .addAction(0, "Stop", stop)
            .build()
        ServiceCompat.startForeground(
            this,
            NOTIFICATION_ID,
            notification,
            if (Build.VERSION.SDK_INT >= 29) {
                ServiceInfo.FOREGROUND_SERVICE_TYPE_MEDIA_PROJECTION
            } else {
                0
            }
        )
    }

    private fun startRecording(resultCode: Int, data: Intent) {
        if (recorder != null) return
        val metrics = resources.displayMetrics
        val width = even(metrics.widthPixels)
        val height = even(metrics.heightPixels)
        val density = metrics.densityDpi
        val file = File(cacheDir, recordFileName(System.currentTimeMillis()))
        outputFile = file
        savedName = file.name
        try {
            val manager = getSystemService(MEDIA_PROJECTION_SERVICE) as MediaProjectionManager
            val mediaProjection = manager.getMediaProjection(resultCode, data)
                ?: throw IllegalStateException("MediaProjection missing")
            mediaProjection.registerCallback(object : MediaProjection.Callback() {
                override fun onStop() {
                    mainHandler.post { stopRecording() }
                }
            }, mainHandler)
            projection = mediaProjection

            val mediaRecorder = if (Build.VERSION.SDK_INT >= 31) {
                MediaRecorder(this)
            } else {
                @Suppress("DEPRECATION")
                MediaRecorder()
            }
            mediaRecorder.setVideoSource(MediaRecorder.VideoSource.SURFACE)
            mediaRecorder.setOutputFormat(MediaRecorder.OutputFormat.MPEG_4)
            mediaRecorder.setVideoEncoder(MediaRecorder.VideoEncoder.H264)
            mediaRecorder.setVideoSize(width, height)
            mediaRecorder.setVideoFrameRate(30)
            mediaRecorder.setVideoEncodingBitRate((width * height * 4).coerceAtLeast(4_000_000))
            mediaRecorder.setOutputFile(file.absolutePath)
            mediaRecorder.prepare()
            recorder = mediaRecorder
            display = mediaProjection.createVirtualDisplay(
                "KeithRecord",
                width,
                height,
                density,
                DisplayManager.VIRTUAL_DISPLAY_FLAG_AUTO_MIRROR,
                mediaRecorder.surface,
                null,
                mainHandler
            )
            mediaRecorder.start()
            running = true
            showOverlay()
            DrawerActions.toast(this, "Recording. Tap REC or Recorder to stop.")
        } catch (_: Exception) {
            DrawerActions.toast(this, "Recording failed to start")
            stopRecording()
        }
    }

    private fun stopRecording() {
        val file = outputFile
        val name = savedName
        try {
            recorder?.stop()
        } catch (_: Exception) {
        }
        releaseCapture()
        hideOverlay()
        running = false
        val saved = if (file != null && name != null && file.exists() && file.length() > 0L) {
            publish(file, name)
        } else {
            null
        }
        file?.delete()
        if (saved != null) {
            DrawerActions.toast(this, "Saved Movies/Keith/$name")
        } else {
            DrawerActions.toast(this, "Recording stopped")
        }
        stopForeground(STOP_FOREGROUND_REMOVE)
        stopSelf()
    }

    private fun publish(file: File, name: String): String? {
        return try {
            val values = ContentValues().apply {
                put(MediaStore.Video.Media.DISPLAY_NAME, name)
                put(MediaStore.Video.Media.MIME_TYPE, "video/mp4")
                put(MediaStore.Video.Media.RELATIVE_PATH, RECORD_RELATIVE_PATH)
            }
            val uri = contentResolver.insert(MediaStore.Video.Media.EXTERNAL_CONTENT_URI, values) ?: return null
            contentResolver.openOutputStream(uri)?.use { output ->
                FileInputStream(file).use { input -> input.copyTo(output) }
            }
            uri.toString()
        } catch (_: Exception) {
            null
        }
    }

    private fun releaseCapture() {
        runCatching { display?.release() }
        display = null
        runCatching { recorder?.reset() }
        runCatching { recorder?.release() }
        recorder = null
        runCatching { projection?.stop() }
        projection = null
        outputFile = null
    }

    private fun showOverlay() {
        if (overlay != null) return
        val wm = getSystemService(WINDOW_SERVICE) as WindowManager
        val view = TextView(this).apply {
            text = "REC"
            textSize = 14f
            setTextColor(Color.WHITE)
            gravity = Gravity.CENTER
            background = GradientDrawable().apply {
                setColor(Color.parseColor("#E0D32F2F"))
                cornerRadius = 28f
            }
            setPadding(28, 12, 28, 12)
            setOnClickListener { stopRecording() }
        }
        val params = WindowManager.LayoutParams(
            WindowManager.LayoutParams.WRAP_CONTENT,
            WindowManager.LayoutParams.WRAP_CONTENT,
            WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
                WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN,
            PixelFormat.TRANSLUCENT
        ).apply {
            gravity = Gravity.TOP or Gravity.CENTER_HORIZONTAL
            y = 140
        }
        runCatching { wm.addView(view, params) }
        overlay = view
    }

    private fun hideOverlay() {
        val view = overlay ?: return
        val wm = getSystemService(WINDOW_SERVICE) as WindowManager
        runCatching { wm.removeView(view) }
        overlay = null
    }

    private fun createChannel() {
        if (Build.VERSION.SDK_INT < 26) return
        val manager = getSystemService(NOTIFICATION_SERVICE) as NotificationManager
        manager.createNotificationChannel(
            NotificationChannel(CHANNEL_ID, "Screen recording", NotificationManager.IMPORTANCE_LOW)
        )
    }

    companion object {
        const val RECORD_RELATIVE_PATH = "Movies/Keith"
        private const val CHANNEL_ID = "keith_record"
        private const val NOTIFICATION_ID = 42
        private const val ACTION_STOP = "com.keith.app.STOP_RECORD"
        private const val EXTRA_RESULT_CODE = "result_code"
        private const val EXTRA_DATA = "data"

        @Volatile
        var running: Boolean = false
            private set

        fun start(context: Context, resultCode: Int, data: Intent) {
            val intent = Intent(context, ScreenRecordService::class.java).apply {
                putExtra(EXTRA_RESULT_CODE, resultCode)
                putExtra(EXTRA_DATA, data)
            }
            if (Build.VERSION.SDK_INT >= 26) {
                context.startForegroundService(intent)
            } else {
                context.startService(intent)
            }
        }

        fun stop(context: Context) {
            context.startService(
                Intent(context, ScreenRecordService::class.java).setAction(ACTION_STOP)
            )
        }

        fun recordFileName(now: Long): String = "keith-record-$now.mp4"

        fun even(value: Int): Int = if (value % 2 == 0) value else value - 1
    }
}
