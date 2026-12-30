package com.ultron.assistant

import android.Manifest
import android.content.Intent
import android.app.AlertDialog
import android.content.pm.PackageManager
import android.provider.ContactsContract
import android.telephony.PhoneNumberUtils
import android.os.Bundle
import android.speech.RecognitionListener
import android.speech.RecognizerIntent
import android.speech.SpeechRecognizer
import android.speech.tts.TextToSpeech
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import java.util.Locale
import kotlin.math.cos
import kotlin.math.sin

private val Void = Color(0xFF030807)
private val Panel = Color(0xCC071713)
private val Neon = Color(0xFF35F2B0)
private val DimNeon = Color(0xFF167D60)
private val Muted = Color(0xFF83A99C)

class MainActivity : ComponentActivity(), TextToSpeech.OnInitListener {
    private var speechRecognizer: SpeechRecognizer? = null
    private var tts: TextToSpeech? = null
    private var ttsReady = false
    private var onVoiceText: ((String) -> Unit)? = null
    private var onVoiceState: ((String) -> Unit)? = null
    private var pendingContactCommand: com.ultron.assistant.commands.UltronCommand.DraftWhatsAppToContact? = null

    private val contactsPermission = registerForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        val command = pendingContactCommand
        if (granted && command != null) resolveWhatsAppContact(command)
        else {
            pendingContactCommand = null
            onVoiceState?.invoke("CONTACT PERMISSION DENIED")
            say("सर, नाम से WhatsApp contact ढूँढने के लिए Contacts permission चाहिए।")
        }
    }

    private val micPermission = registerForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        if (granted) startListening() else onVoiceState?.invoke("MIC PERMISSION DENIED")
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        window.statusBarColor = android.graphics.Color.TRANSPARENT
        window.navigationBarColor = android.graphics.Color.TRANSPARENT
        @Suppress("DEPRECATION")
        window.decorView.systemUiVisibility =
            (android.view.View.SYSTEM_UI_FLAG_LAYOUT_STABLE
                or android.view.View.SYSTEM_UI_FLAG_LAYOUT_FULLSCREEN
                or android.view.View.SYSTEM_UI_FLAG_LAYOUT_HIDE_NAVIGATION
                or android.view.View.SYSTEM_UI_FLAG_FULLSCREEN
                or android.view.View.SYSTEM_UI_FLAG_HIDE_NAVIGATION
                or android.view.View.SYSTEM_UI_FLAG_IMMERSIVE_STICKY)
        tts = TextToSpeech(this, this)
        setContent {
            MaterialTheme {
                Surface(modifier = Modifier.fillMaxSize(), color = Void) {
                    UltronHome(
                        onListen = { requestListening() },
                        onSpeak = { say(it) },
                        bindVoiceCallbacks = { textCallback, stateCallback ->
                            onVoiceText = textCallback
                            onVoiceState = stateCallback
                        }
                    )
                }
            }
        }
    }

    override fun onInit(status: Int) {
        ttsReady = status == TextToSpeech.SUCCESS
        if (ttsReady) {
            val hindi = Locale("hi", "IN")
            val englishIndia = Locale("en", "IN")
            val preferred = if ((tts?.isLanguageAvailable(hindi) ?: TextToSpeech.LANG_NOT_SUPPORTED) >= TextToSpeech.LANG_AVAILABLE) hindi else englishIndia
            tts?.language = preferred
        }
    }

    private fun requestListening() {
        if (!SpeechRecognizer.isRecognitionAvailable(this)) {
            onVoiceState?.invoke("SPEECH SERVICE UNAVAILABLE")
            return
        }
        if (checkSelfPermission(Manifest.permission.RECORD_AUDIO) != PackageManager.PERMISSION_GRANTED) {
            micPermission.launch(Manifest.permission.RECORD_AUDIO)
        } else startListening()
    }

    private fun startListening() {
        try {
            if (speechRecognizer == null) speechRecognizer = SpeechRecognizer.createSpeechRecognizer(this)
            speechRecognizer?.setRecognitionListener(object : RecognitionListener {
                override fun onReadyForSpeech(params: Bundle?) { onVoiceState?.invoke("LISTENING") }
                override fun onBeginningOfSpeech() { onVoiceState?.invoke("HEARING YOU") }
                override fun onRmsChanged(rmsdB: Float) {}
                override fun onBufferReceived(buffer: ByteArray?) {}
                override fun onEndOfSpeech() { onVoiceState?.invoke("PROCESSING VOICE") }
                override fun onError(error: Int) {
                    val message = when (error) {
                        SpeechRecognizer.ERROR_AUDIO -> "MICROPHONE AUDIO ERROR"
                        SpeechRecognizer.ERROR_CLIENT -> "VOICE SESSION INTERRUPTED"
                        SpeechRecognizer.ERROR_INSUFFICIENT_PERMISSIONS -> "MICROPHONE PERMISSION REQUIRED"
                        SpeechRecognizer.ERROR_NETWORK, SpeechRecognizer.ERROR_NETWORK_TIMEOUT -> "NETWORK UNAVAILABLE FOR SPEECH"
                        SpeechRecognizer.ERROR_NO_MATCH -> "NO CLEAR SPEECH DETECTED"
                        SpeechRecognizer.ERROR_RECOGNIZER_BUSY -> "VOICE SERVICE BUSY • TRY AGAIN"
                        SpeechRecognizer.ERROR_SERVER -> "SPEECH SERVICE ERROR"
                        SpeechRecognizer.ERROR_SPEECH_TIMEOUT -> "NO SPEECH • TAP MIC TO RETRY"
                        else -> "VOICE ERROR • TAP MIC TO RETRY"
                    }
                    onVoiceState?.invoke(message)
                }
                override fun onResults(results: Bundle?) {
                    val spoken = results?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)?.firstOrNull()
                    if (!spoken.isNullOrBlank()) {
                        onVoiceText?.invoke(spoken)
                        handleVoiceCommand(spoken)
                    } else onVoiceState?.invoke("NO SPEECH DETECTED")
                }
                override fun onPartialResults(partialResults: Bundle?) {
                    val partial = partialResults?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)?.firstOrNull()
                    if (!partial.isNullOrBlank()) onVoiceText?.invoke(partial)
                }
                override fun onEvent(eventType: Int, params: Bundle?) {}
            })
            val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
                putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
                // Use the device's configured recognition language. Mixed Hindi/English
                // accuracy is supplied by the installed recognition service, not assumed here.
                putExtra(RecognizerIntent.EXTRA_LANGUAGE, Locale.getDefault().toLanguageTag())
                putExtra(RecognizerIntent.EXTRA_LANGUAGE_PREFERENCE, Locale.getDefault().toLanguageTag())
                putExtra(RecognizerIntent.EXTRA_PARTIAL_RESULTS, true)
                putExtra(RecognizerIntent.EXTRA_MAX_RESULTS, 3)
                putExtra(RecognizerIntent.EXTRA_PROMPT, "Speak a command")
            }
            onVoiceState?.invoke("STARTING MICROPHONE")
            speechRecognizer?.startListening(intent)
        } catch (_: Exception) {
            onVoiceState?.invoke("COULD NOT START MICROPHONE")
        }
    }

    private fun handleVoiceCommand(spokenText: String) {
        onVoiceState?.invoke("UNDERSTANDING COMMAND")
        val command = com.ultron.assistant.commands.CommandParser.parse(spokenText)
        if (command is com.ultron.assistant.commands.UltronCommand.DraftWhatsAppToContact) {
            pendingContactCommand = command
            if (checkSelfPermission(Manifest.permission.READ_CONTACTS) == PackageManager.PERMISSION_GRANTED) {
                resolveWhatsAppContact(command)
            } else {
                onVoiceState?.invoke("CONTACT PERMISSION REQUIRED")
                say("जी सर, ${command.contactName} को contacts में खोजने के लिए अनुमति चाहिए।")
                contactsPermission.launch(Manifest.permission.READ_CONTACTS)
            }
            return
        }
        val result = com.ultron.assistant.commands.AndroidCommandExecutor(this).execute(command)
        when (result) {
            is com.ultron.assistant.commands.CommandResult.Success -> {
                onVoiceState?.invoke("COMMAND EXECUTED")
                say(result.spokenResponse)
            }
            is com.ultron.assistant.commands.CommandResult.NeedsConfirmation -> {
                onVoiceState?.invoke("WAITING FOR CONFIRMATION")
                say(result.spokenResponse)
            }
            is com.ultron.assistant.commands.CommandResult.Failure -> {
                onVoiceState?.invoke("COMMAND NOT COMPLETED")
                say(result.spokenResponse)
            }
        }
    }


    private data class WhatsAppContact(val name: String, val number: String)

    private fun resolveWhatsAppContact(command: com.ultron.assistant.commands.UltronCommand.DraftWhatsAppToContact) {
        pendingContactCommand = null
        val matches = mutableListOf<WhatsAppContact>()
        val projection = arrayOf(
            ContactsContract.CommonDataKinds.Phone.DISPLAY_NAME,
            ContactsContract.CommonDataKinds.Phone.NUMBER
        )
        try {
            contentResolver.query(
                ContactsContract.CommonDataKinds.Phone.CONTENT_URI,
                projection,
                "${ContactsContract.CommonDataKinds.Phone.DISPLAY_NAME} LIKE ? ESCAPE '\\'",
                arrayOf("%${escapeLike(command.contactName)}%"),
                "${ContactsContract.CommonDataKinds.Phone.DISPLAY_NAME} COLLATE NOCASE ASC"
            )?.use { cursor ->
                val nameIndex = cursor.getColumnIndexOrThrow(ContactsContract.CommonDataKinds.Phone.DISPLAY_NAME)
                val numberIndex = cursor.getColumnIndexOrThrow(ContactsContract.CommonDataKinds.Phone.NUMBER)
                while (cursor.moveToNext()) {
                    val name = cursor.getString(nameIndex).orEmpty()
                    val number = cursor.getString(numberIndex).orEmpty()
                    if (name.isNotBlank() && number.isNotBlank() &&
                        matches.none { it.name.equals(name, ignoreCase = true) && PhoneNumberUtils.normalizeNumber(it.number) == PhoneNumberUtils.normalizeNumber(number) }) {
                        matches.add(WhatsAppContact(name, number))
                    }
                }
            }
        } catch (_: SecurityException) {
            onVoiceState?.invoke("CONTACT ACCESS DENIED")
            say("सर, contacts पढ़ने की अनुमति नहीं मिली।")
            return
        } catch (_: Exception) {
            onVoiceState?.invoke("CONTACT SEARCH FAILED")
            say("सर, contacts में खोज पूरी नहीं हो पाई।")
            return
        }

        if (matches.isEmpty()) {
            onVoiceState?.invoke("CONTACT NOT FOUND")
            say("सर, ${command.contactName} नाम का contact नहीं मिला। नाम दोबारा बोलिए या contact सेव कीजिए।")
            return
        }

        val exactMatches = matches.filter { it.name.trim().equals(command.contactName.trim(), ignoreCase = true) }
        val candidates = if (exactMatches.isNotEmpty()) exactMatches else matches
        if (candidates.size == 1) {
            openWhatsAppDraft(candidates.first(), command.message)
            return
        }

        onVoiceState?.invoke("MULTIPLE CONTACTS FOUND")
        val labels = candidates.map { "${it.name}  •  ${maskPhone(it.number)}" }.toTypedArray()
        AlertDialog.Builder(this)
            .setTitle("Choose WhatsApp contact")
            .setItems(labels) { _, which -> openWhatsAppDraft(candidates[which], command.message) }
            .setNegativeButton("Cancel") { dialog, _ ->
                dialog.dismiss()
                onVoiceState?.invoke("WHATSAPP DRAFT CANCELLED")
            }
            .show()
        say("सर, इस नाम से एक से ज़्यादा contacts मिले हैं। सही contact चुनिए।")
    }

    private fun escapeLike(value: String): String =
        value.replace("\\", "\\\\").replace("%", "\\%").replace("_", "\\_")

    private fun maskPhone(number: String): String {
        val digits = PhoneNumberUtils.normalizeNumber(number).trimStart('+')
        return if (digits.length > 4) "•••• ${digits.takeLast(4)}" else digits
    }

    private fun openWhatsAppDraft(contact: WhatsAppContact, message: String) {
        val normalized = PhoneNumberUtils.normalizeNumber(contact.number)
        val internationalNumber = when {
            contact.number.trim().startsWith("+") -> normalized.trimStart('+')
            normalized.length == 10 && Locale.getDefault().country.equals("IN", ignoreCase = true) -> "91$normalized"
            normalized.length in 11..15 -> normalized
            else -> ""
        }
        if (internationalNumber.length !in 11..15) {
            onVoiceState?.invoke("CONTACT NUMBER NEEDS COUNTRY CODE")
            say("सर, ${contact.name} के नंबर में country code स्पष्ट नहीं है। Contact में country code के साथ नंबर सेव कीजिए।")
            return
        }
        val encoded = java.net.URLEncoder.encode(message, "UTF-8")
        val uri = android.net.Uri.parse("https://wa.me/$internationalNumber?text=$encoded")
        val intent = Intent(Intent.ACTION_VIEW, uri)
            .setPackage("com.whatsapp")
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        if (intent.resolveActivity(packageManager) == null) {
            onVoiceState?.invoke("WHATSAPP NOT AVAILABLE")
            say("सर, इस डिवाइस पर WhatsApp उपलब्ध नहीं है।")
            return
        }
        try {
            startActivity(intent)
            onVoiceState?.invoke("WHATSAPP DRAFT READY • SEND REQUIRES YOUR TAP")
            say("जी सर, ${contact.name} के लिए message draft तैयार है। जाँचकर Send दबाइए।")
        } catch (_: Exception) {
            onVoiceState?.invoke("WHATSAPP DRAFT FAILED")
            say("सर, WhatsApp message draft नहीं खुल पाया।")
        }
    }

    private fun say(message: String) {
        if (!ttsReady) {
            onVoiceState?.invoke("TEXT TO SPEECH NOT READY")
            return
        }
        val hindiLocale = Locale("hi", "IN")
        val englishLocale = Locale("en", "IN")
        val targetLocale = if (message.any { it in '\u0900'..'\u097F' }) hindiLocale else englishLocale
        if ((tts?.isLanguageAvailable(targetLocale) ?: TextToSpeech.LANG_NOT_SUPPORTED) >= TextToSpeech.LANG_AVAILABLE) {
            tts?.language = targetLocale
        }
        tts?.speak(message, TextToSpeech.QUEUE_FLUSH, null, "ultron_reply")
    }

    override fun onPause() {
        // Mic is strictly foreground and user initiated. Never keep listening in background.
        speechRecognizer?.cancel()
        onVoiceState?.invoke("MICROPHONE OFF • APP NOT IN FOREGROUND")
        super.onPause()
    }

    override fun onDestroy() {
        speechRecognizer?.destroy()
        speechRecognizer = null
        tts?.stop()
        tts?.shutdown()
        super.onDestroy()
    }
}

