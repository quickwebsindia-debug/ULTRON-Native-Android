package com.ultron.assistant.commands

import java.util.Locale

/**
 * Deterministic, offline-first intent parser for commands that can be safely
 * executed without an AI service. Unsupported or ambiguous utterances stay Unknown.
 */
object CommandParser {
    private val numbers = mapOf(
        "one" to 1, "two" to 2, "three" to 3, "four" to 4, "five" to 5,
        "six" to 6, "seven" to 7, "eight" to 8, "nine" to 9, "ten" to 10,
        "eleven" to 11, "twelve" to 12, "thirteen" to 13, "fourteen" to 14,
        "fifteen" to 15, "twenty" to 20, "thirty" to 30, "forty" to 40,
        "fifty" to 50, "ek" to 1, "एक" to 1, "do" to 2, "दो" to 2,
        "teen" to 3, "तीन" to 3, "char" to 4, "chaar" to 4, "चार" to 4,
        "paanch" to 5, "panch" to 5, "पांच" to 5, "पाँच" to 5,
        "cheh" to 6, "chhe" to 6, "छह" to 6, "saat" to 7, "सात" to 7,
        "aath" to 8, "आठ" to 8, "nau" to 9, "नौ" to 9, "das" to 10, "दस" to 10,
        "gyarah" to 11, "ग्यारह" to 11, "barah" to 12, "बारह" to 12,
        "pandrah" to 15, "पंद्रह" to 15, "bees" to 20, "बीस" to 20,
        "tees" to 30, "तीस" to 30, "chaalis" to 40, "चालीस" to 40,
        "pachaas" to 50, "पचास" to 50
    )

    fun parse(rawText: String): UltronCommand {
        val text = normalize(rawText)
        if (text.isBlank()) return UltronCommand.Unknown(rawText)

        // Parse explicit international-number drafts first so the contact-name matcher cannot shadow them.
        parseWhatsAppDraft(rawText)?.let { return it }
        parseWhatsAppContact(rawText)?.let { return it }
        parseTimer(text)?.let { return it }
        parseYouTubeSearch(text)?.let { return it }
        parseGoogleSearch(text)?.let { return it }

        val app = when {
            listOf("youtube", "you tube", "यूट्यूब").any { text.contains(it) } -> AppTarget.YOUTUBE
            listOf("whatsapp", "whats app", "व्हाट्सएप", "व्हाट्स ऐप").any { text.contains(it) } -> AppTarget.WHATSAPP
            listOf("google", "गूगल").any { text.contains(it) } -> AppTarget.GOOGLE
            listOf("chrome", "browser", "क्रोम").any { text.contains(it) } -> AppTarget.CHROME
            else -> null
        }
        if (app != null && (
            listOf("open", "launch", "start", "khol", "kholo", "kholna", "chalao", "chalu karo", "dikhao", "mujhe", "खोलो", "खोल", "चालू करो", "दिखाओ").any { text.contains(it) } ||
            text in setOf("youtube", "you tube", "whatsapp", "whats app", "google", "chrome", "browser")
        )) return UltronCommand.OpenApp(app)

        return UltronCommand.Unknown(rawText)
    }

    private fun parseTimer(text: String): UltronCommand.SetTimer? {
        if (listOf("timer", "countdown", "alarm", "lagao", "laga do", "set", "टाइमर", "लगाओ").none { text.contains(it) }) return null
        val duration = Regex(
            """(?:^|\s)(\d{1,4}|one|two|three|four|five|six|seven|eight|nine|ten|eleven|twelve|fifteen|twenty|thirty|forty|fifty|ek|do|teen|char|chaar|paanch|panch|cheh|chhe|saat|aath|nau|das|gyarah|barah|pandrah|bees|tees|chaalis|pachaas|एक|दो|तीन|चार|पांच|पाँच|छह|सात|आठ|नौ|दस|ग्यारह|बारह|पंद्रह|बीस|तीस|चालीस|पचास)\s*(hours?|hrs?|hr|ghante?|घंटे?|minutes?|mins?|min|मिनट|seconds?|secs?|sec|सेकंड)(?=\s|$)"""
        ).find(text) ?: return null

        val amountToken = duration.groupValues[1]
        val unit = duration.groupValues[2]
        val amount = amountToken.toIntOrNull() ?: numbers[amountToken] ?: return null
        if (amount <= 0) return null
        val multiplier = when {
            unit.startsWith("hour") || unit.startsWith("hr") || unit.startsWith("ghant") || unit.startsWith("घंट") -> 3600
            unit.startsWith("min") || unit == "मिनट" -> 60
            else -> 1
        }
        val total = amount.toLong() * multiplier
        if (total !in 1L..86400L) return null
        return UltronCommand.SetTimer(total.toInt())
    }

    private fun parseWhatsAppDraft(rawText: String): UltronCommand.DraftWhatsAppMessage? {
        // Match case-insensitively, but retain the user's original message casing for the draft.
        val text = rawText.trim().replace(Regex("""\\s+"""), " ")
        if (!Regex("""\\b(whatsapp|whats app)\\b""", RegexOption.IGNORE_CASE).containsMatchIn(text)) return null
        val match = Regex(
            """^(?:send\\s+)?message\\s+(\\+?\\d[\\d -]{6,18}?)\\s+on\\s+(?:whatsapp|whats app)\\s+(?:saying|that says)\\s+(.+)$""",
            RegexOption.IGNORE_CASE
        ).find(text) ?: Regex(
            """(?:whatsapp|whats app)\\s+(?:message\\s+)?(?:to\\s+)?(\\+?[\\d][\\d\\s-]{6,18})\\s+(?:saying|that says|message|bolo|likho)\\s+(.+)""",
            RegexOption.IGNORE_CASE
        ).find(text) ?: Regex(
            """(?:whatsapp|whats app)\\s+(?:par|pe)\\s+(\\+?[\\d][\\d\\s-]{6,18})\\s+(?:ko\\s+)?(?:message|msg)\\s+(?:bhejo|send karo|likho)\\s+(.+)""",
            RegexOption.IGNORE_CASE
        ).find(text) ?: Regex(
            """(?:send|message)\\s+(.+?)\\s+on\\s+(?:whatsapp|whats app)\\s+(?:saying|that says)\\s+(.+)""",
            RegexOption.IGNORE_CASE
        ).find(text) ?: return null

        val first = match.groupValues[1].trim()
        val second = match.groupValues[2].trim()
        val phone = first.filter { it.isDigit() }
        if (phone.length !in 11..15 || second.isBlank()) return null
        return UltronCommand.DraftWhatsAppMessage(phone, second)
    }

