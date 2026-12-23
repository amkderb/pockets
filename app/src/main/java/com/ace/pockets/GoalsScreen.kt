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
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

@Composable
fun GoalsScreen(app: App) {
    val rev = app.rev
    var adding by remember { mutableStateOf(false) }
    var editing by remember { mutableStateOf<Goal?>(null) }
    var addingTo by remember { mutableStateOf<Goal?>(null) }
    var deleting by remember { mutableStateOf<Goal?>(null) }
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 14.dp)) {
        Text("SAVINGS GOALS", color = C.Gold, fontFamily = C.Serif, fontWeight = FontWeight.Bold, fontSize = 22.sp, modifier = Modifier.padding(top = 12.dp))
        Spacer(Modifier.height(8.dp))
        PButton("+ NEW GOAL", C.Gold, C.Ink, Modifier.fillMaxWidth()) { adding = true }
        Spacer(Modifier.height(10.dp))
        if (app.st.goals.isEmpty()) {
            PCard {
                Text("No savings goals yet", color = C.Text, fontWeight = FontWeight.Bold, fontSize = 16.sp)
                Text("Tap + NEW GOAL to start saving for something.", color = C.Muted, fontSize = 13.sp, modifier = Modifier.padding(top = 4.dp))
            }
        }
        for (g in app.st.goals) {
            val frac = if (g.target > 0.0) (g.saved / g.target).toFloat().coerceIn(0f, 1f) else 0f
            PCard {
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    Ring(frac)
                    Spacer(Modifier.width(12.dp))
                    Column(Modifier.weight(1f)) {
                        Text(g.name, color = C.Text, fontWeight = FontWeight.Bold, fontSize = 17.sp)
                        Text(app.moneyAbs(g.saved) + " of " + app.moneyAbs(g.target), color = C.Gold, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
                        if (g.target > 0.0 && g.saved >= g.target) {
                            Text("GOAL REACHED 🎉", color = C.Mint, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                        }
                        if (g.deadline.isNotBlank()) {
                            val dl = daysUntil(g.deadline)
                            val tail = when {
                                dl == null -> ""
                                dl > 0 -> " · $dl days left"
                                dl == 0L -> " · due today"
                                else -> " · DEADLINE PASSED"
                            }
                            Text("By " + g.deadline + tail, color = if (dl != null && dl < 0) C.Danger else C.Muted, fontSize = 11.sp)
                        }
                        val pace = app.goalPerMonth(g)
                        if (pace != null) {
                            Text("Save " + app.moneyAbs(pace) + "/month to make it", color = C.Gold, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                        }
                    }
                }
                Spacer(Modifier.height(8.dp))
                PProgress(frac, C.Emerald)
                Spacer(Modifier.height(10.dp))
                Row(Modifier.fillMaxWidth()) {
                    PButton("ADD MONEY", C.Emerald, C.Ink, Modifier.weight(1.2f)) { addingTo = g }
                    Spacer(Modifier.width(6.dp))
                    PGhostButton("EDIT", C.Gold, Modifier.weight(0.8f)) { editing = g }
                    Spacer(Modifier.width(6.dp))
                    PGhostButton("DELETE", C.Danger, Modifier.weight(1f)) { deleting = g }
                }
            }
            Spacer(Modifier.height(10.dp))
        }
        Spacer(Modifier.height(20.dp))
    }
    if (adding) GoalDialog(app, null) { adding = false }
    val ed = editing
    if (ed != null) GoalDialog(app, ed) { editing = null }
    val g = addingTo
    if (g != null) AddMoneyDialog(app, g) { addingTo = null }
    val d = deleting
    if (d != null) ConfirmDeleteGoal(app, d) { deleting = null }
}