@Composable
private fun UltronHome(
    onListen: () -> Unit,
    onSpeak: (String) -> Unit,
    bindVoiceCallbacks: ((String) -> Unit, (String) -> Unit) -> Unit
) {
    var selected by remember { mutableStateOf("CORE") }
    var voiceStatus by remember { mutableStateOf("VOICE READY • TAP MIC") }
    var transcript by remember { mutableStateOf("Awaiting command...") }
    var lastSpoken by remember { mutableStateOf("") }

    SideEffect {
        bindVoiceCallbacks(
            { transcript = it },
            { voiceStatus = it }
        )
    }

    BoxWithConstraints(
        modifier = Modifier.fillMaxSize().background(
            Brush.radialGradient(colors = listOf(Color(0xFF0A241C), Void))
        )
    ) {
        Column(Modifier.fillMaxSize().padding(horizontal = 22.dp, vertical = 14.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
                Column {
                    Text("ULTRON", color = Neon, fontSize = 19.sp, fontWeight = FontWeight.Black, letterSpacing = 4.sp)
                    Text("NATIVE INTELLIGENCE INTERFACE", color = Muted, fontSize = 8.sp, letterSpacing = 2.sp)
                }
                Spacer(Modifier.weight(1f))
                StatusPill("SYSTEM ONLINE")
                Spacer(Modifier.width(8.dp))
                StatusPill("MIC • TAP TO USE")
            }
            Spacer(Modifier.height(10.dp))
            Row(Modifier.weight(1f).fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                HudPanel(
                    title = if (selected == "VISUALS") "HOLOGRAM LAB" else "SYSTEM",
                    lines = if (selected == "VISUALS")
                        listOf("SCENE / ORBITAL WIREFRAME", "RENDER / TOUCH INTERACTIVE", "SATELLITE DATA / NOT CONNECTED")
                    else listOf("CORE / READY", "MIC / USER INITIATED", "SCREEN / NEVER READ"),
                    modifier = Modifier.weight(1f)
                )
                Box(Modifier.weight(1.45f).fillMaxHeight(), contentAlignment = Alignment.Center) {
                    if (selected == "VISUALS") HologramGlobe(Modifier.fillMaxSize())
                    else Reactor(selected = selected, modifier = Modifier.fillMaxSize(), onListen = onListen)
                }
                HudPanel(
                    title = if (selected == "VISUALS") "SCENE DATA" else "VOICE CONSOLE",
                    lines = if (selected == "VISUALS")
                        listOf("ORBIT / ACTIVE", "GRID / WIREFRAME", "TOUCH / ENABLED")
                    else listOf(voiceStatus, transcript.take(72), "MIC ONLY WHEN TAPPED"),
                    modifier = Modifier.weight(1f)
                )
            }
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.Center, verticalAlignment = Alignment.CenterVertically) {
                listOf("CORE", "VISUALS", "SYSTEM", "ABOUT").forEach { item ->
                    val active = selected == item
                    Box(
                        modifier = Modifier.padding(horizontal = 5.dp).clip(RoundedCornerShape(8.dp))
                            .background(if (active) Color(0x3329E9A5) else Panel)
                            .border(1.dp, if (active) Neon.copy(alpha = .65f) else DimNeon.copy(alpha = .35f), RoundedCornerShape(8.dp))
                            .clickable { selected = item }.padding(horizontal = 18.dp, vertical = 10.dp)
                    ) {
                        Text(item, color = if (active) Neon else Muted, fontSize = 10.sp, letterSpacing = 1.5.sp)
                    }
                }
                Spacer(Modifier.width(12.dp))
                Box(
                    Modifier.clip(CircleShape).background(Color(0x3329E9A5))
                        .border(1.dp, Neon, CircleShape).clickable { onListen() }
                        .padding(horizontal = 18.dp, vertical = 10.dp)
                ) { Text("MIC  ●", color = Neon, fontSize = 10.sp, fontWeight = FontWeight.Bold) }
                Spacer(Modifier.width(6.dp))
                Box(
                    Modifier.clip(CircleShape).background(Panel)
                        .border(1.dp, DimNeon, CircleShape).clickable {
                            val reply = if (transcript == "Awaiting command...") "ULTRON voice output is online." else "You said: $transcript"
                            lastSpoken = reply
                            onSpeak(reply)
                            voiceStatus = "SPEAKING RESPONSE"
                        }.padding(horizontal = 15.dp, vertical = 10.dp)
                ) { Text("TEST VOICE", color = Muted, fontSize = 9.sp) }
            }
            if (lastSpoken.isNotBlank()) {
                Text(lastSpoken, color = Muted, fontSize = 8.sp, modifier = Modifier.align(Alignment.CenterHorizontally).padding(top = 5.dp))
            }
        }
    }
}

