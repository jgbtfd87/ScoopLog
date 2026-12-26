package com.example.drawer

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class QrPayloadTest {
    private lateinit var context: Context

    @Before
    fun setUp() {
        context = ApplicationProvider.getApplicationContext()
        context.getSharedPreferences("keith_drawer_qr", Context.MODE_PRIVATE).edit().clear().commit()
        QrHistory.clear(context)
    }

    @Test
    fun normalizeTrimsAndDropsBlank() {
        assertEquals("https://keith.app", QrPayload.normalize("  https://keith.app  "))
        assertEquals("", QrPayload.normalize("   "))
        assertEquals("", QrPayload.normalize(null))
    }

    @Test
    fun openableUriAcceptsLinksAndRejectsPlainText() {
        assertNotNull(QrPayload.openableUri("https://example.com/path"))
        assertNotNull(QrPayload.webUri("www.example.com"))
        assertNotNull(QrPayload.openableUri("mailto:jeff@example.com"))
        assertNull(QrPayload.openableUri("just some text"))
        assertNull(QrPayload.openableUri("WIFI:T:WPA;S:home;P:secret;;"))
        assertNull(QrPayload.webUri("mailto:jeff@example.com"))
    }

    @Test
    fun urlLaunchDefaultsToChromeAndPersistsChoice() {
        assertEquals(QrUrlLaunch.CHROME, QrStore.urlLaunch(context))
        QrStore.setUrlLaunch(context, QrUrlLaunch.ASK)
        assertEquals(QrUrlLaunch.ASK, QrStore.urlLaunch(context))
    }

    @Test
    fun previewParsesHtmlTitle() {
        assertEquals("Keith QR", QrPreview.parseTitle("<html><title> Keith QR </title></html>"))
        assertEquals("A & B", QrPreview.parseTitle("<TITLE>A &amp; B</TITLE>"))
        assertEquals(null, QrPreview.parseTitle("<html></html>"))
    }

    @Test
    fun inspectFlagsUnsafeLinksAndReadsWifi() {
        val inspection = QrInspect.inspect("http://192.168.0.12/login?utm_source=qr&keep=1")
        assertEquals(QrKind.WEB, inspection.kind)
        assertEquals("http://192.168.0.12/login?keep=1", inspection.cleanedUrl)
        assertTrue(inspection.warnings.any { it.contains("HTTP") })
        assertTrue(inspection.warnings.any { it.contains("IP") })
        val wifi = QrInspect.parseWifi("WIFI:T:WPA;S:Home;P:secret;H:true;;")
        assertEquals("Home", wifi?.ssid)
        assertEquals("secret", wifi?.password)
        assertEquals(true, wifi?.hidden)
    }

    @Test
    fun historyKeepsNewestUniqueScan() {
        QrHistory.add(context, "first")
        QrHistory.add(context, "second")
        QrHistory.add(context, "first")
        val items = QrHistory.items(context)
        assertEquals("first", items.first().value)
        assertEquals(2, items.size)
    }

    @Test
    fun inspectReadsContactAndEventCards() {
        val contact = QrInspect.inspect("BEGIN:VCARD\nFN:Jeff Vibe\nTEL:555-0100\nEMAIL:jeff@example.com\nEND:VCARD")
        assertEquals(QrKind.CONTACT, contact.kind)
        assertEquals("Jeff Vibe", contact.contact?.name)
        assertEquals("555-0100", contact.contact?.phone)
        val event = QrInspect.inspect("BEGIN:VEVENT\nSUMMARY:Standup\nDTSTART:20261226T140000\nLOCATION:Desk\nEND:VEVENT")
        assertEquals(QrKind.EVENT, event.kind)
        assertEquals("Standup", event.event?.title)
        assertEquals("Desk", event.event?.location)
    }
}
