package com.agon.app.ui

import android.app.Activity
import android.app.Application
import android.content.Context
import androidx.activity.compose.BackHandler
import androidx.compose.animation.*
import androidx.compose.animation.core.*
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.listSaver
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.saveable.rememberSaveableStateHolder
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import androidx.lifecycle.*
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.room.withTransaction
import com.agon.app.data.*
import com.agon.app.ui.components.FinancialHealthStudioDialog
import com.agon.app.ui.screens.NetWorthAssetsScreen
import com.agon.app.ui.theme.*
import kotlinx.coroutines.*
import java.math.BigDecimal
import java.text.NumberFormat
import java.util.Locale

enum class Page { Home, Activity, Analytics, Calendar, Settings, Profile, Appearance, Accounts, Assets, Budgets, Goals, Bills, Reminders, Categories, Calculators, Currency, Language, Dates, BillSetup, TransactionSetup, Security, Privacy, Export, Backup, Storage, Recovery, Streaks, Badges, Trends, Help }
val tabs = listOf(Page.Home,Page.Activity,Page.Analytics,Page.Calendar)
data class Draft(val existing: Expense? = null, val type: String = "EXPENSE", val date: Long = System.currentTimeMillis(), val account: Long? = null, val copy: Expense? = null)

private class SaveNotice(override val message: String, val icon: ImageVector): SnackbarVisuals {
    override val duration = SnackbarDuration.Short
    override val actionLabel: String? = null
    override val withDismissAction = false
}

@Composable
private fun SavedFeedback(notice: SaveNotice) {
    val motion=LocalAnimationsEnabled.current
    val reveal=remember(notice) { Animatable(if (motion) 0f else 1f) }
    LaunchedEffect(notice,motion) { reveal.animateTo(1f,appSpring(motion,.52f,310f)) }
    Surface(shape=CardShape,color=MaterialTheme.colorScheme.inverseSurface,
        contentColor=MaterialTheme.colorScheme.inverseOnSurface,modifier=Modifier.graphicsLayer {
            translationY=(1-reveal.value)*30.dp.toPx()
        }) {
        Row(Modifier.padding(horizontal=16.dp,vertical=10.dp),verticalAlignment=Alignment.CenterVertically,
            horizontalArrangement=Arrangement.spacedBy(10.dp)) {
            Box(Modifier.size(34.dp).iconLift(height=6.dp,tilt=-12f),contentAlignment=Alignment.Center) {
                Icon(notice.icon,null,Modifier.size(24.dp))
                Icon(Icons.Rounded.Check,null,Modifier.align(Alignment.BottomEnd).size(16.dp)
                    .iconLift(delayMs=165,height=4.dp).background(IncomeGreen,CircleShape).padding(2.dp),tint=textColorFor(IncomeGreen))
            }
            Text(notice.message,style=MaterialTheme.typography.titleSmall)
        }
    }
}

