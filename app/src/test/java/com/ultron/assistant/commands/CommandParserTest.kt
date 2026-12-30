package com.ultron.assistant.commands

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class CommandParserTest {

    @Test
    fun parsesEnglishAndHinglishAppLaunches() {
        assertEquals(UltronCommand.OpenApp(AppTarget.YOUTUBE), CommandParser.parse("Open YouTube"))
        assertEquals(UltronCommand.OpenApp(AppTarget.YOUTUBE), CommandParser.parse("YouTube kholo"))
        assertEquals(UltronCommand.OpenApp(AppTarget.WHATSAPP), CommandParser.parse("Mujhe WhatsApp chahiye"))
        assertEquals(UltronCommand.OpenApp(AppTarget.GOOGLE), CommandParser.parse("Google kholo"))
        assertEquals(UltronCommand.OpenApp(AppTarget.YOUTUBE), CommandParser.parse("यूट्यूब खोलो"))
    }

    @Test
    fun parsesGoogleAndYouTubeSearchesWithoutConfusingAppLaunch() {
        assertEquals(UltronCommand.SearchWeb("climate change"), CommandParser.parse("Search for climate change on Google"))
        assertEquals(UltronCommand.SearchWeb("climate change"), CommandParser.parse("Google pe climate change search karo"))
        assertEquals(UltronCommand.SearchYouTube("maths revision"), CommandParser.parse("Search for maths revision on YouTube"))
        assertEquals(UltronCommand.SearchYouTube("maths revision"), CommandParser.parse("YouTube pe maths revision search karo"))
        assertEquals(UltronCommand.OpenApp(AppTarget.GOOGLE), CommandParser.parse("Google kholo"))
    }

    @Test
    fun parsesTimerDurationsInEnglishAndHinglish() {
        assertEquals(UltronCommand.SetTimer(300), CommandParser.parse("Set timer for 5 minutes"))
        assertEquals(UltronCommand.SetTimer(300), CommandParser.parse("5 minute ka timer lagao"))
        assertEquals(UltronCommand.SetTimer(300), CommandParser.parse("timer 5 min"))
        assertEquals(UltronCommand.SetTimer(3600), CommandParser.parse("set timer for one hour"))
        assertEquals(UltronCommand.SetTimer(300), CommandParser.parse("5 मिनट का टाइमर लगाओ"))
        assertEquals(UltronCommand.SetTimer(60), CommandParser.parse("ek minute ka timer laga do"))
    }

    @Test
    fun rejectsAmbiguousOrOutOfRangeTimerCommands() {
        assertTrue(CommandParser.parse("I have 5 minutes") is UltronCommand.Unknown)
        assertTrue(CommandParser.parse("set timer for 25 hours") is UltronCommand.Unknown)
        assertTrue(CommandParser.parse("set timer for zero minutes") is UltronCommand.Unknown)
    }

    @Test
    fun parsesWhatsAppDraftButDoesNotCreateSendCommand() {
        assertEquals(
            UltronCommand.DraftWhatsAppMessage("919876543210", "hello mom"),
            CommandParser.parse("WhatsApp message to 919876543210 saying hello mom")
        )
        assertEquals(
            UltronCommand.DraftWhatsAppMessage("919876543210", "I am on my way"),
            CommandParser.parse("message 919876543210 on WhatsApp saying I am on my way")
        )
        assertEquals(
            UltronCommand.DraftWhatsAppMessage("919876543210", "I will call you"),
            CommandParser.parse("WhatsApp par 919876543210 ko message bhejo I will call you")
        )
    }


    @Test
    fun parsesWhatsAppMessagesByContactName() {
        assertEquals(
            UltronCommand.DraftWhatsAppToContact("rahul", "Kal 5 baje milna, please!"),
            CommandParser.parse("Rahul ko message bhejo: Kal 5 baje milna, please!")
        )
        assertEquals(
            UltronCommand.DraftWhatsAppToContact("mummy", "main ghar aa raha hoon"),
            CommandParser.parse("Mummy ko WhatsApp bhejo main ghar aa raha hoon")
        )
        assertEquals(
            UltronCommand.DraftWhatsAppToContact("aarchi", "notes bhej dena"),
            CommandParser.parse("Aarchi ko WhatsApp par message bhejo notes bhej dena")
        )
    }


    @Test
    fun parsesNaturalHindiWhatsAppContactCommands() {
        assertEquals(
            UltronCommand.DraftWhatsAppToContact("राहुल", "कल शाम मिलना"),
            CommandParser.parse("राहुल को मैसेज भेजो: कल शाम मिलना")
        )
        assertEquals(
            UltronCommand.DraftWhatsAppToContact("मम्मी", "मैं घर आ रहा हूँ"),
            CommandParser.parse("मम्मी को व्हाट्सएप पर मैसेज भेजो: मैं घर आ रहा हूँ")
        )
        assertEquals(
            UltronCommand.DraftWhatsAppToContact("rahul", "Call me when free"),
            CommandParser.parse("Rahul ko yeh message bhejo: Call me when free")
        )
    }

    @Test
    fun rejectsWhatsAppNumbersWithoutCountryCode() {
        assertTrue(
            CommandParser.parse("WhatsApp message to 9876543210 saying hello") is UltronCommand.Unknown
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
