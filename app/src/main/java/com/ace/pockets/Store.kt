package com.ace.pockets

import android.content.ContentUris
import android.content.ContentValues
import android.content.Context
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale

fun today(): String = SimpleDateFormat("yyyy-MM-dd", Locale.US).format(Date())
fun monthOf(date: String): String = if (date.length >= 7) date.substring(0, 7) else today().substring(0, 7)
fun monthTitle(key: String): String {
    val parts = key.split("-")
    if (parts.size < 2) return key
    val m = parts[1].toIntOrNull() ?: return key
    val names = listOf("JAN", "FEB", "MAR", "APR", "MAY", "JUN", "JUL", "AUG", "SEP", "OCT", "NOV", "DEC")
    return (names.getOrNull(m - 1) ?: "?") + " " + parts[0]
}
fun monthShort(key: String): String = monthTitle(key).take(3)
fun last6Months(): List<String> {
    val out = ArrayList<String>()
    val cal = Calendar.getInstance()
    cal.add(Calendar.MONTH, -5)
    for (i in 0 until 6) {
        out.add(String.format(Locale.US, "%04d-%02d", cal.get(Calendar.YEAR), cal.get(Calendar.MONTH) + 1))
        cal.add(Calendar.MONTH, 1)
    }
    return out
}
fun plainNum(v: Double): String = if (Math.abs(v - Math.round(v).toDouble()) < 0.005) Math.round(v).toString() else String.format(Locale.US, "%.2f", v)
fun parseAmt(s: String): Double = s.trim().replace(',', '.').toDoubleOrNull() ?: 0.0
fun yesterday(): String = SimpleDateFormat("yyyy-MM-dd", Locale.US).format(Date(System.currentTimeMillis() - 86400000L))
fun validDate(s: String): Boolean {
    val t = s.trim()
    if (!Regex("\\d{4}-\\d{2}-\\d{2}").matches(t)) return false
    return try {
        val f = SimpleDateFormat("yyyy-MM-dd", Locale.US)
        f.isLenient = false
        f.parse(t) != null
    } catch (_: Throwable) { false }
}
fun daysUntil(date: String): Long? {
    val t = date.trim()
    if (!validDate(t)) return null
    return try {
        val f = SimpleDateFormat("yyyy-MM-dd", Locale.US)
        val d = f.parse(t) ?: return null
        val start = f.parse(today()) ?: return null
        Math.round((d.time - start.time) / 86400000.0)
    } catch (_: Throwable) { null }
}

class App(ctx: Context) {
    private val appCtx: Context = ctx.applicationContext
    private val prefs = appCtx.getSharedPreferences("pockets_state", Context.MODE_PRIVATE)
    var st: AppState = AppState()
    var rev by mutableStateOf(0)
    var exportMsg by mutableStateOf("")

    init {
        load()
        if (st.onboarded) {
            processRecurring()
            processRecurringBills()
        }
    }

    private fun load() {
        val raw = prefs.getString("state", null)
        if (raw == null) return
        try { st = parseState(JSONObject(raw)) } catch (_: Throwable) { st = AppState() }
    }

    private fun save() { prefs.edit().putString("state", stateJson(st).toString()).apply() }
    fun bump() { rev = rev + 1; save() }

    // ---------- formatting ----------
    fun cur(): String = if (st.currency.isBlank()) "EGP" else st.currency
    fun fmt(v: Double): String {
        val a = Math.abs(v)
        return if (Math.abs(a - Math.round(a).toDouble()) < 0.005) String.format(Locale.US, "%,.0f", a) else String.format(Locale.US, "%,.2f", a)
    }
    fun money(v: Double): String = (if (v < 0) "-" else "") + cur() + " " + fmt(v)
    fun moneyAbs(v: Double): String = cur() + " " + fmt(v)

