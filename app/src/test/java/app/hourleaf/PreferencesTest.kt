// SPDX-License-Identifier: GPL-3.0-only
package app.hourleaf

import org.junit.Assert.assertEquals
import org.junit.Test

class PreferencesTest {
    @Test fun legacyUsersKeepRussianAndExplicitChoicesHavePriority() {
        assertEquals(Language.RU, languageForInstall(null, true))
        assertEquals(Language.EN, languageForInstall("en", true))
        assertEquals(Language.SYSTEM, languageForInstall("SYSTEM", true))
        assertEquals(Language.RU, languageForInstall("RU", false))
    }

    @Test fun newInstallFollowsSystemWithEnglishFallback() {
        val system = languageForInstall(null, false)
        assertEquals(Language.SYSTEM, system)
        assertEquals("ru", system.resolve("ru"))
        assertEquals("en", system.resolve("de"))
        assertEquals("en", Language.EN.resolve("ru"))
        assertEquals("ru", Language.RU.resolve("en"))
    }
}
