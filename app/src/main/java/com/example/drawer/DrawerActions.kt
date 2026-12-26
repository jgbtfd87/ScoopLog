package com.example.drawer

import android.accessibilityservice.AccessibilityService
import android.content.ClipData
import android.content.ClipboardManager
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.hardware.camera2.CameraCharacteristics
import android.hardware.camera2.CameraManager
import android.graphics.Bitmap
import android.graphics.Rect
import android.media.AudioManager
import android.net.Uri
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.provider.MediaStore
import android.provider.Settings
import android.widget.Toast
import androidx.core.content.FileProvider
import java.io.File
import java.io.FileOutputStream

object DrawerActions {
    private var flashlightOn = false
    fun copyText(context: Context, text: String) {
        val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
        clipboard.setPrimaryClip(ClipData.newPlainText("Keith", text))
        ClipboardStore.add(context, text)
    }

    fun pasteText(context: Context): String? {
        val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
        val text = clipboard.primaryClip?.getItemAt(0)?.coerceToText(context)?.toString()
        if (!text.isNullOrBlank()) ClipboardStore.add(context, text)
        return text
    }

    fun launchPackage(context: Context, packageName: String): Boolean {
        val launch = when (packageName) {
            "com.android.settings" -> Intent(Settings.ACTION_SETTINGS)
            else -> context.packageManager.getLaunchIntentForPackage(packageName)
        } ?: return false
        launch.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        return start(context, launch)
    }

