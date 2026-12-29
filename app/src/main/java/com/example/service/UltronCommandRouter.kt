package com.example.service

import com.example.model.ConnectedAppUi
import com.example.model.QuickContactUi

sealed interface ParsedVoiceCommand {
    data class YouTubePlay(val query: String) : ParsedVoiceCommand
    data class YouTubeFullFlow(
        val query: String,
        val playLatest: Boolean,
        val subscribe: Boolean,
        val like: Boolean,
        val skipAd: Boolean,
    ) : ParsedVoiceCommand
    data class MultiStepChain(val steps: List<ParsedVoiceCommand>) : ParsedVoiceCommand
    data class AccessibilityStep(val action: AutomationAction) : ParsedVoiceCommand
    data class WhatsAppCall(val contactName: String, val isVideo: Boolean) : ParsedVoiceCommand
    data class WhatsAppMessage(val contactName: String, val message: String) : ParsedVoiceCommand
    data class EmailSend(val recipientQuery: String, val subject: String, val body: String) : ParsedVoiceCommand
    data class SmsMessage(val contactName: String, val message: String) : ParsedVoiceCommand
    data class VoiceCall(val contactName: String) : ParsedVoiceCommand
    data class CallControl(val action: String) : ParsedVoiceCommand // "pickup" or "cut"
    data class OpenAnyApp(val appName: String, val matchedConnectedApp: ConnectedAppUi? = null) : ParsedVoiceCommand
    data class SetTimer(val minutes: Int) : ParsedVoiceCommand
    data class SetAlarm(val hour: Int, val minute: Int) : ParsedVoiceCommand
    data object ShowWeather : ParsedVoiceCommand
    data object ShowBattery : ParsedVoiceCommand
    data class OpenPanel(val panel: String) : ParsedVoiceCommand // "wifi", "bluetooth", "sound"
    data object WakeOnly : ParsedVoiceCommand
}

object UltronCommandRouter {
    private val wakeTokens = listOf(
        "hey ultron", "ok ultron", "hello ultron",
        "ultron", "altron", "oltron", "alltron", "utron", "ultro",
        "अल्ट्रॉन", "अल्ट्रोन", "अल्टरन",
    )

    fun containsWakeWord(text: String): Boolean {
        val lower = text.lowercase().trim()
        return wakeTokens.any { token -> lower.contains(token) }
    }

    fun stripWakeWord(text: String): String {
        var result = text.trim()
        wakeTokens.forEach { token ->
            result = result.replace(Regex("(?i)\\b${Regex.escape(token)}\\b"), "")
            result = result.replace(token, "", ignoreCase = true)
        }
        return result.trim().trim(',', '.', '!', '?', ':', ';').trim()
    }

