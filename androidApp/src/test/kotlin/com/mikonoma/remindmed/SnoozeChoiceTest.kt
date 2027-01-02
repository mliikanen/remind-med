package com.mikonoma.remindmed

import java.time.Duration
import kotlin.test.Test
import kotlin.test.assertEquals

class SnoozeChoiceTest {
    @Test
    fun `it is from 5 minutes to 4 hours`() {
        val lengths = SnoozeChoice.HOURS.flatMap { hours ->
            val choice = SnoozeChoice().withHours(hours)
            SnoozeChoice.MINUTES.filter(choice::canHave).map { choice.copy(minutes = it).length }
        }
        assertEquals((5L..240L step 5).map(Duration::ofMinutes), lengths)
    }

    @Test
    fun `other hours keep the minutes if they can`() {
        assertEquals(SnoozeChoice(3, 45), SnoozeChoice(1, 45).withHours(3))
        assertEquals(SnoozeChoice(4, 0), SnoozeChoice(1, 45).withHours(4))
        assertEquals(SnoozeChoice(0, 5), SnoozeChoice(1, 0).withHours(0))
    }
}
