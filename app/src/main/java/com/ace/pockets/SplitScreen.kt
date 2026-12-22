package com.ace.pockets

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

@Composable
fun SplitScreen(app: App, onBack: () -> Unit) {
    val rev = app.rev
    var total by remember { mutableStateOf("") }
    var tip by remember { mutableStateOf("") }
    var name by remember { mutableStateOf("") }
    val people = remember { mutableStateListOf<String>() }
    val custom = remember { mutableStateMapOf<String, String>() }
    var mode by remember { mutableStateOf("even") }
    var msg by remember { mutableStateOf("") }
    val focus = LocalFocusManager.current
    val tot = parseAmt(total)
    val tipPct = parseAmt(tip)
    val grand = tot * (1.0 + tipPct / 100.0)
    val n = people.size
    val evenShare = if (n > 0) grand / n else 0.0
    val assigned = if (mode == "custom") people.sumOf { parseAmt(custom[it] ?: "") } else 0.0
    val leftToAssign = grand - assigned

    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState())) {
        SubHeader("SPLIT BILL", onBack)
        Column(Modifier.padding(horizontal = 14.dp)) {
            PCard {
                FieldLabel("TOTAL BILL")
                PField(total, { total = it }, "Total amount", numeric = true)
                FieldLabel("TIP %")
                PField(tip, { tip = it }, "Tip % (default 0)", numeric = true)
                FieldLabel("PEOPLE")
                Row(verticalAlignment = Alignment.CenterVertically) {
                    PField(name, { name = it }, "Add person", Modifier.weight(1f))
                    Spacer(Modifier.width(8.dp))
                    PButton("ADD", C.Emerald, C.Ink) {
                        val nm = name.trim()
                        if (nm.isNotEmpty() && !people.contains(nm)) {
                            people.add(nm)
                            custom[nm] = ""
                        }
                        name = ""
                        focus.clearFocus()
                    }
                }
                Spacer(Modifier.height(8.dp))
                Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState())) {
                    for (p in people) {
                        Box(
                            Modifier.padding(end = 8.dp).clip(RoundedCornerShape(20.dp)).background(C.Card2)
                                .border(1.dp, C.Border, RoundedCornerShape(20.dp))
                                .clickable { people.remove(p); custom.remove(p) }
                                .padding(horizontal = 12.dp, vertical = 7.dp)
                        ) {
                            Text("$p ✕", color = C.Text, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
                        }
                    }
                }
                Spacer(Modifier.height(8.dp))
                FieldLabel("SPLIT MODE")
                Row {
                    PChip("EVEN", mode == "even") { mode = "even" }
                    PChip("CUSTOM", mode == "custom") { mode = "custom" }
                }
            }
            Spacer(Modifier.height(10.dp))
            SectionTitle("EACH PERSON PAYS", if (n > 0) app.moneyAbs(grand) + " total" else "")
            if (n == 0) {
                PCard { Text("Add people to see their shares.", color = C.Muted, fontSize = 13.sp) }
            }
            for (p in people) {
                val share = if (mode == "even") evenShare else parseAmt(custom[p] ?: "")
                PCard {
                    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.weight(1f)) {
                            Text(p, color = C.Text, fontWeight = FontWeight.Bold, fontSize = 15.sp)
                            Text(if (mode == "even") "Share of " + app.moneyAbs(grand) else "Custom amount", color = C.Muted, fontSize = 11.sp)
                        }
                        if (mode == "even") {
                            Text(app.moneyAbs(share), color = C.Gold, fontWeight = FontWeight.Bold, fontSize = 17.sp)
                        } else {
                            PField(custom[p] ?: "", { custom[p] = it }, "Amount", Modifier.width(120.dp), numeric = true)
                        }
                    }
                }
                Spacer(Modifier.height(6.dp))
            }
            if (mode == "custom" && n > 0 && grand > 0.0) {
                Text(
                    if (leftToAssign >= -0.005) "LEFT TO ASSIGN " + app.moneyAbs(leftToAssign) else "OVER BY " + app.moneyAbs(-leftToAssign),
                    color = if (leftToAssign >= -0.005) C.Gold else C.Danger, fontSize = 13.sp, fontWeight = FontWeight.Bold,
                    modifier = Modifier.padding(bottom = 8.dp)
                )
            }
            Spacer(Modifier.height(6.dp))
            PButton("SAVE AS OWED", C.Gold, C.Ink, Modifier.fillMaxWidth()) {
                if (n == 0 || grand <= 0.0) {
                    msg = "Add a total and at least one person"
                } else if (mode == "custom" && Math.abs(leftToAssign) > 0.005) {
                    msg = "Custom amounts must add up to " + app.moneyAbs(grand)
                } else {
                    var saved = 0
                    val parts = ArrayList<String>()
                    for (p in people) {
                        val share = if (mode == "even") evenShare else parseAmt(custom[p] ?: "")
                        if (share > 0.0) {
                            app.addDebt(p, "owes_me", share, "Split bill " + app.moneyAbs(grand), today())
                            saved++
                            parts.add(p + " " + app.moneyAbs(share))
                        }
                    }
                    msg = if (saved > 0) "Saved as owed: " + parts.joinToString(", ") else "No shares to save"
                }
            }
            if (msg.isNotEmpty()) Text(msg, color = C.Mint, fontSize = 13.sp, fontWeight = FontWeight.SemiBold, modifier = Modifier.padding(top = 8.dp))
            Spacer(Modifier.height(24.dp))
        }
    }
}