    fun parse(
        rawText: String,
        apps: List<ConnectedAppUi>,
        contacts: List<QuickContactUi>,
    ): ParsedVoiceCommand? {
        val strippedOriginal = stripWakeWord(rawText)
        val workingOriginal = strippedOriginal.ifBlank { rawText.trim() }
        val lower = rawText.lowercase().trim()
        val stripped = strippedOriginal.lowercase().trim()
        if (containsWakeWord(rawText) && stripped.isBlank()) {
            return ParsedVoiceCommand.WakeOnly
        }
        val query = stripped.ifBlank { lower }

        // 0. Compound YouTube Autonomous Flow
        if ("youtube" in query || "यूट्यूब" in query || ("subscribe" in query && "like" in query)) {
            val wantsPlayLatest = listOf("latest", "letest", "top", "first", "video play", "play", "chalao", "lagao").any { it in query }
            val wantsSubscribe = listOf("subscribe", "subscibe", "sub", "सदस्यता").any { it in query }
            val wantsLike = listOf("like", "लाइक").any { it in query }
            val wantsSkip = listOf("skip ad", "skip", "ऐड हटाओ").any { it in query }

            val cleanedQuery = query
                .replace(Regex("(यूट्यूब)"), " ")
                .replace(
                    Regex("(?i)\\b(?:youtube|open|kholo|ker ke|karke|kar ke|search|find|dhoondh|dhundh|latest|letest|new|top|first|video|videos|play|chalao|lagao|subscribe|subscibe|like|bhi|aur|or|and|ko|ki|ka|ke|par|mein|me|do|kar|ker|karo|please|skip|ad|phir|fir|uske baad)\\b"),
                    " ",
                )
                .replace(Regex("\\s+"), " ")
                .trim()

            val dedupedQuery = dedupePhrases(cleanedQuery)

            if (wantsSubscribe || wantsLike || wantsSkip) {
                return ParsedVoiceCommand.YouTubeFullFlow(
                    query = dedupedQuery,
                    playLatest = wantsPlayLatest || dedupedQuery.isNotBlank(),
                    subscribe = wantsSubscribe,
                    like = wantsLike,
                    skipAd = wantsSkip,
                )
            }
            if (dedupedQuery.isNotBlank()) {
                return ParsedVoiceCommand.YouTubePlay(dedupedQuery)
            }
        }

        // 1. Multi-step chained commands split by "phir / fir / uske baad / and then / then"
        val chainParts = workingOriginal
            .split(Regex("(?i)\\b(?:uske baad|and then|then|phir|fir)\\b"))
            .map { it.trim().trim(',') }
            .filter { it.isNotBlank() }
        if (chainParts.size > 1) {
            val parsedSteps = chainParts.mapNotNull { part -> parseSingle(part, apps, contacts) }
            if (parsedSteps.size > 1) {
                return ParsedVoiceCommand.MultiStepChain(parsedSteps)
            }
        }

        return parseSingle(workingOriginal, apps, contacts)
    }

