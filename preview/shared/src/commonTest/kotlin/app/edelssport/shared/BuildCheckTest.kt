package app.edelssport.shared

import kotlin.test.Test
import kotlin.test.assertEquals

class BuildCheckTest {
    @Test
    fun displaysTheHostPlatform() {
        assertEquals("KMP-Kern läuft auf JVM", BuildCheck.status("JVM"))
    }
}