    // ---------- totals ----------
    fun balance(): Double = st.txns.sumOf { if (it.kind == "income") it.amount else -it.amount }
    fun spentIn(key: String): Double = st.txns.filter { it.kind == "expense" && it.date.startsWith(key) }.sumOf { it.amount }
    fun incomeIn(key: String): Double = st.txns.filter { it.kind == "income" && it.date.startsWith(key) }.sumOf { it.amount }
    fun spentCat(catId: Long, key: String): Double = st.txns.filter { it.kind == "expense" && it.catId == catId && it.date.startsWith(key) }.sumOf { it.amount }
    fun totalBudget(): Double = st.cats.filter { !it.income && it.budget > 0.0 }.sumOf { it.budget }
    fun spentToday(): Double = spentIn(today())
    fun avgPerDay(): Double {
        val day = Calendar.getInstance().get(Calendar.DAY_OF_MONTH).coerceAtLeast(1)
        return spentIn(monthOf(today())) / day
    }
    fun prevMonthKey(): String {
        val cal = Calendar.getInstance()
        cal.add(Calendar.MONTH, -1)
        return String.format(Locale.US, "%04d-%02d", cal.get(Calendar.YEAR), cal.get(Calendar.MONTH) + 1)
    }
    fun lastMonthSpent(): Double = spentIn(prevMonthKey())
    fun monthCompare(): Int? {
        val last = lastMonthSpent()
        if (last <= 0.0) return null
        val cur = spentIn(monthOf(today()))
        return Math.round((cur - last) / last * 100.0).toInt()
    }
    fun topCategory(key: String): Pair<Cat, Double>? {
        var best: Cat? = null
        var bestAmt = 0.0
        for (c in st.cats) {
            if (c.income) continue
            val v = spentCat(c.id, key)
            if (v > bestAmt) { bestAmt = v; best = c }
        }
        val b = best ?: return null
        return b to bestAmt
    }
    fun recentTxns(kind: String, limit: Int = 4): List<Txn> {
        val out = ArrayList<Txn>()
        val seen = HashSet<String>()
        for (t in st.txns.sortedByDescending { it.id }) {
            if (t.kind != kind) continue
            val n = t.note.trim()
            if (n.isEmpty() || seen.contains(n.lowercase())) continue
            seen.add(n.lowercase())
            out.add(t)
            if (out.size >= limit) break
        }
        return out
    }
    fun daysLeftInMonth(): Int {
        val cal = Calendar.getInstance()
        val last = cal.getActualMaximum(Calendar.DAY_OF_MONTH)
        return (last - cal.get(Calendar.DAY_OF_MONTH) + 1).coerceAtLeast(1)
    }
    fun safePerDay(): Double {
        val left = totalBudget() - spentIn(monthOf(today()))
        if (left <= 0.0) return 0.0
        return left / daysLeftInMonth()
    }
    fun spentThisWeek(): Double {
        val cal = Calendar.getInstance()
        while (cal.get(Calendar.DAY_OF_WEEK) != Calendar.MONDAY) cal.add(Calendar.DAY_OF_MONTH, -1)
        val from = SimpleDateFormat("yyyy-MM-dd", Locale.US).format(cal.time)
        val to = today()
        return st.txns.filter { it.kind == "expense" && it.date >= from && it.date <= to }.sumOf { it.amount }
    }
    fun cat(id: Long): Cat? = st.cats.firstOrNull { it.id == id }
    fun catLabel(id: Long): String = cat(id)?.name ?: "Other"
    fun catEmoji(id: Long): String = cat(id)?.emoji ?: "📦"
    fun catColorOf(id: Long): String = cat(id)?.color ?: "#8CA3BF"

    // ---------- transactions ----------
    fun addTxn(kind: String, amount: Double, catId: Long, note: String, date: String) {
        st.txns.add(Txn(st.nextId++, kind, amount, catId, note, date.ifBlank { today() }))
        bump()
    }
    fun updateTxn(id: Long, kind: String, amount: Double, catId: Long, note: String, date: String) {
        val t = st.txns.firstOrNull { it.id == id } ?: return
        t.kind = kind
        t.amount = amount
        t.catId = catId
        t.note = note
        t.date = date.ifBlank { t.date }
        bump()
    }
    fun deleteTxn(id: Long) {
        st.txns.removeAll { it.id == id }
        bump()
    }

