package ir.hamedan.budgetmanagement.data.repository

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class ProfileMergeTest {
    @Test fun `omitted values keep what is stored`() {
        assertEquals("female", ProfileMerge.gender("female", ""))
        assertEquals("2000-01-02", ProfileMerge.birthDate("2000-01-02", null))
    }

    @Test fun `explicit values replace and an empty date clears`() {
        assertEquals("prefer_not_to_say", ProfileMerge.gender("male", "prefer_not_to_say"))
        assertNull(ProfileMerge.birthDate("2000-01-02", ""))
    }
}