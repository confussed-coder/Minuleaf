// SPDX-License-Identifier: GPL-3.0-only
package app.hourleaf

enum class Appearance { SYSTEM, LIGHT, DARK }
enum class Language { SYSTEM, RU, EN }

internal fun languageForInstall(stored: String?, legacy: Boolean) =
    Language.entries.firstOrNull { it.name.equals(stored, ignoreCase = true) }
        ?: if (legacy) Language.RU else Language.SYSTEM

internal fun Language.resolve(systemLanguage: String) = when (this) {
    Language.RU -> "ru"
    Language.EN -> "en"
    Language.SYSTEM -> if (systemLanguage.equals("ru", ignoreCase = true)) "ru" else "en"
}