    fun openDrawerSettings(context: Context) {
        val intent = Intent(context, com.example.MainActivity::class.java).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP)
            putExtra(com.example.MainActivity.EXTRA_OPEN_DRAWER_SETTINGS, true)
        }
        start(context, intent)
    }

    fun screenshot(context: Context, onDone: (Boolean) -> Unit) {
        val service = DrawerAccessibilityService.instance
        if (service == null) {
            toast(context, "Turn on Keith accessibility for screenshots")
            onDone(false)
            return
        }
        service.captureScreen { bitmap ->
            if (bitmap == null) {
                toast(context, "Screenshot failed")
                onDone(false)
                return@captureScreen
            }
            onDone(deliverCapture(context, bitmap, CaptureKind.SCREENSHOT, "keith-screenshot"))
        }
    }

    fun snip(context: Context, bitmap: Bitmap): Boolean {
        return deliverCapture(context, bitmap, CaptureKind.SNIP, "keith-snip")
    }

    fun crop(bitmap: Bitmap, rect: Rect): Bitmap? {
        val left = rect.left.coerceIn(0, bitmap.width - 1)
        val top = rect.top.coerceIn(0, bitmap.height - 1)
        val right = rect.right.coerceIn(left + 1, bitmap.width)
        val bottom = rect.bottom.coerceIn(top + 1, bitmap.height)
        val width = right - left
        val height = bottom - top
        if (width < 8 || height < 8) return null
        return Bitmap.createBitmap(bitmap, left, top, width, height)
    }

    fun captureForPicker(onDone: (Bitmap?) -> Unit) {
        val service = DrawerAccessibilityService.instance
        if (service == null) {
            onDone(null)
            return
        }
        service.captureScreen(onDone)
    }

    fun toggleAutoRotate(context: Context): Boolean {
        if (!Settings.System.canWrite(context)) {
            toast(context, "Allow Keith to modify system settings")
            context.startActivity(
                Intent(Settings.ACTION_MANAGE_WRITE_SETTINGS).apply {
                    data = Uri.parse("package:${context.packageName}")
                    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                }
            )
            return false
        }
        val current = Settings.System.getInt(
            context.contentResolver,
            Settings.System.ACCELEROMETER_ROTATION,
            0
        )
        val next = if (current == 1) 0 else 1
        Settings.System.putInt(
            context.contentResolver,
            Settings.System.ACCELEROMETER_ROTATION,
            next
        )
        toast(context, if (next == 1) "Auto-rotate on" else "Auto-rotate off")
        return true
    }

    fun toggleFlashlight(context: Context) {
        val camera = context.getSystemService(Context.CAMERA_SERVICE) as CameraManager
        val id = camera.cameraIdList.firstOrNull { cameraId ->
            camera.getCameraCharacteristics(cameraId)
                .get(CameraCharacteristics.FLASH_INFO_AVAILABLE) == true
        }
        if (id == null) {
            toast(context, "Flashlight not found")
            return
        }
        flashlightOn = !flashlightOn
        try {
            camera.setTorchMode(id, flashlightOn)
            toast(context, if (flashlightOn) "Flashlight on" else "Flashlight off")
        } catch (_: Exception) {
            flashlightOn = false
            toast(context, "Allow Keith to use the camera for flashlight")
        }
    }

    fun cycleBrightness(context: Context) {
        if (!Settings.System.canWrite(context)) {
            toast(context, "Allow Keith to modify system settings")
            context.startActivity(
                Intent(Settings.ACTION_MANAGE_WRITE_SETTINGS).apply {
                    data = Uri.parse("package:${context.packageName}")
                    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                }
            )
            return
        }
        val current = Settings.System.getInt(context.contentResolver, Settings.System.SCREEN_BRIGHTNESS, 128)
        val next = when {
            current < 64 -> 96
            current < 128 -> 160
            current < 200 -> 255
            else -> 48
        }
        Settings.System.putInt(context.contentResolver, Settings.System.SCREEN_BRIGHTNESS_MODE, 0)
        Settings.System.putInt(context.contentResolver, Settings.System.SCREEN_BRIGHTNESS, next)
        toast(context, "Brightness ${((next / 255f) * 100).toInt()}%")
    }

    fun showVolume(context: Context) {
        val audio = context.getSystemService(Context.AUDIO_SERVICE) as AudioManager
        audio.adjustStreamVolume(
            AudioManager.STREAM_MUSIC,
            AudioManager.ADJUST_SAME,
            AudioManager.FLAG_SHOW_UI
        )
    }

    fun openWifiSettings(context: Context) {
        start(context, Intent(Settings.ACTION_WIFI_SETTINGS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
    }

    fun openBluetoothSettings(context: Context) {
        start(context, Intent(Settings.ACTION_BLUETOOTH_SETTINGS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
    }

    fun openDndSettings(context: Context) {
        val intent = if (Build.VERSION.SDK_INT >= 28) {
            Intent(Settings.ACTION_ZEN_MODE_PRIORITY_SETTINGS)
        } else {
            Intent(Settings.ACTION_SOUND_SETTINGS)
        }
        start(context, intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
    }

    fun currentUserPackage(context: Context): String? {
        return DrawerAccessibilityService.instance?.currentUserPackage()
    }

    fun forceStopCurrentApp(context: Context, packageName: String?, relaunch: Boolean) {
        val pkg = packageName?.takeIf { ForceStopTarget.isStoppable(it, context.packageName) }
        if (pkg == null) {
            toast(context, "No current app")
            return
        }
        val intent = Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS).apply {
            data = Uri.parse("package:$pkg")
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        if (!start(context, intent)) {
            toast(context, "Could not stop app")
            return
        }
        pollForceStop(context.applicationContext, pkg, relaunch, attempt = 0, clickedStop = false)
    }

    private fun pollForceStop(
        context: Context,
        packageName: String,
        relaunch: Boolean,
        attempt: Int,
        clickedStop: Boolean
    ) {
        val service = DrawerAccessibilityService.instance
        if (service == null) {
            toast(context, "Could not stop app")
            return
        }
        if (!clickedStop) {
            val enabled = service.viewIdEnabled(FORCE_STOP_BUTTON_ID)
            if (enabled == true && service.clickViewId(FORCE_STOP_BUTTON_ID)) {
                forceStopHandler.postDelayed({
                    pollForceStop(context, packageName, relaunch, attempt + 1, clickedStop = true)
                }, 220)
                return
            }
            if (enabled == false) {
                finishForceStop(context, packageName, relaunch, stopped = false)
                return
            }
        } else if (service.clickViewId(FORCE_STOP_OK_ID) || service.clickLabeled("OK")) {
            forceStopHandler.postDelayed({
                finishForceStop(context, packageName, relaunch, stopped = true)
            }, 280)
            return
        }
        if (attempt >= 16) {
            toast(context, "Could not stop app")
            return
        }
        forceStopHandler.postDelayed({
            pollForceStop(context, packageName, relaunch, attempt + 1, clickedStop)
        }, 220)
    }

    private fun finishForceStop(
        context: Context,
        packageName: String,
        relaunch: Boolean,
        stopped: Boolean
    ) {
        if (relaunch) {
            forceStopHandler.postDelayed({
                if (!launchPackage(context, packageName)) toast(context, "Could not reopen app")
            }, 350)
            return
        }
        home()
        toast(context, if (stopped) "App stopped" else "App already stopped")
    }

    fun openAiSelect(context: Context) {
        val intent = Intent("com.sec.spen.smartselect.SMART_SELECT_PLUS_SERVICE").apply {
            setClassName(
                "com.samsung.android.app.smartcapture",
                "com.samsung.android.app.smartcapture.aiassist.controller.AiAssistSmartSelectActivity"
            )
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        if (!start(context, intent)) toast(context, "AI Select not found")
    }

    fun openScreenRecorder(context: Context) {
        if (ScreenRecordService.running) {
            ScreenRecordService.stop(context)
            return
        }
        val intent = Intent(context, ScreenRecordPermissionActivity::class.java).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        if (!start(context, intent)) toast(context, "Could not start Keith recorder")
    }

    fun openQrScanner(context: Context) {
        val intent = Intent(context, QrScanActivity::class.java).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        if (!start(context, intent)) toast(context, "QR scanner unavailable")
    }

    fun openQrUrl(context: Context, raw: String, packageName: String? = null): Boolean {
        val uri = QrPayload.openableUri(raw) ?: return false
        val view = Intent(Intent.ACTION_VIEW, uri).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        if (!packageName.isNullOrBlank()) {
            return start(context, Intent(view).setPackage(packageName))
        }
        val isWeb = QrPayload.webUri(raw) != null
        if (!isWeb) return start(context, view)
        return when (QrStore.urlLaunch(context)) {
            QrUrlLaunch.CHROME -> {
                val chrome = Intent(view).setPackage("com.android.chrome")
                if (start(context, chrome)) true
                else {
                    toast(context, "Chrome not found, using default browser")
                    start(context, view)
                }
            }
            QrUrlLaunch.DEFAULT -> start(context, view)
            QrUrlLaunch.ASK -> start(
                context,
                Intent.createChooser(view, "Open QR link").addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            )
        }
    }

    fun openLens(context: Context) {
        if (lensPresent(context) && start(context, lensIntent())) return
        start(
            context,
            Intent(Intent.ACTION_VIEW, Uri.parse("https://lens.google.com")).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        )
    }

    internal fun lensIntent(): Intent {
        return Intent(Intent.ACTION_MAIN).apply {
            setClassName(LENS_PACKAGE, LENS_ACTIVITY)
            addCategory(Intent.CATEGORY_LAUNCHER)
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
    }

    internal fun lensPresent(context: Context): Boolean {
        return try {
            context.packageManager.getActivityInfo(ComponentName(LENS_PACKAGE, LENS_ACTIVITY), 0)
            true
        } catch (_: Exception) {
            false
        }
    }

    fun searchText(context: Context, text: String) {
        start(
            context,
            Intent(Intent.ACTION_WEB_SEARCH).putExtra("query", text).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        )
    }

    fun shareText(context: Context, text: String) {
        val send = Intent(Intent.ACTION_SEND).apply {
            type = "text/plain"
            putExtra(Intent.EXTRA_TEXT, text)
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        start(context, Intent.createChooser(send, "Share").addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
    }

    fun translateText(context: Context, text: String) {
        val uri = Uri.parse("https://translate.google.com/?sl=auto&tl=en&text=${Uri.encode(text)}")
        start(context, Intent(Intent.ACTION_VIEW, uri).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
    }

    fun global(action: Int): Boolean {
        return DrawerAccessibilityService.instance?.performGlobalAction(action) == true
    }

    fun back() = global(AccessibilityService.GLOBAL_ACTION_BACK)
    fun home() = global(AccessibilityService.GLOBAL_ACTION_HOME)
    fun recents() = global(AccessibilityService.GLOBAL_ACTION_RECENTS)
    fun notifications() = global(AccessibilityService.GLOBAL_ACTION_NOTIFICATIONS)
    fun quickSettings() = global(AccessibilityService.GLOBAL_ACTION_QUICK_SETTINGS)
    fun lockScreen(): Boolean {
        return if (Build.VERSION.SDK_INT >= 28) {
            global(AccessibilityService.GLOBAL_ACTION_LOCK_SCREEN)
        } else {
            false
        }
    }

    fun adjustVolume(context: Context, raise: Boolean) {
        val audio = context.getSystemService(Context.AUDIO_SERVICE) as AudioManager
        audio.adjustStreamVolume(
            AudioManager.STREAM_MUSIC,
            if (raise) AudioManager.ADJUST_RAISE else AudioManager.ADJUST_LOWER,
            AudioManager.FLAG_SHOW_UI
        )
    }

    fun deliverCapture(context: Context, bitmap: Bitmap, kind: CaptureKind, prefix: String): Boolean {
        val toggles = CaptureStore.toggles(context, kind)
        if (!toggles.save && !toggles.copy) {
            toast(context, "Turn on Save or Clipboard")
            return false
        }
        val savedUri = if (toggles.save) saveBitmap(context, bitmap, prefix) else null
        val copyUri = savedUri ?: if (toggles.copy) cacheUri(context, bitmap, prefix) else null
        val copied = toggles.copy && copyUri != null && copyImage(context, copyUri)
        val saved = toggles.save && savedUri != null
        val label = if (kind == CaptureKind.SNIP) "Snip" else "Screenshot"
        val message = when {
            saved && copied -> "$label saved and copied"
            saved -> "$label saved"
            copied -> "$label copied"
            else -> "$label failed"
        }
        toast(context, message)
        return saved || copied
    }

    fun saveBitmap(context: Context, bitmap: Bitmap, prefix: String): Uri? {
        return try {
            val dir = File(context.getExternalFilesDir(null), "captures").apply { mkdirs() }
            val file = File(dir, "$prefix-${System.currentTimeMillis()}.png")
            FileOutputStream(file).use { bitmap.compress(Bitmap.CompressFormat.PNG, 100, it) }
            val values = android.content.ContentValues().apply {
                put(MediaStore.Images.Media.DISPLAY_NAME, file.name)
                put(MediaStore.Images.Media.MIME_TYPE, "image/png")
                put(MediaStore.Images.Media.RELATIVE_PATH, "Pictures/Keith")
            }
            val uri = context.contentResolver.insert(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, values)
            if (uri != null) {
                context.contentResolver.openOutputStream(uri)?.use { stream ->
                    bitmap.compress(Bitmap.CompressFormat.PNG, 100, stream)
                }
            }
            uri
        } catch (_: Exception) {
            null
        }
    }

    private fun cacheUri(context: Context, bitmap: Bitmap, prefix: String): Uri? {
        return try {
            val dir = File(context.cacheDir, "captures").apply { mkdirs() }
            val file = File(dir, "$prefix-${System.currentTimeMillis()}.png")
            FileOutputStream(file).use { bitmap.compress(Bitmap.CompressFormat.PNG, 100, it) }
            FileProvider.getUriForFile(context, "${context.packageName}.captures", file)
        } catch (_: Exception) {
            null
        }
    }

    private fun copyImage(context: Context, uri: Uri): Boolean {
        return try {
            val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
            clipboard.setPrimaryClip(ClipData.newUri(context.contentResolver, "Keith", uri))
            true
        } catch (_: Exception) {
            false
        }
    }

    fun canLaunch(context: Context, packageName: String): Boolean {
        return try {
            context.packageManager.getLaunchIntentForPackage(packageName) != null ||
                packageName == "com.android.settings"
        } catch (_: PackageManager.NameNotFoundException) {
            false
        }
    }

    private fun launchIfPresent(context: Context, packageName: String): Boolean {
        if (!canLaunch(context, packageName)) return false
        return launchPackage(context, packageName)
    }

    private fun start(context: Context, intent: Intent): Boolean {
        return try {
            context.startActivity(intent)
            true
        } catch (_: Exception) {
            false
        }
    }

    fun toast(context: Context, message: String) {
        Toast.makeText(context.applicationContext, message, Toast.LENGTH_SHORT).show()
    }

    internal const val LENS_PACKAGE = "com.google.ar.lens"
    internal const val LENS_ACTIVITY = "com.google.vr.apps.ornament.app.lens.LensLauncherActivity"
    private const val FORCE_STOP_BUTTON_ID = "com.android.settings:id/forcestop_button"
    private const val FORCE_STOP_OK_ID = "android:id/button1"
    private val forceStopHandler = Handler(Looper.getMainLooper())
}
