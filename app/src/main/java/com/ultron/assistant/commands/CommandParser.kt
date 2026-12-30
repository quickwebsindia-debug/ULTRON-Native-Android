package com.ultron.assistant.commands

import java.util.Locale

/**
 * Deterministic, offline-first parser for the first ULTRON command set.
 * It deliberately returns Unknown rather than pretending to understand an unsafe
 * or unsupported request.
 */
object CommandParser {
    private val numberWords = mapOf(
        "one" to 1, "two" to 2, "three" to 3, "four" to 4, "five" to 5,
        "six" to 6, "seven" to 7, "eight" to 8, "nine" to 9, "ten" to 10,
        "ek" to 1, "do" to 2, "teen" to 3, "char" to 4, "chaar" to 4,
        "paanch" to 5, "panch" to 5, "cheh" to 6, "chhe" to 6,
        "saat" to 7, "aath" to 8, "nau" to 9, "das" to 10
    )

    fun parse(rawText: String): UltronCommand {
        val text = normalize(rawText)
        if (text.isBlank()) return UltronCommand.Unknown(rawText)

        parseTimer(text)?.let { return it }
        parseYouTubeSearch(text)?.let { return it }
        parseWebSearch(text)?.let { return it }

        val app = when {
            containsAny(text, "youtube", "you tube") -> AppTarget.YOUTUBE
            containsAny(text, "whatsapp", "whats app") -> AppTarget.WHATSAPP
            containsAny(text, "google") -> AppTarget.GOOGLE
            containsAny(text, "chrome", "browser") -> AppTarget.CHROME
            else -> null
        }

        if (app != null && containsAny(
                text, "open", "launch", "start", "khol", "kholo", "khol do",
                "chalao", "chalu karo", "dikhao", "mujhe", "please"
            )
        ) return UltronCommand.OpenApp(app)

        if (app != null && text in setOf("youtube", "you tube", "whatsapp", "whats app", "google", "chrome", "browser")) {
            return UltronCommand.OpenApp(app)
        }

        return UltronCommand.Unknown(rawText)
    }

    private fun parseTimer(text: String): UltronCommand.SetTimer? {
        val pattern = Regex(
            """(?:set\s+(?:a\s+)?timer\s+(?:for\s+)?)?(\d+|one|two|three|four|five|six|seven|eight|nine|ten|ek|do|teen|char|chaar|paanch|panch|cheh|chhe|saat|aath|nau|das)\s*(seconds?|secs?|sec|minutes?|mins?|min|hours?|hrs?|hr|ghante|ghanta|minute|minutes|second|seconds)?\s*(?:ka\s+)?(?:timer\s*)?(?:lagao|laga\s*do|set\s*karo|set\s*kar\s*do)?"""
        )
        val match = pattern.find(text) ?: return null
        val amountText = match.groupValues[1]
        val amount = amountText.toIntOrNull() ?: numberWords[amountText] ?: return null
        val unit = match.groupValues[2]
        val seconds = when {
            unit.startsWith("hour") || unit.startsWith("hr") || unit.startsWith("ghant") -> amount * 3600
            unit.startsWith("min") -> amount * 60
            else -> amount
        }
        if (seconds !in 1..86400) return null
        val hasTimerIntent = containsAny(text, "timer", "lagao", "laga do", "set") || unit.isNotBlank()
        return if (hasTimerIntent) UltronCommand.SetTimer(seconds) else null
    }

    private fun parseYouTubeSearch(text: String): UltronCommand.SearchYouTube? {
        val hinglish = Regex("""(?:youtube|you tube)\s+(?:pe|par|mein|me)\s+(.+?)\s+(?:search|dhundo|dhoondo|khojo|search karo|kar do|karo)""")
        hinglish.find(text)?.groupValues?.getOrNull(1)?.trim()?.takeIf { it.isNotBlank() }?.let {
            return UltronCommand.SearchYouTube(it)
        }
        val english = Regex("""(?:search|find)\s+(?:for\s+)?(.+?)\s+on\s+(?:youtube|you tube)""")
        english.find(text)?.groupValues?.getOrNull(1)?.trim()?.takeIf { it.isNotBlank() }?.let {
            return UltronCommand.SearchYouTube(it)
        }
        return null
    }

    private fun parseWebSearch(text: String): UltronCommand.SearchWeb? {
        val hinglish = Regex("""google\s+(?:pe|par|mein|me)\s+(.+?)\s+(?:search|dhundo|dhoondo|khojo|search karo|kar do|karo)""")
        hinglish.find(text)?.groupValues?.getOrNull(1)?.trim()?.takeIf { it.isNotBlank() }?.let {
            return UltronCommand.SearchWeb(it)
        }
        val googleSearch = Regex("""google\s+search\s+(?:for\s+)?(.+)$""")
        googleSearch.find(text)?.groupValues?.getOrNull(1)?.trim()?.takeIf { it.isNotBlank() }?.let {
            return UltronCommand.SearchWeb(it)
        }
        val english = Regex("""(?:search|find)\s+(?:for\s+)?(.+?)(?:\s+on\s+google)?$""")
        english.find(text)?.groupValues?.getOrNull(1)?.trim()?.takeIf { it.isNotBlank() }?.let {
            return UltronCommand.SearchWeb(it)
        }
        return null
    }

    private fun normalize(value: String): String =
        value.lowercase(Locale.ROOT)
            .replace(Regex("[,!?;]"), " ")
            .replace(Regex("\\s+"), " ")
            .trim()

    private fun containsAny(text: String, vararg values: String): Boolean =
        values.any { text.contains(it) }
}
