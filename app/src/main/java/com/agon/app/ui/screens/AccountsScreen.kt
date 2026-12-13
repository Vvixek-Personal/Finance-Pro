package com.agon.app.ui

import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.*
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.*
import com.agon.app.data.*
import com.agon.app.ui.theme.*

@Composable
fun AccountsScreen() {
    val n=nav;val b=book
    var edit by remember {mutableStateOf<Account?>(null)}
    var inspect by remember {mutableStateOf<Account?>(null)}
    var removing by remember {mutableStateOf<Account?>(null)}
    Column(Modifier.fillMaxSize()) {
        SettingsHeaderTitle("Accounts",n::back)
        LazyColumn(Modifier.fillMaxSize().navigationBarsPadding(),contentPadding=PaddingValues(horizontal=sideInset,vertical=12.dp),verticalArrangement=Arrangement.spacedBy(14.dp)) {
            item {
                Panel(onClick={n.go(Page.Assets)}) { Row(Modifier.padding(20.dp),verticalAlignment=Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) { Label("Total balance");AmountLabel(b.money(b.balance),31,modifier=Modifier.fillMaxWidth(),privateValue=b.hidden); Spacer(Modifier.height(8.dp));Label("Net worth & assets",color=SleekPrimary) }
                    ShortcutIcon(Symbols.Wallet)
                } }
            }
            item { Header("Your accounts",link="Transfer"){ if(b.accounts.size<2) edit=Account(name="",currencyCode=b.code) else n.add("TRANSFER") } }
            items(b.accounts,key={it.id}) { a ->
                Panel(Modifier.animateItem(),onClick={inspect=a}) {
                    Row(Modifier.fillMaxWidth().padding(15.dp),verticalAlignment=Alignment.CenterVertically) {
                        MiniIcon(when(a.type){"CASH"->Icons.Outlined.Payments;"SAVINGS"->Icons.Outlined.Savings;"CREDIT"->Icons.Outlined.CreditCard;"INVESTMENT"->Icons.Rounded.ShowChart;else->Icons.Outlined.AccountBalance},Color(AssetClass.fromAccountType(a.type).colorHex),46.dp)
                        Spacer(Modifier.width(12.dp))
                        Column(Modifier.weight(1f)) {Text(a.name,style=MaterialTheme.typography.titleMedium,color=SleekTextPrimary,maxLines=1,overflow=TextOverflow.Ellipsis);Label("${a.type.lowercase().replaceFirstChar {it.uppercase()}} · ${a.currencyCode}")}
                        Text(b.money(a.balanceMinor,a.currencyCode),color=if(a.balanceMinor<0) ExpenseRed else SleekTextPrimary,style=MaterialTheme.typography.titleMedium); Icon(Icons.Rounded.ChevronRight,null,tint=SleekTextSecondary,modifier=Modifier.size(19.dp))
                    }
                }
            }
            item { PrimaryAction("Add account") { edit=Account(name="",currencyCode=b.code) } }
        }
    }
    inspect?.let { a -> Sheet(a.name,{inspect=null}) {
        Text(b.money(a.balanceMinor,a.currencyCode),style=MaterialTheme.typography.displaySmall,color=SleekTextPrimary)
        LineItem(Icons.Outlined.ReceiptLong,"Transactions","${b.items.count{it.accountId==a.id}}") { inspect=null;n.activity(account=a.id) }
        LineItem(Symbols.Plus,"Record transaction","") {inspect=null;n.add(account=a.id)}
        if(b.accounts.size>1) LineItem(Symbols.Flow,"Transfer money",""){inspect=null;n.add("TRANSFER",account=a.id)}
        LineItem(Icons.Outlined.Edit,"Edit account","") {inspect=null;edit=a}
        if(b.accounts.size>1) TextButton(onClick={inspect=null;removing=a},modifier=Modifier.align(Alignment.CenterHorizontally)) { Text("Delete account",color=ExpenseRed) }
    } }
    edit?.let { item ->
        val types=listOf("BANK","CASH","SAVINGS","INVESTMENT","CREDIT")
        var type by remember {mutableStateOf(item.type)}
        var name by remember {mutableStateOf(item.name)}
        var amount by remember {mutableStateOf(if(item.id==0L) "" else Money.formatPlain(item.openingBalanceMinor,item.currencyCode))}
        val minor=if(amount.isBlank()) 0L else Money.parse(amount,item.currencyCode)
        val duplicate=b.accounts.any {it.id!=item.id && it.name.equals(name.trim(),true)}
        Sheet(if(item.id==0L) "New account" else "Edit account",{edit=null}) {
            Field(name,"Account name",next=true){name=it}
            if(duplicate)Text("An account already has this name.", color=ExpenseRed)
            Choice("Type",type.lowercase().replaceFirstChar{it.uppercase()},types.map {it.lowercase().replaceFirstChar {it.uppercase()}},Icons.Outlined.AccountBalance){type=types[it]}
            Field(amount,if(type=="CREDIT") "Opening debt (${item.currencyCode})" else "Opening balance (${item.currencyCode})",numeric=true){amount=it}
            PrimaryAction("Save account",enabled=name.isNotBlank() && !duplicate && minor!=null && !n.busy){
                val value=if(type=="CREDIT") -kotlin.math.abs(minor!!) else minor!!
                val updated=item.copy(name=name.trim(),type=type,openingBalanceMinor=value,openingBalance=Money.toDouble(value,item.currencyCode))
                n.write("Account saved",{
                    if(item.name==b.cfg.defaultPaymentMode)b.vm.dispatch(AppSettingsIntent.UpdateDefaultPaymentMode(updated.name))
                    if(item.id>0 && value!=item.openingBalanceMinor)b.vm.preserveOpeningBalance(item.id)
                    edit=null
                }){
                    if(item.id==0L) insertAccount(updated)
                    else if(value==item.openingBalanceMinor) {
                        val original=requireNotNull(getAccountById(item.id))
                        updateAccount(original.copy(name=updated.name,type=updated.type))
                    } else updateAccount(updated)
                }
            }
        }
    }
    removing?.let { target ->
        val replacement=b.accounts.first{it.id!=target.id}
        Confirm("Delete ${target.name}?","Its opening balance will be removed. Transactions and bills will move to ${replacement.name}.","Delete",{removing=null}) {
            n.write("Account removed",{removing=null}) {
                reassignExpensesAccount(target.id,replacement.id)
                dao.getRecurringRulesSnapshot().filter {it.accountId==target.id}.forEach { updateRecurringRule(it.copy(accountId=replacement.id)) }
                deleteAccount(target)
            }
        }
    }
}
