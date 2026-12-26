package com.example.drawer

import android.accessibilityservice.AccessibilityService
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.media.AudioManager
import android.net.Uri
import android.os.Build
import android.provider.MediaStore
import android.provider.Settings
import android.widget.Toast
import java.io.File
import java.io.FileOutputStream

object DrawerActions {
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
        return start(context, launch).also { if (it) RecentsStore.remember(context, packageName) }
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
            val ok = bitmap != null && saveBitmap(context, bitmap, "keith-screenshot")
            toast(context, if (ok) "Screenshot saved" else "Screenshot failed")
            onDone(ok)
        }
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

    fun openCurrentAppInfo(context: Context) {
        val pkg = DrawerAccessibilityService.instance?.foregroundPackage()
        if (pkg.isNullOrBlank() || pkg == context.packageName) {
            toast(context, "No current app")
            return
        }
        val intent = Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS).apply {
            data = Uri.parse("package:$pkg")
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        start(context, intent)
    }

    fun restartCurrentApp(context: Context) {
        val pkg = DrawerAccessibilityService.instance?.foregroundPackage()
        if (pkg.isNullOrBlank() || pkg == context.packageName) {
            toast(context, "No current app")
            return
        }
        launchPackage(context, pkg)
    }

    fun openAiSelect(context: Context) {
        val candidates = listOf(
            "com.samsung.android.app.smartcapture",
            "com.samsung.android.app.cocktailbarservice"
        )
        val launched = candidates.any { launchIfPresent(context, it) }
        if (!launched) screenshot(context) {}
    }

    fun openScreenRecorder(context: Context) {
        val launched = launchIfPresent(context, "com.samsung.android.app.screenrecorder") ||
            start(context, Intent("android.media.action.SCREEN_RECORDER").addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
        if (!launched) toast(context, "Screen recorder not found")
    }

    fun openLens(context: Context) {
        val lens = Intent(Intent.ACTION_VIEW, Uri.parse("google://lens")).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        if (!start(context, lens)) {
            start(
                context,
                Intent(Intent.ACTION_VIEW, Uri.parse("https://lens.google.com")).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            )
        }
    }

    fun openSongSearch(context: Context) {
        val search = Intent(MediaStore.INTENT_ACTION_MEDIA_SEARCH).apply {
            putExtra(MediaStore.EXTRA_MEDIA_FOCUS, "vnd.android.cursor.item/audio")
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        if (!start(context, search)) {
            start(
                context,
                Intent(Intent.ACTION_WEB_SEARCH).putExtra("query", "what's this song")
                    .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            )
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

    fun saveBitmap(context: Context, bitmap: Bitmap, prefix: String): Boolean {
        return try {
            val dir = File(context.getExternalFilesDir(null), "captures").apply { mkdirs() }
            val file = File(dir, "$prefix-${System.currentTimeMillis()}.png")
            FileOutputStream(file).use { bitmap.compress(Bitmap.CompressFormat.PNG, 100, it) }
            val values = android.content.ContentValues().apply {
                put(MediaStore.Images.Media.DISPLAY_NAME, file.name)
                put(MediaStore.Images.Media.MIME_TYPE, "image/png")
            }
            val uri = context.contentResolver.insert(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, values)
            if (uri != null) {
                context.contentResolver.openOutputStream(uri)?.use { stream ->
                    bitmap.compress(Bitmap.CompressFormat.PNG, 100, stream)
                }
            }
            true
        } catch (_: Exception) {
            false
        }
    }

    fun appLabel(context: Context, packageName: String): String {
        return try {
            val info = context.packageManager.getApplicationInfo(packageName, 0)
            context.packageManager.getApplicationLabel(info).toString()
        } catch (_: Exception) {
            packageName.substringAfterLast('.')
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
}