    private fun parseSingle(
        rawQuery: String,
        apps: List<ConnectedAppUi>,
        contacts: List<QuickContactUi>,
    ): ParsedVoiceCommand? {
        val query = rawQuery.lowercase().trim()

        // Call pickup & cut (highest priority hands-free action)
        if (listOf("call pickup", "call uthao", "utha lo", "answer call", "pick up", "receive call", "कॉल उठाओ").any { it in query }) {
            return ParsedVoiceCommand.CallControl("pickup")
        }
        if (listOf("call cut", "call kato", "hang up", "end call", "disconnect call", "decline call", "reject call", "कॉल काटो").any { it in query }) {
            return ParsedVoiceCommand.CallControl("cut")
        }

        // WhatsApp Message (e.g. "Asad ko WhatsApp par message bhejo hello kaise ho")
        if (("whatsapp" in query || "व्हाट्सएप" in query || "watsapp" in query) &&
            listOf("message", "msg", "massage", "bhejo", "send", "likho", "मैसेज", "लिखो", "भेजो").any { it in query }
        ) {
            val extracted = extractContactAndMessage(
                raw = rawQuery,
                channelRegex = Regex("(?i)\\b(?:whatsapp|watsapp|on|par|pe|ko|to|send|bhejo|bhej|do|karo|ker|message|msg|massage|text|likho|ki|that|saying)\\b|व्हाट्सएप|मैसेज|भेजो|लिखो"),
                contacts = contacts,
            )
            return ParsedVoiceCommand.WhatsAppMessage(
                contactName = extracted.first,
                message = extracted.second.ifBlank { "Hello" },
            )
        }

        // Email Send (e.g. "Asad ko email bhejo meeting 5 baje hai" / "email rahul@gmail.com hello")
        if (listOf("email", "e-mail", "mail", "gmail", "ईमेल", "मेल").any { it in query } &&
            listOf("bhejo", "send", "likho", "draft", "karo", "to", "ko", "भेजो", "@").any { it in query }
        ) {
            val emailMatch = Regex("[a-zA-Z0-9._%+-]+@[a-zA-Z0-9.-]+\\.[a-zA-Z]{2,}").find(rawQuery)?.value
            val (recipient, body) = if (emailMatch != null) {
                val after = rawQuery.substringAfter(emailMatch)
                    .replace(Regex("(?i)^\\s*(?:saying|that|ki|body|message|msg|subject|bhejo|send|ko|to|:|-)+\\s*"), "")
                    .trim()
                emailMatch to after
            } else {
                extractContactAndMessage(
                    raw = rawQuery,
                    channelRegex = Regex("(?i)\\b(?:email|e-mail|mail|gmail|on|par|pe|ko|to|send|bhejo|bhej|do|karo|ker|likho|ki|that|saying)\\b|ईमेल|मेल|भेजो|लिखो"),
                    contacts = contacts,
                )
            }
            val cleanBody = body.ifBlank { "Hi, sending a quick message." }
            val subject = cleanBody.split(" ").take(5).joinToString(" ").replaceFirstChar { it.uppercase() }
            return ParsedVoiceCommand.EmailSend(
                recipientQuery = recipient,
                subject = subject,
                body = cleanBody,
            )
        }

        // WhatsApp Video / Voice Call
        if ("whatsapp" in query || "व्हाट्सएप" in query || "watsapp" in query) {
            val isVideo = "video" in query || "वीडियो" in query
            val matchedContact = contacts.firstOrNull { query.contains(it.name.lowercase()) }
            val fallbackName = query
                .replace(Regex("(व्हाट्सएप|वीडियो|कॉल)"), " ")
                .replace(Regex("(?i)\\b(?:whatsapp|watsapp|par|pe|ko|video|voice|call|lagao|karo|ker|do|please|to)\\b"), " ")
                .replace(Regex("\\s+"), " ")
                .trim()
            if (isVideo || "call" in query || "कॉल" in query) {
                return ParsedVoiceCommand.WhatsAppCall(
                    contactName = matchedContact?.name ?: fallbackName.ifBlank { "Contact" },
                    isVideo = isVideo,
                )
            }
        }

        // Regular SMS Message
        if (listOf("sms", "text message").any { it in query } ||
            ("message" in query && listOf("bhejo", "send").any { it in query })
        ) {
            val (name, body) = extractContactAndMessage(
                raw = rawQuery,
                channelRegex = Regex("(?i)\\b(?:sms|text|message|msg|bhejo|send|ko|to|par|ki|saying|karo|do)\\b"),
                contacts = contacts,
            )
            return ParsedVoiceCommand.SmsMessage(name, body.ifBlank { "Hello" })
        }

        // Voice Call by name
        if (listOf("voice call", "call lagao", "call karo", "phone lagao", "phone karo", "dial ", "call ", "फ़ोन लगाओ", "कॉल लगाओ", "कॉल करो").any { it in query }) {
            val matchedContact = contacts.firstOrNull { query.contains(it.name.lowercase()) }
            val targetName = matchedContact?.name ?: query
                .replace(Regex("(फ़ोन|कॉल|लगाओ|करो|को)"), " ")
                .replace(Regex("(?i)\\b(?:voice|phone|call|dial|lagao|karo|ker|do|ko|please|to|my)\\b"), " ")
                .replace(Regex("\\s+"), " ")
                .trim()
            if (targetName.isNotBlank()) return ParsedVoiceCommand.VoiceCall(targetName)
        }

        // YouTube single-step search/play
        if ("youtube" in query || "यूट्यूब" in query || "video lagao" in query || "song lagao" in query || ("play " in query && "spotify" !in query)) {
            val cleaned = query
                .replace(Regex("(यूट्यूब)"), " ")
                .replace(Regex("(?i)\\b(?:youtube|open karke|open|karke|ker ke|par|mein|me|ki|ka|ke|video|videos|song|gaana|lagao|chalao|play|search|please|karo|ker do)\\b"), " ")
                .replace(Regex("\\s+"), " ")
                .trim()
            if (cleaned.isNotBlank()) return ParsedVoiceCommand.YouTubePlay(cleaned)
        }

        // Universal In-App Accessibility Actions
        if (listOf("skip ad", "ad skip").any { it in query }) return ParsedVoiceCommand.AccessibilityStep(AutomationAction.SkipAd)
        if ("subscribe" in query) return ParsedVoiceCommand.AccessibilityStep(AutomationAction.TapSubscribe)
        if (listOf("like video", "video like", "like kar do", "like ker do").any { it in query }) return ParsedVoiceCommand.AccessibilityStep(AutomationAction.TapLike)
        if (listOf("tap send", "click send", "press send", "send kar do", "send button").any { it in query }) return ParsedVoiceCommand.AccessibilityStep(AutomationAction.TapSend)
        if (listOf("scroll down", "neeche scroll", "niche karo").any { it in query }) return ParsedVoiceCommand.AccessibilityStep(AutomationAction.ScrollDown)
        if (listOf("scroll up", "upar scroll", "upar karo").any { it in query }) return ParsedVoiceCommand.AccessibilityStep(AutomationAction.ScrollUp)
        if ("swipe left" in query) return ParsedVoiceCommand.AccessibilityStep(AutomationAction.SwipeLeft)
        if ("swipe right" in query) return ParsedVoiceCommand.AccessibilityStep(AutomationAction.SwipeRight)
        if (listOf("go back", "back jao", "peeche jao", "piche jao").any { it in query }) return ParsedVoiceCommand.AccessibilityStep(AutomationAction.PressBack)
        if (listOf("go home", "home screen", "home jao").any { it in query }) return ParsedVoiceCommand.AccessibilityStep(AutomationAction.PressHome)
        if (listOf("open notification", "notifications", "notification bar").any { it in query }) return ParsedVoiceCommand.AccessibilityStep(AutomationAction.OpenNotifications)
        if (listOf("recent apps", "recents").any { it in query }) return ParsedVoiceCommand.AccessibilityStep(AutomationAction.OpenRecents)
        if (listOf("screenshot", "screen shot").any { it in query }) return ParsedVoiceCommand.AccessibilityStep(AutomationAction.TakeScreenshot)
        if (listOf("pause video", "play video").any { it in query }) return ParsedVoiceCommand.AccessibilityStep(AutomationAction.PlayPause)

        // Generic "type <text>" / "likho <text>" inside any app
        val typeMatch = Regex("(?i)^(?:type|likho|write)\\s+(.+)$").find(rawQuery.trim())
        if (typeMatch != null) {
            val txt = typeMatch.groupValues[1].trim()
            if (txt.isNotBlank()) return ParsedVoiceCommand.AccessibilityStep(AutomationAction.TypeText(txt))
        }

        // Generic "tap/click/press <label>" or "<label> par click karo" inside any app
        val tapPrefix = Regex("(?i)^(?:tap|click|press|daba|dabao)\\s+(?:on\\s+)?(.+)$").find(rawQuery.trim())
        if (tapPrefix != null) {
            val target = tapPrefix.groupValues[1].trim()
            if (target.isNotBlank()) return ParsedVoiceCommand.AccessibilityStep(AutomationAction.TapByText(target))
        }
        val tapSuffix = Regex("(?i)^(.+?)\\s+(?:par|pe|ko)\\s+(?:click|tap|press|dabao)(?:\\s+karo|\\s+ker\\s+do)?$").find(rawQuery.trim())
        if (tapSuffix != null) {
            val target = tapSuffix.groupValues[1].trim()
            if (target.isNotBlank()) return ParsedVoiceCommand.AccessibilityStep(AutomationAction.TapByText(target))
        }

        // Smart Cards & System Controls
        if (listOf("weather", "mausam", "temperature", "मौसम").any { it in query }) return ParsedVoiceCommand.ShowWeather
        if (listOf("battery", "charge", "charging", "बैटरी").any { it in query }) return ParsedVoiceCommand.ShowBattery
        if ("timer" in query || "टाइमर" in query) {
            val mins = Regex("(\\d+)").find(query)?.groupValues?.get(1)?.toIntOrNull() ?: 5
            return ParsedVoiceCommand.SetTimer(mins.coerceIn(1, 180))
        }
        if ("alarm" in query || "अलार्म" in query) {
            val timeMatch = Regex("(\\d{1,2})(?::(\\d{2}))?").find(query)
            val hour = timeMatch?.groupValues?.get(1)?.toIntOrNull()?.coerceIn(0, 23) ?: 7
            val minute = timeMatch?.groupValues?.get(2)?.toIntOrNull()?.coerceIn(0, 59) ?: 0
            return ParsedVoiceCommand.SetAlarm(hour, minute)
        }
        if ("wifi" in query || "wi-fi" in query) return ParsedVoiceCommand.OpenPanel("wifi")
        if ("bluetooth" in query) return ParsedVoiceCommand.OpenPanel("bluetooth")
        if ("volume" in query || "sound" in query) return ParsedVoiceCommand.OpenPanel("sound")

        // Open ANY app (seeded OR installed via PackageManager)
        if (listOf("open", "launch", "kholo", "start", "chalu", "चलाओ", "खोलो").any { it in query }) {
            val targetConnected = apps.firstOrNull { app ->
                query.contains(app.name.lowercase()) || query.contains(app.id.lowercase())
            }
            val extractedName = query
                .replace(Regex("(चलाओ|खोलो|ऐप)"), " ")
                .replace(Regex("(?i)\\b(?:open|launch|kholo|start|chalu|karo|ker|do|app|ko|please)\\b"), " ")
                .replace(Regex("\\s+"), " ")
                .trim()
            if (targetConnected != null || extractedName.isNotBlank()) {
                return ParsedVoiceCommand.OpenAnyApp(
                    appName = targetConnected?.name ?: extractedName,
                    matchedConnectedApp = targetConnected,
                )
            }
        }
        return null
    }

