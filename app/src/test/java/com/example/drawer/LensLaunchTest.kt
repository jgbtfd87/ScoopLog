package com.example.drawer

import android.content.Intent
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class LensLaunchTest {
    @Test
    fun lensIntentTargetsS25LensLauncherActivity() {
        val intent = DrawerActions.lensIntent()
        assertEquals(Intent.ACTION_MAIN, intent.action)
        assertEquals(DrawerActions.LENS_PACKAGE, intent.component?.packageName)
        assertEquals(DrawerActions.LENS_ACTIVITY, intent.component?.className)
        assertTrue(intent.categories?.contains(Intent.CATEGORY_LAUNCHER) == true)
        assertTrue(intent.flags and Intent.FLAG_ACTIVITY_NEW_TASK != 0)
    }
}
