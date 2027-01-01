package ir.hamedan.budgetmanagement.worker

import org.junit.Assert.assertEquals
import org.junit.Test
import java.time.ZoneOffset
import java.time.ZonedDateTime

class ReminderAlarmsTest {
    private fun at(day: Int, hour: Int) = ZonedDateTime.of(2027, 1, day, hour, 0, 0, 0, ZoneOffset.UTC)

    @Test fun picksTheNextSlot() {
        assertEquals(at(1, 9), ReminderAlarms.nextSlot(at(1, 3)))
        assertEquals(at(1, 18), ReminderAlarms.nextSlot(at(1, 9)))
        assertEquals(at(2, 9), ReminderAlarms.nextSlot(at(1, 22)))
    }
}
