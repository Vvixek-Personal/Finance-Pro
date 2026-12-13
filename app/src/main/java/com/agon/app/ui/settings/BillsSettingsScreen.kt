package com.agon.app.ui

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.agon.app.data.*
import com.agon.app.ui.projections.CashFlowProjector
import com.agon.app.ui.theme.*

val intervals=listOf("Once","Daily","Weekly","Monthly","Yearly")
val billOrders=listOf("Due date","Amount","Name")
@Composable
fun BillsSettingsScreen(viewModel:FinanceViewModel,onBack:()->Unit) {
    val b=book;val vm=viewModel
    val show by vm.billShowUpcomingDashboard.collectAsStateWithLifecycle()
    val days by vm.billUpcomingDays.collectAsStateWithLifecycle()
    val frequency by vm.billFrequency.collectAsStateWithLifecycle()
    val category by vm.billCategory.collectAsStateWithLifecycle()
    val order by vm.billSort.collectAsStateWithLifecycle()
    val categories by vm.expenseCategories.collectAsStateWithLifecycle()
    val window=listOf(3,7,14,30)
    val leads=listOf(0,1,3,7)
    val labels=listOf("On the due date","1 day before","3 days before","1 week before")
    val selectedLead=leads.indexOf(b.cfg.billReminderTiming.filter {it.isDigit()}.toIntOrNull()?:0).coerceAtLeast(0)
    var forecast by remember {mutableStateOf(false)}
    val cash=remember(b.items,b.rules,b.balance,b.today,b.code){CashFlowProjector.forecast(b.items,b.rules,b.balance,b.today,b.code)}
    PreferencesPage("Bill preferences",onBack){
        item {PrefCard {
            Text("New bills",style=MaterialTheme.typography.titleLarge)
            Choice("Category",category,categories,Icons.Outlined.Sell){vm.updateBills(category=categories[it])}
            Choice("Repeat",frequency.lowercase().replaceFirstChar{it.uppercase()},intervals,Icons.Outlined.Repeat){vm.updateBills(frequency=intervals[it].uppercase())}
            ToggleLine("Record automatically",b.cfg.billAutoMarkPaid,"Set the default for new bills. No payments are sent."){vm.dispatch(AppSettingsIntent.UpdateBillAutoMarkPaid(it))}
        }}
        item {PrefCard {
            Text("Reminders",style=MaterialTheme.typography.titleMedium)
            Choice("Notify",labels[selectedLead],labels,Symbols.Bell){vm.reminderLead(leads[it])}
            Choice("Sort bills by",billOrders[order],billOrders,Icons.Outlined.Sort){vm.updateBills(order=it)}
            ToggleLine("Show upcoming bills on Home",show){vm.updateBills(show=it)}
            if(show)Choice("Look ahead","$days days",window.map{"$it days"},Symbols.CalendarIcon){vm.updateBills(upcoming=window[it])}
        }}
        item {PrefCard {
            Text("30-day forecast",style=MaterialTheme.typography.titleLarge)
            Label("Estimated balance")
            AmountLabel(b.money(cash.last().balance),28,modifier=Modifier.fillMaxWidth(),privateValue=b.hidden)
            Text("Based on upcoming scheduled entries and your average daily spending over the last 30 days. Actual balances will vary.",color=SleekTextSecondary)
            TextButton(onClick={forecast=!forecast}){Text(if(forecast)"Hide daily forecast" else "Show daily forecast")}
        }}
        if(forecast)items(cash,key={it.date}){day->Panel(Modifier.animateItem()){Row(Modifier.fillMaxWidth().padding(16.dp),verticalAlignment=Alignment.CenterVertically){
            Column(Modifier.weight(1f)){Text(b.whenText(day.date),style=MaterialTheme.typography.titleMedium);if(day.scheduled.isNotEmpty())Label(day.scheduled.joinToString())}
            Text(b.money(day.balance),style=MaterialTheme.typography.titleMedium,color=if(day.balance<0)ExpenseRed else SleekTextPrimary)
        }}}
    }
}
