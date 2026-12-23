package com.ace.pockets

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
fun HomeScreen(app: App, onOpenMore: () -> Unit) {
    val rev = app.rev
    var addKind by remember { mutableStateOf("") }
    val mk = monthOf(today())
    val spent = app.spentIn(mk)
    val earned = app.incomeIn(mk)
    val bal = app.balance()
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 14.dp)) {
        Row(Modifier.fillMaxWidth().padding(top = 10.dp, bottom = 8.dp), verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text("POCKETS", color = C.Mint, fontWeight = FontWeight.Bold, fontSize = 11.sp, letterSpacing = 1.5.sp)
                Text("Hi, ${app.st.name}", color = C.Text, fontFamily = C.Serif, fontWeight = FontWeight.Bold, fontSize = 23.sp)
            }
            Text(
                "⚙", color = C.Muted, fontSize = 20.sp,
                modifier = Modifier.clip(RoundedCornerShape(10.dp)).clickable { onOpenMore() }.padding(8.dp)
            )
        }

        PCard(accent = C.Emerald) {
            Text("BALANCE", color = C.Muted, fontSize = 11.sp, fontWeight = FontWeight.Bold, letterSpacing = 1.sp)
            Text(app.money(bal), color = if (bal >= 0) C.Text else C.Danger, fontFamily = C.Serif, fontWeight = FontWeight.Bold, fontSize = 34.sp)
            Spacer(Modifier.height(8.dp))
            Row(Modifier.fillMaxWidth()) {
                Column(Modifier.weight(1f)) {
                    Text("SPENT THIS MONTH", color = C.Muted, fontSize = 10.sp, fontWeight = FontWeight.Bold)
                    Text(app.moneyAbs(spent), color = C.Gold, fontWeight = FontWeight.Bold, fontSize = 17.sp)
                }
                Column(Modifier.weight(1f)) {
                    Text("INCOME THIS MONTH", color = C.Muted, fontSize = 10.sp, fontWeight = FontWeight.Bold)
                    Text(app.moneyAbs(earned), color = C.Mint, fontWeight = FontWeight.Bold, fontSize = 17.sp)
                }
            }
            Spacer(Modifier.height(8.dp))
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Text("THIS WEEK", color = C.Muted, fontSize = 10.sp, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f))
                Text(app.moneyAbs(app.spentThisWeek()), color = C.Text, fontWeight = FontWeight.Bold, fontSize = 13.sp)
            }
            Spacer(Modifier.height(3.dp))
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Text("TODAY", color = C.Muted, fontSize = 10.sp, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f))
                Text(app.moneyAbs(app.spentToday()), color = C.Text, fontWeight = FontWeight.Bold, fontSize = 13.sp)
            }
            Spacer(Modifier.height(3.dp))
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Text("AVG / DAY", color = C.Muted, fontSize = 10.sp, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f))
                Text(app.moneyAbs(app.avgPerDay()), color = C.Text, fontWeight = FontWeight.Bold, fontSize = 13.sp)
            }
            val cmp = app.monthCompare()
            Spacer(Modifier.height(3.dp))
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Text("VS LAST MONTH", color = C.Muted, fontSize = 10.sp, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f))
                Text(
                    if (cmp == null) "NEW" else if (cmp > 0) "+$cmp%" else "$cmp%",
                    color = when { cmp == null -> C.Muted; cmp > 0 -> C.Danger; cmp < 0 -> C.Mint; else -> C.Text },
                    fontWeight = FontWeight.Bold, fontSize = 13.sp
                )
            }
            Spacer(Modifier.height(14.dp))
            Row(Modifier.fillMaxWidth()) {
                PButton("+ EXPENSE", C.Gold, C.Ink, Modifier.weight(1f)) { addKind = "expense" }
                Spacer(Modifier.width(10.dp))
                PButton("+ INCOME", C.Emerald, C.Ink, Modifier.weight(1f)) { addKind = "income" }
            }
        }

        val over = app.st.cats.filter { !it.income && it.budget > 0.0 && app.spentCat(it.id, mk) > it.budget }
        if (over.isNotEmpty()) {
            Spacer(Modifier.height(10.dp))
            PCard(accent = C.Danger) {
                Text("OVER BUDGET", color = C.Danger, fontWeight = FontWeight.Bold, fontSize = 12.sp, letterSpacing = 1.sp)
                for (c in over) {
                    Text(
                        "${c.emoji} ${c.name}: ${app.moneyAbs(app.spentCat(c.id, mk))} of ${app.moneyAbs(c.budget)}",
                        color = C.Text, fontSize = 14.sp, fontWeight = FontWeight.SemiBold,
                        modifier = Modifier.padding(top = 4.dp)
                    )
                }
            }
        }

        val budgetTotal = app.totalBudget()
        if (budgetTotal > 0.0) {
            val left = budgetTotal - spent
            Spacer(Modifier.height(10.dp))
            PCard(accent = if (left < 0.0) C.Danger else C.Emerald) {
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    Text("MONTHLY BUDGET", color = C.Muted, fontSize = 11.sp, fontWeight = FontWeight.Bold, letterSpacing = 1.sp, modifier = Modifier.weight(1f))
                    Text(app.moneyAbs(budgetTotal), color = C.Text, fontWeight = FontWeight.Bold, fontSize = 14.sp)
                }
                Spacer(Modifier.height(4.dp))
                Text(app.moneyAbs(spent) + " of " + app.moneyAbs(budgetTotal), color = C.Gold, fontWeight = FontWeight.Bold, fontSize = 18.sp)
                Spacer(Modifier.height(6.dp))
                PProgress((spent / budgetTotal).toFloat(), if (left < 0.0) C.Danger else C.Emerald)
                Spacer(Modifier.height(4.dp))
                Text(if (left < 0.0) "OVER BY " + app.moneyAbs(-left) else "LEFT " + app.moneyAbs(left), color = if (left < 0.0) C.Danger else C.Mint, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                if (left >= 0.0) {
                    Text("SAFE TO SPEND " + app.moneyAbs(app.safePerDay()) + "/DAY", color = C.Muted, fontSize = 11.sp, fontWeight = FontWeight.SemiBold, modifier = Modifier.padding(top = 3.dp))
                }
            }
        }

        if (app.st.txns.isEmpty()) {
            Spacer(Modifier.height(10.dp))
            PCard {
                Text("No transactions yet", color = C.Text, fontWeight = FontWeight.Bold, fontSize = 16.sp)
                Text("Tap + EXPENSE or + INCOME to add your first one.", color = C.Muted, fontSize = 13.sp, modifier = Modifier.padding(top = 4.dp))
            }
        }

        Spacer(Modifier.height(12.dp))
        SectionTitle("SPENDING BY CATEGORY", monthTitle(mk))
        PCard {
            val top = app.topCategory(mk)
            if (top != null) {
                Text("TOP CATEGORY: " + top.first.emoji + " " + top.first.name + " · " + app.moneyAbs(top.second), color = C.Muted, fontSize = 11.sp, fontWeight = FontWeight.SemiBold, modifier = Modifier.padding(bottom = 6.dp))
            }
            val spentList = app.st.cats.filter { !it.income }
                .map { c -> Triple(c, C.hex(c.color), app.spentCat(c.id, mk)) }
                .filter { it.third > 0.0 }
            if (spentList.isEmpty()) {
                Text("No spending this month yet.", color = C.Muted, fontSize = 13.sp)
            } else {
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    DonutChart(spentList.map { it.second to it.third }, spent, app.moneyAbs(spent), "SPENT")
                    Spacer(Modifier.width(12.dp))
                    Column(Modifier.weight(1f)) {
                        for (item in spentList) {
                            Row(Modifier.fillMaxWidth().padding(vertical = 3.dp), verticalAlignment = Alignment.CenterVertically) {
                                Box(Modifier.width(10.dp).height(10.dp).clip(RoundedCornerShape(5.dp)).background(item.second))
                                Spacer(Modifier.width(6.dp))
                                Text("${item.first.emoji} ${item.first.name}", color = C.Text, fontSize = 13.sp, fontWeight = FontWeight.SemiBold, modifier = Modifier.weight(1f))
                                Text(app.moneyAbs(item.third), color = C.Mint, fontSize = 13.sp, fontWeight = FontWeight.Bold)
                            }
                        }
                    }
                }
            }
        }

        Spacer(Modifier.height(12.dp))
        SectionTitle("LAST 6 MONTHS")
        PCard {
            val months = last6Months()
            val vals = months.map { app.spentIn(it) }
            BarsChart(months.map { monthShort(it) }, vals)
            Spacer(Modifier.height(8.dp))
            Text("Total this month: " + app.moneyAbs(spent), color = C.Muted, fontSize = 12.sp)
            Text("Last month: " + app.moneyAbs(app.lastMonthSpent()), color = C.Muted, fontSize = 12.sp)
        }
        Spacer(Modifier.height(20.dp))
    }
    if (addKind.isNotEmpty()) {
        TxDialog(app, null, addKind) { addKind = "" }
    }
}
