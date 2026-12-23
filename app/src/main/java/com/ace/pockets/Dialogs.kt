package com.ace.pockets

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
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
fun TxDialog(app: App, existing: Txn?, kind0: String, onClose: () -> Unit) {
    val kind = existing?.kind ?: kind0
    var amount by remember { mutableStateOf(existing?.let { plainNum(it.amount) } ?: "") }
    var note by remember { mutableStateOf(existing?.note ?: "") }
    var date by remember { mutableStateOf(existing?.date ?: today()) }
    var catId by remember {
        mutableStateOf(
            existing?.catId ?: ((if (kind == "income") app.st.cats.firstOrNull { it.income }?.id else app.st.cats.firstOrNull { !it.income }?.id) ?: -1L)
        )
    }
    var confirmDel by remember { mutableStateOf(false) }
    var err by remember { mutableStateOf("") }
    val cats = app.st.cats.filter { if (kind == "income") it.income else !it.income }
    val title = if (existing == null) (if (kind == "income") "NEW INCOME" else "NEW EXPENSE") else "EDIT TRANSACTION"
    PDialog(title, onClose) {
        FieldLabel("AMOUNT")
        PField(amount, { amount = it }, "Amount", numeric = true)
        FieldLabel("CATEGORY")
        Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState())) {
            for (c in cats) PChip("${c.emoji} ${c.name}", catId == c.id) { catId = c.id }
        }
        val recents = if (existing == null) app.recentTxns(kind) else emptyList()
        if (recents.isNotEmpty()) {
            FieldLabel("RECENT")
            Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState())) {
                for (r in recents) PChip(r.note, false) {
                    amount = plainNum(r.amount)
                    note = r.note
                    if (app.cat(r.catId) != null) catId = r.catId
                    err = ""
                }
            }
        }
        FieldLabel("NOTE")
        PField(note, { note = it }, "Note")
        FieldLabel("DATE")
        PField(date, { date = it }, "YYYY-MM-DD")
        Row(Modifier.fillMaxWidth().padding(top = 6.dp)) {
            PChip("TODAY", date.trim() == today()) { date = today() }
            PChip("YESTERDAY", date.trim() == yesterday()) { date = yesterday() }
        }
        if (err.isNotEmpty()) Text(err, color = C.Danger, fontSize = 12.sp, modifier = Modifier.padding(top = 6.dp))
        Spacer(Modifier.height(12.dp))
        if (confirmDel) {
            Text("DELETE THIS TRANSACTION?", color = C.Danger, fontWeight = FontWeight.Bold, fontSize = 13.sp)
            Row(Modifier.fillMaxWidth().padding(top = 8.dp)) {
                PButton("CONFIRM DELETE", C.Danger, C.Text, Modifier.weight(1f)) {
                    existing?.let { app.deleteTxn(it.id) }
                    onClose()
                }
                Spacer(Modifier.width(8.dp))
                PGhostButton("CANCEL", C.Text, Modifier.weight(1f)) { confirmDel = false }
            }
        } else {
            Row(Modifier.fillMaxWidth()) {
                PButton("SAVE", C.Emerald, C.Ink, Modifier.weight(1f)) {
                    val amt = parseAmt(amount)
                    val dt = date.trim()
                    if (amt <= 0.0) {
                        err = "Enter an amount bigger than 0"
                    } else if (!validDate(dt)) {
                        err = "Use a date like 2026-12-22"
                    } else {
                        if (existing == null) app.addTxn(kind, amt, catId, note.trim(), dt)
                        else app.updateTxn(existing.id, kind, amt, catId, note.trim(), dt)
                        onClose()
                    }
                }
                Spacer(Modifier.width(8.dp))
                if (existing != null) {
                    PGhostButton("DELETE", C.Danger, Modifier.weight(1f)) { confirmDel = true }
                } else {
                    PGhostButton("CANCEL", C.Text, Modifier.weight(1f)) { onClose() }
                }
            }
            if (existing != null) {
                Spacer(Modifier.height(8.dp))
                PGhostButton("DUPLICATE", C.Mint, Modifier.fillMaxWidth()) {
                    app.addTxn(existing.kind, existing.amount, existing.catId, existing.note, today())
                    onClose()
                }
                Spacer(Modifier.height(8.dp))
                PGhostButton("CANCEL", C.Text, Modifier.fillMaxWidth()) { onClose() }
            }
        }
    }
}

