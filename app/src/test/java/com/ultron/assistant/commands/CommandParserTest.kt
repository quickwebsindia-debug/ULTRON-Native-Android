package com.ultron.assistant.commands

import org.junit.Assert.assertEquals
import org.junit.Test

class CommandParserTest {

    @Test
    fun parsesEnglishAndHinglishAppLaunches() {
        assertEquals(
            UltronCommand.OpenApp(AppTarget.YOUTUBE),
            CommandParser.parse("Open YouTube")
        )
        assertEquals(
            UltronCommand.OpenApp(AppTarget.WHATSAPP),
            CommandParser.parse("Mujhe WhatsApp chahiye")
        )
        assertEquals(
            UltronCommand.OpenApp(AppTarget.GOOGLE),
            CommandParser.parse("Google kholo")
        )
    }

    @Test
    fun parsesGoogleAndYouTubeSearches() {
        assertEquals(
            UltronCommand.SearchWeb("climate change"),
            CommandParser.parse("Search for climate change on Google")
        )
        assertEquals(
            UltronCommand.SearchWeb("climate change"),
            CommandParser.parse("Google pe climate change search karo")
        )
        assertEquals(
            UltronCommand.SearchYouTube("maths revision"),
            CommandParser.parse("Search for maths revision on YouTube")
        )
    }

    @Test
    fun parsesTimerDurations() {
        assertEquals(
            UltronCommand.SetTimer(300),
            CommandParser.parse("Set timer for 5 minutes")
        )
        assertEquals(
            UltronCommand.SetTimer(300),
            CommandParser.parse("5 minute ka timer lagao")
        )
    }

    @Test
    fun unsupportedCommandsRemainUnknown() {
        assertEquals(
            UltronCommand.Unknown("do something impossible"),
            CommandParser.parse("do something impossible")
        )
    }
}
