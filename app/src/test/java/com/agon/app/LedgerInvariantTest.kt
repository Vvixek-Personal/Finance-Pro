package com.agon.app

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.agon.app.data.*
import com.agon.app.ui.realIncomeMinor
import com.agon.app.ui.realExpenseMinor
import kotlinx.coroutines.runBlocking
import org.junit.*
import org.junit.Assert.*
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.util.Calendar
import java.util.Locale

@RunWith(RobolectricTestRunner::class)
@Config(sdk=[35])
class LedgerInvariantTest {
    private val context: Context = ApplicationProvider.getApplicationContext()
    private lateinit var db: FinanceDatabase
    private lateinit var repo: FinanceRepository
    private lateinit var dao: FinanceDao

    @Before fun open() {
        db=Room.inMemoryDatabaseBuilder(context,FinanceDatabase::class.java).allowMainThreadQueries().build()
        dao=db.financeDao()
        repo=FinanceRepository(dao,db)
    }
    @After fun close(){ db.close() }
    @Test fun contributionsAndTransfersConserveNetWorth() = runBlocking {
        val a=repo.insertAccount(Account(name="Current",currencyCode="USD",openingBalanceMinor=40000))
        val b=repo.insertAccount(Account(name="Cash",currencyCode="USD"))
        val goal=repo.insertSavingsGoal(SavingsGoal(name="Travel",targetAmountMinor=40000,currencyCode="USD"))
        repo.transferBetweenAccounts(a,b,75.45,1000,null,"USD")
        repo.moveSavings(goal,b,7025)
        repo.moveSavings(goal,a,-25)
        val rows=dao.getExpensesSnapshot()
        val feed=com.agon.app.ui.ActivityHistory(rows,dao.getAccountsSnapshot(),dao.getSavingsGoalsSnapshot())
        assertEquals(3,feed.rows.size)
        val transfer=feed.rows.single { it.transfer }
        assertEquals("Current → Cash",feed[transfer]?.title)
        assertEquals(b,feed[transfer]?.destinationId)
        assertEquals("Cash → Travel",feed[rows.single {it.kind=="SAVINGS_LOCK"}]?.title)
        assertEquals("Travel → Current",feed[rows.single {it.kind=="SAVINGS_RELEASE"}]?.title)
        assertEquals(0L,rows.realIncomeMinor("USD"))
        assertEquals(0L,rows.realExpenseMinor("USD"))
        assertEquals(40000L,repo.getAccountById(a)!!.openingBalanceMinor)
        assertEquals(520L,repo.getAccountById(b)!!.balanceMinor)
        assertEquals(7000L,dao.getGoal(goal)!!.currentAmountMinor)
        assertEquals(40000L,repo.getAccountsSnapshot().sumOf{it.balanceMinor}+dao.getGoal(goal)!!.currentAmountMinor)
        assertTrue(runCatching{repo.moveSavings(goal,b,900)}.isFailure)
        assertEquals(4,dao.getExpensesSnapshot().size)
    }
    @Test fun recurringTransactionsAreIdempotentAndMonthEndRecovers() = runBlocking {
        val first=Calendar.getInstance().apply{clear();set(2026,Calendar.JANUARY,31)}.timeInMillis
        val a=repo.insertAccount(Account(name="Primary",openingBalanceMinor=10000))
        val rule=RecurringRule(title="Plan",category="Bills",amountMinor=1550,frequency="MONTHLY",accountId=a,startDate=first,nextDueDate=first)
        val feb=RecurringProcessor.next(rule,first)!!
        assertEquals("2026-02-28",feb.label("yyyy-MM-dd",Locale.US))
        assertEquals("2026-03-31",RecurringProcessor.next(rule,feb)!!.label("yyyy-MM-dd",Locale.US))
        val id=repo.insertRecurringRule(rule.copy(frequency="ONCE",nextDueDate=System.currentTimeMillis()-5000L))
        repeat(2){ RecurringProcessor.post(repo,id,false) }
        assertFalse(dao.getRecurringRuleById(id)!!.isActive)
        assertEquals(8450L,dao.getAccountById(a)!!.balanceMinor)
        assertEquals(1,dao.getExpensesSnapshot().size)
        val manual=repo.insertRecurringRule(rule.copy(frequency="ONCE",note="[MANUAL]"))
        RecurringProcessor.post(repo,manual,false)
        assertEquals(1,dao.getExpensesSnapshot().size)
        RecurringProcessor.post(repo,manual,true)
        assertEquals(6900L,dao.getAccountById(a)!!.balanceMinor)
    }
    @Test fun limitsSurvivePreferenceChangesAndRestart() {
        val prefs=context.getSharedPreferences(AppSettingsManager.PREFS_NAME,Context.MODE_PRIVATE)
        prefs.edit().clear().commit()
        AppSettingsManager.resetInstanceForTesting()
        val settings=AppSettingsManager.getInstance(context)
        settings.dispatch(AppSettingsIntent.UpdateMonthlyBudget(4999.95))
        settings.dispatch(AppSettingsIntent.UpdateCurrency("USD","$","US Dollar"))
        settings.dispatch(AppSettingsIntent.UpdateCurrency("INR","₹","Indian Rupee"))
        assertEquals(4999.95,settings.state.value.monthlyBudget,0.00001)
        settings.dispatch(AppSettingsIntent.UpdateThemeMode("dark"))
        AppSettingsManager.resetInstanceForTesting()
        assertEquals(4999.95,AppSettingsManager.getInstance(context).state.value.monthlyBudget,0.00001)
        AppSettingsManager.resetInstanceForTesting()
    }
    @Test fun indianInputAndMixedLedgerProjection() = runBlocking {
        val id = repo.insertAccount(Account(name="Checking", currencyCode="USD", openingBalanceMinor=10000L))
        val goalId = repo.insertSavingsGoal(SavingsGoal(name="Trip",currencyCode="USD",targetAmountMinor=10000L))
        val paid = Money.parse("₹१,०००.०५", "INR",Locale.US)!!
        assertEquals(100005L,paid)
        repo.insertExpense(Expense(accountId=id,amountMinor=paid,category="Food",currencyCode="INR",date=1L))
        repo.moveSavings(goalId,id,26L,"INR")
        val display = dao.getAccountsSnapshot().displayedIn("INR",dao.getExpensesSnapshot()).single()
        assertEquals(Money.convert(10000L,"USD","INR") - paid - 26L,display.balanceMinor)
        assertEquals(26L,dao.getGoal(goalId)!!.currentAmountMinor)
        assertEquals("USD",dao.getAccountById(id)!!.currencyCode)
        val prefs = context.getSharedPreferences(AppSettingsManager.PREFS_NAME,0)
        prefs.edit().clear().putString("currency_code","INR").putString("stats_currency_code","USD").putString("currency_symbol","$").commit()
        AppSettingsManager.resetInstanceForTesting()
        assertEquals("₹",AppSettingsManager.getInstance(context).state.value.currencySymbol)
        AppSettingsManager.resetInstanceForTesting()
    }
    @Test fun malformedAndOutOfRangeValuesAreRejected() {
        assertNull(Money.parse("1,2,34", "USD",Locale.US))
        assertNull(Money.parse("30oops12", "USD",Locale.US))
        assertNull(Money.parse("9999999999999999999999999", "USD",Locale.US))
        assertNull(Money.parse("1.234", "USD",Locale.US))
        assertEquals(1234L,Money.parse("1.234","KWD",Locale.GERMANY))
        assertEquals(1234L,Money.parse("1,234","KWD",Locale.US))
        assertEquals("92233720368547758.07",Money.formatPlain(Long.MAX_VALUE,"USD"))
    }
}
