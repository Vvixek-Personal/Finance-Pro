package com.agon.app.ui

import android.app.Application
import android.content.Context
import android.net.Uri
import android.os.SystemClock
import android.util.Log
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import androidx.room.withTransaction
import androidx.work.WorkManager
import com.agon.app.api.ExchangeRateClient
import com.agon.app.data.*
import com.agon.app.ui.health.FinancialHealthCalculator
import com.agon.app.ui.insights.*
import com.agon.app.ui.theme.*
import kotlinx.coroutines.*
import kotlinx.coroutines.flow.*
import java.io.File
import java.util.Locale
import kotlin.math.abs

private const val KEY_STREAK_DAYS = "streak_checkin_days"
private const val KEY_STREAK_CELEBRATED_DAY = "streak_celebrated_day"
private const val KEY_DISMISSED_INSIGHTS = "dismissed_insights"
private const val KEY_DISMISSED_INSIGHTS_DAY = "dismissed_insights_day"

/** One Room subscription per table, and one source of truth for each preference. */
class FinanceViewModel(private val app:Application,internal val repository:FinanceRepository):AndroidViewModel(app) {
    val appSettingsManager=AppSettingsManager.getInstance(app)
    private val prefs=app.getSharedPreferences(AppSettingsManager.PREFS_NAME,Context.MODE_PRIVATE)
    private val settings=appSettingsManager.state
    private val config get()=settings.value
    private fun <T> Flow<List<T>>.sharedRows() = stateIn(viewModelScope,SharingStarted.WhileSubscribed(5000),emptyList())
    val lastExchangeRateUpdate=MutableStateFlow(prefs.getString("last_exchange_rate_update",null)?:"Not updated")
    private val displayCode = combine(settings.map { it.currencyCode }.distinctUntilChanged(), lastExchangeRateUpdate) { code, _ -> code }
    val expenses = combine(repository.allExpenses, displayCode) { rows, code ->
        if (rows.all { it.currencyCode == code }) rows else rows.map { it.displayedIn(code) }
    }.flowOn(Dispatchers.Default).sharedRows()
    val accounts = combine(repository.allAccounts, expenses, displayCode) { rows, entries, code ->
        rows.displayedIn(code, entries)
    }.flowOn(Dispatchers.Default).sharedRows()
    val budgets=repository.allBudgets.sharedRows()
    val savingsGoals = combine(repository.allSavingsGoals, displayCode) { rows, code ->
        rows.map { it.displayedIn(code) }
    }.flowOn(Dispatchers.Default).sharedRows()
    val reminders=repository.allReminders.sharedRows()
    val recurringRules = combine(repository.allRecurringRules, displayCode) { rows, code ->
        rows.map { rule -> if (rule.currencyCode == code) rule else rule.copy(
            currencyCode = code, amountMinor = Money.convert(rule.amountMinor, rule.currencyCode, code)) }
    }.flowOn(Dispatchers.Default).sharedRows()
    private fun <T> select(get:(AppSettingsState)->T) = settings.map(get).distinctUntilChanged().stateIn(viewModelScope,SharingStarted.Eagerly,get(config))
    fun dispatch(event:AppSettingsIntent) = appSettingsManager.dispatch(event)
    val selectedLanguage=select{it.language}
    val selectedCurrencyCode=select{it.currencyCode}
    val selectedCurrencySymbol=select{it.currencySymbol}
    val selectedCurrencyName=select{it.currencyName}
    val monthlyBudget=select{it.monthlyBudget}
    val screenshotProtection=select{it.screenshotProtection}
    val defaultTxType=select{it.defaultTxType}
    val confirmTxDelete=select{it.confirmTxDelete}
    val firstDayOfWeek=select{it.firstDayOfWeek}
    val dateFormat=select{it.dateFormat}
    val showDashboardStreak=select{it.showDashboardStreak}
    val streakCelebration=select{it.streakCelebration}
    val streakFreezesEnabled=select{it.streakFreezesEnabled}
    val streakRule=select{it.streakRule}
    val insightsOnDashboard=select{it.insightsOnDashboard}
    val insightSensitivity=select{InsightSensitivity.fromString(it.insightSensitivity)}
    val toastMessage=MutableStateFlow<String?>(null)
    val appLoadingMessage=MutableStateFlow<String?>(null)
    val pendingShortcutAction=MutableStateFlow<String?>(null)
    val privacyRevealOverride=MutableStateFlow(false)
    val isAppLocked=MutableStateFlow(!config.appPin.isNullOrBlank() || config.biometricEnabled)
    val isUpdatingExchangeRates=MutableStateFlow(false)
    val isAutoExchangeRateUpdateEnabled=MutableStateFlow(prefs.getBoolean("is_auto_exchange_rate_update",false))
    val revision=MutableStateFlow(0)
    val showCelebration=MutableStateFlow(false)
    val userName=MutableStateFlow(prefs.getString("user_name",null)?.takeIf { it.isNotBlank() })
    val userJob=MutableStateFlow(prefs.getString("user_job",null).orEmpty())
    val userDob=MutableStateFlow(prefs.getString("user_dob",null).orEmpty())
    val userGender=MutableStateFlow(prefs.getString("user_gender",null).orEmpty())
    val userMonthlyIncome=MutableStateFlow(prefs.getString("user_monthly_income",null).orEmpty())
    val userProfileImageUri=MutableStateFlow(prefs.getString("user_profile_image_uri",null))
    val lastUsedExpenseCategory=MutableStateFlow(prefs.getString("last_used_expense_category",null))
    val lastUsedIncomeCategory=MutableStateFlow(prefs.getString("last_used_income_category",null))
    val budgetIncludeRecurringBills=MutableStateFlow(prefs.getBoolean("budget_include_recurring_bills",true))
    val showCategoryInTransactionList=MutableStateFlow(prefs.getBoolean("show_category_in_transaction_list",true))
    val billShowUpcomingDashboard=MutableStateFlow(prefs.getBoolean("bill_show_upcoming_dashboard",true))
    val billUpcomingDays=MutableStateFlow(prefs.getString("bill_upcoming_days",null)?.substringBefore(' ')?.toIntOrNull() ?: 7)
    val billFrequency=MutableStateFlow(prefs.getString("bill_default_recurrence",null)?.uppercase() ?: "ONCE")
    val billCategory=MutableStateFlow(prefs.getString("bill_default_category",null)?:"Bills")
    val billSort=MutableStateFlow(prefs.getInt("bill_sort",0))
    private val defaults = mapOf(
        "Expense" to listOf("Food","Shopping","Transport","Groceries","Bills","Entertainment","Health","Rent","Travel","Utilities","Home","Education","Subscriptions","Others"),
        "Income" to listOf("Salary","Freelance","Investments","Gifts","Others"),
        "Goals" to listOf("Saving","Investment","Travel","Electronics","Vehicle","Education","Emergency"),
        "Tags" to listOf("Personal","Work","Urgent","Vacation","Health","Family","Business"))
    private fun catalog(type:String):List<String> {
        val old=mapOf("Expense" to "custom_expense_categories","Income" to "custom_income_categories","Goals" to "custom_goal_categories","Tags" to "custom_tags")
        val deleted=prefs.getStringSet(if(type=="Tags") "deleted_tags" else "deleted_categories",emptySet()).orEmpty()
        val names=prefs.getStringSet("catalog_$type",null) ?: ((defaults.getValue(type)+prefs.getStringSet(old.getValue(type),emptySet()).orEmpty()).toSet()-deleted)
        return (defaults.getValue(type).filter{it in names} + (names-defaults.getValue(type).toSet()).sorted()).ifEmpty{defaults.getValue(type)}
    }
    private fun icons() = prefs.all.filterKeys {it.startsWith("cat_icon_")}.mapKeys {it.key.removePrefix("cat_icon_")}.mapValues{it.value.toString()}
    val categoryIcons=MutableStateFlow(icons())
    val expenseCategories=MutableStateFlow(catalog("Expense"))
    val incomeCategories=MutableStateFlow(catalog("Income"))
    val goalCategories=MutableStateFlow(catalog("Goals"))
    val allTags=MutableStateFlow(catalog("Tags"))
    fun names(type:String)=when(type){"Goals"->goalCategories;"Income"->incomeCategories;"Tags"->allTags;else->expenseCategories}
    fun saveName(type:String,old:String?,replacement:String?,icon:String?=null) {
        val flow=names(type)
        val value=replacement?.trim()?.removePrefix("#")?.takeIf {it.isNotBlank()}
        val set=(flow.value-old.orEmpty()).toMutableList()
        if(value!=null && set.none{it.equals(value,true)})set.add(value)
        if(set.isEmpty()){toastMessage.value="Keep at least one category.";return}
        val edit=prefs.edit().putStringSet("catalog_$type",set.toSet())
        if(icon!=null && value!=null)edit.putString("cat_icon_$value",icon)
        edit.apply()
        flow.value=catalog(type);categoryIcons.value=icons()
        if(old!=null && value!=null && value!=old) asyncChange("Name updated") {
            repository.database.withTransaction {
                val dao=repository.dao
                if(type=="Goals") dao.getSavingsGoalsSnapshot().filter{it.category==old}.forEach{dao.updateSavingsGoal(it.copy(category=value))}
                else {
                    val tag=Regex("#${Regex.escape(old)}(?![\\p{L}\\p{N}_])")
                    dao.getExpensesSnapshot().forEach {tx->
                        if(type=="Tags" && tx.note!=null && tag.containsMatchIn(tx.note)) dao.updateExpense(tx.copy(note=tag.replace(tx.note){"#$value"}))
                        if(type!="Tags" && tx.category==old && tx.external && tx.income==(type=="Income"))dao.updateExpense(tx.copy(category=value))
                    }
                    if(type=="Expense")dao.getBudgetsSnapshot().filter{it.category==old}.forEach{dao.updateBudget(it.copy(category=value))}
                    if(type!="Tags")dao.getRecurringRulesSnapshot().filter{it.category==old}.forEach{dao.updateRecurringRule(it.copy(category=value))}
                }
            }
        }
    }
    fun addCustomCategory(name:String,type:String) = saveName(if(type=="INCOME")"Income" else "Expense",null,name)
    fun rememberEntry(type:Int,category:String) {
        val income=type==1
        (if(income) lastUsedIncomeCategory else lastUsedExpenseCategory).value=category
        prefs.edit().putString(if(income)"last_used_income_category" else "last_used_expense_category",category).apply()
    }
    private val today=MutableStateFlow(StreakEngine.epochDay(System.currentTimeMillis()))
    private val checkIns=MutableStateFlow(prefs.getStringSet(KEY_STREAK_DAYS,null)?.mapNotNull {it.toLongOrNull()}?.toSet().orEmpty())
    private val dismissed=MutableStateFlow(if(prefs.getLong(KEY_DISMISSED_INSIGHTS_DAY,0)==today.value)prefs.getStringSet(KEY_DISMISSED_INSIGHTS,null).orEmpty() else emptySet())
    val streakSnapshot=combine(expenses,checkIns,today,streakRule,streakFreezesEnabled) { list, days, date, rule, freezes ->
        val recorded=list.asSequence().filter {it.external && it.id>0}.map{ StreakEngine.epochDay(it.date) }.toSet()
        StreakEngine.compute(if(rule=="LOG_TRANSACTION")recorded else days+recorded,date,freezes)
    }.flowOn(Dispatchers.Default).stateIn(viewModelScope,SharingStarted.Eagerly,StreakSnapshot())
    val moneyInsights=combine(expenses,budgets,settings,today) {rows,limits,c,_ ->
        val period=System.currentTimeMillis().label("MM-yyyy",Locale.US)
        InsightEngine.generate(InsightInput(rows,c.currencyCode,c.monthlyBudget,limits.filter{it.monthYear==period || it.monthYear=="ALL"},sensitivity=InsightSensitivity.fromString(c.insightSensitivity),formatAmount={ UiPrefs.formatAmount(it,c.currencySymbol) }))
    }.combine(dismissed){all,ids->all.filterNot {it.id in ids}}.flowOn(Dispatchers.Default).sharedRows()
    fun dismissInsight(id:String){
        dismissed.value=dismissed.value+id
        prefs.edit().putLong(KEY_DISMISSED_INSIGHTS_DAY,today.value).putStringSet(KEY_DISMISSED_INSIGHTS,dismissed.value).apply()
    }
    fun restoreDismissedInsights(){dismissed.value=emptySet();prefs.edit().remove(KEY_DISMISSED_INSIGHTS).apply()}
    fun checkIn(){
        val date=StreakEngine.epochDay(System.currentTimeMillis())
        if(today.value!=date){restoreDismissedInsights();today.value=date}
        if(date !in checkIns.value){
            checkIns.value=(checkIns.value+date).sortedDescending().take(800).toSet()
            prefs.edit().putStringSet(KEY_STREAK_DAYS,checkIns.value.map{it.toString()}.toSet()).apply()
        }
    }
    init {
        checkIn()
        viewModelScope.launch {
            settings.collect { c->
                UiPrefs.syncFrom(c);syncMask()
                if(themeModeState!=c.themeMode)themeModeState=c.themeMode
                activeFontFamilyChoiceState=c.fontFamily
                isHighContrastActive=c.highContrastMode
                updateThemeColors(c.themeIndex,c.customThemeHue)
            }
        }
        viewModelScope.launch {
            selectedLanguage.collect {LanguageManager.applyAppLocale(app,it)}
        }
        viewModelScope.launch {
            streakSnapshot.collect { s->
                if(s.todayComplete && prefs.getLong(KEY_STREAK_CELEBRATED_DAY,-1)!=today.value){
                    val hadVisit=prefs.contains(KEY_STREAK_CELEBRATED_DAY)
                    prefs.edit().putLong(KEY_STREAK_CELEBRATED_DAY,today.value).apply()
                    showCelebration.value=hadVisit && when(config.streakCelebration){"OFF"->false;"MILESTONES"->s.isMilestoneDay || s.current==1;else->true}
                }
            }
        }
        // A scheduler outage must never prevent opening the ledger, applying due rules or writing a snapshot.
        viewModelScope.launch(Dispatchers.IO) {
            runCatching { RecurringTransactionWorker.schedule(app) }.onFailure { Log.w("Schedule", "Daily work unavailable", it) }
            runCatching { RecurringProcessor.processRecurringRules(app,repository.database) }.onFailure { Log.w("Schedule", "Some rules could not be posted", it) }
            runCatching { AutoBackupManager.ensureTodaySnapshot(app) }.onFailure { Log.w("Snapshots", "Will retry next visit", it) }
        }
        if(isAutoExchangeRateUpdateEnabled.value && System.currentTimeMillis()-prefs.getLong("rates_time",0)>864000000L) fetchRates(true)
    }
    private fun asyncChange(success:String,action:suspend ()->Unit) {
        viewModelScope.launch {
            try {
                withContext(Dispatchers.IO){action()}
                if(success.isNotBlank())toastMessage.value=success
            }catch(e:CancellationException){throw e}
            catch(e:Exception){ Log.w("Financer","Ledger operation failed",e); toastMessage.value="Couldn’t complete that change. Please try again." }
        }
    }
    private fun syncMask(){UiPrefs.maskRowAmounts=config.hideSensitiveAmounts || (config.privacyModeEnabled && !privacyRevealOverride.value)}
    fun togglePrivacyReveal(){privacyRevealOverride.value=!privacyRevealOverride.value;syncMask()}
    fun togglePrivacyModeEnabled(enabled:Boolean){privacyRevealOverride.value=false;dispatch(AppSettingsIntent.SetPrivacyModeEnabled(enabled));syncMask()}
    fun toggleAnimationEnabled(on:Boolean)=dispatch(AppSettingsIntent.SetAnimationsEnabled(on))
    fun toggleHaptics(on:Boolean)=dispatch(AppSettingsIntent.UpdateHapticsEnabled(on))
    fun toggleCardGlow(on:Boolean)=dispatch(AppSettingsIntent.UpdateCardGlowAnimation(on))
    fun toggleHighContrast(on:Boolean)=dispatch(AppSettingsIntent.UpdateHighContrastMode(on))
    fun toggleCompactLayout(on:Boolean)=UiPrefs.setCompactLayout(appSettingsManager,on)
    fun toggleConfirmBeforeExit(on:Boolean)=UiPrefs.setConfirmBeforeExit(appSettingsManager,on)
    fun toggleLongPressToEdit(on:Boolean)=UiPrefs.setLongPressToEdit(appSettingsManager,on)
    fun toggleShowCents(on:Boolean)=UiPrefs.setShowCents(appSettingsManager,on)
    fun toggleShowTransactionTags(on:Boolean)=UiPrefs.setShowTransactionTags(appSettingsManager,on)
    fun updateTextSizeOption(option:String)=UiPrefs.setTextSize(appSettingsManager,option)
    fun updateFontFamily(font:String)=dispatch(AppSettingsIntent.UpdateFontFamily(font))
    fun updateThemeMode(mode:String)=dispatch(AppSettingsIntent.UpdateThemeMode(mode))
    fun updateTheme(index:Int)=dispatch(AppSettingsIntent.UpdateTheme(index,config.customThemeHue))
    fun updateCustomThemeHue(hue:Float)=dispatch(AppSettingsIntent.UpdateTheme(15,hue))
    fun updateLanguage(language:String)=dispatch(AppSettingsIntent.UpdateLanguage(language))
    fun updateFirstDayOfWeek(day:String)=UiPrefs.setFirstDayOfWeek(appSettingsManager,day)
    fun updateDateFormat(format:String)=UiPrefs.setDateFormat(appSettingsManager,format)
    fun updateStreakRule(value:String)=dispatch(AppSettingsIntent.UpdateStreakRule(value))
    fun toggleStreakFreezes(on:Boolean)=dispatch(AppSettingsIntent.UpdateStreakFreezesEnabled(on))
    fun updateStreakCelebration(value:String)=dispatch(AppSettingsIntent.UpdateStreakCelebration(value))
    fun toggleShowDashboardStreak(on:Boolean)=dispatch(AppSettingsIntent.UpdateShowDashboardStreak(on))
    fun toggleInsightsOnDashboard(on:Boolean)=dispatch(AppSettingsIntent.UpdateInsightsOnDashboard(on))
    fun updateInsightSensitivity(value:InsightSensitivity)=dispatch(AppSettingsIntent.UpdateInsightSensitivity(value.name))
    fun updateMonthlyBudget(newLimit:Double)=dispatch(AppSettingsIntent.UpdateMonthlyBudget(newLimit))
    fun updateBudgetWarningThresholdPercent(percent:Int)=dispatch(AppSettingsIntent.UpdateBudgetWarningThresholdPercent(percent))
    fun toggleBudgetIncludeRecurringBills(on:Boolean){budgetIncludeRecurringBills.value=on;prefs.edit().putBoolean("budget_include_recurring_bills",on).apply()}
    fun toggleCategoryLabels(on:Boolean){showCategoryInTransactionList.value=on;prefs.edit().putBoolean("show_category_in_transaction_list",on).apply()}
    fun preserveOpeningBalance(id:Long){
        for(key in listOf("sample_bank","sample_reserve","sample_cash")) if(prefs.getLong(key,-1L)==id) prefs.edit().remove(key).apply()
    }
    fun setPendingShortcutAction(action:String){pendingShortcutAction.value=action}
    fun clearPendingShortcutAction(){pendingShortcutAction.value=null}
    fun clearToastMessage(){toastMessage.value=null}
    fun saveUserProfile(name:String,dob:String,job:String,income:String,gender:String){
        if(name.isBlank())return
        userName.value=name.trim();userJob.value=job;userDob.value=dob;userGender.value=gender;userMonthlyIncome.value=income
        prefs.edit().putString("user_name",name.trim()).putString("user_job",job).putString("user_dob",dob).putString("user_gender",gender).putString("user_monthly_income",income).apply()
    }
    fun updateUserProfileImageFromUri(context:Context,uri:Uri)=asyncChange("Photo updated") {
        val dir=File(context.filesDir,"images").apply{mkdirs()}
        val output=File.createTempFile("avatar_",".jpg",dir)
        requireNotNull(context.contentResolver.openInputStream(uri)).use {input ->output.outputStream().use {input.copyTo(it)}}
        require(output.length()>0)
        val path=Uri.fromFile(output).toString()
        prefs.edit().putString("user_profile_image_uri",path).apply();userProfileImageUri.value=path
        dir.listFiles().orEmpty().filter {it.name.startsWith("avatar_")&&it!=output}.forEach{it.delete()}
    }
    fun removeUserProfileImage(context:Context)=asyncChange("") {
        prefs.edit().remove("user_profile_image_uri").apply();userProfileImageUri.value=null
        File(context.filesDir,"images").listFiles().orEmpty().filter{it.name.startsWith("avatar_")}.forEach{it.delete()}
        File(context.filesDir,"user_profile_avatar.jpg").delete()
    }
    fun updateDefaultCurrency(unit: CurrencyItem) {
        if (unit.code == config.currencyCode) return
        try {
            dispatch(AppSettingsIntent.UpdateCurrency(unit.code, unit.symbol, unit.name))
            toastMessage.value = "Showing amounts in ${unit.code}"
        } catch (_: IllegalArgumentException) {
            toastMessage.value = "Unable to convert the limits to ${unit.code}."
        }
    }
    fun toggleAutoExchangeRateUpdate(enabled:Boolean){
        prefs.edit().putBoolean("is_auto_exchange_rate_update",enabled).apply()
        isAutoExchangeRateUpdateEnabled.value=enabled
        if(enabled)refreshExchangeRates()
    }
    fun refreshExchangeRates()=fetchRates(false)
    private fun fetchRates(silent:Boolean){
        if(isUpdatingExchangeRates.value)return
        viewModelScope.launch {
            isUpdatingExchangeRates.value=true
            try {
                ExchangeRateClient.fetchExchangeRates()
                appSettingsManager.reloadStateAfterWipe()
                repository.database.withTransaction{repository.syncAllAccountBalances()}
                val stamp=System.currentTimeMillis().label("MMM d, yyyy · h:mm a")
                prefs.edit().putString("last_exchange_rate_update",stamp).apply()
                lastExchangeRateUpdate.value=stamp
                if(!silent)toastMessage.value="Exchange rates updated"
            } catch (_:Exception){if(!silent)toastMessage.value="Couldn’t refresh rates. Check your connection."}
            finally {isUpdatingExchangeRates.value=false}
        }
    }
    fun updateBills(frequency:String=billFrequency.value,category:String=billCategory.value,order:Int=billSort.value,upcoming:Int=billUpcomingDays.value,show:Boolean=billShowUpcomingDashboard.value){
        billFrequency.value=frequency;billCategory.value=category;billSort.value=order;billUpcomingDays.value=upcoming;billShowUpcomingDashboard.value=show
        prefs.edit().putString("bill_default_recurrence",frequency).putString("bill_default_category",category).putInt("bill_sort",order).putString("bill_upcoming_days",upcoming.toString()).putBoolean("bill_show_upcoming_dashboard",show).apply()
    }
    fun reminderLead(days:Int){dispatch(AppSettingsIntent.UpdateBillReminderTiming(days.toString()));asyncChange(""){RecurringBillReminderScheduler.rescheduleAll(app)}}
    fun insertRecurringRule(rule:RecurringRule)=saveSchedule(rule)
    fun updateRecurringRule(rule:RecurringRule)=saveSchedule(rule)
    private fun saveSchedule(rule:RecurringRule)=asyncChange("Schedule saved") {
        val saved=repository.database.withTransaction {
            val id=if(rule.id==0L) repository.insertRecurringRule(rule) else {repository.updateRecurringRule(rule);rule.id}
            if(rule.nextDueDate<=System.currentTimeMillis() && rule.note?.contains("[MANUAL]")!=true)RecurringProcessor.post(repository,id,false)
            repository.getRecurringRuleById(id)
        }
        if(saved!=null)RecurringBillReminderScheduler.scheduleForRule(app,saved)
    }
    fun deleteRecurringRule(rule:RecurringRule)=asyncChange("Schedule removed"){repository.deleteRecurringRule(rule);RecurringBillReminderScheduler.cancelForRule(app,rule.id)}
    fun insertReminder(text:String,date:Long,isEnabled:Boolean)=asyncChange("Reminder saved"){
        val id=repository.insertReminder(ReminderEntity(text=text,dueDate=date,isEnabled=isEnabled))
        if(isEnabled)ReminderScheduler.scheduleReminder(app,id,text,date)
    }
    fun updateReminder(item:ReminderEntity)=asyncChange(""){
        repository.updateReminder(item)
        if(item.isEnabled && !item.isCompleted)ReminderScheduler.scheduleReminder(app,item.id,item.text,item.dueDate) else ReminderScheduler.cancelReminder(app,item.id)
    }
    fun deleteReminder(item:ReminderEntity)=asyncChange("Reminder removed"){repository.deleteReminder(item);ReminderScheduler.cancelReminder(app,item.id)}
    private var backgroundTime:Long?=null
    private var externalAction=false
    fun suppressNextAutoLock(){externalAction=true}
    fun onAppBackgrounded(){ backgroundTime=SystemClock.elapsedRealtime();privacyRevealOverride.value=false;syncMask() }
    fun onAppForegrounded(){
        checkIn()
        val last=backgroundTime ?: return
        backgroundTime=null
        val elapsed=SystemClock.elapsedRealtime()
        val ignore=externalAction && elapsed-last < 120000L
        externalAction=false
        if(!ignore && PinSecurityUtils.shouldLock(AutoLockDuration.fromString(config.autoLockDuration).millis,last,elapsed,!config.appPin.isNullOrEmpty()||config.biometricEnabled,false))isAppLocked.value=true
        asyncChange(""){RecurringProcessor.processRecurringRules(app,repository.database)}
    }
    fun lockNow(){if(!config.appPin.isNullOrBlank()||config.biometricEnabled)isAppLocked.value=true}
    fun unlockWithBiometrics(){if(config.biometricEnabled){appSettingsManager.resetPinLockoutAndAttempts();isAppLocked.value=false}}
    suspend fun verifyPasscode(code:String,unlock:Boolean):PinSecurityUtils.PinVerifyResult = withContext(Dispatchers.Default) {
        if(appSettingsManager.getLockoutStatus().isLocked)return@withContext PinSecurityUtils.PinVerifyResult.Failed
        val current=config.appPin ?: return@withContext PinSecurityUtils.PinVerifyResult.Failed
        val result=PinSecurityUtils.verifyPin(code,current)
        when(result){
            PinSecurityUtils.PinVerifyResult.Success->{appSettingsManager.resetPinLockoutAndAttempts();if(PinSecurityUtils.needsRehash(current))dispatch(AppSettingsIntent.SetPin(code));if(unlock)isAppLocked.value=false}
            PinSecurityUtils.PinVerifyResult.Failed->appSettingsManager.recordFailedPinAttempt()
            else->Unit
        }
        result
    }
    suspend fun savePasscode(code:String?) = withContext(Dispatchers.Default) {
        dispatch(AppSettingsIntent.SetPin(code));appSettingsManager.resetPinLockoutAndAttempts()
        if(code==null)dispatch(AppSettingsIntent.SetBiometricEnabled(false))
    }
    fun clearLedger(resetSecurity:Boolean=false){
        viewModelScope.launch {
            appLoadingMessage.value="Clearing this ledger…"
            try {
                val code=if(resetSecurity)"INR" else config.currencyCode
                withContext(Dispatchers.IO){
                    repository.database.withTransaction {repository.clearAllData();repository.ensureDefaultAccountCreated(code)}
                    runCatching { WorkManager.getInstance(app).cancelAllWork().result.get() }
                    listOf("receipts","images","user_profile_avatar.jpg","snapshots","auto_backups","db_pre_migration").forEach{File(app.filesDir,it).deleteRecursively()}
                    File(app.cacheDir,"reports").deleteRecursively()
                    if(resetSecurity){prefs.edit().clear().commit();app.getSharedPreferences("finance_prefs",0).edit().clear().commit()}
                    else prefs.edit().remove("sample_data").remove("user_profile_image_uri").remove(KEY_STREAK_DAYS).remove("monthly_budget").remove("monthly_budget_minor").remove("daily_backup_day").apply()
                    runCatching { RecurringTransactionWorker.schedule(app) }
                }
                checkIns.value=emptySet();checkIn();restoreDismissedInsights();userProfileImageUri.value=null
                reloadRecords();isAppLocked.value=false;toastMessage.value="Ledger cleared"
            } catch(_:Exception){toastMessage.value="Couldn’t finish clearing the ledger."}
            finally {appLoadingMessage.value=null}
        }
    }
    fun reloadRecords(){
        appSettingsManager.reloadStateAfterWipe()
        defaults.keys.forEach{names(it).value=catalog(it)};categoryIcons.value=icons()
        userName.value=prefs.getString("user_name",null)?.takeIf{it.isNotBlank()};userJob.value=prefs.getString("user_job",null).orEmpty()
        revision.value++
        asyncChange(""){
            RecurringBillReminderScheduler.rescheduleAll(app)
            repository.dao.getRemindersSnapshot().filter{it.isEnabled&&!it.isCompleted && it.dueDate>System.currentTimeMillis()}.forEach {ReminderScheduler.scheduleReminder(app,it.id,it.text,it.dueDate)}
        }
    }
    fun getFinancialHealthScore(simulatedMonthlySavingsBoost:Double=0.0,simulatedExpenseCut:Double=0.0)=FinancialHealthCalculator().calculateHealthScore(expenses.value,savingsGoals.value,accounts.value,config.monthlyBudget,config.currencyCode,simulatedMonthlySavingsBoost,simulatedExpenseCut)
    fun getNetWorthSummary(targetCurrencyCode:String):NetWorthSummary {
        val code=targetCurrencyCode
        val reserves=savingsGoals.value.map {g->Account(id=g.id,name=g.name,type="SAVINGS",currencyCode=g.currencyCode,balanceMinor=g.currentAmountMinor,balance=g.currentAmount)}
        val rows=(accounts.value+reserves).map {a->
            val v=Money.toDouble(a.converted(code),code)
            val type=if(v<0)AssetClass.LIABILITIES else AssetClass.fromAccountType(a.type).takeUnless{it==AssetClass.LIABILITIES} ?: AssetClass.LIQUID
            AccountAllocationItem(a,v,type,0.0)
        }
        val assets=rows.sumOf{it.convertedBalance.coerceAtLeast(0.0)}
        val debt=rows.sumOf{(-it.convertedBalance).coerceAtLeast(0.0)}
        val parts=AssetClass.entries.map { type->
            val group=rows.filter {it.assetClass==type}
            val amount=group.sumOf{abs(it.convertedBalance)}
            val base=if(type==AssetClass.LIABILITIES)debt else assets
            AssetClassBreakdown(type,amount,if(base>0)amount/base*100 else 0.0,group.size,group.map{it.copy(percentageOfTotalAssets=if(base>0)abs(it.convertedBalance)/base*100 else 0.0)})
        }
        val cash=parts[0].totalAmount
        val notes=listOf("Account balances include recorded transactions and opening balances.","Goal balances count as reserves, not as cash available to spend.")
        return NetWorthSummary(assets,debt,assets-debt,cash,parts[1].totalAmount,parts[2].totalAmount,code,parts,if(assets>0)cash/assets else 0.0,if(assets>0)debt/assets else 0.0,notes)
    }
}
class FinanceViewModelFactory(private val application:Application,private val repository:FinanceRepository):ViewModelProvider.Factory {
    @Suppress("UNCHECKED_CAST")
    override fun <T:ViewModel> create(modelClass:Class<T>):T {
        require(modelClass.isAssignableFrom(FinanceViewModel::class.java))
        return FinanceViewModel(application,repository) as T
    }
}
