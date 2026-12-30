package com.ultron.assistant.commands

import android.content.Context
import android.content.ActivityNotFoundException
import android.content.Intent
import android.net.Uri
import android.provider.AlarmClock
import java.net.URLEncoder
import java.nio.charset.StandardCharsets

class AndroidCommandExecutor(private val context: Context) {

    fun execute(command: UltronCommand): CommandResult = try {
        when (command) {
            is UltronCommand.OpenApp -> openApp(command.target)
            is UltronCommand.SearchWeb -> searchWeb(command.query)
            is UltronCommand.SearchYouTube -> searchYouTube(command.query)
            is UltronCommand.SetTimer -> setTimer(command.seconds)
            is UltronCommand.DraftWhatsAppMessage -> draftWhatsAppMessage(command)
            // Contact-name lookup is handled by MainActivity because it needs the runtime Contacts permission.
            is UltronCommand.DraftWhatsAppToContact -> CommandResult.Failure(
                "सर, पहले Contacts permission के साथ contact resolve करना होगा।"
            )
            is UltronCommand.Unknown -> CommandResult.Failure(
                "माफ़ कीजिए सर, यह कमांड अभी उपलब्ध नहीं है। आप इसे दूसरे तरीके से बोल सकते हैं।"
            )
        }
    } catch (_: Exception) {
        CommandResult.Failure("सर, कमांड पूरी नहीं हो पाई। कृपया दोबारा कोशिश कीजिए।")
    }

    private fun openApp(target: AppTarget): CommandResult {
        val launchIntent = context.packageManager.getLaunchIntentForPackage(target.packageName)
            ?: return CommandResult.Failure("सर, इस डिवाइस पर ${target.displayName} इंस्टॉल नहीं मिला।")
        launchIntent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        context.startActivity(launchIntent)
        return CommandResult.Success("जी सर, ${target.displayName} खोल रहा हूँ।")
    }

    private fun searchWeb(query: String): CommandResult {
        if (query.isBlank()) return CommandResult.Failure("सर, क्या सर्च करना है?")
        val encoded = URLEncoder.encode(query, StandardCharsets.UTF_8.name())
        val webUri = Uri.parse("https://www.google.com/search?q=$encoded")
        val intent = Intent(Intent.ACTION_VIEW, webUri).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        context.startActivity(intent)
        return CommandResult.Success("जी सर, Google पर $query खोज रहा हूँ।")
    }

    private fun searchYouTube(query: String): CommandResult {
        if (query.isBlank()) return CommandResult.Failure("सर, YouTube पर क्या सर्च करना है?")
        val encoded = URLEncoder.encode(query, StandardCharsets.UTF_8.name())
        val uri = Uri.parse("https://www.youtube.com/results?search_query=$encoded")
        val appIntent = Intent(Intent.ACTION_VIEW, uri)
            .setPackage(AppTarget.YOUTUBE.packageName)
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        val fallback = Intent(Intent.ACTION_VIEW, uri).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        context.startActivity(
            if (appIntent.resolveActivity(context.packageManager) != null) appIntent else fallback
        )
        return CommandResult.Success("जी सर, YouTube पर $query खोज रहा हूँ।")
    }

    private fun setTimer(seconds: Int): CommandResult {
        if (seconds !in 1..86400) {
            return CommandResult.Failure("सर, टाइमर एक सेकंड से चौबीस घंटे के बीच होना चाहिए।")
        }
        val intent = Intent(AlarmClock.ACTION_SET_TIMER).apply {
            putExtra(AlarmClock.EXTRA_LENGTH, seconds)
            putExtra(AlarmClock.EXTRA_MESSAGE, "ULTRON timer")
            putExtra(AlarmClock.EXTRA_SKIP_UI, true)
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        try {
            context.startActivity(intent)
        } catch (_: ActivityNotFoundException) {
            return CommandResult.Failure("सर, इस डिवाइस पर टाइमर सेट करने वाला Clock ऐप उपलब्ध नहीं है।")
        }
        val duration = when {
            seconds % 3600 == 0 -> "${seconds / 3600} घंटे"
            seconds % 60 == 0 -> "${seconds / 60} मिनट"
            else -> "$seconds सेकंड"
        }
        return CommandResult.Success("जी सर, $duration का टाइमर सेट करने का अनुरोध Clock ऐप को भेज दिया है।")
    }

    private fun draftWhatsAppMessage(command: UltronCommand.DraftWhatsAppMessage): CommandResult {
        val encoded = URLEncoder.encode(command.message, StandardCharsets.UTF_8.name())
        val uri = Uri.parse("https://wa.me/${command.phoneNumber}?text=$encoded")
        val intent = Intent(Intent.ACTION_VIEW, uri)
            .setPackage(AppTarget.WHATSAPP.packageName)
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        if (intent.resolveActivity(context.packageManager) == null) {
            return CommandResult.Failure("सर, WhatsApp उपलब्ध नहीं है या इस नंबर के लिए चैट नहीं खुल पाई।")
        }
        context.startActivity(intent)
        return CommandResult.NeedsConfirmation(
            "जी सर, WhatsApp में मैसेज का ड्राफ्ट खोल दिया है। भेजने से पहले स्क्रीन पर नंबर और मैसेज जाँचकर Send दबाइए।"
        )
    }
}
