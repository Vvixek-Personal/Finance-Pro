package com.agon.app.ui

import android.Manifest
import android.app.TimePickerDialog
import android.content.pm.PackageManager
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.*
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.compose.ui.unit.Dp
import com.agon.app.data.*
import com.agon.app.ui.theme.*
import java.util.Calendar

@Composable
fun BillRow(rule:RecurringRule, inset:Dp=15.dp, onClick:()->Unit) {
    val b=book
    Row(Modifier.fillMaxWidth().clickable(onClick=onClick).padding(horizontal=inset,vertical=13.dp),verticalAlignment=Alignment.CenterVertically) {
        MiniIcon(if(rule.isActive) Symbols.Bill else Icons.Outlined.CheckCircle,if(rule.isActive) SleekPrimary else IncomeGreen,38.dp)
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f)) {
            Text(rule.title,style=MaterialTheme.typography.titleMedium,color=SleekTextPrimary,maxLines=1,overflow=TextOverflow.Ellipsis)
            Label(if(rule.isActive) "${b.whenText(rule.nextDueDate)} · ${rule.frequency.lowercase()}" else "Completed",color=if(rule.isActive && rule.nextDueDate<b.today) ExpenseRed else SleekTextSecondary)
        }
        Text(b.money(rule.amountMinor,rule.currencyCode),style=MaterialTheme.typography.titleMedium,color=SleekTextPrimary)
    }
}
@Composable
fun BillsScreen(remindersFirst:Boolean) {
    val b=book;val n=nav;val vm=b.vm
    val ctx=LocalContext.current
    val sort by vm.billSort.collectAsStateWithLifecycle()
    val defaultCategory by vm.billCategory.collectAsStateWithLifecycle()
    val frequency by vm.billFrequency.collectAsStateWithLifecycle()
    val expenseCategories by vm.expenseCategories.collectAsStateWithLifecycle()
    val incomeCategories by vm.incomeCategories.collectAsStateWithLifecycle()
    val pending=when(sort){1->b.pending.sortedByDescending {Money.convert(it.amountMinor,it.currencyCode,b.code)};2->b.pending.sortedBy {it.title};else->b.pending}
    var tab by rememberSaveable {mutableIntStateOf(if(remindersFirst) 1 else 0)}
    var rule by remember {mutableStateOf<RecurringRule?>(null)}
    var reminder by remember {mutableStateOf<ReminderEntity?>(null)}
    var confirmDelete by remember {mutableStateOf(false)}
    val permission=rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { if(!it)n.message("Reminders are saved. Notifications are off.") }
    fun notifyIfAllowed() {
        if(Build.VERSION.SDK_INT>=33 && ContextCompat.checkSelfPermission(ctx,Manifest.permission.POST_NOTIFICATIONS)!=PackageManager.PERMISSION_GRANTED) permission.launch(Manifest.permission.POST_NOTIFICATIONS)
    }
    fun add() {
        val due=b.today.shift(1)+9*3600000
        if(tab==1) reminder=ReminderEntity(text="",dueDate=due) else rule=RecurringRule(title="",category=defaultCategory,frequency=frequency,startDate=due,nextDueDate=due,currencyCode=b.code,accountId=b.accounts.first().id,note=if(b.cfg.billAutoMarkPaid) "[TYPE:EXPENSE]" else "[MANUAL]")
    }
    Column(Modifier.fillMaxSize()) {
        SettingsHeaderTitle(if(remindersFirst) "Notifications" else "Bills & reminders",n::back,trailing={RoundButton(Symbols.Plus,if(tab==1) "Add reminder" else "Add bill",tint=SleekPrimary){add()}})
        LazyColumn(Modifier.fillMaxSize().navigationBarsPadding(),contentPadding=PaddingValues(sideInset),verticalArrangement=Arrangement.spacedBy(13.dp)) {
            item {Segments(listOf("Upcoming","Reminders","Completed"),tab){tab=it}}
            val rules=if(tab==0) pending else if(tab==2) b.rules.filterNot {it.isActive} else emptyList()
            if(tab==0 && rules.isNotEmpty()) item {
                val upcoming=rules.filter{it.nextDueDate<b.today.shift(31) && it.note?.contains("[TYPE:INCOME]")!=true}
                Panel(Modifier.arrive(),onClick={n.go(Page.BillSetup)}){Row(Modifier.fillMaxWidth().padding(18.dp),verticalAlignment=Alignment.CenterVertically){
                    Column(Modifier.weight(1f)){Label("Bills due within 30 days");AmountLabel(b.money(upcoming.sumOf {Money.convert(it.amountMinor,it.currencyCode,b.code)}),29,modifier=Modifier.fillMaxWidth(),privateValue=b.hidden);Spacer(Modifier.height(5.dp));Label("Cash flow forecast",color=SleekPrimary)}
                    ShortcutIcon(Symbols.Bill)
                }}
            }
            val alerts=b.reminders.filter {if(tab==2) it.isCompleted else tab==1 && !it.isCompleted}.sortedBy {it.dueDate}
            if(tab==1 && b.pending.isNotEmpty()) item { Header("Due soon",Modifier.padding(vertical=7.dp),"All bills"){tab=0};Panel { b.pending.take(3).forEach {r->BillRow(r){rule=r}} } }
            if(tab==1) item {Header("Reminders",link="Add"){add()}}
            if(rules.isEmpty() && alerts.isEmpty()) item {
                EmptyPanel(Symbols.Bell,listOf("No upcoming bills","No reminders","Nothing completed yet")[tab],listOf("Add a bill to keep track of due dates.","Set a reminder for an upcoming payment.","Completed bills and reminders appear here.")[tab],if(tab==2)null else if(tab==1)"Add reminder" else "Add a bill"){add()}
            }
            items(rules,key={"b${it.id}"}) { x-> Panel(Modifier.animateItem()){BillRow(x){rule=x}} }
            items(alerts,key={"r${it.id}"}) { x -> Panel(Modifier.animateItem()) {
                Row(Modifier.fillMaxWidth().clickable {reminder=x}.padding(12.dp),verticalAlignment=Alignment.CenterVertically) {
                    IconButton(onClick={vm.updateReminder(x.copy(isCompleted=!x.isCompleted))}) {Icon(if(x.isCompleted) Icons.Rounded.CheckCircle else Icons.Outlined.RadioButtonUnchecked,"Toggle completed",tint=SleekPrimary)}
                    Column(Modifier.weight(1f)){Text(x.text,style=MaterialTheme.typography.titleMedium); Label(UiPrefs.formatDateTime(x.dueDate))}
                    Icon(Icons.Rounded.ChevronRight,null,tint=SleekTextSecondary)
                }
            } }
            item { Panel { MenuRow(Symbols.Gear,"Bill preferences",SleekPrimary,last=true){n.go(Page.BillSetup)} } }
        }
    }
    rule?.let {item ->
        var title by remember {mutableStateOf(item.title)}
        var amount by remember {mutableStateOf(if(item.amountMinor==0L) "" else Money.formatPlain(item.amountMinor,item.currencyCode))}
        var frequency by remember {mutableStateOf(item.frequency)}
        var account by remember {mutableStateOf(b.accounts.find {it.id==item.accountId} ?: b.accounts.first())}
        var due by remember {mutableLongStateOf(item.nextDueDate)}
        var auto by remember {mutableStateOf(item.note?.contains("[MANUAL]")!=true)}
        var income by remember {mutableStateOf(item.note?.contains("[TYPE:INCOME]")==true)}
        val periods=intervals
        val categories=if(income) incomeCategories else expenseCategories
        var choice by rememberSaveable(income){mutableStateOf(item.category.takeIf{it in categories} ?: if(income) "Salary" else defaultCategory)}
        val minor=Money.parse(amount,item.currencyCode)
        Sheet(if(item.id==0L) "Add bill or income" else item.title,{rule=null}) {
            if(item.isActive) {
                Segments(listOf("Bill","Income"),if(income) 1 else 0){income=it==1}
                Field(title,"Name",next=true){title=it};Field(amount,"Amount (${b.code})",numeric=true){amount=it}
                DateChoice(due,"Due date"){due=it}
                Choice("Category",choice,categories,getCategoryIcon(choice)){choice=categories[it]}
                Choice("Repeat",frequency.lowercase().replaceFirstChar{it.uppercase()},periods,Icons.Rounded.Repeat){frequency=periods[it].uppercase()}
                Choice("Account",account.name,b.accounts.map {it.name},Icons.Outlined.AccountBalanceWallet){account=b.accounts[it]}
                ToggleLine("Record automatically",auto,"Adds an entry on the due date. No money is sent."){auto=it}
                PrimaryAction(if(item.id==0L) "Add to calendar" else "Save changes",enabled=title.isNotBlank() && (minor ?: 0)>0) {
                    val edited=item.copy(title=title.trim(),category=choice,amountMinor=minor!!,startDate=if(due!=item.nextDueDate)due else item.startDate,nextDueDate=due,frequency=frequency,accountId=account.id,note=(if(auto) "" else "[MANUAL]")+(if(income) "[TYPE:INCOME]" else "[TYPE:EXPENSE]"))
                    if(item.id==0L) vm.insertRecurringRule(edited) else vm.updateRecurringRule(edited)
                    rule=null;notifyIfAllowed()
                }
                if(item.id!=0L) TextButton(onClick={
                    n.write("Entry recorded",{rule=null}) {
                        val updated=RecurringProcessor.post(this,item.id,true)
                        if(updated?.isActive==true && item.id>0) RecurringBillReminderScheduler.scheduleForRule(ctx,updated) else RecurringBillReminderScheduler.cancelForRule(ctx,item.id)
                    }
                },modifier=Modifier.align(Alignment.CenterHorizontally)){Text(if(item.note?.contains("[TYPE:INCOME]")==true) "Mark received & record income" else "Mark paid & record expense")}
            } else Text("This item is complete. Its transaction will stay in your ledger.")
            if(item.id!=0L) TextButton(onClick={confirmDelete=true},modifier=Modifier.align(Alignment.CenterHorizontally)){Text("Delete schedule",color=ExpenseRed)}
        }
    }
    reminder?.let {item ->
        var title by remember {mutableStateOf(item.text)}
        var whenDue by remember {mutableLongStateOf(item.dueDate)}
        var alert by remember {mutableStateOf(item.isEnabled)}
        Sheet(if(item.id==0L)"New reminder" else "Edit reminder",{reminder=null}) {
            Field(title,"Remind me to…"){title=it}
            DateChoice(whenDue,"Date"){whenDue=it}
            LineItem(Icons.Rounded.Schedule,"Time",whenDue.label("h:mm a")) {
                val cal=Calendar.getInstance().apply { timeInMillis=whenDue }
                TimePickerDialog(ctx,{_,h,m -> cal.set(Calendar.HOUR_OF_DAY,h);cal.set(Calendar.MINUTE,m);whenDue=cal.timeInMillis},cal.get(Calendar.HOUR_OF_DAY),cal.get(Calendar.MINUTE),false).show()
            }
            ToggleLine("Notify me",alert){alert=it}
            PrimaryAction("Save reminder",enabled=title.isNotBlank()) {
                if(item.id==0L)vm.insertReminder(title.trim(),whenDue,alert) else vm.updateReminder(item.copy(text=title.trim(),dueDate=whenDue,isEnabled=alert))
                reminder=null;if(alert)notifyIfAllowed()
            }
            if(item.id!=0L) TextButton(onClick={confirmDelete=true},modifier=Modifier.align(Alignment.CenterHorizontally)){Text("Delete reminder",color=ExpenseRed)}
        }
    }
    if(confirmDelete) Confirm("Delete this item?","Future notifications for this item will stop. Recorded transactions won’t change.","Delete",{confirmDelete=false}){
        rule?.let {vm.deleteRecurringRule(it)};reminder?.let {vm.deleteReminder(it)};confirmDelete=false;rule=null;reminder=null
    }
}
