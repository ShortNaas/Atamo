package work.naas.atamo.data

import java.util.Locale

/**
 * Single place that knows zh-Hant / zh-Hans: the app stores and compares full
 * script tags ("zh-Hant", "zh-Hans").
 */
object LocaleTags {
    const val ZH_HANT = "zh-Hant"
    const val ZH_HANS = "zh-Hans"

    /**
     * Normalize any incoming tag ("zh_TW", "zh-HK", "zh", "zh-Hant-TW", ...)
     * to "zh-Hant" / "zh-Hans" / base language. Bare "zh" stays "zh-Hans"
     * because every existing zh catalogue is Simplified.
     */
    fun normalizeAppTag(raw: String?): String {
        val tag = raw?.trim()?.replace('_', '-')?.takeIf { it.isNotBlank() } ?: return "en"
        val lower = tag.lowercase(Locale.ROOT)
        if (lower.startsWith("zh")) {
            // Explicit script wins.
            if ("hant" in lower) return ZH_HANT
            if ("hans" in lower) return ZH_HANS
            // Region implies script.
            if ("tw" in lower || "hk" in lower || "mo" in lower) return ZH_HANT
            if ("cn" in lower || "sg" in lower || "my" in lower) return ZH_HANS
            // Bare "zh" (or "zh-Latn" etc.): existing catalogues are Simplified.
            return ZH_HANS
        }
        // Other languages: base language only ("en-US" -> "en"), with legacy fixes.
        val base = Locale.forLanguageTag(tag).language.lowercase(Locale.ROOT).ifBlank { lower.substringBefore('-') }
        return when (base) {
            "iw" -> "he"
            "in" -> "id"
            "ji" -> "yi"
            else -> base.ifBlank { "en" }
        }
    }
}
