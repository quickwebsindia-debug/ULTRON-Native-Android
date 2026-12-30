package com.ultron.assistant.commands

enum class AppTarget(val displayName: String, val packageName: String) {
    YOUTUBE("YouTube", "com.google.android.youtube"),
    GOOGLE("Google", "com.google.android.googlequicksearchbox"),
    WHATSAPP("WhatsApp", "com.whatsapp"),
    CHROME("Chrome", "com.android.chrome")
}

sealed class UltronCommand {
    data class OpenApp(val target: AppTarget) : UltronCommand()
    data class SearchWeb(val query: String) : UltronCommand()
    data class SearchYouTube(val query: String) : UltronCommand()
    data class SetTimer(val seconds: Int) : UltronCommand()
    data class DraftWhatsAppMessage(val phoneNumber: String, val message: String) : UltronCommand()
    data class DraftWhatsAppToContact(val contactName: String, val message: String) : UltronCommand()
    data class Unknown(val originalText: String) : UltronCommand()
}

sealed class CommandResult {
    data class Success(val spokenResponse: String) : CommandResult()
    data class NeedsConfirmation(val spokenResponse: String) : CommandResult()
    data class Failure(val spokenResponse: String) : CommandResult()
}
