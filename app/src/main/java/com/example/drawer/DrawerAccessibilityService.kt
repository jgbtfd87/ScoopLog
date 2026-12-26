package com.example.drawer

import android.accessibilityservice.AccessibilityService
import android.graphics.Bitmap
import android.graphics.Rect
import android.os.Build
import android.view.Display
import android.view.accessibility.AccessibilityEvent
import android.view.accessibility.AccessibilityNodeInfo
import java.util.concurrent.Executors

data class ScreenTextHit(
    val text: String,
    val bounds: Rect
)

class DrawerAccessibilityService : AccessibilityService() {
    private val screenshotExecutor = Executors.newSingleThreadExecutor()

    override fun onServiceConnected() {
        super.onServiceConnected()
        instance = this
        OverlayHost.start(this)
        DrawerActions.pasteText(this)
    }

    override fun onAccessibilityEvent(event: AccessibilityEvent?) {
        if (event?.eventType == AccessibilityEvent.TYPE_WINDOW_STATE_CHANGED) {
            val pkg = event.packageName?.toString()
            if (!pkg.isNullOrBlank()) RecentsStore.remember(this, pkg)
        }
    }

    override fun onInterrupt() = Unit

    override fun onDestroy() {
        if (instance === this) instance = null
        OverlayHost.stop()
        screenshotExecutor.shutdownNow()
        super.onDestroy()
    }

    fun foregroundPackage(): String? {
        return rootInActiveWindow?.packageName?.toString()
    }

    fun collectScreenText(): List<ScreenTextHit> {
        val root = rootInActiveWindow ?: return emptyList()
        val hits = mutableListOf<ScreenTextHit>()
        walk(root, hits)
        return hits
    }

    fun captureScreen(onDone: (Bitmap?) -> Unit) {
        if (Build.VERSION.SDK_INT < 30) {
            onDone(null)
            return
        }
        takeScreenshot(
            Display.DEFAULT_DISPLAY,
            screenshotExecutor,
            object : TakeScreenshotCallback {
                override fun onSuccess(screenshot: ScreenshotResult) {
                    val bitmap = Bitmap.wrapHardwareBuffer(
                        screenshot.hardwareBuffer,
                        screenshot.colorSpace
                    )?.copy(Bitmap.Config.ARGB_8888, false)
                    screenshot.hardwareBuffer.close()
                    OverlayHost.postToMain { onDone(bitmap) }
                }

                override fun onFailure(errorCode: Int) {
                    OverlayHost.postToMain { onDone(null) }
                }
            }
        )
    }

    private fun walk(node: AccessibilityNodeInfo, hits: MutableList<ScreenTextHit>) {
        val text = sequenceOf(node.text, node.contentDescription)
            .mapNotNull { it?.toString()?.trim() }
            .firstOrNull { it.isNotEmpty() }
        if (text != null) {
            val bounds = Rect()
            node.getBoundsInScreen(bounds)
            if (bounds.width() > 8 && bounds.height() > 8) {
                hits.add(ScreenTextHit(text, bounds))
            }
        }
        for (i in 0 until node.childCount) {
            val child = node.getChild(i) ?: continue
            walk(child, hits)
        }
    }

    companion object {
        @Volatile
        var instance: DrawerAccessibilityService? = null
    }
}