@Composable
fun CatDialog(app: App, existing: Cat?, onClose: () -> Unit) {
    val rev = app.rev
    var name by remember { mutableStateOf(existing?.name ?: "") }
    var emoji by remember { mutableStateOf(existing?.emoji ?: "📦") }
    var color by remember { mutableStateOf(existing?.color ?: PALETTE[0]) }
    var budget by remember { mutableStateOf(if (existing != null && existing.budget > 0.0) plainNum(existing.budget) else "") }
    var confirmDel by remember { mutableStateOf(false) }
    var err by remember { mutableStateOf("") }
    val title = if (existing == null) "NEW CATEGORY" else "EDIT CATEGORY"
    PDialog(title, onClose) {
        FieldLabel("CATEGORY NAME")
        PField(name, { name = it }, "Category name")
        FieldLabel("EMOJI")
        Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState())) {
            for (e in EMOJIS) {
                Box(
                    Modifier.padding(end = 6.dp).size(40.dp).clip(RoundedCornerShape(12.dp))
                        .background(if (emoji == e) C.Card2 else C.Bg2)
                        .border(if (emoji == e) 2.dp else 1.dp, if (emoji == e) C.Mint else C.Border, RoundedCornerShape(12.dp))
                        .clickable { emoji = e },
                    contentAlignment = Alignment.Center
                ) { Text(e, fontSize = 18.sp) }
            }
        }
        FieldLabel("COLOUR")
        Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState())) {
            for (h in PALETTE) {
                Box(
                    Modifier.padding(end = 8.dp).size(30.dp).clip(CircleShape).background(C.hex(h))
                        .border(if (color == h) 2.dp else 1.dp, if (color == h) C.Text else C.Border, CircleShape)
                        .clickable { color = h }
                )
            }
        }
        if (existing == null || !existing.income) {
            FieldLabel("MONTHLY BUDGET (OPTIONAL)")
            PField(budget, { budget = it }, "Monthly budget (optional)", numeric = true)
        }
        if (err.isNotEmpty()) Text(err, color = C.Danger, fontSize = 12.sp, modifier = Modifier.padding(top = 6.dp))
        Spacer(Modifier.height(12.dp))
        if (confirmDel) {
            Text("DELETE CATEGORY? ITS TRANSACTIONS MOVE TO OTHER.", color = C.Danger, fontWeight = FontWeight.Bold, fontSize = 12.sp)
            Row(Modifier.fillMaxWidth().padding(top = 8.dp)) {
                PButton("CONFIRM DELETE", C.Danger, C.Text, Modifier.weight(1f)) {
                    existing?.let { app.deleteCat(it.id) }
                    onClose()
                }
                Spacer(Modifier.width(8.dp))
                PGhostButton("CANCEL", C.Text, Modifier.weight(1f)) { confirmDel = false }
            }
        } else {
            Row(Modifier.fillMaxWidth()) {
                PButton("SAVE", C.Emerald, C.Ink, Modifier.weight(1f)) {
                    if (name.isBlank()) {
                        err = "Enter a category name"
                    } else {
                        val b = parseAmt(budget)
                        if (existing == null) app.addCat(name.trim(), emoji, color, b, false)
                        else app.updateCat(existing.id, name.trim(), emoji, color, b)
                        onClose()
                    }
                }
                Spacer(Modifier.width(8.dp))
                if (existing != null && !existing.income) {
                    PGhostButton("DELETE", C.Danger, Modifier.weight(1f)) { confirmDel = true }
                } else {
                    PGhostButton("CANCEL", C.Text, Modifier.weight(1f)) { onClose() }
                }
            }
            if (existing != null && !existing.income) {
                Spacer(Modifier.height(8.dp))
                PGhostButton("CANCEL", C.Text, Modifier.fillMaxWidth()) { onClose() }
            }
        }
    }
}