@Stable
class Navigation(val vm: FinanceViewModel, val snack: SnackbarHostState) {
    var routes by mutableStateOf(listOf(Page.Home))
    val page get() = routes.last()
    var detail by mutableStateOf<Expense?>(null)
    var editor by mutableStateOf<Draft?>(null)
    var delete by mutableStateOf<List<Expense>>(emptyList())
    var health by mutableStateOf(false)
    var streak by mutableStateOf(false)
    var sample by mutableStateOf(vm.getApplication<Application>().getSharedPreferences(AppSettingsManager.PREFS_NAME,Context.MODE_PRIVATE).getBoolean("sample_data",false))
    var activityCategory by mutableStateOf<String?>(null)
    var activityQuery by mutableStateOf("")
    var activityAccount by mutableStateOf<Long?>(null)
    var activityType by mutableIntStateOf(0)
    var activityRange by mutableStateOf<LongRange?>(null)
    var analyticsPeriod by mutableStateOf<Int?>(null)
    var filterReset by mutableIntStateOf(0)
    var scrollToTop by mutableIntStateOf(0)
    var busy by mutableStateOf(false)
    fun back() { routes = if(routes.size > 1) routes.dropLast(1) else listOf(Page.Home) }
    fun go(to:Page) {
        if (to == page) { scrollToTop++; return }
        routes = if(to in tabs) listOf(to) else routes + to
    }
    fun activity(type:Int=0,category:String?=null,account:Long?=null,dates:LongRange?=null,query:String="") {
        filterReset++; activityType=type; activityCategory=category; activityAccount=account; activityRange=dates; activityQuery=query; go(Page.Activity)
    }
    fun add(type:String=vm.defaultTxType.value, time:Long=System.currentTimeMillis(),account: Long?=null) { editor=Draft(type=type,date=time,account=account) }
    fun message(text: String, icon: ImageVector?=null) {
        vm.viewModelScope.launch {
            snack.currentSnackbarData?.dismiss()
            if(icon==null) snack.showSnackbar(text,duration=SnackbarDuration.Short)
            else snack.showSnackbar(SaveNotice(text,icon))
        }
    }
    fun write(success: String, done: () -> Unit = {}, icon: ImageVector?=null, task: suspend FinanceRepository.()->Unit) {
        if(busy) return
        busy=true
        vm.viewModelScope.launch {
            try {
                vm.repository.database.withTransaction { task(vm.repository) }
                done()
                if(success.isNotEmpty()) message(success,icon)
            } catch(e: CancellationException) { throw e }
            catch(e: Exception) { message((e as? IllegalArgumentException)?.message ?: "Couldn’t save. Check your entries and try again.") }
            finally { busy=false }
        }
    }
    fun requestDelete(entries:List<Expense>) {
        val allowed=entries.filterNot { it.saving }
        if(allowed.isEmpty()) { message("Manage these deposits in Goals."); return }
        if(vm.confirmTxDelete.value) delete=allowed else remove(allowed)
    }
    fun remove(entries:List<Expense>) {
        delete=emptyList()
        val records=mutableListOf<Expense>()
        write("",done={
            vm.viewModelScope.launch {
                snack.currentSnackbarData?.dismiss()
                val undo = snack.showSnackbar(if(entries.size==1) "Transaction deleted" else "${entries.size} transactions deleted", "Undo", duration=SnackbarDuration.Short)
                if(undo==SnackbarResult.ActionPerformed) write("Restored") { records.forEach { insertExpense(it) } }
            }
        }) {
            entries.forEach { e ->
                val saved = getExpenseById(e.id) ?: return@forEach
                if(saved.transfer) {
                    val twin = getExpenseById(saved.id + if(saved.income) -1L else 1L)
                    require(twin!=null && twin.transfer && twin.income!=saved.income && twin.date==saved.date && twin.amountMinor==saved.amountMinor) { "The linked transfer couldn’t be found." }
                    records.add(twin); deleteExpense(twin)
                }
                records.add(saved); deleteExpense(saved)
            }
        }
    }
}

class Book(val vm: FinanceViewModel, val items: List<Expense>,val accounts:List<Account>,val budgets:List<Budget>,val goals:List<SavingsGoal>,
           val rules:List<RecurringRule>,val reminders:List<ReminderEntity>,val cfg: AppSettingsState,val today:Long,val hidden:Boolean, val name:String,val photo:String?) {
    val code get()=cfg.currencyCode
    val symbol get()=CurrencyManager.getSymbol(code)
    val balance = accounts.sumOf { it.converted(code) }
    internal val history by lazy { ActivityHistory(items,accounts,goals) }
    val pending = rules.filter { it.isActive }.sortedBy { it.nextDueDate }
    val month get()=today.monthStart()
    fun tr(text:String)=LanguageManager.tr(text,cfg.language)
    fun money(amount: Long, currency:String=code, mask:Boolean=hidden):String {
        if(mask) return "••••••"
        val display = Money.convertOrNull(amount,currency,code) ?: return "—"
        val digits=Money.minorDigits(code)
        val count=if(cfg.showCents) digits else 0
        val f = if(code=="INR") indianFormat.get()!! else amountFormat.get()!!
        f.minimumFractionDigits=count; f.maximumFractionDigits=count
        val value = BigDecimal.valueOf(display,digits)
        return (if(display<0) "−" else "") + symbol + f.format(value.abs())
    }
    fun whenText(t:Long):String = when(t.midnight()) {
        today -> "Today"
        today.shift(-1) -> "Yesterday"
        today.shift(1) -> "Tomorrow"
        else -> if (t.label("yyyy")==today.label("yyyy")) t.label("MMM d") else UiPrefs.formatDate(t)
    }
    companion object {
        private val amountFormat = object: ThreadLocal<NumberFormat>() { override fun initialValue() = NumberFormat.getNumberInstance(Locale.US) }
        private val indianFormat = object: ThreadLocal<NumberFormat>() { override fun initialValue() = NumberFormat.getNumberInstance(Locale.forLanguageTag("en-IN")) }
    }
}
private val LocalNav = staticCompositionLocalOf<Navigation> { error("No navigation host") }
private val LocalBook = compositionLocalOf<Book> { error("No open ledger") }
val nav: Navigation @Composable get() = LocalNav.current
val book: Book @Composable get() = LocalBook.current