    // ---------- categories ----------
    fun seedCats() {
        if (st.cats.isNotEmpty()) return
        st.cats.add(Cat(st.nextId++, "Food", "🍔", "#F4C95D", 0.0, false))
        st.cats.add(Cat(st.nextId++, "Transport", "🚌", "#3B82F6", 0.0, false))
        st.cats.add(Cat(st.nextId++, "School", "🎒", "#A78BFA", 0.0, false))
        st.cats.add(Cat(st.nextId++, "Games", "🎮", "#EC4899", 0.0, false))
        st.cats.add(Cat(st.nextId++, "Clothes", "👕", "#22D3EE", 0.0, false))
        st.cats.add(Cat(st.nextId++, "Savings", "🐖", "#34D399", 0.0, false))
        st.cats.add(Cat(st.nextId++, "Other", "📦", "#8CA3BF", 0.0, false))
        st.cats.add(Cat(st.nextId++, "Income", "💰", "#10B981", 0.0, true))
    }
    fun addCat(name: String, emoji: String, color: String, budget: Double, income: Boolean) {
        st.cats.add(Cat(st.nextId++, name, emoji, color, budget, income))
        bump()
    }
    fun updateCat(id: Long, name: String, emoji: String, color: String, budget: Double) {
        val c = cat(id) ?: return
        c.name = name
        c.emoji = emoji
        c.color = color
        c.budget = budget
        bump()
    }
    fun deleteCat(id: Long) {
        val c = cat(id) ?: return
        if (c.income) return
        val fallback = st.cats.firstOrNull { !it.income && it.id != id }?.id ?: -1L
        for (t in st.txns) if (t.catId == id) t.catId = fallback
        st.cats.removeAll { it.id == id }
        bump()
    }

    // ---------- debts ----------
    fun addDebt(person: String, dir: String, amount: Double, note: String, date: String) {
        val nm = person.trim()
        val existing = st.debts.firstOrNull { it.person.equals(nm, true) }?.person ?: nm
        st.debts.add(Debt(st.nextId++, existing, dir, amount, 0.0, note, date.ifBlank { today() }))
        bump()
    }
    fun updateDebt(id: Long, person: String, dir: String, amount: Double, note: String) {
        val d = st.debts.firstOrNull { it.id == id } ?: return
        val nm = person.trim()
        val existing = st.debts.firstOrNull { it.id != id && it.person.equals(nm, true) }?.person ?: nm
        d.person = existing
        d.dir = dir
        d.amount = amount
        d.note = note
        bump()
    }
    fun remaining(d: Debt): Double = (d.amount - d.paid).coerceAtLeast(0.0)
    fun addPay(debtId: Long, amount: Double) {
        val d = st.debts.firstOrNull { it.id == debtId } ?: return
        val rem = remaining(d)
        val p = amount.coerceAtMost(rem)
        if (p <= 0.0) return
        d.paid += p
        st.pays.add(Pay(st.nextId++, d.id, d.person, p, today()))
        bump()
    }
    fun removePay(payId: Long) {
        val p = st.pays.firstOrNull { it.id == payId } ?: return
        val d = st.debts.firstOrNull { it.id == p.debtId }
        if (d != null) d.paid = (d.paid - p.amount).coerceAtLeast(0.0)
        st.pays.removeAll { it.id == payId }
        bump()
    }
    fun deleteDebt(debtId: Long) {
        st.debts.removeAll { it.id == debtId }
        st.pays.removeAll { it.debtId == debtId }
        bump()
    }
    fun settleDebt(debtId: Long) {
        val d = st.debts.firstOrNull { it.id == debtId } ?: return
        val rem = remaining(d)
        if (rem > 0.0) {
            d.paid = d.amount
            st.pays.add(Pay(st.nextId++, d.id, d.person, rem, today()))
        }
        bump()
    }
    fun owedToMe(): Double = st.debts.sumOf { if (it.dir == "owes_me") remaining(it) else 0.0 }
    fun iOwe(): Double = st.debts.sumOf { if (it.dir == "i_owe") remaining(it) else 0.0 }
    fun peopleTotals(dir: String): List<Pair<String, Double>> {
        val m = LinkedHashMap<String, Pair<String, Double>>()
        for (d in st.debts) {
            if (d.dir == dir && remaining(d) > 0.004) {
                val key = d.person.lowercase()
                val prev = m[key]
                if (prev == null) m[key] = d.person to remaining(d)
                else m[key] = prev.first to (prev.second + remaining(d))
            }
        }
        return m.values.map { it.first to it.second }
    }

