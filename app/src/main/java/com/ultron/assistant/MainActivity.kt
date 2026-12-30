package com.ultron.assistant

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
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
        if (ttsReady) tts?.language = Locale.getDefault()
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
                    onVoiceState?.invoke("VOICE ERROR • TRY AGAIN")
                }
                override fun onResults(results: Bundle?) {
                    val spoken = results?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)?.firstOrNull()
                    if (!spoken.isNullOrBlank()) {
                        onVoiceText?.invoke(spoken)
                        onVoiceState?.invoke("VOICE CAPTURED")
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
                putExtra(RecognizerIntent.EXTRA_LANGUAGE, Locale.getDefault())
                putExtra(RecognizerIntent.EXTRA_PARTIAL_RESULTS, true)
                putExtra(RecognizerIntent.EXTRA_PROMPT, "Speak to ULTRON")
            }
            onVoiceState?.invoke("STARTING MICROPHONE")
            speechRecognizer?.startListening(intent)
        } catch (_: Exception) {
            onVoiceState?.invoke("COULD NOT START MICROPHONE")
        }
    }

    private fun say(message: String) {
        if (ttsReady) tts?.speak(message, TextToSpeech.QUEUE_FLUSH, null, "ultron_reply")
        else onVoiceState?.invoke("TEXT TO SPEECH NOT READY")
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
                StatusPill("VOICE LOCAL")
            }
            Spacer(Modifier.height(10.dp))
            Row(Modifier.weight(1f).fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                HudPanel(
                    title = if (selected == "VISUALS") "HOLOGRAM LAB" else "SYSTEM",
                    lines = if (selected == "VISUALS")
                        listOf("SCENE / ORBITAL", "RENDER / HOLOGRAPHIC", "3D ENGINE / PLANNED")
                    else listOf("CORE / READY", "VOICE / ANDROID SPEECH", "AI / NOT CONNECTED"),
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
                    else listOf(voiceStatus, transcript.take(72), "TAP MIC TO SPEAK"),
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
    val transition = rememberInfiniteTransition(label = "globe")
    val spin by transition.animateFloat(0f, 360f, infiniteRepeatable(tween(18000), RepeatMode.Restart), label = "spin")
    Canvas(modifier) {
        val center = Offset(size.width / 2, size.height / 2)
        val r = size.minDimension * .29f
        drawCircle(Neon.copy(alpha = .08f), r * 1.55f, center)
        drawCircle(Neon.copy(alpha = .8f), r, center, style = Stroke(1.4.dp.toPx()))
        drawOval(Neon.copy(alpha = .65f), Offset(center.x-r, center.y-r*.35f), androidx.compose.ui.geometry.Size(r*2, r*.7f), style = Stroke(1.dp.toPx()))
        drawOval(DimNeon.copy(alpha = .8f), Offset(center.x-r*.48f, center.y-r), androidx.compose.ui.geometry.Size(r*.96f, r*2), style = Stroke(1.dp.toPx()))
        for (i in 0..11) {
            val y = center.y - r + (2*r*i/11f)
            val half = kotlin.math.sqrt((r*r - (y-center.y)*(y-center.y)).coerceAtLeast(0f))
            drawLine(DimNeon.copy(alpha = .5f), Offset(center.x-half, y), Offset(center.x+half, y), .7.dp.toPx())
        }
        for (i in 0 until 36) {
            val a = Math.toRadians(i*10.0 + spin)
            val x = center.x + cos(a).toFloat()*r
            val y = center.y + sin(a).toFloat()*r
            drawCircle(Neon.copy(alpha = .7f), if (i%3==0) 2.dp.toPx() else 1.dp.toPx(), Offset(x,y))
        }
        drawCircle(Neon.copy(alpha = .5f), r*1.35f, center, style = Stroke(.7.dp.toPx()))
        drawLine(Neon.copy(alpha = .5f), Offset(center.x-r*1.5f, center.y), Offset(center.x+r*1.5f, center.y), .7.dp.toPx())
        drawLine(Neon.copy(alpha = .5f), Offset(center.x, center.y-r*1.5f), Offset(center.x, center.y+r*1.5f), .7.dp.toPx())
    }
    Column(modifier.fillMaxSize(), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Bottom) {
        Text("ORBITAL PROJECTION", color = Neon, fontSize = 9.sp, letterSpacing = 2.sp)
        Text("2D HOLOGRAPHIC PREVIEW • 3D ENGINE NEXT", color = Muted, fontSize = 7.sp, letterSpacing = 1.sp)
        Spacer(Modifier.height(20.dp))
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
