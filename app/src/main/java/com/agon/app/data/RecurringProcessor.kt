package com.agon.app.data

import android.content.Context
import androidx.room.withTransaction
import com.agon.app.ui.RecurringBillReminderScheduler
import java.util.Calendar

object RecurringProcessor {
    private val endPattern = Regex("\\[END:(\\d+)\\]")
    private fun end(rule: RecurringRule) = rule.note?.let { endPattern.find(it)?.groupValues?.get(1)?.toLongOrNull() } ?: Long.MAX_VALUE
    fun next(rule: RecurringRule, from: Long): Long? {
        val cal = Calendar.getInstance().apply { timeInMillis = from }
        val start = Calendar.getInstance().apply { timeInMillis = rule.startDate }
        when (rule.frequency) {
            "DAILY" -> cal.add(Calendar.DAY_OF_YEAR,1)
            "WEEKLY" -> cal.add(Calendar.WEEK_OF_YEAR,1)
            "MONTHLY", "YEARLY" -> {
                cal.set(Calendar.DAY_OF_MONTH,1)
                cal.add(Calendar.MONTH, if (rule.frequency == "MONTHLY") 1 else 12)
                cal.set(Calendar.DAY_OF_MONTH,minOf(start.get(Calendar.DAY_OF_MONTH),cal.getActualMaximum(Calendar.DAY_OF_MONTH)))
            }
            else -> return null
        }
        return cal.timeInMillis.takeIf { it > from && it <= end(rule) }
    }
    fun occurrencesBetween(rule: RecurringRule, startTime: Long, endTime: Long): List<Long> = buildList {
        var t = rule.startDate
        while (t <= minOf(endTime,end(rule))) {
            if (t >= startTime) add(t.midnight())
            t = next(rule,t) ?: break
        }
    }
    suspend fun post(repo: FinanceRepository, id: Long, manual: Boolean): RecurringRule? = repo.database.withTransaction {
        val rule = repo.getRecurringRuleById(id) ?: return@withTransaction null
        if (!rule.isActive || (rule.note?.contains("[MANUAL]") == true && !manual)) return@withTransaction null
        val now = System.currentTimeMillis()
        val account = repo.getAccountById(rule.accountId) ?: repo.getAccountsSnapshot().firstOrNull() ?: return@withTransaction null
        var updated = rule.copy(accountId = account.id)
        if (updated.nextDueDate > end(rule)) updated = updated.copy(isActive = false)
        var count = 0
        while (updated.isActive && (manual || updated.nextDueDate <= now) && count++ < 512) {
            val date = if (manual) now else updated.nextDueDate
            if (!repo.dao.recurringExpenseExists(id, date)) {
                val income = rule.note?.contains("[TYPE:INCOME]") == true || (rule.note?.contains("[TYPE:EXPENSE]") != true && rule.category in listOf("Salary","Income","Bonus","Investment"))
                repo.dao.insertExpense(Expense(amount = Money.toDouble(rule.amountMinor,rule.currencyCode), amountMinor = rule.amountMinor, category = rule.category,
                    date = date, note = rule.title, type = if(income) "INCOME" else "EXPENSE", currencyCode = rule.currencyCode,
                    accountId = account.id, kind = "RECURRING", recurringRuleId = id))
            }
            val time = next(rule,updated.nextDueDate)
            updated = updated.copy(nextDueDate = time ?: updated.nextDueDate, isActive = time != null)
            if (manual) break
        }
        repo.updateRecurringRule(updated)
        repo.syncAccountBalance(account.id)
        updated
    }
    suspend fun processRecurringRules(context: Context, db: FinanceDatabase) {
        val repo = FinanceRepository(db.financeDao(),db)
        val now = System.currentTimeMillis()
        repo.dao.getRecurringRulesSnapshot().filter { it.isActive && it.nextDueDate <= now && it.note?.contains("[MANUAL]") != true }.forEach { rule ->
            val saved = post(repo, rule.id, false) ?: return@forEach
            if (saved.isActive) RecurringBillReminderScheduler.scheduleForRule(context, saved)
            else RecurringBillReminderScheduler.cancelForRule(context, saved.id)
        }
    }
}
