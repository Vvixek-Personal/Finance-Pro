package com.agon.app.ui

import androidx.compose.foundation.layout.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.agon.app.data.AppSettingsIntent
import com.agon.app.data.Money
import com.agon.app.ui.theme.*

@Composable
fun TransactionSettingsScreen(viewModel:FinanceViewModel,onBack:()->Unit) {
    val b=book;val c=b.cfg;val send=viewModel::dispatch
    val labels by viewModel.showCategoryInTransactionList.collectAsStateWithLifecycle()
    var threshold by remember {mutableStateOf(false)}
    PreferencesPage("Transactions",onBack){
        item {PrefCard {
            Text("Default entry",style=MaterialTheme.typography.titleMedium)
            Segments(listOf("Expense","Income"),if(c.defaultTxType=="INCOME")1 else 0){send(AppSettingsIntent.UpdateDefaultTxType(if(it==1)"INCOME" else "EXPENSE"))}
            val choices=listOf("First available")+b.accounts.map{it.name}
            Choice("Account",if(c.defaultPaymentMode in choices)c.defaultPaymentMode else choices.first(),choices,Icons.Outlined.AccountBalanceWallet){send(AppSettingsIntent.UpdateDefaultPaymentMode(choices[it]))}
        }}
        item {Panel {
            ToggleLine("Remember category",c.rememberLastCategory,"Use your last category for each transaction type."){send(AppSettingsIntent.UpdateRememberLastCategory(it))}
            ToggleLine("Suggest categories",c.autoSuggestCategory,"Suggest a match when you type a description."){send(AppSettingsIntent.UpdateAutoSuggestCategory(it))}
            ToggleLine("Confirm deletions",c.confirmTxDelete){send(AppSettingsIntent.UpdateConfirmTxDelete(it))}
            ToggleLine("Play a sound",c.soundFeedbackEnabled,"Use a quiet click after a successful save."){send(AppSettingsIntent.UpdateSoundFeedbackEnabled(it))}
        }}
        item {Panel {
            ToggleLine("Large amount warning",c.highAmountWarningEnabled,"Ask before saving an amount above your limit."){send(AppSettingsIntent.UpdateHighAmountWarning(it,c.highAmountThreshold))}
            if(c.highAmountWarningEnabled)MenuRow(Icons.Outlined.Notifications,"Warning limit",WarningOrange,b.money(Money.fromDouble(c.highAmountThreshold,b.code)),true){threshold=true}
        }}
        item {Panel {
            ToggleLine("Group by date",c.groupByDate){send(AppSettingsIntent.UpdateGroupByDate(it))}
            ToggleLine("Show category labels",labels,update=viewModel::toggleCategoryLabels)
            ToggleLine("Hold to edit",c.longPressToEdit,update=viewModel::toggleLongPressToEdit)
        }}
        item {PrefCard {
            Text("Default analytics period",style=MaterialTheme.typography.titleMedium)
            val periods=listOf("7D","30D","1Y")
            Segments(listOf("7 days","30 days","12 months"),periods.indexOf(c.defaultAnalyticsPeriod).coerceAtLeast(0)){send(AppSettingsIntent.UpdateDefaultAnalyticsPeriod(periods[it]))}
        }}
    }
    if(threshold) {
        var text by remember{mutableStateOf(Money.formatPlain(Money.fromDouble(c.highAmountThreshold,b.code),b.code))}
        val amount=Money.parse(text,b.code)
        Sheet("Warning limit",{threshold=false}){
            Field(text,"Amount (${b.code})",numeric=true){text=it}
            PrimaryAction("Save limit",enabled=(amount ?: 0)>0){send(AppSettingsIntent.UpdateHighAmountWarning(true,Money.toDouble(amount!!,b.code)));threshold=false}
        }
    }
}
