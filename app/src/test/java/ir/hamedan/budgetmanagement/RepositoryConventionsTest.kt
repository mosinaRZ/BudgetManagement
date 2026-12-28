package ir.hamedan.budgetmanagement

import java.io.File
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** Guards for naming and build configuration that no compiler checks. */
class RepositoryConventionsTest {
    private val root: File = generateSequence(File("").absoluteFile) { it.parentFile }
        .first { File(it, "settings.gradle.kts").isFile }

    private fun sources(extension: String) = listOf("app/src", "backend")
        .flatMap { File(root, it).walkTopDown().filter { f -> f.isFile && f.extension == extension }.toList() }

    private fun names(files: List<File>) = files.map { it.relativeTo(root).invariantSeparatorsPath }

    @Test fun `Kotlin files are PascalCase`() {
        val bad = sources("kt").filterNot { Regex("[A-Z][A-Za-z0-9]*\\.kt").matches(it.name) }
        assertEquals(emptyList<String>(), names(bad))
    }

    @Test fun `Go files are snake_case`() {
        val bad = sources("go").filterNot { Regex("[a-z0-9]+(_[a-z0-9]+)*\\.go").matches(it.name) }
        assertEquals(emptyList<String>(), names(bad))
    }

    @Test fun `no misspelled package folders`() {
        assertFalse(File(root, "app/src/test/java/ir/hamedan/budgetmanagement/ui/screens/catr" + "gories").exists())
    }

    @Test fun `the build has no default IP address`() {
        val script = File(root, "app/build.gradle.kts").readText()
        assertFalse(Regex("""\b\d{1,3}(\.\d{1,3}){3}\b""").containsMatchIn(script))
    }

    @Test fun `release artifacts require signing`() {
        val script = File(root, "app/build.gradle.kts").readText()
        assertTrue("assembleRelease" in script && "releaseSigningProblems()" in script)
    }

    @Test fun `ProGuard rules target the SQLCipher library in use`() {
        val rules = File(root, "app/proguard-rules.pro").readText()
        assertFalse("net.sqlcipher" in rules)
        assertTrue("net.zetetic.database.**" in rules)
    }
}