@Composable
private fun Reactor(selected: String, modifier: Modifier = Modifier, onListen: () -> Unit) {
    val transition = rememberInfiniteTransition(label = "reactor")
    val rotation by transition.animateFloat(0f, 360f, infiniteRepeatable(tween(14000), RepeatMode.Restart), label = "rotation")
    val pulse by transition.animateFloat(.88f, 1.06f, infiniteRepeatable(tween(1800), RepeatMode.Reverse), label = "pulse")
    Box(modifier, contentAlignment = Alignment.Center) {
        Canvas(Modifier.fillMaxSize()) {
            val c = Offset(size.width / 2, size.height / 2)
            val radius = size.minDimension * .34f
            drawCircle(Neon.copy(alpha = .035f), radius * 1.5f, c)
            drawCircle(DimNeon.copy(alpha = .23f), radius * 1.24f, c, style = Stroke(1.dp.toPx()))
            drawCircle(Neon.copy(alpha = .5f), radius * pulse, c, style = Stroke(1.4.dp.toPx()))
            drawArc(Brush.sweepGradient(listOf(Color.Transparent, Neon, Color.Transparent, DimNeon, Color.Transparent)),
                rotation, 105f, false, Offset(c.x - radius * 1.12f, c.y - radius * 1.12f),
                androidx.compose.ui.geometry.Size(radius * 2.24f, radius * 2.24f), style = Stroke(3.dp.toPx(), cap = StrokeCap.Round))
            drawArc(Neon.copy(alpha = .42f), -rotation * .7f, 65f, false,
                Offset(c.x - radius * .9f, c.y - radius * .9f),
                androidx.compose.ui.geometry.Size(radius * 1.8f, radius * 1.8f), style = Stroke(2.dp.toPx(), cap = StrokeCap.Round))
            for (i in 0 until 48) {
                val angle = Math.toRadians(i * 7.5)
                val inner = radius * 1.31f
                val outer = inner + if (i % 4 == 0) 9.dp.toPx() else 4.dp.toPx()
                drawLine(if (i % 4 == 0) Neon.copy(alpha = .8f) else DimNeon.copy(alpha = .55f),
                    Offset(c.x + cos(angle).toFloat() * inner, c.y + sin(angle).toFloat() * inner),
                    Offset(c.x + cos(angle).toFloat() * outer, c.y + sin(angle).toFloat() * outer), 1.dp.toPx())
            }
            drawCircle(Neon.copy(alpha = .12f), radius * .63f, c)
            drawCircle(Neon.copy(alpha = .75f), radius * .48f, c, style = Stroke(1.dp.toPx()))
            drawCircle(Neon.copy(alpha = .13f), radius * .4f, c)
        }
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Text("U", color = Neon, fontSize = 54.sp, fontWeight = FontWeight.Light, letterSpacing = 2.sp)
            Text(selected, color = Muted, fontSize = 9.sp, letterSpacing = 3.sp)
            Text("TAP MIC BELOW TO SPEAK", color = DimNeon, fontSize = 7.sp, letterSpacing = 1.sp,
                modifier = Modifier.clickable { onListen() }.padding(6.dp))
        }
    }
}

