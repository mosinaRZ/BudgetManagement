package ir.hamedan.budgetmanagement.data.sync

import ir.hamedan.budgetmanagement.data.local.models.CategoryEntity
import ir.hamedan.budgetmanagement.testing.FakeCategoryRepository
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Test

class DefaultCategorySeederTest {

    private fun seed(
        categories: FakeCategoryRepository,
        signedIn: Boolean = false,
        pulled: Boolean = true,
        history: Boolean = false
    ): Int = runBlocking {
        DefaultCategorySeeder(SyncGate(), categories, { signedIn }, { pulled }, { history }).seedIfNeeded()
        categories.inserted.size
    }

    private fun category(title: String) = CategoryEntity(id = title, title = title)

    @Test fun `empty guest workspace is seeded`() =
        assertEquals(9, seed(FakeCategoryRepository()))

    @Test fun `renamed built-in category is not recreated`() =
        assertEquals(0, seed(FakeCategoryRepository(category("My meals"))))

    @Test fun `deleted built-in categories are not recreated`() =
        assertEquals(0, seed(FakeCategoryRepository(category("SAVING_GOAL"))))

    @Test fun `new account is seeded`() =
        assertEquals(9, seed(FakeCategoryRepository(), signedIn = true))

    @Test fun `account with server data is not seeded`() =
        assertEquals(0, seed(FakeCategoryRepository(), signedIn = true, history = true))

    @Test fun `failed or partial sync defers seeding`() =
        assertEquals(0, seed(FakeCategoryRepository(), signedIn = true, pulled = false))
}