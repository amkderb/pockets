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
fun CatsScreen(app: App, onBack: () -> Unit) {
    val rev = app.rev
    var adding by remember { mutableStateOf(false) }
    var editing by remember { mutableStateOf<Cat?>(null) }
    val mk = monthOf(today())
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState())) {
        SubHeader("CATEGORIES & BUDGETS", onBack)
        Column(Modifier.padding(horizontal = 14.dp)) {
            PButton("+ NEW CATEGORY", C.Gold, C.Ink, Modifier.fillMaxWidth()) { adding = true }
            Spacer(Modifier.height(8.dp))
            Text(
                "TOTAL BUDGETS " + app.moneyAbs(app.totalBudget()) + " · SPENT " + app.moneyAbs(app.spentIn(mk)),
                color = C.Muted, fontSize = 12.sp, fontWeight = FontWeight.SemiBold
            )
            Spacer(Modifier.height(8.dp))
            for (c in app.st.cats) {
                val spent = app.spentCat(c.id, mk)
                Row(
                    Modifier.fillMaxWidth().padding(bottom = 8.dp).clip(RoundedCornerShape(16.dp))
                        .background(C.Card).border(1.dp, C.Border, RoundedCornerShape(16.dp))
                        .clickable { editing = c }.padding(12.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Box(
                        Modifier.size(38.dp).clip(RoundedCornerShape(12.dp)).background(C.hex(c.color).copy(alpha = 0.2f)),
                        contentAlignment = Alignment.Center
                    ) { Text(c.emoji, fontSize = 18.sp) }
                    Spacer(Modifier.width(10.dp))
                    Column(Modifier.weight(1f)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text(c.name, color = C.Text, fontWeight = FontWeight.Bold, fontSize = 15.sp)
                            if (c.income) Text(" · INCOME", color = C.Mint, fontSize = 10.sp, fontWeight = FontWeight.Bold)
                        }
                        if (!c.income) {
                            if (c.budget > 0.0) {
                                Text(
                                    app.moneyAbs(spent) + " of " + app.moneyAbs(c.budget),
                                    color = if (spent > c.budget) C.Danger else C.Muted, fontSize = 12.sp
                                )
                                Spacer(Modifier.height(4.dp))
                                PProgress((spent / c.budget).toFloat(), if (spent > c.budget) C.Danger else C.Emerald)
                                if (spent > c.budget) {
                                    Text("OVER BUDGET", color = C.Danger, fontSize = 10.sp, fontWeight = FontWeight.Bold, modifier = Modifier.padding(top = 3.dp))
                                }
                            } else {
                                Text("No budget", color = C.Dim, fontSize = 12.sp)
                            }
                        }
                    }
                }
            }
            Spacer(Modifier.height(20.dp))
        }
    }
    if (adding) CatDialog(app, null) { adding = false }
    val ed = editing
    if (ed != null) CatDialog(app, ed) { editing = null }
}