    private fun parseWhatsAppContact(rawText: String): UltronCommand.DraftWhatsAppToContact? {
        val cleaned = rawText.trim().replace(
            Regex("""^\s*(?:hey\s+)?ultron[\s,:-]+""", RegexOption.IGNORE_CASE),
            ""
        ).trim()
        val patterns = listOf(
            Regex("""^(.+?)\s+ko\s+(?:(?:yeh|ye|this)\s+)?(?:whatsapp\s+)?(?:message|msg)\s+(?:bhejo|bhej do|send karo|likho|karo)\s*[:,-]?\s*(.+)$""", RegexOption.IGNORE_CASE),
            Regex("""^(.+?)\s+ko\s+(?:व्हाट्सएप\s+(?:पर\s+)?)?(?:मैसेज|संदेश)\s+(?:भेजो|भेज दो|भेज दीजिए)\s*[:,-]?\s*(.+)$"""),
            Regex("""^(.+?)\s+को\s+(?:(?:ये|यह|इस)\s+)?(?:मैसेज|संदेश)\s+(?:भेजो|भेज दो|भेज दीजिए)\s*[:,-]?\s*(.+)$"""),
            Regex("""^(?:whatsapp\s+(?:par|pe)\s+)?(.+?)\s+ko\s+(?:ek\s+)?(?:yeh\s+)?message\s+(?:bhejo|bhej do|send karo)\s*[:,-]?\s*(.+)$""", RegexOption.IGNORE_CASE),
            Regex("""^(.+?)\s+को\s+व्हाट्सएप\s+पर\s+(?:मैसेज|संदेश)\s+(?:भेजो|भेज दो)\s*[:,-]?\s*(.+)$"""),
            Regex("""^(?:send|bhejo)\s+(?:a\s+)?whatsapp\s+message\s+to\s+(.+?)\s+(?:saying|that says)\s+(.+)$""", RegexOption.IGNORE_CASE),
            Regex("""^(.+?)\s+ko\s+whatsapp\s+(?:bhejo|bhej do|message bhejo)\s*[:,-]?\s*(.+)$""", RegexOption.IGNORE_CASE),
            Regex("""^(.+?)\s+ko\s+whatsapp\s+par\s+(?:message|msg)\s+(?:bhejo|bhej do|send karo)\s*[:,-]?\s*(.+)$""", RegexOption.IGNORE_CASE),
            Regex("""^(.+?)\s+ko\s+whatsapp\s+karo\s*[:,-]?\s*(.+)$""", RegexOption.IGNORE_CASE)
        )
        for (pattern in patterns) {
            val match = pattern.find(cleaned) ?: continue
            val name = match.groupValues[1].trim().trim('"', '\'')
            val message = match.groupValues[2].trim().trim('"', '\'')
            if (name.isNotBlank() && message.isNotBlank() &&
                name.length <= 80 && name.any { it.isLetter() }) {
                return UltronCommand.DraftWhatsAppToContact(name.lowercase(Locale.ROOT), message)
            }
        }
        return null
    }

    private fun parseYouTubeSearch(text: String): UltronCommand.SearchYouTube? {
        val patterns = listOf(
            Regex("""(?:search|find)\s+(?:for\s+)?(.+?)\s+on\s+(?:youtube|you ?tube)\b"""),
            Regex("""(?:youtube|you ?tube)\s+(?:pe|par|mein|me)\s+(.+?)\s+(?:search|dhundo|dhoondo|khojo|search karo|kar do|karo)\b"""),
            Regex("""(?:youtube|you ?tube)\s+(?:search|find)\s+(?:for\s+)?(.+)""")
        )
        for (pattern in patterns) {
            val query = pattern.find(text)?.groupValues?.getOrNull(1)?.trim()?.trimEnd('.', '?')
            if (!query.isNullOrBlank()) return UltronCommand.SearchYouTube(query)
        }
        return null
    }

    private fun parseGoogleSearch(text: String): UltronCommand.SearchWeb? {
        val patterns = listOf(
            Regex("""(?:search|find)\s+(?:for\s+)?(.+?)\s+on\s+google\b"""),
            Regex("""google\s+(?:pe|par|mein|me)\s+(.+?)\s+(?:search|dhundo|dhoondo|khojo|search karo|kar do|karo)\b"""),
            Regex("""google\s+search\s+(?:for\s+)?(.+)""")
        )
        for (pattern in patterns) {
            val query = pattern.find(text)?.groupValues?.getOrNull(1)?.trim()?.trimEnd('.', '?')
            if (!query.isNullOrBlank()) return UltronCommand.SearchWeb(query)
        }
        return null
    }

    private fun normalize(value: String): String =
        value.lowercase(Locale.ROOT)
            .replace(Regex("""[,.!?;]"""), " ")
            .replace(Regex("""\s+"""), " ")
            .trim()

}