@Composable
fun FinanceAppScreen(vm:FinanceViewModel) {
    val context=LocalContext.current
    val cfg by vm.appSettingsManager.state.collectAsStateWithLifecycle()
    val items by vm.expenses.collectAsStateWithLifecycle()
    val allAccounts by vm.accounts.collectAsStateWithLifecycle()
    val budgets by vm.budgets.collectAsStateWithLifecycle()
    val goals by vm.savingsGoals.collectAsStateWithLifecycle()
    val rules by vm.recurringRules.collectAsStateWithLifecycle()
    val reminders by vm.reminders.collectAsStateWithLifecycle()
    val name by vm.userName.collectAsStateWithLifecycle()
    val image by vm.userProfileImageUri.collectAsStateWithLifecycle()
    val revealed by vm.privacyRevealOverride.collectAsStateWithLifecycle()
    val locked by vm.isAppLocked.collectAsStateWithLifecycle()
    val toast by vm.toastMessage.collectAsStateWithLifecycle()
    val shortcut by vm.pendingShortcutAction.collectAsStateWithLifecycle()
    val refresh by vm.revision.collectAsStateWithLifecycle()
    val rateDate by vm.lastExchangeRateUpdate.collectAsStateWithLifecycle()
    val celebration by vm.showCelebration.collectAsStateWithLifecycle()
    val host=remember { SnackbarHostState() }
    val router=rememberSaveable(saver=listSaver(save={ n:Navigation -> n.routes.map {it.name} }, restore={ saved -> Navigation(vm,host).apply {routes=saved.map {Page.valueOf(it)}} })) { Navigation(vm,host) }
    val lifecycle = LocalLifecycleOwner.current
    var today by remember { mutableLongStateOf(System.currentTimeMillis().midnight()) }
    val anim=cfg.isAnimationEnabled && systemAnimationsAllowed()
    val density=LocalDensity.current
    val data=remember(items,allAccounts,budgets,goals,rules,reminders,cfg,today,revealed,name,image,router.sample,rateDate) {
        Book(vm,items,allAccounts,budgets,goals,rules,reminders,cfg,today,cfg.privacyModeEnabled && !revealed,name ?: if(router.sample) "Alex Morgan" else "My profile", image)
    }
    DisposableEffect(lifecycle,vm) {
        val observer=LifecycleEventObserver { _, event -> when(event) {
            Lifecycle.Event.ON_STOP -> vm.onAppBackgrounded()
            Lifecycle.Event.ON_START -> { vm.onAppForegrounded(); today=System.currentTimeMillis().midnight() }
            else -> Unit
        } }
        lifecycle.lifecycle.addObserver(observer)
        onDispose { lifecycle.lifecycle.removeObserver(observer) }
    }
    LaunchedEffect(today) { delay((today.shift(1) - System.currentTimeMillis()).coerceAtLeast(500L)); today=System.currentTimeMillis().midnight();vm.checkIn() }
    LaunchedEffect(refresh){
        if(refresh>0){
            router.sample=context.getSharedPreferences(AppSettingsManager.PREFS_NAME,0).getBoolean("sample_data",false)
            router.detail=null;router.editor=null;router.delete=emptyList();router.routes=listOf(Page.Home)
            vm.revision.value=0
        }
    }
    LaunchedEffect(celebration,locked){if(!locked && celebration){router.streak=true;vm.showCelebration.value=false}}
    LaunchedEffect(shortcut,locked,allAccounts.isNotEmpty()) {
        if (!locked && shortcut!=null && allAccounts.isNotEmpty()) {
            when(shortcut) {
                "add_expense" -> router.add("EXPENSE")
                "add_income" -> router.add("INCOME")
                "open_analytics" -> router.go(Page.Analytics)
                "open_calendar" -> router.go(Page.Calendar)
                "open_reminders" -> router.go(Page.Reminders)
            }
            vm.clearPendingShortcutAction()
        }
    }
    LaunchedEffect(toast) { toast?.let { router.message(it); vm.clearToastMessage() } }
    val mute=remember { object:androidx.compose.ui.hapticfeedback.HapticFeedback {override fun performHapticFeedback(hapticFeedbackType:androidx.compose.ui.hapticfeedback.HapticFeedbackType) {} } }
    CompositionLocalProvider(androidx.compose.ui.platform.LocalHapticFeedback provides (if(cfg.hapticsEnabled) androidx.compose.ui.platform.LocalHapticFeedback.current else mute),LocalNav provides router,LocalBook provides data, LocalAutoLockSuppressor provides vm::suppressNextAutoLock,
        LocalHapticsEnabled provides cfg.hapticsEnabled, LocalAnimationsEnabled provides anim, LocalCompactLayout provides cfg.compactLayout,
        LocalGlowEffectsEnabled provides cfg.cardGlowAnimation, LocalDensity provides Density(density.density,density.fontScale*UiPrefs.scaleForLabel(cfg.textSize))) {
        Box(Modifier.fillMaxSize().background(SleekBg)) {
            if(locked && (!cfg.appPin.isNullOrBlank() || cfg.biometricEnabled)) {
                BackHandler { (context as? Activity)?.moveTaskToBack(true) }
                PinLockScreen(viewModel=vm)
            } else {
                if (allAccounts.isNotEmpty()) LedgerNavigation(router,vm) else Box(Modifier.align(Alignment.Center)) { CircularProgressIndicator() }
                if(router.health) FinancialHealthStudioDialog(vm,{router.health=false},{router.health=false;router.go(Page.Budgets)},{router.health=false;router.go(Page.Goals)})
                if(router.streak) DailyStreakCelebrationDialog(vm.streakSnapshot.collectAsStateWithLifecycle().value,cfg.streakRule,{router.streak=false}){router.streak=false;router.go(Page.Streaks)}
                router.detail?.let { tx -> EntryDetail(tx) }
                if (allAccounts.isNotEmpty()) router.editor?.let { draft -> key(draft) { EntryEditor(draft) } }
                if(router.delete.isNotEmpty()) Confirm(if(router.delete.size==1) "Delete transaction?" else "Delete selected transactions?",if(router.delete.any {it.transfer}) "Both sides of the transfer will be removed." else "The account balance will update automatically.","Delete",{router.delete=emptyList()}) { router.remove(router.delete) }
                val loading by vm.appLoadingMessage.collectAsStateWithLifecycle()
                ProcessingDialog(loading!=null,loading.orEmpty(),"Please keep Financer Pro open.")
                SnackbarHost(host,Modifier.align(Alignment.BottomCenter).navigationBarsPadding().padding(horizontal=12.dp).padding(bottom=if(router.page in tabs) 88.dp else 16.dp)) { data ->
                    val notice = data.visuals as? SaveNotice
                    if (notice != null) SavedFeedback(notice) else Snackbar(data)
                }
            }
        }
    }
}

