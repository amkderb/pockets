package com.ace.pockets

data class Txn(var id: Long, var kind: String, var amount: Double, var catId: Long, var note: String, var date: String)
data class Cat(var id: Long, var name: String, var emoji: String, var color: String, var budget: Double, var income: Boolean)
data class Debt(var id: Long, var person: String, var dir: String, var amount: Double, var paid: Double, var note: String, var date: String)
data class Pay(var id: Long, var debtId: Long, var person: String, var amount: Double, var date: String)
data class Goal(var id: Long, var name: String, var target: Double, var saved: Double, var deadline: String)
data class Bill(var id: Long, var name: String, var amount: Double, var catId: Long, var kind: String, var day: Int, var enabled: Boolean, var lastMonth: String)

class AppState {
    var onboarded: Boolean = false
    var name: String = ""
    var currency: String = "EGP"
    var monthlyAllowance: Double = 0.0
    var txns: MutableList<Txn> = mutableListOf()
    var cats: MutableList<Cat> = mutableListOf()
    var debts: MutableList<Debt> = mutableListOf()
    var pays: MutableList<Pay> = mutableListOf()
    var goals: MutableList<Goal> = mutableListOf()
    var bills: MutableList<Bill> = mutableListOf()
    var nextId: Long = 1L
    var allowanceEnabled: Boolean = false
    var allowanceAmount: Double = 0.0
    var allowanceDay: Int = 1
    var lastAllowanceMonth: String = ""
}