@Composable
private fun HologramGlobe(modifier: Modifier = Modifier) {
    var yaw by remember { mutableFloatStateOf(0f) }
    var pitch by remember { mutableFloatStateOf(-12f) }
    var zoom by remember { mutableFloatStateOf(1f) }

    Box(modifier, contentAlignment = Alignment.Center) {
        Canvas(
            Modifier.fillMaxSize().pointerInput(Unit) {
                detectTransformGestures { _, pan, zoomChange, _ ->
                    yaw += pan.x * 0.45f
                    pitch = (pitch + pan.y * 0.35f).coerceIn(-78f, 78f)
                    zoom = (zoom * zoomChange).coerceIn(0.72f, 1.75f)
                }
            }
        ) {
            val center = Offset(size.width / 2f, size.height / 2f)
            val radius = size.minDimension * 0.34f * zoom
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(Color(0x5530DDB0), Color(0x2220A980), Color.Transparent),
                    center = center,
                    radius = radius * 1.35f
                ),
                radius = radius * 1.35f,
                center = center
            )
            drawCircle(Color(0x8830E8B0), radius, center, style = Stroke(1.4.dp.toPx()))

            fun project(latitude: Double, longitude: Double): Pair<Offset, Float> {
                val lat = Math.toRadians(latitude)
                val lon = Math.toRadians(longitude)
                val x0 = kotlin.math.cos(lat) * kotlin.math.sin(lon)
                val y0 = kotlin.math.sin(lat)
                val z0 = kotlin.math.cos(lat) * kotlin.math.cos(lon)
                val yr = Math.toRadians(yaw.toDouble())
                val pr = Math.toRadians(pitch.toDouble())
                val x1 = x0 * kotlin.math.cos(yr) + z0 * kotlin.math.sin(yr)
                val z1 = -x0 * kotlin.math.sin(yr) + z0 * kotlin.math.cos(yr)
                val y2 = y0 * kotlin.math.cos(pr) - z1 * kotlin.math.sin(pr)
                val z2 = y0 * kotlin.math.sin(pr) + z1 * kotlin.math.cos(pr)
                return Offset(
                    center.x + (x1 * radius).toFloat(),
                    center.y - (y2 * radius).toFloat()
                ) to z2.toFloat()
            }

            fun drawCurve(points: List<Pair<Offset, Float>>, alpha: Float) {
                for (index in 0 until points.lastIndex) {
                    val a = points[index]
                    val b = points[index + 1]
                    if (a.second > -0.025f && b.second > -0.025f) {
                        val depthAlpha = ((a.second + b.second) * 0.5f).coerceIn(0f, 1f)
                        drawLine(
                            color = Color(0xFF45E9B5).copy(alpha = alpha * (0.25f + depthAlpha * 0.75f)),
                            start = a.first,
                            end = b.first,
                            strokeWidth = if (alpha > 0.5f) 1.1.dp.toPx() else 0.75.dp.toPx()
                        )
                    }
                }
            }

            for (latitude in -75..75 step 15) {
                val points = (0..180 step 3).map { longitude ->
                    project(latitude.toDouble(), longitude.toDouble())
                }
                drawCurve(points, if (latitude == 0) 0.82f else 0.48f)
            }
            for (longitude in 0 until 180 step 15) {
                val points = (-90..90 step 2).map { latitude ->
                    project(latitude.toDouble(), longitude.toDouble())
                }
                drawCurve(points, 0.58f)
            }

            val axis = radius * 1.18f
            drawCircle(Color(0x5545E9B5), axis, center, style = Stroke(0.8.dp.toPx()))
            drawCircle(Color(0xAA45E9B5), radius * 0.025f, center)
        }
        Column(
            modifier = Modifier.align(Alignment.BottomCenter).padding(bottom = 12.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text("ORBITAL WIREFRAME", color = Neon, fontSize = 9.sp, letterSpacing = 2.sp)
            Text("DRAG TO ROTATE  •  PINCH TO ZOOM", color = Muted, fontSize = 7.sp, letterSpacing = 1.sp)
        }
    }
}

