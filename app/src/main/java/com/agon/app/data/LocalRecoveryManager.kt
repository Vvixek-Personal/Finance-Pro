package com.agon.app.data

import android.content.Context
import android.util.Base64
import androidx.room.withTransaction
import com.agon.app.ui.CurrencyManager
import java.io.File
import java.security.MessageDigest
import java.util.Locale
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import org.json.JSONArray
import org.json.JSONObject

/** The same versioned archive is used for manual backups, on-device recovery and automatic snapshots. */
@Serializable
internal data class LedgerBackup(
    val formatVersion:Int = 3,
    val schemaVersion:Int = FINANCE_DB_VERSION,
    val createdAt:Long,
    val accounts:List<Account>,
    val expenses:List<Expense>,
    val budgets:List<Budget> = emptyList(),
    val savingsGoals:List<SavingsGoal> = emptyList(),
    val recurringRules:List<RecurringRule> = emptyList(),
    val reminders:List<ReminderEntity> = emptyList(),
    val settings:BackupSettings = BackupSettings()
)

/** Intentionally an allowlist: lock credentials, biometrics, device grants and paths are not portable. */
@Serializable
internal data class BackupSettings(
    val currencyCode:String = "INR",
    val monthlyBudget:Double = 0.0,
    val userName:String? = null,
    val job:String? = null,
    val stats:String? = null,
    val lists:Map<String,Set<String>> = emptyMap(),
    val icons:Map<String,String> = emptyMap(),
    val samples:Map<String,Long> = emptyMap(),
    val language:String? = null,
    val themeMode:String? = null,
    val themeIndex:Int? = null,
    val hue:Float? = null,
)

@Serializable
private data class Envelope(val formatVersion:Int=3,val checksum:String,val payload:String)

data class SnapshotMeta(val fileName:String,val createdAt:Long,val fileSize:Long=0L,val accountsCount:Int=0,val expensesCount:Int=0,val budgetsCount:Int=0,val savingsGoalsCount:Int=0,val remindersCount:Int=0,val isValid:Boolean=true)