@Composable
fun DebtDialog(app: App, existing: Debt? = null, onClose: () -> Unit) {
    var person by remember { mutableStateOf(existing?.person ?: "") }
    var amount by remember { mutableStateOf(existing?.let { plainNum(it.amount) } ?: "") }
    var dir by remember { mutableStateOf(existing?.dir ?: "owes_me") }
    var note by remember { mutableStateOf(existing?.note ?: "") }
    var date by remember { mutableStateOf(existing?.date ?: today()) }
    var err by remember { mutableStateOf("") }
    PDialog(if (existing == null) "NEW DEBT" else "EDIT DEBT", onClose) {
        FieldLabel("FRIEND'S NAME")
        PField(person, { person = it }, "Friend's name")
        FieldLabel("AMOUNT")
        PField(amount, { amount = it }, "Amount", numeric = true)
        FieldLabel("DIRECTION")
        Row(Modifier.fillMaxWidth()) {
            PChip("THEY OWE ME", dir == "owes_me") { dir = "owes_me" }
            PChip("I OWE THEM", dir == "i_owe") { dir = "i_owe" }
        }
        FieldLabel("NOTE")
        PField(note, { note = it }, "Note")
        FieldLabel("DATE")
        PField(date, { date = it }, "YYYY-MM-DD")
        if (err.isNotEmpty()) Text(err, color = C.Danger, fontSize = 12.sp, modifier = Modifier.padding(top = 6.dp))
        Spacer(Modifier.height(12.dp))
        Row(Modifier.fillMaxWidth()) {
            PButton("SAVE", C.Emerald, C.Ink, Modifier.weight(1f)) {
                val amt = parseAmt(amount)
                if (person.isBlank()) {
                    err = "Enter a name"
                } else if (amt <= 0.0) {
                    err = "Enter an amount bigger than 0"
                } else if (existing == null) {
                    app.addDebt(person, dir, amt, note.trim(), if (date.trim().length >= 8) date.trim() else today())
                    onClose()
                } else {
                    app.updateDebt(existing.id, person, dir, amt, note.trim())
                    onClose()
                }
            }
            Spacer(Modifier.width(8.dp))
            PGhostButton("CANCEL", C.Text, Modifier.weight(1f)) { onClose() }
        }
    }
}

