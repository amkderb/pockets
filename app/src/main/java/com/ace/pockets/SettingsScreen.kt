package com.ace.pockets

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

@Composable
fun SettingsScreen(app: App, onBack: () -> Unit) {
    val rev = app.rev
    var name by remember { mutableStateOf(app.st.name) }
    var cur by remember { mutableStateOf(app.st.currency) }
    var allow by remember { mutableStateOf(if (app.st.monthlyAllowance > 0.0) plainNum(app.st.monthlyAllowance) else "") }
    var saved by remember { mutableStateOf("") }
    var confirmClear by remember { mutableStateOf(false) }
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState())) {
        SubHeader("SETTINGS", onBack)
        Column(Modifier.padding(horizontal = 14.dp)) {
            PCard {
                FieldLabel("NAME")
                PField(name, { name = it }, "Your name")
                FieldLabel("CURRENCY")
                PField(cur, { cur = it }, "EGP")
                FieldLabel("MONTHLY ALLOWANCE")
                PField(allow, { allow = it }, "0", numeric = true)
                Spacer(Modifier.height(12.dp))
                PButton("SAVE PROFILE", C.Emerald, C.Ink, Modifier.fillMaxWidth()) {
                    app.setProfile(name, cur, parseAmt(allow))
                    saved = "Profile saved"
                }
                if (saved.isNotEmpty()) Text(saved, color = C.Mint, fontSize = 12.sp, modifier = Modifier.padding(top = 6.dp))
            }
            Spacer(Modifier.height(10.dp))
            PCard(accent = C.Danger) {
                Text("DATA", color = C.Text, fontWeight = FontWeight.Bold, fontSize = 15.sp)
                Text("Clearing deletes every transaction, category, debt and goal from this phone.", color = C.Muted, fontSize = 12.sp)
                Spacer(Modifier.height(8.dp))
                PGhostButton("CLEAR ALL DATA", C.Danger, Modifier.fillMaxWidth()) { confirmClear = true }
            }
            Spacer(Modifier.height(14.dp))
            Text("POCKETS v1.0", color = C.Muted, fontSize = 11.sp, fontWeight = FontWeight.Bold, letterSpacing = 1.sp)
            Spacer(Modifier.height(20.dp))
        }
    }
    if (confirmClear) {
        PDialog("CLEAR ALL DATA?", { confirmClear = false }) {
            Text("This deletes every transaction, budget, debt and goal and returns to onboarding.", color = C.Muted, fontSize = 13.sp)
            Spacer(Modifier.height(12.dp))
            Row(Modifier.fillMaxWidth()) {
                PButton("CLEAR EVERYTHING", C.Danger, C.Text, Modifier.weight(1f)) {
                    app.clearAll()
                    confirmClear = false
                }
                Spacer(Modifier.width(8.dp))
                PGhostButton("CANCEL", C.Text, Modifier.weight(1f)) { confirmClear = false }
            }
        }
    }
}