object LocalRecoveryManager {
    private val codec=Json { ignoreUnknownKeys=true; encodeDefaults=true }
    private const val CODE_PREFIX="FINANCER_PRO_V3:"
    private val listKeys=listOf("custom_expense_categories","custom_income_categories","custom_goal_categories","custom_tags","deleted_categories","deleted_tags","catalog_Expense","catalog_Income","catalog_Goals","catalog_Tags")
    private val sampleKeys=listOf("sample_bank","sample_reserve","sample_cash")
    private fun dir(ctx:Context)=File(ctx.filesDir,"snapshots").apply {mkdirs()}
    private fun digest(data:String)=MessageDigest.getInstance("SHA-256").digest(data.toByteArray()).joinToString(""){"%02x".format(Locale.US,it)}
    private fun wrap(backup:LedgerBackup):String {
        val text=codec.encodeToString(backup)
        return codec.encodeToString(Envelope(checksum=digest(text),payload=text))
    }
    private fun unwrap(raw:String):LedgerBackup {
        val wrapped=codec.decodeFromString<Envelope>(raw)
        require(digest(wrapped.payload)==wrapped.checksum){"This backup is incomplete or damaged."}
        return codec.decodeFromString<LedgerBackup>(wrapped.payload)
    }
    private suspend fun capture(ctx:Context,db:FinanceDatabase,portable:Boolean):LedgerBackup = db.withTransaction {
        val dao=db.financeDao()
        val prefs=ctx.getSharedPreferences(AppSettingsManager.PREFS_NAME,0)
        val currency=prefs.getString("currency_code",null) ?: "INR"
        val lists=listKeys.filter {prefs.contains(it)}.associateWith {prefs.getStringSet(it,null).orEmpty()}
        val icons=prefs.all.filterKeys {it.startsWith("cat_icon_")}.mapValues{it.value.toString()}
        val sample=if(prefs.getBoolean("sample_data",false))sampleKeys.associateWith{prefs.getLong(it,-1)} else emptyMap()
        val budgetCode = prefs.getString("monthly_budget_currency",currency) ?: currency
        val budget = if (prefs.contains("monthly_budget_minor")) Money.toDouble(Money.convert(prefs.getLong("monthly_budget_minor",0),budgetCode,currency),currency) else prefs.getFloat("monthly_budget",0f).toDouble()
        val cfg=BackupSettings(currencyCode=currency,monthlyBudget=budget,
            userName=prefs.getString("user_name",null),job=prefs.getString("user_job",null),stats=currency,
            lists=lists,icons=icons,samples=sample,language=prefs.getString("language",null),themeMode=prefs.getString("theme_mode",null),
            themeIndex=prefs.getInt("theme_index",0),hue=prefs.getFloat("custom_theme_hue",210f))
        val entries=dao.getExpensesSnapshot();val goals=dao.getSavingsGoalsSnapshot()
        LedgerBackup(createdAt=System.currentTimeMillis(),accounts=dao.getAccountsSnapshot(),expenses=if(portable) entries.map {it.copy(imagePath=null)} else entries,
            budgets=dao.getBudgetsSnapshot(),savingsGoals=if(portable) goals.map {it.copy(imageUri=null)} else goals,
            reminders=dao.getRemindersSnapshot(),recurringRules=dao.getRecurringRulesSnapshot(),settings=cfg)
    }
    fun listSnapshots(context:Context):List<SnapshotMeta> = dir(context).listFiles().orEmpty().filter {it.isFile&&it.extension=="json"}.map { file ->
        try {
            val b=unwrap(file.readText())
            SnapshotMeta(file.name,b.createdAt,file.length(),b.accounts.size,b.expenses.size,b.budgets.size,b.savingsGoals.size,b.reminders.size,b.accounts.isNotEmpty())
        } catch (_:Exception) {SnapshotMeta(file.name,file.lastModified(),file.length(),isValid=false)}
    }.sortedByDescending {it.createdAt}
    suspend fun createSnapshot(context:Context,db:FinanceDatabase):Boolean = withContext(Dispatchers.IO) {
        try {
            val data=capture(context,db,false)
            if(data.accounts.isEmpty())return@withContext true
            val folder=dir(context)
            val file=File.createTempFile("snapshot_${data.createdAt}_",".tmp",folder)
            file.writeText(wrap(data))
            check(file.renameTo(File(folder,file.nameWithoutExtension+".json")))
            folder.listFiles().orEmpty().filter{it.extension=="json"}.sortedByDescending{it.lastModified()}.drop(10).forEach{it.delete()}
            true
        } catch (_:Exception){false}
    }
    fun deleteSnapshot(context:Context,fileName:String):Boolean = File(fileName).name==fileName && File(dir(context),fileName).delete()

    suspend fun portable(context:Context,db:FinanceDatabase,asCode:Boolean=false):String=withContext(Dispatchers.IO) {
        val raw=wrap(capture(context,db,true))
        if(asCode)CODE_PREFIX+Base64.encodeToString(raw.toByteArray(),Base64.NO_WRAP) else raw
    }

