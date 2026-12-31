package ir.hamedan.budgetmanagement.utils

import org.junit.Assert.assertEquals
import org.junit.Test

class CategoryEditedTitleTest {

    @Test fun `untouched localized name keeps the built-in key`() {
        assertEquals("FOOD", CategoryNameRules.editedTitle("FOOD", "خوراکی و رستوران", true))
        assertEquals("FOOD", CategoryNameRules.editedTitle("FOOD", " Food & Dining ", false))
    }

    @Test fun `new name replaces the old one`() =
        assertEquals("غذا", CategoryNameRules.editedTitle("FOOD", " غذا ", true))

    @Test fun `untouched user title stays`() =
        assertEquals("Gym", CategoryNameRules.editedTitle("Gym", "Gym", false))
}