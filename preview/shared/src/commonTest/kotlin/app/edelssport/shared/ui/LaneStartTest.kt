package app.edelssport.shared.ui

import kotlin.test.Test
import kotlin.test.assertFalse
import kotlin.test.assertTrue

/** A lane nobody is in stays on its first card when the station order puts others in front. */
class LaneStartTest {
    @Test
    fun untouchedLaneGoesBackToTheNewFirstCard() {
        val lane = LaneStart()
        assertFalse(lane.keepAtStart("station:Das Erste", atStart = true))
        // The first plan has arrived: ZDF is used most and now leads the row.
        assertTrue(lane.keepAtStart("station:ZDF", atStart = true))
    }

    @Test
    fun sameFirstCardLeavesTheLaneAlone() {
        val lane = LaneStart()
        lane.keepAtStart("station:ZDF", atStart = true)
        assertFalse(lane.keepAtStart("station:ZDF", atStart = true))
    }

    @Test
    fun focusedLaneStaysWithTheViewersCard() {
        val lane = LaneStart()
        lane.keepAtStart("station:Das Erste", atStart = true)
        lane.focused = true
        assertFalse(lane.keepAtStart("station:ZDF", atStart = true))
    }

    @Test
    fun scrolledLaneKeepsItsPosition() {
        val lane = LaneStart()
        lane.keepAtStart("station:Das Erste", atStart = false)
        assertFalse(lane.keepAtStart("station:ZDF", atStart = false))
    }

    @Test
    fun laneLeftAtItsStartIsKeptThereAgain() {
        val lane = LaneStart()
        lane.keepAtStart("station:Das Erste", atStart = true)
        lane.focused = true
        lane.keepAtStart("station:ZDF", atStart = true)
        lane.focused = false
        assertTrue(lane.keepAtStart("station:Sport1", atStart = true))
    }
}
