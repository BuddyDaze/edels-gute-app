package app.edelssport.shared.data

import app.edelssport.shared.Programme
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.time.Instant

class ScheduleSnapshotTest {
    @Test
    fun roundTripKeepsTheOriginalProgrammeDayAndIndependentDirectoryTimestamp() {
        val savedAt = Instant.parse("2026-12-07T08:30:00Z")
        val observedAt = Instant.parse("2026-12-06T14:00:00Z")
        val directoryAt = Instant.parse("2026-12-07T08:40:00Z")
        val programme = Programme(listOf(listOf("16:00", "ARD", "Beispiel", "")), savedAt, observedAt)
        val state = ProgrammeState(programme, listOf("ARD"), senderDirectoryCheckedAt = directoryAt)

        val restored = decodeScheduleSnapshot(state.encodeScheduleSnapshot())
        assertEquals(state, restored)
        assertEquals(Instant.parse("2026-12-06T15:00:00Z"), restored?.programme?.events?.single()?.start)
    }

    @Test
    fun invalidProgrammeDoesNotPreventAValidDirectoryFromBeingRead() {
        val snapshot = """{"version":1,"rows":[{}],"savedAt":1796657400000,"senders":["ARD","ARD",false]}"""
        assertEquals(listOf("ARD"), decodeScheduleSnapshot(snapshot)?.senders)
        assertNull(decodeScheduleSnapshot(snapshot)?.programme)
        assertNull(decodeScheduleSnapshot("""{"version":2,"senders":["ARD"]}"""))
    }
}
