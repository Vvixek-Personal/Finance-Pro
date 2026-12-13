package com.agon.app.data

import android.content.Context
import androidx.room.withTransaction
import com.agon.app.api.ExchangeRateClient
import com.agon.app.ui.CurrencyManager
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale

fun Long.midnight(): Long = Calendar.getInstance().apply {
    timeInMillis = this@midnight
    set(Calendar.HOUR_OF_DAY, 0); set(Calendar.MINUTE, 0); set(Calendar.SECOND, 0); set(Calendar.MILLISECOND, 0)
}.timeInMillis
fun Long.shift(days: Int = 0, months: Int = 0): Long = Calendar.getInstance().apply {
    timeInMillis = this@shift
    add(Calendar.MONTH, months); add(Calendar.DAY_OF_MONTH, days)
}.timeInMillis
fun Long.monthStart(): Long = Calendar.getInstance().apply {
    timeInMillis = this@monthStart.midnight(); set(Calendar.DAY_OF_MONTH, 1)
}.timeInMillis
fun Long.label(pattern: String, locale: Locale = Locale.getDefault()) = SimpleDateFormat(pattern, locale).format(Date(this))
val Expense.income get() = type == "INCOME" || kind == "TRANSFER_IN" || kind == "SAVINGS_RELEASE"
val Expense.transfer get() = kind.startsWith("TRANSFER") || type == "TRANSFER" || category.equals("Transfer", true)
val Expense.saving get() = kind.startsWith("SAVINGS") || category == "Locked Savings" || category == "Goal Withdrawal"
val Expense.external get() = !transfer && !saving
val Expense.displayTitle get() = note?.lineSequence()?.firstOrNull()?.substringBefore(" #")?.trim()?.takeIf { it.isNotBlank() && !it.startsWith("#") } ?: category
fun Expense.converted(code: String) = Money.convertOrNull(amountMinor, currencyCode, code) ?: 0L
fun Account.converted(code: String) = Money.convertOrNull(balanceMinor, currencyCode, code) ?: 0L

// Non-destructive projections: a currency preference never rewrites the ledger.
internal fun Expense.displayedIn(code: String): Expense {
    if (currencyCode == code) return this
    val value = converted(code)
    return copy(amountMinor = value, amount = Money.toDouble(value, code), currencyCode = code,
        originalAmountMinor = originalAmountMinor ?: amountMinor, originalCurrencyCode = originalCurrencyCode ?: currencyCode)
}

internal fun SavingsGoal.displayedIn(code: String): SavingsGoal {
    if (currencyCode == code) return this
    val target = Money.convert(targetAmountMinor, currencyCode, code)
    val current = Money.convert(currentAmountMinor, currencyCode, code)
    val contribution = Money.convert(contributionAmountMinor, currencyCode, code)
    return copy(currencyCode = code, targetAmountMinor = target, targetAmount = Money.toDouble(target, code),
        currentAmountMinor = current, currentAmount = Money.toDouble(current, code),
        contributionAmountMinor = contribution, contributionAmount = Money.toDouble(contribution, code))
}

// Convert each posting once so an INR entry in an older USD account still changes the visible balance by the exact paise entered.
internal fun List<Account>.displayedIn(code: String, entries: List<Expense>): List<Account> {
    if (all { it.currencyCode == code }) return this
    val changes = mutableMapOf<Long, Long>()
    for (entry in entries) {
        val amount = entry.converted(code)
        changes[entry.accountId] = (changes[entry.accountId] ?: 0L) + if (entry.income) amount else -amount
    }
    return map { account ->
        if (account.currencyCode == code) account else {
            val start = Money.convert(account.openingBalanceMinor, account.currencyCode, code)
            val total = start + (changes[account.id] ?: 0L)
            account.copy(currencyCode = code, openingBalanceMinor = start, openingBalance = Money.toDouble(start, code),
                balanceMinor = total, balance = Money.toDouble(total, code))
        }
    }
}

