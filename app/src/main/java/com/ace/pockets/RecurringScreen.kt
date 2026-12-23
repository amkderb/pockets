package com.ace.pockets

import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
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
fun RecurringScreen(app: App, onBack: () -> Unit) {
    val rev = app.rev
    var adding by remember { mutableStateOf(false) }
    var confirmDel by remember { mutableStateOf(-1L) }
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState())) {
        SubHeader("RECURRING BILLS", onBack)
        Column(Modifier.padding(horizontal = 14.dp)) {
            PButton("+ NEW BILL", C.Gold, C.Ink, Modifier.fillMaxWidth()) { adding = true }
            Spacer(Modifier.height(8.dp))
            Text("Bills add themselves on their day each month when you open the app.", color = C.Muted, fontSize = 12.sp)
            Spacer(Modifier.height(10.dp))
            if (app.st.bills.isEmpty()) {
                PCard {
                    Text("No recurring bills yet", color = C.Text, fontWeight = FontWeight.Bold, fontSize = 16.sp)
                    Text("Tap + NEW BILL for rent, data, subscriptions or pocket money.", color = C.Muted, fontSize = 13.sp, modifier = Modifier.padding(top = 4.dp))
                }
            }
            for (b in app.st.bills) {
                PCard(accent = if (b.enabled) C.Emerald else C.Border) {
                    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                        Text(app.catEmoji(b.catId), fontSize = 20.sp)
                        Spacer(Modifier.width(10.dp))
                        Column(Modifier.weight(1f)) {
                            Text(b.name, color = C.Text, fontWeight = FontWeight.Bold, fontSize = 15.sp)
                            Text(
                                (if (b.kind == "income") "+" else "-") + app.moneyAbs(b.amount) + " · day " + b.day + " · " + app.catLabel(b.catId) + " · next " + app.billNextLabel(b),
                                color = C.Muted, fontSize = 12.sp
                            )
                        }
                        Switch(
                            checked = b.enabled,
                            onCheckedChange = { app.setBillEnabled(b.id, it) },
                            colors = SwitchDefaults.colors(
                                checkedThumbColor = C.Emerald,
                                checkedTrackColor = C.Mint.copy(alpha = 0.4f),
                                uncheckedThumbColor = C.Muted,
                                uncheckedTrackColor = C.Card2
                            )
                        )
                    }
                    Spacer(Modifier.height(8.dp))
                    if (confirmDel == b.id) {
                        Text("DELETE THIS BILL?", color = C.Danger, fontWeight = FontWeight.Bold, fontSize = 12.sp)
                        Row(Modifier.fillMaxWidth().padding(top = 6.dp)) {
                            PButton("CONFIRM DELETE", C.Danger, C.Text, Modifier.weight(1f)) {
                                app.deleteBill(b.id)
                                confirmDel = -1L
                            }
                            Spacer(Modifier.width(8.dp))
                            PGhostButton("CANCEL", C.Text, Modifier.weight(1f)) { confirmDel = -1L }
                        }
                    } else {
                        Row(Modifier.fillMaxWidth()) {
                            PGhostButton("POST NOW", C.Mint, Modifier.weight(1f)) { app.postBillNow(b.id) }
                            Spacer(Modifier.width(8.dp))
                            PGhostButton("DELETE", C.Danger, Modifier.weight(1f)) { confirmDel = b.id }
                        }
                    }
                }
                Spacer(Modifier.height(8.dp))
            }
            Spacer(Modifier.height(20.dp))
        }
    }
    if (adding) BillDialog(app) { adding = false }
}