    /** The former portable code used final balances as opening balances and omitted the account
     * field on some entries. Reconstruct opening amounts once rather than posting the ledger twice. */
    private fun legacy(root:JSONObject):LedgerBackup {
        require(root.has("accounts") && (root.has("expenses") || root.has("transactions")))
        val previous=root.optJSONObject("settings") ?: JSONObject()
        val code=previous.optString("selectedCurrencyCode","INR")
        val accArray=root.getJSONArray("accounts")
        val accounts=codec.decodeFromString<List<Account>>(accArray.toString())
        require(accounts.isNotEmpty())
        val rows=mutableListOf<Expense>()
        listOf("expenses","transactions").forEach { key ->
            val a=root.optJSONArray(key) ?: JSONArray()
            repeat(a.length()) { i ->
                val raw=a.getJSONObject(i)
                if(!raw.has("currencyCode"))raw.put("currencyCode",code)
                if(!raw.has("category"))raw.put("category","Others")
                val decoded=codec.decodeFromString<Expense>(raw.toString())
                val acct=accounts.firstOrNull{it.id==decoded.accountId} ?: accounts.first()
                val minor=if(raw.has("amountMinor")) decoded.amountMinor else Money.fromDouble(decoded.amount,decoded.currencyCode)
                rows.add(decoded.copy(amountMinor=minor,amount=Money.toDouble(minor,decoded.currencyCode),accountId=acct.id))
            }
        }
        val repaired=accounts.mapIndexed { index, account ->
            if(accArray.getJSONObject(index).has("openingBalanceMinor")) account else {
                val change=rows.filter { it.accountId==account.id }.sumOf { if(it.income) it.converted(account.currencyCode) else -it.converted(account.currencyCode) }
                val opening=Money.subtract(account.balanceMinor,change)
                account.copy(openingBalanceMinor=opening,openingBalance=Money.toDouble(opening,account.currencyCode))
            }
        }
        val rawReminders=root.optJSONArray("reminders") ?: JSONArray()
        val alerts=(0 until rawReminders.length()).mapNotNull { i->
            val item=rawReminders.getJSONObject(i)
            val t=item.optString("dueDate").let{raw->raw.toLongOrNull() ?: runCatching {java.text.SimpleDateFormat("dd/MM/yyyy",Locale.US).parse(raw)?.time}.getOrNull()}
            t?.let{ReminderEntity(text=item.optString("text","Reminder"),dueDate=it,isCompleted=item.optBoolean("isCompleted",false),isEnabled=item.optBoolean("isEnabled",true))}
        }
        val rawBills=root.optJSONArray("bills") ?: JSONArray()
        val rules=codec.decodeFromString<List<RecurringRule>>(root.optJSONArray("recurringRules")?.toString() ?: "[]").toMutableList()
        repeat(rawBills.length()) { i ->
            val item=rawBills.getJSONObject(i)
            val due=runCatching {java.text.SimpleDateFormat("dd/MM/yyyy",Locale.US).parse(item.optString("dueDate"))?.time}.getOrNull() ?: return@repeat
            rules.add(RecurringRule(title=item.optString("title","Bill"),category="Bills",amountMinor=item.optLong("amountMinor",Money.fromDouble(item.optDouble("amount",0.0),code)),frequency="ONCE",startDate=due,nextDueDate=due,currencyCode=code,accountId=accounts.first().id,note="[MANUAL]"))
        }
        val profile=root.optJSONObject("profile")
        return LedgerBackup(createdAt=root.optLong("exportedAt",System.currentTimeMillis()),accounts=repaired,expenses=rows,
            budgets=codec.decodeFromString(root.optJSONArray("budgets")?.toString()?:"[]"), savingsGoals=codec.decodeFromString(root.optJSONArray("savingsGoals")?.toString()?:"[]"),
            recurringRules=rules,reminders=alerts,settings=BackupSettings(currencyCode=code,monthlyBudget=previous.optDouble("monthlyBudget",0.0),stats=previous.optString("statsCurrencyCode",code),userName=profile?.optString("userName"),job=profile?.optString("userJob")))
    }

    internal fun readPortable(input:String):LedgerBackup {
        val text=input.trim()
        require(text.length in 1..24000000)
        val raw=if(text.startsWith("{"))text else String(Base64.decode(text.removePrefix(CODE_PREFIX).removePrefix("AISTUDIO_BACKUP_V1:"),Base64.DEFAULT))
        val obj=JSONObject(raw)
        val data=if(obj.has("payload"))unwrap(raw) else legacy(obj)
        return data.copy(expenses=data.expenses.map {it.copy(imagePath=null)},savingsGoals=data.savingsGoals.map {it.copy(imageUri=null)})
    }

