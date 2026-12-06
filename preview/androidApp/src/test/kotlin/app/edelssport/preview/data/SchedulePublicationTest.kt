package app.edelssport.preview.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class SchedulePublicationTest {
    @Test
    fun findsTheApprovedEmbedAndNormalizesTheStationDirectory() {
        val source = SchedulePublication.parse(
            """
            <iframe src="https://cryptpad.fr.invalid/pad/#/2/pad/view/wrong/embed/"></iframe>
            <IFRAME title="Sendeplan" src='https://cryptpad.fr/pad/#/2/pad/view/fixture/embed/'></IFRAME>
            <a href="/overview" target="PLAYER"><span>Das</span> Erste</a>
            <a href="/overview" target="player">Das Erste</a>
            <a href="/overview">Fetz HP</a>
            <a href="/off" target="player">Player-Off</a>
            <a href="/schedule">Sendeplan</a>
            """.trimIndent(),
        )
        assertEquals("https://cryptpad.fr/pad/#/2/pad/view/fixture/embed/", source.embed)
        assertEquals(listOf("Das Erste", "Fetz HP"), source.senders)
    }

    @Test
    fun senderDirectoryRemainsAvailableIfThePlanFrameChanges() {
        val source = SchedulePublication.parse(
            """
            <a target="player">ZDF</a>
            <iframe src="https://cryptpad.fr:81/pad/#/2/pad/view/wrong/embed/"></iframe>
            <iframe src="https://cryptpad.fr/pad/#/2/pad/edit/wrong/embed/"></iframe>
            <iframe src="https://name@cryptpad.fr/pad/#/2/pad/view/wrong/embed/"></iframe>
            """.trimIndent(),
        )
        assertNull(source.embed)
        assertEquals(listOf("ZDF"), source.senders)
    }
}