    // ---------- goals ----------
    fun addGoal(name: String, target: Double, deadline: String) {
        st.goals.add(Goal(st.nextId++, name, target, 0.0, deadline))
        bump()
    }
    fun addGoalMoney(id: Long, amount: Double) {
        val g = st.goals.firstOrNull { it.id == id } ?: return
        g.saved += amount
        bump()
    }
    fun withdrawGoalMoney(id: Long, amount: Double): Boolean {
        val g = st.goals.firstOrNull { it.id == id } ?: return false
        if (amount <= 0.0 || amount > g.saved + 0.0001) return false
        g.saved = (g.saved - amount).coerceAtLeast(0.0)
        bump()
        return true
    }
    fun updateGoal(id: Long, name: String, target: Double, deadline: String) {
        val g = st.goals.firstOrNull { it.id == id } ?: return
        g.name = name
        g.target = target
        g.deadline = deadline
        bump()
    }
    fun deleteGoal(id: Long) {
        st.goals.removeAll { it.id == id }
        bump()
    }
    fun goalPerMonth(g: Goal): Double? {
        val dl = daysUntil(g.deadline) ?: return null
        if (dl <= 0) return null
        val rem = g.target - g.saved
        if (rem <= 0.0) return null
        val months = (dl / 30.44).coerceAtLeast(0.5)
        return Math.ceil(rem / months)
    }

    // ---------- recurring bills ----------
    fun addBill(name: String, amount: Double, catId: Long, kind: String, day: Int) {
        st.bills.add(Bill(st.nextId++, name.trim(), amount, catId, kind, day.coerceIn(1, 28), true, ""))
        processRecurringBills()
        bump()
    }
    fun deleteBill(id: Long) {
        st.bills.removeAll { it.id == id }
        bump()
    }
    fun setBillEnabled(id: Long, on: Boolean) {
        val b = st.bills.firstOrNull { it.id == id } ?: return
        b.enabled = on
        if (on) processRecurringBills()
        bump()
    }
    fun postBillNow(id: Long): Boolean {
        val b = st.bills.firstOrNull { it.id == id } ?: return false
        if (b.amount <= 0.0) return false
        val catId = if (cat(b.catId) == null) (st.cats.firstOrNull()?.id ?: -1L) else b.catId
        st.txns.add(Txn(st.nextId++, if (b.kind == "income") "income" else "expense", b.amount, catId, b.name, today()))
        b.lastMonth = monthOf(today())
        bump()
        return true
    }
    fun billNextLabel(b: Bill): String {
        val cal = Calendar.getInstance()
        val mk = String.format(Locale.US, "%04d-%02d", cal.get(Calendar.YEAR), cal.get(Calendar.MONTH) + 1)
        val names = listOf("JAN", "FEB", "MAR", "APR", "MAY", "JUN", "JUL", "AUG", "SEP", "OCT", "NOV", "DEC")
        var m = cal.get(Calendar.MONTH)
        if (b.lastMonth == mk || cal.get(Calendar.DAY_OF_MONTH) > b.day) m = (m + 1) % 12
        return names[m] + " " + b.day
    }
    fun processRecurringBills() {
        if (!st.onboarded || st.bills.isEmpty()) return
        val now = Calendar.getInstance()
        val mk = String.format(Locale.US, "%04d-%02d", now.get(Calendar.YEAR), now.get(Calendar.MONTH) + 1)
        var changed = false
        for (b in st.bills) {
            if (!b.enabled || b.amount <= 0.0 || b.lastMonth == mk) continue
            if (now.get(Calendar.DAY_OF_MONTH) < b.day) continue
            val catId = if (cat(b.catId) == null) (st.cats.firstOrNull()?.id ?: -1L) else b.catId
            st.txns.add(Txn(st.nextId++, if (b.kind == "income") "income" else "expense", b.amount, catId, b.name, today()))
            b.lastMonth = mk
            changed = true
        }
        if (changed) save()
    }