    internal suspend fun restore(context:Context,db:FinanceDatabase,b:LedgerBackup) = withContext(Dispatchers.IO) {
        val codes=CurrencyManager.getRatesMap().keys
        val s=b.settings
        require(b.schemaVersion<=FINANCE_DB_VERSION && s.currencyCode in codes && s.monthlyBudget in 0.0..9.0e12)
        require(b.accounts.isNotEmpty() && b.accounts.all{it.currencyCode in codes && it.name.isNotBlank() && it.id>0})
        require(b.accounts.distinctBy{it.id}.size==b.accounts.size)
        require(b.expenses.all {it.currencyCode in codes && it.amountMinor>=0 && it.date>=0 && it.type in listOf("EXPENSE","INCOME","TRANSFER")})
        require(b.savingsGoals.all {it.currencyCode in codes && it.currentAmountMinor>=0} && b.budgets.all{it.currencyCode in codes})
        require(b.recurringRules.all{it.currencyCode in codes && it.amountMinor>=0 && it.nextDueDate>0})
        val repository=FinanceRepository(db.financeDao(),db)
        check(createSnapshot(context,db)) { "Could not save a safety copy." }
        repository.restoreAllData(b.expenses,b.accounts,b.budgets,b.savingsGoals,b.reminders,b.recurringRules)
        val cur=CurrencyManager.getByCode(s.currencyCode)
        val settings=context.getSharedPreferences(AppSettingsManager.PREFS_NAME,0)
        val edit=settings.edit().remove("monthly_budget").putLong("monthly_budget_minor",Money.fromDouble(s.monthlyBudget,cur.code))
            .putString("monthly_budget_currency",cur.code).putString("currency_code",cur.code).putString("currency_symbol",cur.symbol).putString("currency_name",cur.name)
            .putString("selected_currency_code",cur.code).putString("selected_currency_symbol",cur.symbol).putString("selected_currency_name",cur.name)
            .putString("stats_currency_code",cur.code).putString("stats_currency_symbol",cur.symbol).putString("stats_currency_name",cur.name)
            .putBoolean("sample_data",s.samples.isNotEmpty())
        for(k in sampleKeys) edit.putLong(k,s.samples[k]?:-1L)
        if(b.formatVersion>=3) {
            for(k in listKeys) edit.putStringSet(k,s.lists[k])
            settings.all.keys.filter{it.startsWith("cat_icon_")}.forEach {edit.remove(it)}
            s.icons.filterKeys {it.startsWith("cat_icon_")}.forEach{(k,v)->edit.putString(k,v)}
            edit.putString("user_name",s.userName).putString("user_job",s.job)
            s.language?.let {edit.putString("language",it)}
            s.themeMode?.let {edit.putString("theme_mode",it)}
            s.themeIndex?.let {edit.putInt("theme_index",it.coerceIn(0,15))}
            s.hue?.let {edit.putFloat("custom_theme_hue",it.coerceIn(0f,360f))}
        }
        edit.apply()
    }
    suspend fun restoreSnapshot(context:Context,db:FinanceDatabase,fileName:String,allowUnverifiedLegacy:Boolean=false,onCurrencyRestored:(String,String,String,Double)->Unit):Boolean=withContext(Dispatchers.IO) {
        try {
            require(fileName==File(fileName).name)
            val text=File(dir(context),fileName).readText()
            val data=if(allowUnverifiedLegacy && !JSONObject(text).has("payload")) legacy(JSONObject(text)) else unwrap(text)
            restore(context,db,data)
            val c=CurrencyManager.getByCode(data.settings.currencyCode)
            onCurrencyRestored(c.code,c.symbol,c.name,data.settings.monthlyBudget)
            true
        }catch(_:Exception){false}
    }
}