internal class ArtworkTransition(val shared:SharedTransitionScope,val visibility:AnimatedVisibilityScope)
internal val LocalArtworkTransition=staticCompositionLocalOf<ArtworkTransition?> { null }

@Composable
private fun LedgerNavigation(n:Navigation,vm:FinanceViewModel) {
    val settings=book.cfg
    val context=LocalContext.current
    val enabled=LocalAnimationsEnabled.current
    val focus = androidx.compose.ui.platform.LocalFocusManager.current
    val typing = WindowInsets.ime.getBottom(LocalDensity.current)>0
    LaunchedEffect(n.page,n.editor!=null) { focus.clearFocus() }
    val holder=rememberSaveableStateHolder()
    var exit by remember { mutableStateOf(false) }
    BackHandler(n.page!=Page.Home || settings.confirmBeforeExit) { if(n.page==Page.Home) exit=true else n.back() }
    if(exit) Confirm("Close Financer Pro?","Your records are saved on this device.","Close",{exit=false},false){(context as? Activity)?.finish()}
    val bg=SleekBg
    Box(Modifier.fillMaxSize().windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Horizontal)), contentAlignment=Alignment.TopCenter) {
        SharedTransitionLayout(Modifier.fillMaxSize()) {
        val shared=this
        AnimatedContent(n.routes,modifier=Modifier.fillMaxSize(),transitionSpec={
            if(!enabled) (EnterTransition.None togetherWith ExitTransition.None).using(null)
            else if(targetState.size==1 && initialState.size==1) {
                val dir=if(targetState.last().ordinal>initialState.last().ordinal) 1 else -1
                (slideInHorizontally(tween(320,easing=AppleDecelerateEasing)) {dir*it/10} + fadeIn(tween(200))) togetherWith
                    (slideOutHorizontally(tween(230,easing=AppleDecelerateEasing)) {-dir*it/12} + fadeOut(tween(125)))
            } else if(targetState.size>initialState.size) {
                (slideInHorizontally(tween(365,easing=AppleDecelerateEasing)){it} + fadeIn(tween(120))) togetherWith
                    (slideOutHorizontally(tween(320,easing=AppleDecelerateEasing)){-it/5} + fadeOut(tween(280)))
            } else (slideInHorizontally(tween(330,easing=AppleDecelerateEasing)){-it/5} + fadeIn(tween(200))) togetherWith
                (slideOutHorizontally(tween(320,easing=AppleDecelerateEasing)){it} + fadeOut(tween(230)))
        },contentKey={it.last()},label="navigation") { path ->
            val page=path.last()
            val motion=remember(shared,this) { ArtworkTransition(shared,this) }
            CompositionLocalProvider(LocalArtworkTransition provides motion) {
            holder.SaveableStateProvider(page.name) {
                Box(Modifier.fillMaxSize().background(bg),contentAlignment=Alignment.TopCenter) {
                    Box(Modifier.widthIn(max=680.dp).fillMaxSize().then(if(page in tabs && page!=Page.Home) Modifier.statusBarsPadding() else Modifier)) {
                        if(page in tabs) {
                            val state=rememberLazyListState()
                            val count=n.scrollToTop
                            LaunchedEffect(count) {
                                if(n.page==page && count!=0) {
                                    if(enabled && state.firstVisibleItemIndex<50) state.animateScrollToItem(0) else state.scrollToItem(0)
                                    n.scrollToTop=0
                                }
                            }
                            when(page) {
                                Page.Home -> HomeScreen(state)
                                Page.Activity -> TransactionsScreen(state)
                                Page.Analytics -> AnalyticsScreen(state)
                                else -> CalendarScreen(state)
                            }
                        } else when(page) {
                            Page.Accounts -> AccountsScreen()
                            Page.Assets -> NetWorthAssetsScreen(vm,n::back)
                            Page.Budgets -> BudgetOverview()
                            Page.Goals -> SavingGoalsFullScreen(vm,n::back)
                            Page.Bills, Page.Reminders -> BillsScreen(page==Page.Reminders)
                            Page.Categories -> CategoriesTagsScreen(vm,n::back)
                            Page.BillSetup -> BillsSettingsScreen(vm,n::back)
                            Page.Calculators -> CalculationsScreen(vm,n::back)
                            Page.Currency -> CurrencySettingsScreen(vm,n::back)
                            Page.Language -> LanguageScreen(vm,n::back)
                            Page.TransactionSetup -> TransactionSettingsScreen(vm,n::back)
                            Page.Dates -> DateTimeScreen(vm,n::back)
                            Page.Security -> SecuritySettingsScreen(vm,n::back)
                            Page.Privacy -> PrivacySettingsScreen(vm,n::back)
                            Page.Export -> ExportDataScreen(vm,n::back)
                            Page.Storage -> DataManagementScreen(vm,n::back) { n.go(Page.Recovery) }
                            Page.Backup -> BackupRestoreScreen(vm,n::back)
                            Page.Recovery -> LocalRecoveryScreen(vm,n::back)
                            Page.Streaks -> StreakInsightsSettingsScreen(vm,n::back)
                            Page.Badges -> BadgesMilestonesScreen(vm,n::back)
                            Page.Trends -> SpendingTrendsScreen()
                            else -> SettingsScreen(page)
                        }
                    }
                }
            }
            }
        }
        }
        AnimatedVisibility(n.page in tabs && !typing,Modifier.align(Alignment.BottomCenter),enter=slideInVertically(appTween(280)){it/2}+fadeIn(appTween(200)),exit=slideOutVertically(appTween(200)){it/2}+fadeOut(appTween(165))) { FloatingDockBar(n.routes.first()) }
    }
}

@Composable
fun listInsets() = PaddingValues(start=sideInset, end=sideInset, bottom=102.dp+WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding())
