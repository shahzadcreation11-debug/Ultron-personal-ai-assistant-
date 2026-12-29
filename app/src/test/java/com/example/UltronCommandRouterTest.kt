package com.example

import com.example.service.AutomationAction
import com.example.service.ParsedVoiceCommand
import com.example.service.UltronCommandRouter
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class UltronCommandRouterTest {

    @Test
    fun parsesCompoundTechnoGamerzYouTubeFlow() {
        val command = UltronCommandRouter.parse(
            rawText = "Ultron youtube open ker ke techno gamerz search ker ke letest video play ker ke techno gamerz ko subscribe ker do or like bhi ker do",
            apps = emptyList(),
            contacts = emptyList(),
        )
        assertTrue(command is ParsedVoiceCommand.YouTubeFullFlow)
        val flow = command as ParsedVoiceCommand.YouTubeFullFlow
        assertEquals("techno gamerz", flow.query)
        assertTrue(flow.playLatest)
        assertTrue(flow.subscribe)
        assertTrue(flow.like)
    }

    @Test
    fun preservesChannelWordsContainingStopWordSubstrings() {
        val command = UltronCommandRouter.parse(
            rawText = "youtube open karke sourav joshi comedy shorts play karo aur like kar do",
            apps = emptyList(),
            contacts = emptyList(),
        )
        assertTrue(command is ParsedVoiceCommand.YouTubeFullFlow)
        val flow = command as ParsedVoiceCommand.YouTubeFullFlow
        assertEquals("sourav joshi comedy shorts", flow.query)
        assertTrue(flow.like)
    }

    @Test
    fun parsesWhatsAppMessageAndEmailCommands() {
        val wa = UltronCommandRouter.parse(
            rawText = "Ultron Asad ko WhatsApp par message bhejo hello kaise ho",
            apps = emptyList(),
            contacts = emptyList(),
        )
        assertTrue(wa is ParsedVoiceCommand.WhatsAppMessage)
        val waCmd = wa as ParsedVoiceCommand.WhatsAppMessage
        assertEquals("Asad", waCmd.contactName)
        assertEquals("hello kaise ho", waCmd.message)

        val email = UltronCommandRouter.parse(
            rawText = "email rahul@example.com saying meeting at 5 pm",
            apps = emptyList(),
            contacts = emptyList(),
        )
        assertTrue(email is ParsedVoiceCommand.EmailSend)
        val emailCmd = email as ParsedVoiceCommand.EmailSend
        assertEquals("rahul@example.com", emailCmd.recipientQuery)
        assertEquals("meeting at 5 pm", emailCmd.body)
    }

    @Test
    fun parsesCallControlOpenAnyAppAndMultiStepChain() {
        assertEquals(
            ParsedVoiceCommand.CallControl("pickup"),
            UltronCommandRouter.parse("Ultron call pickup karo", emptyList(), emptyList()),
        )
        assertEquals(
            ParsedVoiceCommand.CallControl("cut"),
            UltronCommandRouter.parse("call cut karo", emptyList(), emptyList()),
        )
        val openCalc = UltronCommandRouter.parse("Ultron calculator kholo", emptyList(), emptyList())
        assertTrue(openCalc is ParsedVoiceCommand.OpenAnyApp)
        assertEquals("calculator", (openCalc as ParsedVoiceCommand.OpenAnyApp).appName)

        val chain = UltronCommandRouter.parse("open calculator phir type 123 phir scroll down", emptyList(), emptyList())
        assertTrue(chain is ParsedVoiceCommand.MultiStepChain)
        val steps = (chain as ParsedVoiceCommand.MultiStepChain).steps
        assertEquals(3, steps.size)
        assertEquals(ParsedVoiceCommand.AccessibilityStep(AutomationAction.TypeText("123")), steps[1])
    }

    @Test
    fun parsesStandaloneSkipAdAndWakeOnly() {
        assertEquals(ParsedVoiceCommand.WakeOnly, UltronCommandRouter.parse("अल्ट्रॉन", emptyList(), emptyList()))
        assertEquals(ParsedVoiceCommand.WakeOnly, UltronCommandRouter.parse("Ultron", emptyList(), emptyList()))
        assertEquals(
            ParsedVoiceCommand.AccessibilityStep(AutomationAction.SkipAd),
            UltronCommandRouter.parse("skip ad", emptyList(), emptyList()),
        )
    }
}
