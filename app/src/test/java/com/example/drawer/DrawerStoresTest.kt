package com.example.drawer

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class DrawerStoresTest {
    private lateinit var context: Context

    @Before
    fun setUp() {
        context = ApplicationProvider.getApplicationContext()
        context.getSharedPreferences("keith_drawer_clipboard", Context.MODE_PRIVATE).edit().clear().commit()
        context.getSharedPreferences("keith_drawer_notes", Context.MODE_PRIVATE).edit().clear().commit()
        context.getSharedPreferences("keith_drawer_recents", Context.MODE_PRIVATE).edit().clear().commit()
    }

    @Test
    fun clipboardKeepsNewestUniqueClipAndHonorsPin() {
        ClipboardStore.add(context, "first")
        ClipboardStore.add(context, "second")
        ClipboardStore.add(context, "first")
        val listed = ClipboardStore.list(context)
        assertEquals("first", listed.first().text)
        ClipboardStore.togglePin(context, listed.first().id)
        ClipboardStore.clearUnpinned(context)
        val remaining = ClipboardStore.list(context)
        assertEquals(1, remaining.size)
        assertTrue(remaining.first().pinned)
    }

    @Test
    fun notesSaveEditAndPin() {
        val note = NotesStore.upsert(context, null, "door code")
        requireNotNull(note)
        NotesStore.upsert(context, note.id, "door code 12")
        NotesStore.togglePin(context, note.id)
        val listed = NotesStore.list(context)
        assertEquals(1, listed.size)
        assertEquals("door code 12", listed.first().text)
        assertTrue(listed.first().pinned)
    }

    @Test
    fun recentsRememberLatestPackageFirst() {
        RecentsStore.remember(context, "com.aistudio.boards.kxmrvq")
        RecentsStore.remember(context, "com.aistudio.cadence.mxbqkp")
        RecentsStore.remember(context, "com.aistudio.boards.kxmrvq")
        assertEquals(
            listOf("com.aistudio.boards.kxmrvq", "com.aistudio.cadence.mxbqkp"),
            RecentsStore.list(context)
        )
    }
}