    /**
     * Splits phrases like:
     * - "Asad ko WhatsApp par message bhejo hello kaise ho" -> ("Asad", "hello kaise ho")
     * - "send whatsapp message to Rahul saying I am coming" -> ("Rahul", "I am coming")
     */
    private fun extractContactAndMessage(
        raw: String,
        channelRegex: Regex,
        contacts: List<QuickContactUi>,
    ): Pair<String, String> {
        val lower = raw.lowercase()
        // Case 1: Hinglish "... bhejo <msg>" / "... likho <msg>" / "... saying <msg>" / "... ki <msg>"
        val verbMarker = Regex("(?i)\\b(?:bhejo|likho|saying|that)\\b|भेजो|लिखो").find(raw)
        val splitMarker = verbMarker ?: Regex("(?i)\\b(?:msg|message|massage)\\b").find(raw)
        if (splitMarker != null) {
            val before = raw.substring(0, splitMarker.range.first).trim()
            val after = raw.substring(splitMarker.range.last + 1)
                .replace(Regex("(?i)^\\s*(?:to|ko|ki|par|pe|on|whatsapp|watsapp|email|mail|gmail|sms|bhejo|bhej|send|karo|ker|do|:|-)+\\s*"), "")
                .trim()
            // Check if contact is in `before` (Hinglish: "Asad ko ... bhejo hello")
            val matchedBefore = contacts.firstOrNull { before.lowercase().contains(it.name.lowercase()) }
            val cleanBefore = before.replace(channelRegex, " ").replace(Regex("\\s+"), " ").trim()
            if (matchedBefore != null) {
                return matchedBefore.name to after
            }
            if (cleanBefore.isNotBlank()) {
                return cleanBefore to after
            }
            // English: "send whatsapp message to Rahul saying I am coming"
            val engSplit = Regex("(?i)^(?:to\\s+)?([a-zA-Z0-9 .]{1,28}?)\\s+(?:saying|that|ki|:|,)\\s+(.+)$").find(after)
            if (engSplit != null) {
                return engSplit.groupValues[1].trim() to engSplit.groupValues[2].trim()
            }
            val matchedAfter = contacts.firstOrNull { after.lowercase().startsWith(it.name.lowercase()) }
            if (matchedAfter != null) {
                val msg = after.substring(matchedAfter.name.length).trim()
                return matchedAfter.name to msg
            }
            val words = after.split(" ").filter { it.isNotBlank() }
            if (words.size >= 2) {
                return words.first() to words.drop(1).joinToString(" ")
            }
            return after to ""
        }

        // Case 2: fallback strip keywords
        val matched = contacts.firstOrNull { lower.contains(it.name.lowercase()) }
        val cleaned = raw.replace(channelRegex, " ").replace(Regex("\\s+"), " ").trim()
        return (matched?.name ?: cleaned.ifBlank { "Contact" }) to ""
    }

    private fun dedupePhrases(input: String): String {
        val tokens = input.split(" ").filter { it.isNotBlank() }
        if (tokens.size < 2) return input
        val seen = linkedSetOf<String>()
        tokens.forEach { seen.add(it) }
        return seen.joinToString(" ")
    }
}
