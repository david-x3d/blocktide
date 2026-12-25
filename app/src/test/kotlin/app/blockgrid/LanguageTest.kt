package app.blockgrid

import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config

/** The app speaks German on German devices and English everywhere else. */
@RunWith(RobolectricTestRunner::class)
class LanguageTest {
    private fun check(resume: String, again: String) {
        val context = RuntimeEnvironment.getApplication()
        assertEquals(resume, context.getString(R.string.resume))
        assertEquals(again, context.getString(R.string.again))
        assertEquals("Blocktide", context.getString(R.string.app_name))
    }

    @Test @Config(qualifiers = "de-rDE") fun `German device`() = check("Weiterspielen", "Nochmal")
    @Test @Config(qualifiers = "de-rAT") fun `Austrian device`() = check("Weiterspielen", "Nochmal")
    @Test @Config(qualifiers = "en-rUS") fun `American device`() = check("Continue", "Play again")
    @Test @Config(qualifiers = "fr-rFR") fun `any other device gets English`() = check("Continue", "Play again")
}