@Composable
private fun HudPanel(title: String, lines: List<String>, modifier: Modifier = Modifier) {
    Column(modifier.padding(6.dp).clip(RoundedCornerShape(12.dp)).background(Panel)
        .border(1.dp, DimNeon.copy(alpha = .45f), RoundedCornerShape(12.dp)).padding(12.dp)) {
        Text(title, color = Neon, fontSize = 10.sp, letterSpacing = 2.sp, fontWeight = FontWeight.Bold)
        Spacer(Modifier.height(12.dp))
        lines.forEach { line ->
            Text(line, color = Muted, fontSize = 8.sp, letterSpacing = .4.sp, lineHeight = 16.sp, maxLines = 3)
            Spacer(Modifier.height(5.dp))
        }
    }
}

@Composable
private fun StatusPill(label: String) {
    Row(Modifier.clip(CircleShape).background(Color(0x3322D99A))
        .border(1.dp, DimNeon.copy(alpha = .5f), CircleShape).padding(horizontal = 9.dp, vertical = 5.dp),
        verticalAlignment = Alignment.CenterVertically) {
        Box(Modifier.size(5.dp).clip(CircleShape).background(Neon))
        Spacer(Modifier.width(6.dp))
        Text(label, color = Neon, fontSize = 7.sp, letterSpacing = 1.sp)
    }
}
