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
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import java.util.Locale

@Composable
fun MoneyScreen(app: App) {
    val rev = app.rev
    var q by remember { mutableStateOf("") }
    var fMonth by remember { mutableStateOf("") }
    var fCat by remember { mutableStateOf(-1L) }
    var fKind by remember { mutableStateOf("") }
    var sort by remember { mutableStateOf("new") }
    var editing by remember { mutableStateOf<Txn?>(null) }
    val focus = LocalFocusManager.current
    val mk = monthOf(today())
    val months = (listOf(mk) + app.st.txns.map { monthOf(it.date) }).distinct().sortedDescending()
    val catsUsed = app.st.cats.filter { c -> app.st.txns.any { it.catId == c.id } }
    val base = app.st.txns.filter { t ->
        (fKind.isEmpty() || t.kind == fKind) &&
            (fMonth.isEmpty() || monthOf(t.date) == fMonth) &&
            (fCat < 0L || t.catId == fCat) &&
            (q.isBlank() || t.note.contains(q, true) || app.catLabel(t.catId).contains(q, true) ||
                plainNum(t.amount).contains(q.trim(), true) || t.date.contains(q.trim(), true))
    }
    val list = when (sort) {
        "old" -> base.sortedBy { it.date + String.format(Locale.US, "%06d", it.id) }
        "big" -> base.sortedByDescending { it.amount }
        else -> base.sortedByDescending { it.date + String.format(Locale.US, "%06d", it.id) }
    }

    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 14.dp)) {
        Row(Modifier.fillMaxWidth().padding(top = 12.dp), verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text("TRANSACTIONS", color = C.Gold, fontFamily = C.Serif, fontWeight = FontWeight.Bold, fontSize = 22.sp)
                Text("Tap one to edit or delete", color = C.Muted, fontSize = 12.sp)
            }
            Box(
                Modifier.clip(RoundedCornerShape(12.dp)).background(C.Card2).border(1.dp, C.Border, RoundedCornerShape(12.dp))
                    .clickable { focus.clearFocus(); sort = when (sort) { "new" -> "old"; "old" -> "big"; else -> "new" } }
                    .padding(horizontal = 10.dp, vertical = 7.dp)
            ) {
                Text(
                    "SORT " + when (sort) { "old" -> "OLDEST"; "big" -> "BIGGEST"; else -> "NEWEST" },
                    color = C.Mint, fontSize = 11.sp, fontWeight = FontWeight.Bold
                )
            }
        }
        Spacer(Modifier.height(10.dp))
        PField(q, { q = it }, "Search notes or categories")
        SectionTitle("TYPE")
        Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState())) {
            PChip("ALL TYPES", fKind.isEmpty()) { focus.clearFocus(); fKind = "" }
            PChip("SPENT", fKind == "expense") { focus.clearFocus(); fKind = "expense" }
            PChip("INCOME", fKind == "income") { focus.clearFocus(); fKind = "income" }
        }
        SectionTitle("MONTH")
        Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState())) {
            PChip("ALL MONTHS", fMonth.isEmpty()) { focus.clearFocus(); fMonth = "" }
            for (m in months) PChip(monthTitle(m), fMonth == m) { focus.clearFocus(); fMonth = m }
        }
        SectionTitle("CATEGORY")
        Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState())) {
            PChip("ALL CATS", fCat < 0L) { focus.clearFocus(); fCat = -1L }
            for (c in catsUsed) PChip("${c.emoji} ${c.name}", fCat == c.id) { focus.clearFocus(); fCat = c.id }
        }
        Spacer(Modifier.height(6.dp))
        val outSum = list.filter { it.kind == "expense" }.sumOf { it.amount }
        val inSum = list.filter { it.kind == "income" }.sumOf { it.amount }
        Text(
            "${list.size} shown · spent " + app.moneyAbs(outSum) + " · in " + app.moneyAbs(inSum),
            color = C.Muted, fontSize = 12.sp, fontWeight = FontWeight.SemiBold,
            modifier = Modifier.padding(bottom = 6.dp)
        )
        if (list.isEmpty()) {
            PCard { Text("No transactions match", color = C.Muted, fontSize = 14.sp) }
        }
        for (t in list) {
            TxnRow(app, t) { editing = t }
            Spacer(Modifier.height(8.dp))
        }
        Spacer(Modifier.height(20.dp))
    }
    val ed = editing
    if (ed != null) TxDialog(app, ed, ed.kind) { editing = null }
}

@Composable
fun TxnRow(app: App, t: Txn, onClick: () -> Unit) {
    val col = C.hex(app.catColorOf(t.catId))
    Row(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(16.dp)).background(C.Card)
            .border(1.dp, C.Border, RoundedCornerShape(16.dp)).clickable { onClick() }.padding(12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            Modifier.size(40.dp).clip(RoundedCornerShape(12.dp)).background(col.copy(alpha = 0.18f)),
            contentAlignment = Alignment.Center
        ) {
            Text(app.catEmoji(t.catId), fontSize = 19.sp)
        }
        Spacer(Modifier.width(10.dp))
        Column(Modifier.weight(1f)) {
            Text(if (t.note.isBlank()) app.catLabel(t.catId) else t.note, color = C.Text, fontWeight = FontWeight.Bold, fontSize = 15.sp)
            Text(app.catLabel(t.catId) + " · " + t.date, color = C.Muted, fontSize = 11.sp)
        }
        Text(
            (if (t.kind == "income") "+" else "-") + app.moneyAbs(t.amount),
            color = if (t.kind == "income") C.Mint else C.Text,
            fontWeight = FontWeight.Bold, fontSize = 15.sp
        )
    }
}
