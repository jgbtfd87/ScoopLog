package com.example.drawer

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class CaptureStoreTest {
    private lateinit var context: Context

    @Before
    fun setUp() {
        context = ApplicationProvider.getApplicationContext()
        context.getSharedPreferences("keith_drawer_capture", Context.MODE_PRIVATE).edit().clear().commit()
    }

    @Test
    fun screenshotAndSnipDefaultToSaveAndCopy() {
        val screenshot = CaptureStore.toggles(context, CaptureKind.SCREENSHOT)
        val snip = CaptureStore.toggles(context, CaptureKind.SNIP)
        assertTrue(screenshot.save)
        assertTrue(screenshot.copy)
        assertTrue(snip.save)
        assertTrue(snip.copy)
    }

    @Test
    fun togglesStayIndependentPerTool() {
        CaptureStore.setCopy(context, CaptureKind.SCREENSHOT, false)
        CaptureStore.setSave(context, CaptureKind.SNIP, false)
        val screenshot = CaptureStore.toggles(context, CaptureKind.SCREENSHOT)
        val snip = CaptureStore.toggles(context, CaptureKind.SNIP)
        assertTrue(screenshot.save)
        assertFalse(screenshot.copy)
        assertFalse(snip.save)
        assertTrue(snip.copy)
    }

    @Test
    fun turningOffLastCaptureToggleKeepsTheOtherOn() {
        CaptureStore.setCopy(context, CaptureKind.SCREENSHOT, false)
        CaptureStore.setSave(context, CaptureKind.SCREENSHOT, false)
        val screenshot = CaptureStore.toggles(context, CaptureKind.SCREENSHOT)
        assertFalse(screenshot.save)
        assertTrue(screenshot.copy)
        CaptureStore.setCopy(context, CaptureKind.SNIP, false)
        CaptureStore.setSave(context, CaptureKind.SNIP, false)
        val snip = CaptureStore.toggles(context, CaptureKind.SNIP)
        assertFalse(snip.save)
        assertTrue(snip.copy)
    }
}