suspend fun openFinanceFile(context: Context): FinanceRepository {
    val settings = context.getSharedPreferences(AppSettingsManager.PREFS_NAME, Context.MODE_PRIVATE)
    ExchangeRateClient.load(settings)
    val fresh = !context.getDatabasePath(DATABASE_NAME).exists() && !settings.contains("user_name") && !settings.contains("currency_code")
    val db = FinanceDatabase.getDatabase(context)
    val repo = FinanceRepository(db.financeDao(), db)
    db.withTransaction {
        if (fresh && repo.getAccountsSnapshot().isEmpty()) {
            val now = System.currentTimeMillis()
            val today = now.midnight()
            val currency = "INR"
            val unit = CurrencyManager.getByCode(currency)
            val main = repo.insertAccount(Account(name = "Checking", currencyCode = currency))
            val cash = repo.insertAccount(Account(name = "Cash", type = "CASH", currencyCode = currency, openingBalanceMinor = 65000))
            val reserve = repo.insertAccount(Account(name = "Savings", type = "SAVINGS", currencyCode = currency, openingBalanceMinor = 546000))
            var serial = 0L
            suspend fun row(days: Int, value: Long, title: String, category: String, income: Boolean = false, account: Long = main) {
                serial++
                val stamp = if (days == 0) maxOf(today, now - serial * 900000L) else today.shift(-days) + (18 - (serial % 8)) * 3600000L
                repo.dao.insertExpense(Expense(id = -serial, amount = Money.toDouble(value,currency), amountMinor = value,
                    category = category, date = stamp, note = title, type = if(income) "INCOME" else "EXPENSE", currencyCode = currency, accountId = account))
            }
            row(0, 650, "Starbucks", "Food", account = cash)
            row(0, 85000, "PayPal", "Freelance", true)
            row(0, 12900, "Apple Store", "Shopping")
            row(1, 1099, "Spotify Premium", "Subscriptions")
            row(1, 2240, "Uber", "Transport")
            row(1, 4595, "Fresh Market", "Groceries", account = cash)
            row(2, 3180, "Bistro 22", "Food")
            row(3, 9899, "Nike", "Shopping")
            row(3, 1549, "Netflix", "Entertainment")
            row(4, 4690, "Whole Foods", "Groceries")
            row(5, 7435, "Electricity", "Utilities")
            row(6, 1650, "Lunch", "Food", account = cash)
            row(7, 1600, "Figma", "Subscriptions")
            row(8, 10500, "Train tickets", "Travel")
            row(9, 36800, "Airbnb", "Travel")
            row(10, 2880, "Pharmacy", "Health")
            row(11, 2250, "Uber", "Transport")
            row(12, 2900, "Gym", "Health")
            row(13, 940, "Bakery", "Food")
            val payday = minOf(9, today.label("d",Locale.US).toInt() - 1)
            row(payday, 540000, "Monthly salary", "Salary", true)
            for (month in 0..5) {
                val d = 16 + month * 30
                row(d, 124000, "Apartment rent", "Rent")
                row(d + 1, 799, "Google One", "Subscriptions")
                row(d + 3, 15400L + month * 873, "Groceries", "Groceries")
                row(d + 6, 10550L + month * 442, "City rail", "Transport")
                row(d + 9, 6500L + month * 853, "Dinner", "Food")
                row(d + 12, 28300L + month * 652, "Weekend trip", "Travel")
                row(d + 14, 276000L + month * 1800, "Studio payroll", "Salary", true)
            }
            repo.syncAllAccountBalances()
            val bank = repo.getAccountById(main)!!
            val opening = 2485060L - repo.getAccountsSnapshot().sumOf { it.balanceMinor }
            repo.updateAccount(bank.copy(openingBalanceMinor = opening))
            repo.syncAccountBalance(main)
            listOf("Food" to 48000L, "Shopping" to 60000L, "Groceries" to 35000L, "Transport" to 24000L).forEachIndexed { i, (name,limit) ->
                repo.insertBudget(Budget(id = -1L-i, category = name, amountLimitMinor = limit, monthYear = today.label("MM-yyyy", Locale.US), currencyCode = currency))
            }
            repo.insertSavingsGoal(SavingsGoal(id = -1, name = "Japan trip", category = "Travel", targetAmountMinor = 350000, currentAmountMinor = 185000, targetDate = today.shift(months = 6), iconTag = "✈️", currencyCode = currency))
            repo.insertSavingsGoal(SavingsGoal(id = -2, name = "New laptop", category = "Electronics", targetAmountMinor = 210000, currentAmountMinor = 78000, targetDate = today.shift(months = 9), iconTag = "💻", currencyCode = currency))
            listOf("Home internet" to 5999L, "Electricity" to 7450L).forEachIndexed { i, (name,amt) ->
                val due = today.shift(days = 2 + i * 5) + 36000000
                repo.insertRecurringRule(RecurringRule(id = -1L-i, title = name, amountMinor = amt, category = "Bills", frequency = "MONTHLY", startDate = due, nextDueDate = due, currencyCode = currency, accountId = main, note = "[MANUAL]"))
            }
            settings.edit().putBoolean("sample_data", true).putString("currency_code", currency).putString("selected_currency_code",currency)
                .putString("currency_symbol",unit.symbol).putString("selected_currency_symbol",unit.symbol).putString("currency_name",unit.name).putString("selected_currency_name",unit.name)
                .putString("theme_mode","light").putString("streak_celebration","MILESTONES").putBoolean("is_gst_enabled",false).putBoolean("is_monthly_safe_enabled",false)
                .putLong("monthly_budget_minor",300000).putString("monthly_budget_currency",currency).putLong("sample_bank", main).putLong("sample_cash", cash).putLong("sample_reserve", reserve).commit()
        } else if (repo.getAccountsSnapshot().isEmpty()) repo.ensureDefaultAccountCreated(settings.getString("currency_code",null) ?: "INR")
    }
    return repo
}

/** Example rows use reserved negative IDs, so removal never deletes an entry the user added. */
suspend fun FinanceRepository.removeExamples(context: Context) {
    val prefs = context.getSharedPreferences(AppSettingsManager.PREFS_NAME,Context.MODE_PRIVATE)
    if (!prefs.getBoolean("sample_data", false)) return
    database.withTransaction {
        dao.getExpensesSnapshot().filter { it.id < 0L }.forEach { dao.deleteExpense(it) }
        dao.getBudgetsSnapshot().filter { it.id < 0L }.forEach { dao.deleteBudget(it) }
        dao.getSavingsGoalsSnapshot().filter { it.id < 0L }.forEach { dao.deleteSavingsGoal(it) }
        dao.getRecurringRulesSnapshot().filter { it.id < 0L }.forEach { dao.deleteRecurringRule(it) }
        for (key in listOf("sample_bank", "sample_cash", "sample_reserve")) {
            val acc = getAccountById(prefs.getLong(key, -1)) ?: continue
            dao.updateAccount(acc.copy(openingBalance = 0.0, openingBalanceMinor = 0))
        }
        syncAllAccountBalances()
    }
    prefs.edit().remove("sample_data").apply()
}
