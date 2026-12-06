package app.edelssport.preview.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Test
import org.w3c.dom.Element
import javax.xml.parsers.DocumentBuilderFactory
import kotlin.time.Instant

class ScheduleStoreTest {
    @Test
    fun loadsLegacyScheduleWithSeparateObservationTime() {
        val fixture = javaClass.getResourceAsStream("/schedule-v023.xml")!!.use {
            DocumentBuilderFactory.newInstance().newDocumentBuilder().parse(it).documentElement
        }
        fun field(tag: String, name: String): Element {
            val values = fixture.getElementsByTagName(tag)
            return (0 until values.length).map { values.item(it) as Element }.single { it.getAttribute("name") == name }
        }
        val savedAt = field("long", "savedAt").getAttribute("value").toLong()
        val observedAt = field("long", "observedAt").getAttribute("value").toLong()
        val programme = requireNotNull(decodeProgramme(field("string", "rows").textContent, savedAt, observedAt))
        assertEquals(2, programme.events.size)
        assertEquals("Fetz 2", programme.events.first().info)
        assertEquals("Schalke – Dortmund", programme.events.first().title)
        assertEquals(Instant.fromEpochMilliseconds(observedAt), programme.observedAt)
        assertEquals(Instant.fromEpochMilliseconds(savedAt), programme.savedAt)
    }

    @Test
    fun acceptsPreviousMissingObservationTimeAndRejectsUnusablePayloads() {
        assertNotNull(decodeProgramme("""[["15:00","Das Erste","Magazin"]]""", 1796569200000))
        assertNull(decodeProgramme("""[["So.","","",""],["25:00","Das Erste","Ungültig",""]]""", 1796569200000))
        assertNull(decodeProgramme("""[42]""", 1796569200000))
        assertNull(decodeProgramme("[]", 1796569200000))
    }
}
