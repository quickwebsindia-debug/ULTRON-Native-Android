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

        parseWhatsAppDraft(text)?.let { return it }
        parseTimer(text)?.let { return it }
        parseYouTubeSearch(text)?.let { return it }
        parseGoogleSearch(text)?.let { return it }

        val app = when {
            Regex("""\b(you ?tube)\b""").containsMatchIn(text) -> AppTarget.YOUTUBE
            Regex("""\b(whats ?app)\b""").containsMatchIn(text) -> AppTarget.WHATSAPP
            Regex("""\bgoogle\b""").containsMatchIn(text) -> AppTarget.GOOGLE
            Regex("""\b(chrome|browser)\b""").containsMatchIn(text) -> AppTarget.CHROME
            else -> null
        }
        if (app != null && (
            Regex("""\b(open|launch|start|khol|kholo|kholna|chalao|chalu karo|dikhao|mujhe)\b""").containsMatchIn(text) ||
            text in setOf("youtube", "you tube", "whatsapp", "whats app", "google", "chrome", "browser")
        )) return UltronCommand.OpenApp(app)

        return UltronCommand.Unknown(rawText)
    }

    private fun parseTimer(text: String): UltronCommand.SetTimer? {
        if (!Regex("""\b(timer|countdown|alarm|lagao|laga do|set)\b""").containsMatchIn(text)) return null
        val duration = Regex(
            """(?:(\d{1,4}|[a-z]+|[अ-ह]+)\s*(hours?|hrs?|hr|ghante?|घंटे?|minutes?|mins?|min|मिनट|seconds?|secs?|sec|सेकंड)\b)|(?:for\s+(\d{1,4}|[a-z]+|[अ-ह]+)\s*(hours?|hrs?|hr|ghante?|घंटे?|minutes?|mins?|min|मिनट|seconds?|secs?|sec|सेकंड)\b)"""
        ).find(text) ?: return null

        val amountToken = duration.groupValues[1].ifBlank { duration.groupValues[3] }
        val unit = duration.groupValues[2].ifBlank { duration.groupValues[4] }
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

    private fun parseWhatsAppDraft(text: String): UltronCommand.DraftWhatsAppMessage? {
        if (!Regex("""\b(whatsapp|whats app)\b""").containsMatchIn(text)) return null
        val match = Regex(
            """(?:whatsapp|whats app)\s+(?:message\s+)?(?:to\s+)?(\+?[\d][\d\s-]{6,18})\s+(?:saying|that says|message|bolo|likho)\s+(.+)"""
        ).find(text) ?: Regex(
            """(?:send|message)\s+(.+?)\s+on\s+(?:whatsapp|whats app)\s+(?:saying|that says)\s+(.+)"""
        ).find(text) ?: return null

        val first = match.groupValues[1].trim()
        val second = match.groupValues[2].trim()
        val phone = first.filter { it.isDigit() }
        if (phone.length !in 8..15 || second.isBlank()) return null
        return UltronCommand.DraftWhatsAppMessage(phone, second)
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
