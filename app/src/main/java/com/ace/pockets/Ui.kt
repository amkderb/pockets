package com.ace.pockets

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties

@Composable
fun PCard(modifier: Modifier = Modifier, accent: Color = C.Border, content: @Composable ColumnScope.() -> Unit) {
    Column(
        modifier.fillMaxWidth().background(C.Card, RoundedCornerShape(18.dp))
            .border(1.dp, accent, RoundedCornerShape(18.dp)).padding(14.dp),
        content = content
    )
}

@Composable
fun SectionTitle(text: String, right: String = "") {
    Row(Modifier.fillMaxWidth().padding(top = 6.dp, bottom = 6.dp), verticalAlignment = Alignment.CenterVertically) {
        Text(text, color = C.Gold, fontFamily = C.Serif, fontWeight = FontWeight.Bold, fontSize = 14.sp, letterSpacing = 1.sp)
        if (right.isNotEmpty()) {
            Spacer(Modifier.weight(1f))
            Text(right, color = C.Muted, fontSize = 12.sp)
        }
    }
}

@Composable
fun PButton(text: String, bg: Color = C.Emerald, fg: Color = C.Ink, modifier: Modifier = Modifier, onClick: () -> Unit) {
    Box(
        modifier.clip(RoundedCornerShape(14.dp)).background(bg).clickable { onClick() }.padding(horizontal = 14.dp, vertical = 11.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(text, color = fg, fontWeight = FontWeight.Bold, fontSize = 13.sp, letterSpacing = 0.5.sp)
    }
}

@Composable
fun PGhostButton(text: String, fg: Color = C.Text, modifier: Modifier = Modifier, onClick: () -> Unit) {
    Box(
        modifier.clip(RoundedCornerShape(14.dp)).background(C.Card2).border(1.dp, C.Border, RoundedCornerShape(14.dp)).clickable { onClick() }.padding(horizontal = 14.dp, vertical = 11.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(text, color = fg, fontWeight = FontWeight.SemiBold, fontSize = 13.sp)
    }
}

@Composable
fun PChip(text: String, selected: Boolean, onClick: () -> Unit) {
    Box(
        Modifier.padding(end = 8.dp).clip(RoundedCornerShape(20.dp))
            .background(if (selected) C.Emerald else C.Card2)
            .border(1.dp, if (selected) C.Mint else C.Border, RoundedCornerShape(20.dp))
            .clickable { onClick() }.padding(horizontal = 12.dp, vertical = 7.dp)
    ) {
        Text(text, color = if (selected) C.Ink else C.Text, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
    }
}

@Composable
fun PField(value: String, onChange: (String) -> Unit, placeholder: String, modifier: Modifier = Modifier, numeric: Boolean = false) {
    BasicTextField(
        value = value,
        onValueChange = onChange,
        singleLine = true,
        textStyle = TextStyle(color = C.Text, fontSize = 16.sp, fontWeight = FontWeight.SemiBold),
        cursorBrush = SolidColor(C.Mint),
        keyboardOptions = KeyboardOptions(keyboardType = if (numeric) KeyboardType.Decimal else KeyboardType.Text),
        modifier = modifier.fillMaxWidth(),
        decorationBox = { inner ->
            Box(
                Modifier.fillMaxWidth().background(C.Bg2, RoundedCornerShape(12.dp))
                    .border(1.dp, C.Border, RoundedCornerShape(12.dp))
                    .padding(horizontal = 14.dp, vertical = 13.dp)
            ) {
                if (value.isEmpty()) Text(placeholder, color = C.Dim, fontSize = 15.sp)
                inner()
            }
        }
    )
}

@Composable
fun FieldLabel(t: String) {
    Text(t, color = C.Muted, fontSize = 11.sp, fontWeight = FontWeight.Bold, letterSpacing = 1.sp, modifier = Modifier.padding(top = 8.dp, bottom = 4.dp))
}

@Composable
fun PDialog(title: String, onClose: () -> Unit, content: @Composable ColumnScope.() -> Unit) {
    Dialog(onDismissRequest = { }, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        Box(Modifier.fillMaxWidth().padding(horizontal = 12.dp).imePadding(), contentAlignment = Alignment.Center) {
            Column(
                Modifier.fillMaxWidth().background(C.Card, RoundedCornerShape(20.dp))
                    .border(1.dp, C.Border, RoundedCornerShape(20.dp))
                    .padding(16.dp)
                    .verticalScroll(rememberScrollState())
            ) {
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    Text(title, color = C.Gold, fontFamily = C.Serif, fontWeight = FontWeight.Bold, fontSize = 17.sp, modifier = Modifier.weight(1f))
                    Text(
                        "✕", color = C.Muted, fontSize = 18.sp, fontWeight = FontWeight.Bold,
                        modifier = Modifier.clip(RoundedCornerShape(8.dp)).clickable { onClose() }.padding(6.dp)
                    )
                }
                Spacer(Modifier.height(8.dp))
                content()
            }
        }
    }
}

@Composable
fun PProgress(fraction: Float, color: Color) {
    Box(Modifier.fillMaxWidth().height(8.dp).clip(RoundedCornerShape(4.dp)).background(C.Bg2)) {
        if (fraction > 0f) {
            Box(Modifier.fillMaxWidth(fraction.coerceIn(0.001f, 1f)).height(8.dp).clip(RoundedCornerShape(4.dp)).background(color))
        }
    }
}

@Composable
fun DonutChart(slices: List<Pair<Color, Double>>, total: Double, center: String, sub: String) {
    Box(Modifier.size(168.dp), contentAlignment = Alignment.Center) {
        Canvas(Modifier.fillMaxSize()) {
            val sw = 22.dp.toPx()
            val inset = sw / 2f
            val arcSize = Size(size.width - sw, size.height - sw)
            val topLeft = Offset(inset, inset)
            if (total <= 0.0) {
                drawArc(color = C.Border, startAngle = 0f, sweepAngle = 360f, useCenter = false, topLeft = topLeft, size = arcSize, style = Stroke(width = sw))
            } else {
                var start = -90f
                for ((col, v) in slices) {
                    if (v <= 0.0) continue
                    val sweep = (v / total * 360.0).toFloat()
                    drawArc(color = col, startAngle = start, sweepAngle = sweep, useCenter = false, topLeft = topLeft, size = arcSize, style = Stroke(width = sw))
                    start += sweep
                }
            }
        }
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Text(center, color = C.Text, fontWeight = FontWeight.Bold, fontSize = 17.sp)
            Text(sub, color = C.Muted, fontSize = 11.sp)
        }
    }
}

@Composable
fun BarsChart(labels: List<String>, values: List<Double>) {
    val n = values.size.coerceAtLeast(1)
    val maxV = (values.maxOrNull() ?: 0.0).coerceAtLeast(1.0)
    Column(Modifier.fillMaxWidth()) {
        Canvas(Modifier.fillMaxWidth().height(120.dp)) {
            val slot = size.width / n
            val bw = slot * 0.52f
            val base = size.height
            for (i in 0 until n) {
                val v = values.getOrElse(i) { 0.0 }
                val h = if (v > 0.0) ((v / maxV) * (size.height * 0.88)).toFloat().coerceAtLeast(6.dp.toPx()) else 2.dp.toPx()
                val x = i * slot + (slot - bw) / 2f
                val col = if (i == n - 1) C.Gold else C.Emerald
                drawRoundRect(
                    color = if (v > 0.0) col else C.Border,
                    topLeft = Offset(x, base - h),
                    size = Size(bw, h),
                    cornerRadius = CornerRadius(6.dp.toPx(), 6.dp.toPx())
                )
            }
        }
        Row(Modifier.fillMaxWidth().padding(top = 4.dp)) {
            for (i in 0 until n) {
                Text(
                    labels.getOrElse(i) { "" },
                    color = if (i == n - 1) C.Gold else C.Muted,
                    fontSize = 11.sp, fontWeight = FontWeight.Bold, textAlign = TextAlign.Center,
                    modifier = Modifier.weight(1f)
                )
            }
        }
    }
}

@Composable
fun Ring(frac: Float) {
    Box(Modifier.size(58.dp), contentAlignment = Alignment.Center) {
        Canvas(Modifier.fillMaxSize()) {
            val sw = 7.dp.toPx()
            val inset = sw / 2f
            val sz = Size(size.width - sw, size.height - sw)
            drawArc(color = C.Border, startAngle = -90f, sweepAngle = 360f, useCenter = false, topLeft = Offset(inset, inset), size = sz, style = Stroke(sw))
            if (frac > 0f) {
                drawArc(color = C.Emerald, startAngle = -90f, sweepAngle = 360f * frac.coerceIn(0f, 1f), useCenter = false, topLeft = Offset(inset, inset), size = sz, style = Stroke(sw, cap = StrokeCap.Round))
            }
        }
        Text("${(frac.coerceIn(0f, 1f) * 100).toInt()}%", color = C.Text, fontSize = 12.sp, fontWeight = FontWeight.Bold)
    }
}

@Composable
fun SubHeader(title: String, onBack: () -> Unit) {
    Row(Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 10.dp), verticalAlignment = Alignment.CenterVertically) {
        Text(
            "← BACK", color = C.Mint, fontWeight = FontWeight.Bold, fontSize = 13.sp,
            modifier = Modifier.clip(RoundedCornerShape(10.dp)).clickable { onBack() }.padding(6.dp)
        )
        Spacer(Modifier.width(8.dp))
        Text(title, color = C.Gold, fontFamily = C.Serif, fontWeight = FontWeight.Bold, fontSize = 19.sp)
    }
}

@Composable
fun BottomNav(tab: Int, onTab: (Int) -> Unit) {
    val items = listOf("🏠" to "HOME", "💸" to "MONEY", "🤝" to "OWE", "🎯" to "GOALS", "⚙️" to "MORE")
    Row(Modifier.fillMaxWidth().background(C.Bg2).padding(vertical = 6.dp), horizontalArrangement = Arrangement.SpaceEvenly) {
        items.forEachIndexed { i, pair ->
            val emoji = pair.first
            val label = pair.second
            Column(
                Modifier.clip(RoundedCornerShape(12.dp)).clickable { onTab(i) }.padding(horizontal = 10.dp, vertical = 5.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Text(emoji, fontSize = 17.sp)
                Text(label, color = if (i == tab) C.Gold else C.Muted, fontSize = 10.sp, fontWeight = FontWeight.Bold, letterSpacing = 0.5.sp)
            }
        }
    }
}

@Composable
fun ColorDot(col: Color) {
    Box(Modifier.size(10.dp).clip(CircleShape).background(col))
}
