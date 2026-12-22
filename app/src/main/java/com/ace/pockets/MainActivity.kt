package com.ace.pockets

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent { PocketsRoot() }
    }
}

@Composable
fun PocketsRoot() {
    val ctx = LocalContext.current.applicationContext
    val app = remember { App(ctx) }
    val rev = app.rev
    Box(Modifier.fillMaxSize().background(C.Bg)) {
        if (!app.st.onboarded) {
            OnboardingScreen(app)
        } else {
            MainShell(app)
        }
    }
}

@Composable
fun OnboardingScreen(app: App) {
    val rev = app.rev
    var name by remember { mutableStateOf("") }
    var cur by remember { mutableStateOf("EGP") }
    var allow by remember { mutableStateOf("") }
    Column(
        Modifier.fillMaxSize().background(C.Bg).systemBarsPadding().imePadding()
            .verticalScroll(rememberScrollState()).padding(22.dp)
    ) {
        Spacer(Modifier.height(36.dp))
        Text("POCKETS", color = C.Gold, fontFamily = C.Serif, fontWeight = FontWeight.Bold, fontSize = 38.sp, letterSpacing = 2.sp)
        Text("MONEY, SORTED.", color = C.Mint, fontWeight = FontWeight.Bold, fontSize = 13.sp, letterSpacing = 1.sp)
        Spacer(Modifier.height(26.dp))
        PCard {
            FieldLabel("YOUR NAME")
            PField(name, { name = it }, "Your name")
            FieldLabel("CURRENCY")
            PField(cur, { cur = it }, "EGP")
            FieldLabel("MONTHLY ALLOWANCE (OPTIONAL)")
            PField(allow, { allow = it }, "0", numeric = true)
        }
        Spacer(Modifier.height(18.dp))
        PButton("START", C.Emerald, C.Ink, Modifier.fillMaxWidth()) {
            val nm = name.trim().ifBlank { "Friend" }
            val c = cur.trim().uppercase().ifBlank { "EGP" }
            app.finishOnboarding(nm, c, parseAmt(allow))
        }
        Spacer(Modifier.height(14.dp))
        Text("Fully offline. Your money data never leaves this phone.", color = C.Muted, fontSize = 12.sp)
    }
}

@Composable
fun MainShell(app: App) {
    val rev = app.rev
    var tab by remember { mutableStateOf(0) }
    var sub by remember { mutableStateOf("") }
    BackHandler(enabled = sub.isNotEmpty()) { sub = "" }
    BackHandler(enabled = sub.isEmpty() && tab != 0) { tab = 0 }
    Column(Modifier.fillMaxSize().systemBarsPadding().imePadding()) {
        if (sub.isEmpty()) {
            Box(Modifier.weight(1f).fillMaxWidth()) {
                when (tab) {
                    0 -> HomeScreen(app) { tab = 4 }
                    1 -> MoneyScreen(app)
                    2 -> OweScreen(app)
                    3 -> GoalsScreen(app)
                    else -> MoreScreen(app) { sub = it }
                }
            }
            BottomNav(tab) { tab = it }
        } else {
            when (sub) {
                "cats" -> CatsScreen(app) { sub = "" }
                "split" -> SplitScreen(app) { sub = "" }
                "bills" -> RecurringScreen(app) { sub = "" }
                "settings" -> SettingsScreen(app) { sub = "" }
                else -> Box(Modifier.fillMaxSize())
            }
        }
    }
}
