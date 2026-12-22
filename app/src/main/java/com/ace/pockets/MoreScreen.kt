package com.ace.pockets

import android.content.Intent
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

@Composable
fun MoreScreen(app: App, onOpenSub: (String) -> Unit) {
    val rev = app.rev
    val ctx = LocalContext.current
    var setupAllow by remember { mutableStateOf(false) }
    var allowMsg by remember { mutableStateOf("") }
    var backupMsg by remember { mutableStateOf("") }
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 14.dp)) {
        Text("POCKETS", color = C.Gold, fontFamily = C.Serif, fontWeight = FontWeight.Bold, fontSize = 22.sp, modifier = Modifier.padding(top = 12.dp))
        Text("MORE OPTIONS", color = C.Mint, fontSize = 11.sp, fontWeight = FontWeight.Bold, letterSpacing = 1.5.sp)
        Spacer(Modifier.height(10.dp))

        PCard {
            Row(Modifier.fillMaxWidth().clickable { onOpenSub("split") }, verticalAlignment = Alignment.CenterVertically) {
                Text("🧾", fontSize = 20.sp)
                Spacer(Modifier.width(10.dp))
                Column(Modifier.weight(1f)) {
                    Text("SPLIT BILL", color = C.Text, fontWeight = FontWeight.Bold, fontSize = 15.sp)
                    Text("Split a bill with friends and save their share as owed", color = C.Muted, fontSize = 12.sp)
                }
                Text("›", color = C.Muted, fontSize = 22.sp)
            }
        }
        Spacer(Modifier.height(8.dp))

        PCard {
            Row(Modifier.fillMaxWidth().clickable { onOpenSub("cats") }, verticalAlignment = Alignment.CenterVertically) {
                Text("🏷️", fontSize = 20.sp)
                Spacer(Modifier.width(10.dp))
                Column(Modifier.weight(1f)) {
                    Text("CATEGORIES & BUDGETS", color = C.Text, fontWeight = FontWeight.Bold, fontSize = 15.sp)
                    Text("Custom categories, colours and monthly budgets", color = C.Muted, fontSize = 12.sp)
                }
                Text("›", color = C.Muted, fontSize = 22.sp)
            }
        }
        Spacer(Modifier.height(8.dp))

        PCard(accent = if (app.st.allowanceEnabled) C.Emerald else C.Border) {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text("AUTOMATIC ALLOWANCE", color = C.Text, fontWeight = FontWeight.Bold, fontSize = 15.sp)
                    if (app.st.allowanceEnabled) {
                        Text(app.moneyAbs(app.st.allowanceAmount) + " every month on day " + app.st.allowanceDay, color = C.Mint, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                        Text("NEXT ON " + app.nextAllowanceLabel(), color = C.Muted, fontSize = 11.sp, fontWeight = FontWeight.SemiBold)
                    } else {
                        Text("OFF", color = C.Muted, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                    }
                }
                Switch(
                    checked = app.st.allowanceEnabled,
                    onCheckedChange = { app.setAllowanceEnabled(it) },
                    colors = SwitchDefaults.colors(
                        checkedThumbColor = C.Emerald,
                        checkedTrackColor = C.Mint.copy(alpha = 0.4f),
                        uncheckedThumbColor = C.Muted,
                        uncheckedTrackColor = C.Card2
                    )
                )
            }
            Spacer(Modifier.height(8.dp))
            Row(Modifier.fillMaxWidth()) {
                PGhostButton("SET UP ALLOWANCE", C.Gold, Modifier.weight(1f)) { setupAllow = true }
                Spacer(Modifier.width(8.dp))
                PGhostButton("ADD NOW", C.Mint, Modifier.weight(1f)) {
                    allowMsg = if (app.addAllowanceNow()) "Allowance added" else "Set up the allowance first"
                }
            }
            if (allowMsg.isNotEmpty()) Text(allowMsg, color = C.Mint, fontSize = 12.sp, modifier = Modifier.padding(top = 6.dp))
        }
        Spacer(Modifier.height(8.dp))

        PCard {
            Row(Modifier.fillMaxWidth().clickable { onOpenSub("bills") }, verticalAlignment = Alignment.CenterVertically) {
                Text("🔁", fontSize = 20.sp)
                Spacer(Modifier.width(10.dp))
                Column(Modifier.weight(1f)) {
                    Text("RECURRING BILLS", color = C.Text, fontWeight = FontWeight.Bold, fontSize = 15.sp)
                    Text("Monthly bills and pocket money that add themselves", color = C.Muted, fontSize = 12.sp)
                }
                Text("›", color = C.Muted, fontSize = 22.sp)
            }
        }
        Spacer(Modifier.height(8.dp))

        PCard {
            Text("BACKUP", color = C.Text, fontWeight = FontWeight.Bold, fontSize = 15.sp)
            Text("Export or import everything as a JSON file in Download/Pockets", color = C.Muted, fontSize = 12.sp)
            Spacer(Modifier.height(8.dp))
            Row(Modifier.fillMaxWidth()) {
                PButton("EXPORT BACKUP", C.Emerald, C.Ink, Modifier.weight(1f)) { backupMsg = "Exported to " + app.exportBackup() }
                Spacer(Modifier.width(8.dp))
                PGhostButton("IMPORT BACKUP", C.Gold, Modifier.weight(1f)) {
                    backupMsg = if (app.importBackup()) "Backup restored" else "No valid backup found"
                }
            }
            Spacer(Modifier.height(8.dp))
            PGhostButton("EXPORT CSV", C.Mint, Modifier.fillMaxWidth()) { backupMsg = "CSV saved to " + app.exportCsv() }
            if (backupMsg.isNotEmpty()) Text(backupMsg, color = C.Mint, fontSize = 12.sp, modifier = Modifier.padding(top = 6.dp))
        }
        Spacer(Modifier.height(8.dp))

        PCard {
            Text("SHARE A SUMMARY", color = C.Text, fontWeight = FontWeight.Bold, fontSize = 15.sp)
            Text("Send your money summary to your AI assistant for advice", color = C.Muted, fontSize = 12.sp)
            Spacer(Modifier.height(8.dp))
            PButton("ASK PALLY", C.Gold, C.Ink, Modifier.fillMaxWidth()) {
                val i = Intent(Intent.ACTION_SEND).apply {
                    type = "text/plain"
                    putExtra(Intent.EXTRA_TEXT, app.summaryText())
                }
                try {
                    ctx.startActivity(Intent.createChooser(i, "Ask Pally"))
                } catch (_: Throwable) {
                }
            }
        }
        Spacer(Modifier.height(8.dp))

        PCard {
            Row(Modifier.fillMaxWidth().clickable { onOpenSub("settings") }, verticalAlignment = Alignment.CenterVertically) {
                Text("⚙️", fontSize = 20.sp)
                Spacer(Modifier.width(10.dp))
                Column(Modifier.weight(1f)) {
                    Text("SETTINGS", color = C.Text, fontWeight = FontWeight.Bold, fontSize = 15.sp)
                    Text("Name, currency, monthly allowance, clear data", color = C.Muted, fontSize = 12.sp)
                }
                Text("›", color = C.Muted, fontSize = 22.sp)
            }
        }
        Spacer(Modifier.height(20.dp))
    }
    if (setupAllow) AllowanceDialog(app) { setupAllow = false }
}
