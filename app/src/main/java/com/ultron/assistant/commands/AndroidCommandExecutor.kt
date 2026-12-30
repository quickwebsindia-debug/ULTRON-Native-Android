package com.ultron.assistant.commands

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.provider.AlarmClock
import android.provider.SearchManager
import java.net.URLEncoder
import java.nio.charset.StandardCharsets

class AndroidCommandExecutor(private val context: Context) {

    fun execute(command: UltronCommand): CommandResult {
        return try {
            when (command) {
                is UltronCommand.OpenApp -> openApp(command.target)
                is UltronCommand.SearchWeb -> searchWeb(command.query)
                is UltronCommand.SearchYouTube -> searchYouTube(command.query)
                is UltronCommand.SetTimer -> setTimer(command.seconds)
                is UltronCommand.Unknown -> CommandResult.Failure(
                    "Maaf kijiye sir, yeh command abhi supported nahi hai. Aap ise doosre tareeke se bol sakte hain."
                )
            }
        } catch (_: Exception) {
            CommandResult.Failure("Sir, command execute nahi ho paayi. Kripya dobara try kijiye.")
        }
    }

    private fun openApp(target: AppTarget): CommandResult {
        val launchIntent = context.packageManager.getLaunchIntentForPackage(target.packageName)
            ?: return CommandResult.Failure(
                "Sir, ${target.displayName} is device par installed nahi mila."
            )
        launchIntent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        context.startActivity(launchIntent)
        return CommandResult.Success("Ji sir, ${target.displayName} khol raha hoon.")
    }

    private fun searchWeb(query: String): CommandResult {
        val intent = Intent(Intent.ACTION_WEB_SEARCH).apply {
            putExtra(SearchManager.QUERY, query)
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        if (intent.resolveActivity(context.packageManager) != null) {
            context.startActivity(intent)
        } else {
            val encoded = URLEncoder.encode(query, StandardCharsets.UTF_8.name())
            context.startActivity(
                Intent(Intent.ACTION_VIEW, Uri.parse("https://www.google.com/search?q=$encoded"))
                    .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            )
        }
        return CommandResult.Success("Ji sir, Google par $query search kar raha hoon.")
    }

    private fun searchYouTube(query: String): CommandResult {
        val encoded = URLEncoder.encode(query, StandardCharsets.UTF_8.name())
        val intent = Intent(
            Intent.ACTION_VIEW,
            Uri.parse("https://www.youtube.com/results?search_query=$encoded")
        ).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        context.startActivity(intent)
        return CommandResult.Success("Ji sir, YouTube par $query search kar raha hoon.")
    }

    private fun setTimer(seconds: Int): CommandResult {
        val intent = Intent(AlarmClock.ACTION_SET_TIMER).apply {
            putExtra(AlarmClock.EXTRA_LENGTH, seconds)
            putExtra(AlarmClock.EXTRA_SKIP_UI, false)
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        if (intent.resolveActivity(context.packageManager) == null) {
            return CommandResult.Failure("Sir, is device par timer app available nahi hai.")
        }
        context.startActivity(intent)
        val spokenTime = when {
            seconds % 3600 == 0 -> "${seconds / 3600} ghante"
            seconds % 60 == 0 -> "${seconds / 60} minute"
            else -> "$seconds second"
        }
        return CommandResult.Success("Ji sir, $spokenTime ka timer set karne ke liye khol raha hoon.")
    }
}