    // ---------- profile and allowance ----------
    fun finishOnboarding(name: String, currency: String, allowance: Double) {
        st.onboarded = true
        st.name = name
        st.currency = currency
        st.monthlyAllowance = allowance
        seedCats()
        if (allowance > 0.0) {
            st.allowanceEnabled = true
            st.allowanceAmount = allowance
            st.allowanceDay = 1
            processRecurring()
        }
        bump()
    }
    fun setProfile(name: String, currency: String, allowance: Double) {
        if (name.isNotBlank()) st.name = name.trim()
        st.currency = currency.trim().uppercase().ifBlank { "EGP" }
        st.monthlyAllowance = allowance
        bump()
    }
    fun setAllowance(amount: Double, day: Int) {
        st.allowanceAmount = amount
        st.allowanceDay = day.coerceIn(1, 28)
        st.allowanceEnabled = amount > 0.0
        processRecurring()
        bump()
    }
    fun addAllowanceNow(): Boolean {
        if (!st.onboarded || st.allowanceAmount <= 0.0) return false
        val now = Calendar.getInstance()
        val mk = String.format(Locale.US, "%04d-%02d", now.get(Calendar.YEAR), now.get(Calendar.MONTH) + 1)
        val incCat = st.cats.firstOrNull { it.income }?.id ?: st.cats.firstOrNull()?.id ?: -1L
        st.txns.add(Txn(st.nextId++, "income", st.allowanceAmount, incCat, "Monthly allowance", today()))
        st.lastAllowanceMonth = mk
        bump()
        return true
    }
    fun nextAllowanceLabel(): String {
        val cal = Calendar.getInstance()
        val names = listOf("JAN", "FEB", "MAR", "APR", "MAY", "JUN", "JUL", "AUG", "SEP", "OCT", "NOV", "DEC")
        val mk = String.format(Locale.US, "%04d-%02d", cal.get(Calendar.YEAR), cal.get(Calendar.MONTH) + 1)
        var m = cal.get(Calendar.MONTH)
        val posted = st.lastAllowanceMonth == mk
        val beforeDay = cal.get(Calendar.DAY_OF_MONTH) < st.allowanceDay
        if (posted || !beforeDay) {
            m += 1
            if (m > 11) m = 0
        }
        return names[m] + " " + st.allowanceDay
    }
    fun setAllowanceEnabled(on: Boolean) {
        st.allowanceEnabled = on
        if (on) processRecurring()
        bump()
    }
    fun processRecurring() {
        if (!st.onboarded || !st.allowanceEnabled || st.allowanceAmount <= 0.0) return
        val now = Calendar.getInstance()
        val mk = String.format(Locale.US, "%04d-%02d", now.get(Calendar.YEAR), now.get(Calendar.MONTH) + 1)
        if (st.lastAllowanceMonth == mk) return
        if (now.get(Calendar.DAY_OF_MONTH) < st.allowanceDay) return
        val incCat = st.cats.firstOrNull { it.income }?.id ?: st.cats.firstOrNull()?.id ?: -1L
        st.txns.add(Txn(st.nextId++, "income", st.allowanceAmount, incCat, "Monthly allowance", today()))
        st.lastAllowanceMonth = mk
        save()
    }
    fun clearAll() {
        st = AppState()
        bump()
    }

