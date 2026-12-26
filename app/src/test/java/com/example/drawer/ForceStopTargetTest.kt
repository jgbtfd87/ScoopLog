package com.example.drawer

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ForceStopTargetTest {
    @Test
    fun chromeIsStoppableAndHomeIsNot() {
        assertTrue(ForceStopTarget.isStoppable("com.android.chrome", "com.keith.app"))
        assertTrue(ForceStopTarget.isStoppable("com.google.android.calculator", "com.keith.app"))
        assertFalse(ForceStopTarget.isStoppable("com.sec.android.app.launcher", "com.keith.app"))
        assertFalse(ForceStopTarget.isStoppable("com.keith.app", "com.keith.app"))
        assertFalse(ForceStopTarget.isStoppable("com.android.settings", "com.keith.app"))
        assertFalse(ForceStopTarget.isStoppable("com.android.systemui", "com.keith.app"))
        assertTrue(ForceStopTarget.isHome("com.sec.android.app.launcher"))
        assertFalse(ForceStopTarget.isHome("com.android.chrome"))
    }
}
