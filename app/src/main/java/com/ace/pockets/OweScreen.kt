package com.ace.pockets

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

@Composable
fun OweScreen(app: App) {
    val rev = app.rev
    var adding by remember { mutableStateOf(false) }
    var person by remember { mutableStateOf("") }
    var q by remember { mutableStateOf("") }
    val owesMe = app.peopleTotals("owes_me").filter { q.isBlank() || it.first.contains(q.trim(), true) }
    val iOwe = app.peopleTotals("i_owe").filter { q.isBlank() || it.first.contains(q.trim(), true) }
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 14.dp)) {
        Text("OWE & OWING", color = C.Gold, fontFamily = C.Serif, fontWeight = FontWeight.Bold, fontSize = 22.sp, modifier = Modifier.padding(top = 12.dp))
        Spacer(Modifier.height(8.dp))
        Row(Modifier.fillMaxWidth()) {
            PCard(Modifier.weight(1f), accent = C.Gold) {
                Text("OWED TO ME", color = C.Muted, fontSize = 10.sp, fontWeight = FontWeight.Bold)
                Text(app.moneyAbs(app.owedToMe()), color = C.Gold, fontWeight = FontWeight.Bold, fontSize = 19.sp)
            }
            Spacer(Modifier.width(10.dp))
            PCard(Modifier.weight(1f), accent = C.Danger) {
                Text("I OWE", color = C.Muted, fontSize = 10.sp, fontWeight = FontWeight.Bold)
                Text(app.moneyAbs(app.iOwe()), color = C.Text, fontWeight = FontWeight.Bold, fontSize = 19.sp)
            }
        }
        Spacer(Modifier.height(10.dp))
        PButton("+ NEW DEBT", C.Gold, C.Ink, Modifier.fillMaxWidth()) { adding = true }
        Spacer(Modifier.height(8.dp))
        PField(q, { q = it }, "Search people")
        Spacer(Modifier.height(4.dp))
        if (app.st.debts.isEmpty()) {
            PCard {
                Text("No debts yet", color = C.Text, fontWeight = FontWeight.Bold, fontSize = 16.sp)
                Text("Tap + NEW DEBT to track who owes who.", color = C.Muted, fontSize = 13.sp, modifier = Modifier.padding(top = 4.dp))
            }
        }
        SectionTitle("OWES ME")
        if (owesMe.isEmpty()) Text("Nobody owes you right now.", color = C.Dim, fontSize = 13.sp)
        for (pair in owesMe) {
            PersonRow(pair.first, app.moneyAbs(pair.second), "owes_me") { person = pair.first }
        }
        SectionTitle("I OWE")
        if (iOwe.isEmpty()) Text("You don't owe anyone right now.", color = C.Dim, fontSize = 13.sp)
        for (pair in iOwe) {
            PersonRow(pair.first, app.moneyAbs(pair.second), "i_owe") { person = pair.first }
        }
        Spacer(Modifier.height(24.dp))
    }
    if (adding) DebtDialog(app) { adding = false }
    if (person.isNotEmpty()) PersonDialog(app, person) { person = "" }
}

@Composable
fun PersonRow(name: String, total: String, dir: String, onClick: () -> Unit) {
    Row(
        Modifier.fillMaxWidth().padding(bottom = 8.dp).clip(RoundedCornerShape(16.dp))
            .background(C.Card).border(1.dp, C.Border, RoundedCornerShape(16.dp))
            .clickable { onClick() }.padding(12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            Modifier.size(38.dp).clip(CircleShape)
                .background(if (dir == "owes_me") C.Emerald.copy(alpha = 0.2f) else C.Danger.copy(alpha = 0.2f)),
            contentAlignment = Alignment.Center
        ) {
            Text(name.take(1).uppercase(), color = if (dir == "owes_me") C.Mint else C.Danger, fontWeight = FontWeight.Bold, fontSize = 16.sp)
        }
        Spacer(Modifier.width(10.dp))
        Column(Modifier.weight(1f)) {
            Text(name, color = C.Text, fontWeight = FontWeight.Bold, fontSize = 15.sp)
            Text(if (dir == "owes_me") "Owes you" else "You owe", color = C.Muted, fontSize = 11.sp)
        }
        Text(total, color = if (dir == "owes_me") C.Gold else C.Text, fontWeight = FontWeight.Bold, fontSize = 15.sp)
    }
}

