package com.spotpriceplugs.domain

import org.junit.Assert.assertEquals
import org.junit.Test

class RefresherRetryTest {

    @Test
    fun soonAtFirstThenLessOften() {
        assertEquals(listOf(15L, 15L, 30L, 30L, 60L, 60L), (0..5).map(Refresher::retryDelayMinutes))
    }

    @Test
    fun aLatePublicationIsStillCaughtInTheEvening() {
        // The daily run at 14:05 finds no prices: the looks that follow
        // reach past 19:00 instead of giving up an hour later.
        var minutes = 14 * 60 + 5
        var done = 0
        while (minutes / 60 in 12..19) {
            minutes += Refresher.retryDelayMinutes(done).toInt()
            done++
        }
        assertEquals(9, done)
        assertEquals(20 * 60 + 35, minutes)
    }
}