@Composable
fun PersonDialog(app: App, person: String, onClose: () -> Unit) {
    val rev = app.rev
    var payFor by remember { mutableStateOf(-1L) }
    var payAmt by remember { mutableStateOf("") }
    var err by remember { mutableStateOf("") }
    var confirmDel by remember { mutableStateOf(-1L) }
    var editDebt by remember { mutableStateOf(-1L) }
    val debts = app.st.debts.filter { it.person.equals(person, true) }.sortedByDescending { it.id }
    val active = debts.filter { app.remaining(it) > 0.004 }
    val pays = app.st.pays.filter { it.person.equals(person, true) }.sortedByDescending { it.id }
    PDialog(person.uppercase(), onClose) {
        if (active.isEmpty()) {
            Text("All settled up.", color = C.Mint, fontSize = 14.sp, fontWeight = FontWeight.Bold)
            Spacer(Modifier.height(8.dp))
        }
        for (d in active) {
            PCard(accent = if (d.dir == "owes_me") C.Gold else C.Danger) {
                Text(
                    if (d.dir == "owes_me") "THEY OWE ME" else "I OWE THEM",
                    color = C.Muted, fontSize = 10.sp, fontWeight = FontWeight.Bold, letterSpacing = 1.sp
                )
                Text(app.moneyAbs(app.remaining(d)) + " left", color = C.Text, fontWeight = FontWeight.Bold, fontSize = 18.sp)
                Text(
                    (if (d.note.isNotBlank()) d.note + " · " else "") + d.date + " · started " + app.moneyAbs(d.amount),
                    color = C.Muted, fontSize = 11.sp
                )
                if (d.paid > 0.004) {
                    Text("PAID SO FAR " + app.moneyAbs(d.paid), color = C.Mint, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                }
                Spacer(Modifier.height(8.dp))
                if (payFor == d.id) {
                    PField(payAmt, { payAmt = it }, "Payment amount", numeric = true)
                    if (err.isNotEmpty()) Text(err, color = C.Danger, fontSize = 12.sp)
                    Row(Modifier.fillMaxWidth().padding(top = 8.dp)) {
                        PButton("SAVE PAYMENT", C.Emerald, C.Ink, Modifier.weight(1f)) {
                            val a = parseAmt(payAmt)
                            if (a <= 0.0) {
                                err = "Enter an amount bigger than 0"
                            } else {
                                app.addPay(d.id, a)
                                payFor = -1L
                                payAmt = ""
                                err = ""
                            }
                        }
                        Spacer(Modifier.width(8.dp))
                        PGhostButton("CANCEL", C.Text, Modifier.weight(1f)) {
                            payFor = -1L
                            payAmt = ""
                            err = ""
                        }
                    }
                } else {
                    Row(Modifier.fillMaxWidth()) {
                        PButton("ADD PAYMENT", C.Emerald, C.Ink, Modifier.weight(1f)) {
                            payFor = d.id
                            payAmt = ""
                            err = ""
                        }
                        Spacer(Modifier.width(8.dp))
                        PGhostButton("SETTLE UP", C.Gold, Modifier.weight(1f)) { app.settleDebt(d.id) }
                    }
                }
                Spacer(Modifier.height(8.dp))
                if (confirmDel == d.id) {
                    Text("DELETE THIS DEBT?", color = C.Danger, fontWeight = FontWeight.Bold, fontSize = 12.sp)
                    Row(Modifier.fillMaxWidth().padding(top = 6.dp)) {
                        PButton("CONFIRM DELETE", C.Danger, C.Text, Modifier.weight(1f)) {
                            app.deleteDebt(d.id)
                            confirmDel = -1L
                        }
                        Spacer(Modifier.width(8.dp))
                        PGhostButton("CANCEL", C.Text, Modifier.weight(1f)) { confirmDel = -1L }
                    }
                } else {
                    Row(Modifier.fillMaxWidth()) {
                        PGhostButton("EDIT DEBT", C.Gold, Modifier.weight(1f)) { editDebt = d.id }
                        Spacer(Modifier.width(8.dp))
                        PGhostButton("DELETE DEBT", C.Danger, Modifier.weight(1f)) { confirmDel = d.id }
                    }
                }
            }
            Spacer(Modifier.height(8.dp))
        }
        if (debts.isNotEmpty() || pays.isNotEmpty()) {
            SectionTitle("HISTORY")
            for (d in debts) {
                Text(
                    "Debt " + app.moneyAbs(d.amount) + (if (d.note.isNotBlank()) " · " + d.note else "") + " · " + d.date,
                    color = C.Muted, fontSize = 12.sp, modifier = Modifier.padding(bottom = 3.dp)
                )
            }
            for (p in pays) {
                Row(Modifier.fillMaxWidth().padding(bottom = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                    Text("Paid " + app.moneyAbs(p.amount) + " · " + p.date, color = C.Mint, fontSize = 12.sp, modifier = Modifier.weight(1f))
                    Text(
                        "UNDO", color = C.Danger, fontWeight = FontWeight.Bold, fontSize = 10.sp,
                        modifier = Modifier.clip(RoundedCornerShape(8.dp)).background(C.Card2)
                            .border(1.dp, C.Border, RoundedCornerShape(8.dp))
                            .clickable { app.removePay(p.id) }.padding(horizontal = 8.dp, vertical = 5.dp)
                    )
                }
            }
        }
        Spacer(Modifier.height(10.dp))
        PGhostButton("CLOSE", C.Text, Modifier.fillMaxWidth()) { onClose() }
    }
    val ed = debts.firstOrNull { it.id == editDebt }
    if (ed != null) DebtDialog(app, ed) { editDebt = -1L }
}

@Composable
fun GoalDialog(app: App, existing: Goal? = null, onClose: () -> Unit) {
    var name by remember { mutableStateOf(existing?.name ?: "") }
    var target by remember { mutableStateOf(existing?.let { plainNum(it.target) } ?: "") }
    var deadline by remember { mutableStateOf(existing?.deadline ?: "") }
    var err by remember { mutableStateOf("") }
    PDialog(if (existing == null) "NEW GOAL" else "EDIT GOAL", onClose) {
        FieldLabel("GOAL NAME")
        PField(name, { name = it }, "Goal name")
        FieldLabel("TARGET AMOUNT")
        PField(target, { target = it }, "Target amount", numeric = true)
        FieldLabel("DEADLINE (OPTIONAL)")
        PField(deadline, { deadline = it }, "Deadline YYYY-MM-DD")
        if (err.isNotEmpty()) Text(err, color = C.Danger, fontSize = 12.sp, modifier = Modifier.padding(top = 6.dp))
        Spacer(Modifier.height(12.dp))
        Row(Modifier.fillMaxWidth()) {
            PButton("SAVE", C.Emerald, C.Ink, Modifier.weight(1f)) {
                val t = parseAmt(target)
                if (name.isBlank()) {
                    err = "Enter a goal name"
                } else if (t <= 0.0) {
                    err = "Enter a target bigger than 0"
                } else {
                    if (existing == null) app.addGoal(name.trim(), t, deadline.trim())
                    else app.updateGoal(existing.id, name.trim(), t, deadline.trim())
                    onClose()
                }
            }
            Spacer(Modifier.width(8.dp))
            PGhostButton("CANCEL", C.Text, Modifier.weight(1f)) { onClose() }
        }
    }
}

@Composable
fun AddMoneyDialog(app: App, goal: Goal, onClose: () -> Unit) {
    val rev = app.rev
    var amount by remember { mutableStateOf("") }
    var mode by remember { mutableStateOf("add") }
    var err by remember { mutableStateOf("") }
    PDialog("ADD MONEY TO " + goal.name.uppercase(), onClose) {
        FieldLabel("AMOUNT")
        PField(amount, { amount = it }, "Amount", numeric = true)
        FieldLabel("QUICK")
        Row(Modifier.fillMaxWidth()) {
            for (v in listOf(50.0, 100.0, 200.0)) PChip(plainNum(v), amount == plainNum(v)) {
                amount = plainNum(v)
                err = ""
            }
        }
        FieldLabel("ACTION")
        Row(Modifier.fillMaxWidth()) {
            PChip("ADD", mode == "add") { mode = "add"; err = "" }
            PChip("WITHDRAW", mode == "withdraw") { mode = "withdraw"; err = "" }
        }
        if (err.isNotEmpty()) Text(err, color = C.Danger, fontSize = 12.sp, modifier = Modifier.padding(top = 6.dp))
        Spacer(Modifier.height(12.dp))
        Row(Modifier.fillMaxWidth()) {
            PButton(if (mode == "add") "SAVE" else "CONFIRM WITHDRAW", C.Emerald, C.Ink, Modifier.weight(1f)) {
                val a = parseAmt(amount)
                if (a <= 0.0) {
                    err = "Enter an amount bigger than 0"
                } else if (mode == "add") {
                    app.addGoalMoney(goal.id, a)
                    onClose()
                } else if (app.withdrawGoalMoney(goal.id, a)) {
                    onClose()
                } else {
                    err = "Can't withdraw more than saved"
                }
            }
            Spacer(Modifier.width(8.dp))
            PGhostButton("CANCEL", C.Text, Modifier.weight(1f)) { onClose() }
        }
    }
}

@Composable
fun ConfirmDeleteGoal(app: App, goal: Goal, onClose: () -> Unit) {
    val rev = app.rev
    PDialog("DELETE GOAL?", onClose) {
        Text("This removes " + goal.name + " and its saved amount.", color = C.Muted, fontSize = 13.sp)
        Spacer(Modifier.height(12.dp))
        Row(Modifier.fillMaxWidth()) {
            PButton("DELETE", C.Danger, C.Text, Modifier.weight(1f)) {
                app.deleteGoal(goal.id)
                onClose()
            }
            Spacer(Modifier.width(8.dp))
            PGhostButton("CANCEL", C.Text, Modifier.weight(1f)) { onClose() }
        }
    }
}

@Composable
fun AllowanceDialog(app: App, onClose: () -> Unit) {
    var amount by remember { mutableStateOf(if (app.st.allowanceAmount > 0.0) plainNum(app.st.allowanceAmount) else "") }
    var day by remember { mutableStateOf(app.st.allowanceDay.toString()) }
    var err by remember { mutableStateOf("") }
    PDialog("SET ALLOWANCE", onClose) {
        FieldLabel("ALLOWANCE AMOUNT")
        PField(amount, { amount = it }, "Allowance amount", numeric = true)
        FieldLabel("DAY OF MONTH (1-28)")
        PField(day, { day = it }, "Day of month (1-28)", numeric = true)
        if (err.isNotEmpty()) Text(err, color = C.Danger, fontSize = 12.sp, modifier = Modifier.padding(top = 6.dp))
        Spacer(Modifier.height(12.dp))
        Row(Modifier.fillMaxWidth()) {
            PButton("SAVE", C.Emerald, C.Ink, Modifier.weight(1f)) {
                val a = parseAmt(amount)
                val d = day.trim().toIntOrNull() ?: 1
                if (a <= 0.0) {
                    err = "Enter an amount bigger than 0"
                } else {
                    app.setAllowance(a, d)
                    onClose()
                }
            }
            Spacer(Modifier.width(8.dp))
            PGhostButton("CANCEL", C.Text, Modifier.weight(1f)) { onClose() }
        }
    }
}

@Composable
fun BillDialog(app: App, onClose: () -> Unit) {
    var name by remember { mutableStateOf("") }
    var amount by remember { mutableStateOf("") }
    var day by remember { mutableStateOf("") }
    var kind by remember { mutableStateOf("expense") }
    var catId by remember { mutableStateOf(app.st.cats.firstOrNull { !it.income }?.id ?: -1L) }
    var err by remember { mutableStateOf("") }
    val cats = app.st.cats.filter { if (kind == "income") it.income else !it.income }
    PDialog("NEW RECURRING BILL", onClose) {
        FieldLabel("BILL NAME")
        PField(name, { name = it }, "Bill name")
        FieldLabel("AMOUNT")
        PField(amount, { amount = it }, "Amount", numeric = true)
        FieldLabel("DAY OF MONTH (1-28)")
        PField(day, { day = it }, "Day of month (1-28)", numeric = true)
        FieldLabel("TYPE")
        Row(Modifier.fillMaxWidth()) {
            PChip("EXPENSE", kind == "expense") {
                kind = "expense"
                catId = app.st.cats.firstOrNull { !it.income }?.id ?: -1L
            }
            PChip("INCOME", kind == "income") {
                kind = "income"
                catId = app.st.cats.firstOrNull { it.income }?.id ?: -1L
            }
        }
        FieldLabel("CATEGORY")
        Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState())) {
            for (c in cats) PChip("${c.emoji} ${c.name}", catId == c.id) { catId = c.id }
        }
        if (err.isNotEmpty()) Text(err, color = C.Danger, fontSize = 12.sp, modifier = Modifier.padding(top = 6.dp))
        Spacer(Modifier.height(12.dp))
        Row(Modifier.fillMaxWidth()) {
            PButton("SAVE", C.Emerald, C.Ink, Modifier.weight(1f)) {
                val amt = parseAmt(amount)
                val dd = day.trim().toIntOrNull()
                if (name.isBlank()) {
                    err = "Enter a bill name"
                } else if (amt <= 0.0) {
                    err = "Enter an amount bigger than 0"
                } else if (dd == null || dd < 1 || dd > 28) {
                    err = "Day must be 1 to 28"
                } else {
                    app.addBill(name.trim(), amt, catId, kind, dd)
                    onClose()
                }
            }
            Spacer(Modifier.width(8.dp))
            PGhostButton("CANCEL", C.Text, Modifier.weight(1f)) { onClose() }
        }
    }
}
