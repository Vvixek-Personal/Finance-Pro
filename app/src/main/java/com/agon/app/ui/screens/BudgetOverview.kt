package com.agon.app.ui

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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.agon.app.data.*
import com.agon.app.ui.theme.*
import java.util.Calendar
import java.util.Locale
import kotlin.math.abs
import kotlin.math.roundToLong

@Composable
fun BudgetOverview() {
    val n=nav;val b=book;val vm=b.vm
    val categories by vm.expenseCategories.collectAsStateWithLifecycle()
    val include by vm.budgetIncludeRecurringBills.collectAsStateWithLifecycle()
    val warning=b.cfg.budgetWarningThresholdPercent
    val limit=Money.fromDouble(b.cfg.monthlyBudget,b.code)
    val current=b.month.label("MM-yyyy",Locale.US)
    val budgets=b.budgets.filter { it.monthYear in listOf(current,"ALL","") }
    val spend=remember(b.items,b.month,include,b.code) {
        val until=b.month.shift(months=1)
        b.items.filter {it.date in b.month until until && !it.income && it.external && (include || it.kind!="RECURRING")}.groupBy{it.category}.mapValues {(_,rows)->rows.sumOf {it.converted(b.code)}}
    }
    val used=spend.values.sum()
    val left=limit-used
    val ratio=if(limit==0L)0f else used.toFloat()/limit
    val period=Calendar.getInstance().apply {timeInMillis=b.today}
    val days=period.getActualMaximum(Calendar.DAY_OF_MONTH)
    val day=period.get(Calendar.DAY_OF_MONTH)
    val daysLeft=days-day+1
    var overall by rememberSaveable {mutableStateOf(false)}
    var edit by remember {mutableStateOf<Budget?>(null)}
    var config by rememberSaveable {mutableStateOf(false)}
    var confirm by remember {mutableStateOf(false)}
    fun add(){edit=Budget(category=categories.firstOrNull {cat->budgets.none{it.category==cat}} ?: categories.firstOrNull() ?: "Others",monthYear=current,currencyCode=b.code)}
    Column(Modifier.fillMaxSize()) {
        SettingsHeaderTitle("Budgets",n::back,trailing={RoundButton(Icons.Rounded.Tune,"Budget options"){config=true}})
        LazyColumn(Modifier.fillMaxSize().navigationBarsPadding(),contentPadding=PaddingValues(horizontal=sideInset,vertical=12.dp),verticalArrangement=Arrangement.spacedBy(15.dp)) {
            item {
                PlanHero(Symbols.Budget,when{limit==0L->"Spent this month";left<0L->"Over budget";else->"Left this month"},b.money(if(limit==0L)used else abs(left)),if(limit==0L)"No monthly limit" else "${b.money(used)} of ${b.money(limit)}", if(limit==0L) "Set limit" else "Edit limit",ratio,if(ratio>1f) ExpenseRed else if(ratio*100>=warning) WarningOrange else SleekPrimary){overall=true}
            }
            if(limit>0L) item {
                Panel { Row(Modifier.fillMaxWidth().padding(17.dp),verticalAlignment=Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {Label("Daily allowance");Spacer(Modifier.height(6.dp));AmountLabel(b.money(left.coerceAtLeast(0)/daysLeft),21,modifier=Modifier.fillMaxWidth(),privateValue=b.hidden);Label("$daysLeft ${if(daysLeft==1) "day" else "days"} left",size=12)}
                    VerticalDivider(Modifier.padding(horizontal=14.dp).height(44.dp),color=SleekBorder)
                    val projection=(used.toDouble()*days/day).roundToLong()
                    Column(Modifier.weight(1f)) {Label("Month-end estimate");Spacer(Modifier.height(6.dp));AmountLabel(b.money(projection),21,if(projection>limit)ExpenseRed else IncomeGreen,Modifier.fillMaxWidth(),b.hidden);Label(if(projection>limit)"Above target" else "Within target",size=12)}
                } }
            }
            item {Header("Category limits",link=if(budgets.isNotEmpty()) "Add" else null,onClick=::add)}
            if(budgets.isEmpty()) item { EmptyPanel(Icons.Outlined.PieChart,"No category limits","Set a separate spending limit for food, shopping or another category.","Set a limit",::add) }
            items(budgets.sortedByDescending {spend[it.category] ?: 0L},key={it.id}) { item->
                val spent=spend[item.category] ?: 0L
                val cap=Money.convert(item.amountLimitMinor,item.currencyCode,b.code)
                val progress=spent.toFloat()/cap.coerceAtLeast(1L)
                val tint=getCategoryColor(item.category)
                Panel(Modifier.animateItem(),onClick={edit=item}) {
                    Column(Modifier.padding(horizontal=16.dp,vertical=15.dp),verticalArrangement=Arrangement.spacedBy(11.dp)) {
                        Row(verticalAlignment=Alignment.CenterVertically) {
                            MiniIcon(getCategoryIcon(item.category),tint,39.dp);Spacer(Modifier.width(11.dp))
                            Column(Modifier.weight(1f)) {Text(item.category,style=MaterialTheme.typography.titleMedium,maxLines=1,overflow=TextOverflow.Ellipsis);Label("${b.money(spent)} of ${b.money(cap)}",size=12)}
                            if(!b.hidden) Text("${(progress*100).toInt()}%",style=MaterialTheme.typography.titleMedium,color=when{spent>cap -> ExpenseRed;progress*100>=warning->WarningOrange;else -> SleekTextPrimary})
                            Icon(Icons.Rounded.ChevronRight,null,tint=SleekTextSecondary,modifier=Modifier.size(19.dp))
                        }
                        ProgressTrack(progress,if(spent>cap) ExpenseRed else tint)
                        if(progress*100>=warning && !b.hidden) Label(if(spent>cap) "${b.money(spent-cap)} over the limit" else "${b.money(cap-spent)} remaining",color=if(spent>cap)ExpenseRed else WarningOrange)
                    }
                }
            }
        }
    }
    if(overall) {
        var amount by rememberSaveable {mutableStateOf(if(limit>0L) Money.formatPlain(limit,b.code) else "")}
        val minor=Money.parse(amount,b.code)
        Sheet("Monthly budget",{overall=false}) {
            Text("This limit applies each month. Category limits are tracked separately.",color=SleekTextSecondary)
            Field(amount,"Spending limit (${b.code})",numeric=true){amount=it}
            PrimaryAction("Save limit",enabled=(minor ?: 0L)>0L){vm.updateMonthlyBudget(Money.toDouble(minor!!,b.code));overall=false}
            if(limit>0L) TextButton(onClick={vm.updateMonthlyBudget(0.0);overall=false},modifier=Modifier.align(Alignment.CenterHorizontally)){Text("Remove monthly limit",color=ExpenseRed)}
        }
    }
    edit?.let { target->
        var category by rememberSaveable {mutableStateOf(target.category)}
        val existing=budgets.find {it.category==category}
        var limitText by rememberSaveable(category) {mutableStateOf(existing?.let {Money.formatPlain(Money.convert(it.amountLimitMinor,it.currencyCode,b.code),b.code)}.orEmpty())}
        val value=Money.parse(limitText,b.code)
        val choices=(categories+spend.keys).distinct().ifEmpty{listOf("Others")}
        Sheet("Category limit",{edit=null}) {
            if(target.id==0L) Choice("Category",category,choices,getCategoryIcon(category)){category=choices[it]}
            else Row(verticalAlignment=Alignment.CenterVertically){MiniIcon(getCategoryIcon(category),getCategoryColor(category));Spacer(Modifier.width(12.dp));Text(category,style=MaterialTheme.typography.titleLarge)}
            Field(limitText,"${b.today.label("MMMM")} limit (${b.code})",numeric=true){limitText=it}
            Label("Spent this month: ${b.money(spend[category] ?: 0L)}")
            PrimaryAction("Save limit",enabled=(value ?: 0)>0L && !n.busy) {
                val budget=Budget(id=existing?.id ?: 0L,category=category,monthYear=current,currencyCode=b.code,amountLimitMinor=value!!)
                n.write("Limit saved",{edit=null}){insertBudget(budget)}
            }
            if(existing!=null) TextButton(onClick={confirm=true},modifier=Modifier.align(Alignment.CenterHorizontally)){Text("Remove limit",color=ExpenseRed)}
        }
        if(confirm && existing!=null) Confirm("Remove this limit?","Your $category transactions will not change.","Remove",{confirm=false}){confirm=false;n.write("Limit removed",{edit=null}){deleteBudget(existing)}}
    }
    if(config) Sheet("Budget options",{config=false}) {
        ToggleLine("Include recurring bills",include,"Count scheduled payments once they’re recorded.",vm::toggleBudgetIncludeRecurringBills)
        Text("Highlight spending at",style=MaterialTheme.typography.titleMedium)
        Segments(listOf("75%","80%","90%","100%"),listOf(75,80,90,100).indexOf(warning).coerceAtLeast(0)){vm.updateBudgetWarningThresholdPercent(listOf(75,80,90,100)[it])}
        LineItem(Icons.Outlined.Category,"Manage categories",""){config=false;n.go(Page.Categories)}
    }
}