    // ---------- backup ----------
    private fun saveDownload(name: String, mime: String, text: String): String {
        return try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                val values = ContentValues()
                values.put(MediaStore.MediaColumns.DISPLAY_NAME, name)
                values.put(MediaStore.MediaColumns.MIME_TYPE, mime)
                values.put(MediaStore.MediaColumns.RELATIVE_PATH, Environment.DIRECTORY_DOWNLOADS + "/Pockets")
                val resolver = appCtx.contentResolver
                try {
                    resolver.delete(
                        MediaStore.Downloads.EXTERNAL_CONTENT_URI,
                        "${MediaStore.MediaColumns.DISPLAY_NAME}=? AND ${MediaStore.MediaColumns.RELATIVE_PATH}=?",
                        arrayOf(name, Environment.DIRECTORY_DOWNLOADS + "/Pockets/")
                    )
                } catch (_: Throwable) {}
                val uri = resolver.insert(MediaStore.Downloads.EXTERNAL_CONTENT_URI, values)
                    ?: return "Could not create the file"
                resolver.openOutputStream(uri)?.use { it.write(text.toByteArray()) }
                "Download/Pockets/$name"
            } else {
                val dir = File(appCtx.getExternalFilesDir(null), "Pockets")
                dir.mkdirs()
                val f = File(dir, name)
                f.writeText(text)
                f.absolutePath
            }
        } catch (e: Exception) {
            "Export failed: ${e.message}"
        }
    }
    fun exportBackup(): String = saveDownload("pockets-backup.json", "application/json", stateJson(st).toString(2))
    fun exportCsv(): String {
        val sb = StringBuilder()
        sb.append("date,type,category,amount,note\n")
        val sorted = st.txns.sortedBy { it.date + String.format(Locale.US, "%06d", it.id) }
        for (t in sorted) {
            val raw = t.note
            val note = if (raw.contains(',') || raw.contains('"') || raw.contains('\n')) "\"" + raw.replace("\"", "\"\"") + "\"" else raw
            sb.append(t.date).append(',').append(t.kind).append(',').append(catLabel(t.catId)).append(',').append(plainNum(t.amount)).append(',').append(note).append('\n')
        }
        return saveDownload("pockets-transactions.csv", "text/csv", sb.toString())
    }

    fun importBackup(): Boolean {
        return try {
            val text = readBackupText() ?: return false
            val j = JSONObject(text)
            if (!j.has("txns") || !j.has("cats")) return false
            st = parseState(j)
            processRecurring()
            processRecurringBills()
            bump()
            true
        } catch (_: Throwable) {
            false
        }
    }

    private fun readBackupText(): String? {
        return try {
            val resolver = appCtx.contentResolver
            val name = "pockets-backup.json"
            val uri = MediaStore.Downloads.EXTERNAL_CONTENT_URI
            val proj = arrayOf(MediaStore.Downloads._ID)
            var found: Uri? = null
            resolver.query(uri, proj, "${MediaStore.MediaColumns.DISPLAY_NAME}=?", arrayOf(name), null)?.use { c ->
                if (c.moveToFirst()) {
                    val id = c.getLong(0)
                    found = ContentUris.withAppendedId(uri, id)
                }
            }
            val u = found ?: return null
            resolver.openInputStream(u)?.use { it.readBytes().toString(Charsets.UTF_8) }
        } catch (_: Throwable) {
            null
        }
    }

    fun summaryText(): String {
        val mk = monthOf(today())
        val sb = StringBuilder()
        sb.append("Pockets summary for ").append(st.name).append("\n")
        sb.append("Balance: ").append(money(balance())).append("\n")
        sb.append("Spent this month: ").append(moneyAbs(spentIn(mk))).append("\n")
        sb.append("Income this month: ").append(moneyAbs(incomeIn(mk))).append("\n")
        sb.append("Owed to me: ").append(moneyAbs(owedToMe())).append(" · I owe: ").append(moneyAbs(iOwe())).append("\n")
        if (st.goals.isNotEmpty()) {
            sb.append("Goals: ")
            sb.append(st.goals.joinToString(", ") { g ->
                val pct = if (g.target > 0) (g.saved / g.target * 100).toInt() else 0
                "${g.name} $pct% (${moneyAbs(g.saved)} of ${moneyAbs(g.target)})"
            })
            sb.append("\n")
        }
        sb.append("Can you help me plan my money?")
        return sb.toString()
    }
}

