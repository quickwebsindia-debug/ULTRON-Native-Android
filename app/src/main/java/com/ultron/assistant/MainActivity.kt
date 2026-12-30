package com.ultron.assistant

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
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

private val Void = Color(0xFF030807)
private val Panel = Color(0xCC071713)
private val Neon = Color(0xFF35F2B0)
private val DimNeon = Color(0xFF167D60)
private val Muted = Color(0xFF83A99C)

class MainActivity : ComponentActivity() {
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
        setContent {
            MaterialTheme {
                Surface(modifier = Modifier.fillMaxSize(), color = Void) {
                    UltronHome()
                }
            }
        }
    }
}

@Composable
private fun UltronHome() {
    var selected by remember { mutableStateOf("CORE") }
    var showInfo by remember { mutableStateOf(false) }

    BoxWithConstraints(
        modifier = Modifier.fillMaxSize().background(
            Brush.radialGradient(
                colors = listOf(Color(0xFF0A241C), Void),
                center = Offset(constraints.maxWidth * 0.5f, constraints.maxHeight * 0.48f),
                radius = constraints.maxWidth * 0.72f
            )
        )
    ) {
        val compact = maxWidth < 700.dp
        Column(Modifier.fillMaxSize().padding(horizontal = 22.dp, vertical = 14.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
                Column {
                    Text("ULTRON", color = Neon, fontSize = 19.sp, fontWeight = FontWeight.Black, letterSpacing = 4.sp)
                    Text("NATIVE INTELLIGENCE INTERFACE", color = Muted, fontSize = 8.sp, letterSpacing = 2.sp)
                }
                Spacer(Modifier.weight(1f))
                StatusPill("SYSTEM ONLINE")
                Spacer(Modifier.width(8.dp))
                StatusPill("LOCAL UI")
            }
            Spacer(Modifier.height(12.dp))
            Row(Modifier.weight(1f).fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                HudPanel(
                    title = "SYSTEM",
                    lines = listOf("CORE  /  READY", "VOICE / NOT CONNECTED", "AI / NOT CONFIGURED"),
                    modifier = Modifier.weight(1f)
                )
                Box(Modifier.weight(1.45f).fillMaxHeight(), contentAlignment = Alignment.Center) {
                    Reactor(selected = selected, modifier = Modifier.fillMaxSize())
                }
                HudPanel(
                    title = "MODULES",
                    lines = listOf("01  CORE", "02  VISUALS", "03  SETTINGS"),
                    modifier = Modifier.weight(1f)
                )
            }
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.Center,
                verticalAlignment = Alignment.CenterVertically
            ) {
                listOf("CORE", "VISUALS", "SYSTEM", "ABOUT").forEach { item ->
                    val active = selected == item
                    Box(
                        modifier = Modifier.padding(horizontal = 5.dp).clip(RoundedCornerShape(8.dp))
                            .background(if (active) Color(0x3329E9A5) else Panel)
                            .border(1.dp, if (active) Neon.copy(alpha = .65f) else DimNeon.copy(alpha = .35f), RoundedCornerShape(8.dp))
                            .clickable {
                                selected = item
                                showInfo = item == "ABOUT" || item == "SYSTEM"
                            }.padding(horizontal = 18.dp, vertical = 10.dp)
                    ) {
                        Text(item, color = if (active) Neon else Muted, fontSize = 10.sp, letterSpacing = 1.5.sp)
                    }
                }
            }
            if (showInfo) {
                Text(
                    if (selected == "ABOUT") "ULTRON 0.1.0  •  Interface prototype" else "Device integrations are not enabled in this build.",
                    color = Muted, fontSize = 9.sp, modifier = Modifier.align(Alignment.CenterHorizontally).padding(top = 6.dp)
                )
            }
        }
    }
}

@Composable
private fun Reactor(selected: String, modifier: Modifier = Modifier) {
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
            drawArc(
                brush = Brush.sweepGradient(listOf(Color.Transparent, Neon, Color.Transparent, DimNeon, Color.Transparent)),
                startAngle = rotation, sweepAngle = 105f, useCenter = false,
                topLeft = Offset(c.x - radius * 1.12f, c.y - radius * 1.12f),
                size = androidx.compose.ui.geometry.Size(radius * 2.24f, radius * 2.24f),
                style = Stroke(width = 3.dp.toPx(), cap = StrokeCap.Round)
            )
            drawArc(
                color = Neon.copy(alpha = .42f), startAngle = -rotation * .7f, sweepAngle = 65f,
                useCenter = false, topLeft = Offset(c.x - radius * .9f, c.y - radius * .9f),
                size = androidx.compose.ui.geometry.Size(radius * 1.8f, radius * 1.8f),
                style = Stroke(width = 2.dp.toPx(), cap = StrokeCap.Round)
            )
            for (i in 0 until 48) {
                val angle = Math.toRadians(i * 7.5)
                val inner = radius * 1.31f
                val outer = inner + if (i % 4 == 0) 9.dp.toPx() else 4.dp.toPx()
                val start = Offset(c.x + kotlin.math.cos(angle).toFloat() * inner, c.y + kotlin.math.sin(angle).toFloat() * inner)
                val end = Offset(c.x + kotlin.math.cos(angle).toFloat() * outer, c.y + kotlin.math.sin(angle).toFloat() * outer)
                drawLine(if (i % 4 == 0) Neon.copy(alpha = .8f) else DimNeon.copy(alpha = .55f), start, end, 1.dp.toPx())
            }
            drawCircle(Neon.copy(alpha = .12f), radius * .63f, c)
            drawCircle(Neon.copy(alpha = .75f), radius * .48f, c, style = Stroke(1.dp.toPx()))
            drawCircle(Neon.copy(alpha = .13f), radius * .4f, c)
        }
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Text("U", color = Neon, fontSize = 54.sp, fontWeight = FontWeight.Light, letterSpacing = 2.sp)
            Text(selected, color = Muted, fontSize = 9.sp, letterSpacing = 3.sp)
            Text("INTERFACE PROTOTYPE", color = DimNeon, fontSize = 7.sp, letterSpacing = 1.5.sp)
        }
    }
}

@Composable
private fun HudPanel(title: String, lines: List<String>, modifier: Modifier = Modifier) {
    Column(
        modifier = modifier.padding(6.dp).clip(RoundedCornerShape(12.dp))
            .background(Panel).border(1.dp, DimNeon.copy(alpha = .45f), RoundedCornerShape(12.dp))
            .padding(12.dp)
    ) {
        Text(title, color = Neon, fontSize = 10.sp, letterSpacing = 2.sp, fontWeight = FontWeight.Bold)
        Spacer(Modifier.height(12.dp))
        lines.forEach { line ->
            Text(line, color = Muted, fontSize = 8.sp, letterSpacing = .5.sp, lineHeight = 16.sp)
            Spacer(Modifier.height(5.dp))
        }
    }
}

@Composable
private fun StatusPill(label: String) {
    Row(
        modifier = Modifier.clip(CircleShape).background(Color(0x3322D99A))
            .border(1.dp, DimNeon.copy(alpha = .5f), CircleShape).padding(horizontal = 9.dp, vertical = 5.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(Modifier.size(5.dp).clip(CircleShape).background(Neon))
        Spacer(Modifier.width(6.dp))
        Text(label, color = Neon, fontSize = 7.sp, letterSpacing = 1.sp)
    }
}