fun stateJson(s: AppState): JSONObject {
    val j = JSONObject()
    j.put("onboarded", s.onboarded)
    j.put("name", s.name)
    j.put("currency", s.currency)
    j.put("monthlyAllowance", s.monthlyAllowance)
    j.put("nextId", s.nextId)
    j.put("allowanceEnabled", s.allowanceEnabled)
    j.put("allowanceAmount", s.allowanceAmount)
    j.put("allowanceDay", s.allowanceDay)
    j.put("lastAllowanceMonth", s.lastAllowanceMonth)
    val ta = JSONArray()
    for (t in s.txns) {
        val o = JSONObject()
        o.put("id", t.id); o.put("kind", t.kind); o.put("amount", t.amount); o.put("catId", t.catId); o.put("note", t.note); o.put("date", t.date)
        ta.put(o)
    }
    j.put("txns", ta)
    val ca = JSONArray()
    for (c in s.cats) {
        val o = JSONObject()
        o.put("id", c.id); o.put("name", c.name); o.put("emoji", c.emoji); o.put("color", c.color); o.put("budget", c.budget); o.put("income", c.income)
        ca.put(o)
    }
    j.put("cats", ca)
    val da = JSONArray()
    for (d in s.debts) {
        val o = JSONObject()
        o.put("id", d.id); o.put("person", d.person); o.put("dir", d.dir); o.put("amount", d.amount); o.put("paid", d.paid); o.put("note", d.note); o.put("date", d.date)
        da.put(o)
    }
    j.put("debts", da)
    val pa = JSONArray()
    for (p in s.pays) {
        val o = JSONObject()
        o.put("id", p.id); o.put("debtId", p.debtId); o.put("person", p.person); o.put("amount", p.amount); o.put("date", p.date)
        pa.put(o)
    }
    j.put("pays", pa)
    val ga = JSONArray()
    for (g in s.goals) {
        val o = JSONObject()
        o.put("id", g.id); o.put("name", g.name); o.put("target", g.target); o.put("saved", g.saved); o.put("deadline", g.deadline)
        ga.put(o)
    }
    j.put("goals", ga)
    val ba = JSONArray()
    for (b in s.bills) {
        val o = JSONObject()
        o.put("id", b.id); o.put("name", b.name); o.put("amount", b.amount); o.put("catId", b.catId); o.put("kind", b.kind); o.put("day", b.day); o.put("enabled", b.enabled); o.put("lastMonth", b.lastMonth)
        ba.put(o)
    }
    j.put("bills", ba)
    return j
}

fun parseState(j: JSONObject): AppState {
    val s = AppState()
    s.onboarded = j.optBoolean("onboarded", false)
    s.name = j.optString("name", "")
    s.currency = j.optString("currency", "EGP")
    s.monthlyAllowance = j.optDouble("monthlyAllowance", 0.0)
    s.nextId = j.optLong("nextId", 1L)
    s.allowanceEnabled = j.optBoolean("allowanceEnabled", false)
    s.allowanceAmount = j.optDouble("allowanceAmount", 0.0)
    s.allowanceDay = j.optInt("allowanceDay", 1)
    s.lastAllowanceMonth = j.optString("lastAllowanceMonth", "")
    val ta = j.optJSONArray("txns")
    if (ta != null) for (i in 0 until ta.length()) {
        val o = ta.getJSONObject(i)
        s.txns.add(Txn(o.optLong("id"), o.optString("kind", "expense"), o.optDouble("amount", 0.0), o.optLong("catId", -1L), o.optString("note", ""), o.optString("date", today())))
    }
    val ca = j.optJSONArray("cats")
    if (ca != null) for (i in 0 until ca.length()) {
        val o = ca.getJSONObject(i)
        s.cats.add(Cat(o.optLong("id"), o.optString("name", "Other"), o.optString("emoji", "📦"), o.optString("color", "#8CA3BF"), o.optDouble("budget", 0.0), o.optBoolean("income", false)))
    }
    val da = j.optJSONArray("debts")
    if (da != null) for (i in 0 until da.length()) {
        val o = da.getJSONObject(i)
        s.debts.add(Debt(o.optLong("id"), o.optString("person", ""), o.optString("dir", "owes_me"), o.optDouble("amount", 0.0), o.optDouble("paid", 0.0), o.optString("note", ""), o.optString("date", today())))
    }
    val pa = j.optJSONArray("pays")
    if (pa != null) for (i in 0 until pa.length()) {
        val o = pa.getJSONObject(i)
        s.pays.add(Pay(o.optLong("id"), o.optLong("debtId"), o.optString("person", ""), o.optDouble("amount", 0.0), o.optString("date", today())))
    }
    val ga = j.optJSONArray("goals")
    if (ga != null) for (i in 0 until ga.length()) {
        val o = ga.getJSONObject(i)
        s.goals.add(Goal(o.optLong("id"), o.optString("name", ""), o.optDouble("target", 0.0), o.optDouble("saved", 0.0), o.optString("deadline", "")))
    }
    val ba = j.optJSONArray("bills")
    if (ba != null) for (i in 0 until ba.length()) {
        val o = ba.getJSONObject(i)
        s.bills.add(Bill(o.optLong("id"), o.optString("name", ""), o.optDouble("amount", 0.0), o.optLong("catId", -1L), o.optString("kind", "expense"), o.optInt("day", 1), o.optBoolean("enabled", true), o.optString("lastMonth", "")))
    }
    if (s.nextId < 1L) s.nextId = 1L
    return s
}
