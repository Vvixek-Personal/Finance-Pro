package com.agon.app.ui

import android.content.Context
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.biometric.BiometricManager
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.*
import androidx.compose.material.icons.outlined.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.agon.app.data.*
import com.agon.app.ui.components.DataImporter
import com.agon.app.ui.components.ImportParseResult
import com.agon.app.ui.theme.*
import kotlinx.coroutines.*
import java.io.ByteArrayOutputStream
import java.io.File
import java.util.Locale

@Composable
fun PreferencesPage(title:String,back:()->Unit,action:(@Composable ()->Unit)?=null,content:LazyListScope.()->Unit){
    Column(Modifier.fillMaxSize()) {
        SettingsHeaderTitle(title,back,trailing=action)
        LazyColumn(Modifier.fillMaxSize().navigationBarsPadding().imePadding(),contentPadding=PaddingValues(start=sideInset,end=sideInset,top=12.dp,bottom=30.dp),verticalArrangement=Arrangement.spacedBy(16.dp),content=content)
    }
}
@Composable
fun PrefCard(content:@Composable ColumnScope.()->Unit) {
    Panel {Column(Modifier.fillMaxWidth().padding(17.dp),verticalArrangement=Arrangement.spacedBy(12.dp),content=content)}
}
@Composable
fun CategoriesTagsScreen(viewModel:FinanceViewModel,onBack:()->Unit) {
    var tab by rememberSaveable {mutableIntStateOf(0)}
    val types=listOf("Expense","Income","Goals","Tags")
    val kind=types[tab]
    val names by viewModel.names(kind).collectAsStateWithLifecycle()
    val icons by viewModel.categoryIcons.collectAsStateWithLifecycle()
    val labels by viewModel.showCategoryInTransactionList.collectAsStateWithLifecycle()
    var edit by rememberSaveable {mutableStateOf<String?>(null)}
    val b=book
    val visual=kind!="Tags"
    PreferencesPage("Categories & tags",onBack,{RoundButton(Symbols.Plus,if(visual)"Add category" else "Add tag",tint=SleekPrimary){edit=""}}){
        item {Segments(types,tab){tab=it}}
        item {Text(if(visual)"Tap a category to rename it or change its icon." else "Add a tag to your notes with #, then find it in Activity.",color=SleekTextSecondary)}
        item {Panel {
            names.forEachIndexed {index,name ->
                MenuRow(if(visual)getCategoryIcon(name,icons) else Icons.Rounded.Tag,name,getCategoryColor(name),last=index==names.lastIndex){edit=name}
            }
        }}
        if(visual)item {Panel {ToggleLine("Show category in Activity",labels,"Turn off to show account names instead.",viewModel::toggleCategoryLabels)}}
    }
    edit?.let { old ->
        var value by rememberSaveable{mutableStateOf(old)}
        var icon by rememberSaveable{mutableStateOf(icons[old])}
        val name=value.trim().removePrefix("#")
        val valid=name.isNotBlank() && name.length<=38 && names.none {it!=old && it.equals(name,true)} && listOf("Transfer","Locked Savings","Goal Withdrawal").none {it.equals(name,true)} && (visual || name.matches(Regex("[\\p{L}\\p{N}_]+")))
        val used=when(kind){"Tags"->b.items.any{it.note?.contains("#$old")==true};"Goals"->b.goals.any {it.category==old};else->b.items.any {it.category==old && it.income==(kind=="Income")} || b.budgets.any {it.category==old}}
        val words=if(visual) "category" else "tag"
        Sheet((if(old.isBlank()) "New " else "Edit ")+words,{edit=null}) {
            Field(value,"Name"){value=it}
            if(!valid && name.isNotEmpty()) Text(if(visual)"Choose a unique name under 39 characters." else "Use a unique tag with letters, numbers or underscores.",color=ExpenseRed)
            if(visual) {
                val symbols=listOf("Food","ShoppingBag","Coffee","ShoppingCart","Home","Car","Bus","Flight","Gift","Movie","Gaming","Work","Salary","Stocks","Electricity","Savings","Gym","Bank","Card","Wallet","Laptop","Health","Pets","School","Tools","BeachAccess","Calendar","Favorite","Star","Star") .distinct()
                symbols.chunked(6).forEach { row->
                    Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.spacedBy(7.dp)){row.forEach{symbol->
                        val selected=icon==symbol
                        Box(Modifier.weight(1f).aspectRatio(1f).background(if(selected)SleekPrimary else SleekInputBg,CircleShape).springTap {icon=symbol},contentAlignment=Alignment.Center){Icon(getCategoryIcon(symbol),symbol,Modifier.size(20.dp),tint=if(selected)onAccentColor else SleekTextSecondary)}
                    }}
                }
            }
            if(old.isNotBlank() && used && name!=old)Text("The change will also apply to existing entries.",color=SleekTextSecondary)
            PrimaryAction(if(old.isEmpty()) "Add $words" else "Save changes",enabled=valid){viewModel.saveName(kind,old.ifBlank{null},name,icon);edit=null}
            if(old.isNotEmpty()) TextButton(onClick={viewModel.saveName(kind,old,null);edit=null},enabled=names.size>1,modifier=Modifier.align(Alignment.CenterHorizontally)){Text(if(used) "Hide from choices" else "Delete $words",color=ExpenseRed)}
        }
    }
}

@Composable
fun SecuritySettingsScreen(viewModel:FinanceViewModel,onBack:()->Unit) {
    val cfg=book.cfg
    val enabled=!cfg.appPin.isNullOrBlank()
    var edit by remember{ mutableStateOf(false) }
    val bio=rememberBiometricStatus()==BiometricManager.BIOMETRIC_SUCCESS
    val durations=AutoLockDuration.entries
    PreferencesPage("App lock",onBack){
        item {PrefCard {
            MiniIcon(if(enabled) Icons.Outlined.Lock else Icons.Outlined.LockOpen,SleekPrimary,48.dp)
            Text(if(enabled) "Passcode enabled" else "Protect your ledger",style=MaterialTheme.typography.titleLarge)
            Text(if(enabled) "You’ll need your passcode to open Financer Pro. You can also lock it when you leave the app." else "Choose a four-digit passcode for this device. Keep it safe. If you forget it, you may need to erase the local data.",color=SleekTextSecondary)
            PrimaryAction(if(enabled)"Change passcode" else "Set a passcode"){edit=true}
        }}
        if(enabled) {
            item {Panel {
                if(bio || cfg.biometricEnabled) ToggleLine("Biometric unlock",cfg.biometricEnabled,"Use biometrics enrolled on this device."){ viewModel.dispatch(AppSettingsIntent.SetBiometricEnabled(it)) }
                else Text("Biometric unlock requires a supported device with a fingerprint or face enrolled.",Modifier.padding(16.dp),color=SleekTextSecondary)
                Column(Modifier.padding(horizontal=14.dp).padding(bottom=14.dp)) {Choice("Lock after",AutoLockDuration.fromString(cfg.autoLockDuration).label,durations.map{it.label},Icons.Outlined.Schedule){viewModel.dispatch(AppSettingsIntent.SetAutoLockDuration(durations[it].name))}}
            }}
            item { PrimaryAction("Lock now"){viewModel.lockNow()} }
        }
    }
    if(edit) ChangePinDialog(viewModel){edit=false}
}
@Composable
fun PrivacySettingsScreen(viewModel:FinanceViewModel,onBack:()->Unit) {
    val c=book.cfg
    PreferencesPage("Privacy",onBack){
        item {Panel {
            ToggleLine("Hide balances",c.privacyModeEnabled,"Open with amounts hidden. Tap the eye on Home to reveal them temporarily.",viewModel::togglePrivacyModeEnabled)
            ToggleLine("Hide transaction amounts",c.hideSensitiveAmounts,"Keep amounts masked in lists, even after revealing your balance."){viewModel.dispatch(AppSettingsIntent.SetHideSensitiveAmounts(it))}
            ToggleLine("Block screenshots",c.screenshotProtection,"Protect screenshots, recordings and previews in Recent apps."){viewModel.dispatch(AppSettingsIntent.SetScreenshotProtection(it))}
        }}
        item {Text("Your ledger stays on this device. Files and reports you choose to share can contain amounts, even when they are hidden on screen.",color=SleekTextSecondary)}
    }
}

@Composable
fun DataManagementScreen(viewModel:FinanceViewModel,onBack:()->Unit,onNavigateToLocalRecovery:()->Unit) {
    val b=book;val n=nav;val ctx=LocalContext.current;val scope=rememberCoroutineScope()
    var parse by remember {mutableStateOf<ImportParseResult?>(null)}
    var busy by remember {mutableStateOf(false)}
    var erase by remember {mutableStateOf(false)}
    var inside by remember {mutableStateOf("")}
    val pick=rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()){uri->
        if(uri!=null) scope.launch {
            busy=true
            parse=withContext(Dispatchers.IO){ DataImporter.parseFile(ctx,uri,b.code,b.accounts.first().id) }
            busy=false
        }
    }
    LaunchedEffect(b.items){inside=withContext(Dispatchers.IO){android.text.format.Formatter.formatFileSize(ctx,ctx.getDatabasePath(DATABASE_NAME).parentFile?.walkTopDown()?.filter{it.isFile && it.name.startsWith(DATABASE_NAME)}?.sumOf{ it.length() } ?: 0L)}}
    PreferencesPage("Import & storage",onBack){
        item {PrefCard {
            Text("Import transactions",style=MaterialTheme.typography.titleLarge)
            Text("Choose a CSV or JSON statement. Review the entries before adding them to one account. Use Backup & restore for a full ledger.",color=SleekTextSecondary)
            PrimaryAction("Choose a file",enabled=!busy){viewModel.suppressNextAutoLock();pick.launch(arrayOf("text/*","application/json","application/octet-stream","application/vnd.ms-excel"))}
        }}
        item {PrefCard {
            Text("On this device",style=MaterialTheme.typography.titleLarge)
            listOf("Transactions" to b.history.rows.size.toString(),"Accounts" to b.accounts.size.toString(),"Database size" to inside).forEach{(key,value)->Row{ Text(key,Modifier.weight(1f));Label(value) }}
            LineItem(Icons.Rounded.Restore,"Local recovery",""){onNavigateToLocalRecovery()}
            TextButton(onClick={File(ctx.cacheDir,"reports").deleteRecursively();n.message("Temporary reports cleared")}){Text("Clear temporary reports")}
        }}
        item {TextButton(onClick={erase=true},modifier=Modifier.fillMaxWidth()){Text("Erase financial data",color=ExpenseRed)}}
    }
    ProcessingDialog(busy,"Reading statement…","Checking dates, currencies and amounts")
    parse?.let {result ->
        var account by remember {mutableStateOf(b.accounts.first())}
        var skip by remember {mutableStateOf(true)}
        val rows=result.transactions.filter {it.external && it.currencyCode in CurrencyManager.getRatesMap() && it.amountMinor>0}
        val ignored=result.transactions.size-rows.size+result.errors.size
        Sheet("Import ${result.format}",{parse=null}) {
            Text("${rows.size} ${if(rows.size==1)"transaction" else "transactions"} ready",style=MaterialTheme.typography.titleLarge)
            if(ignored>0 || rows.isEmpty()) Text(if(rows.isEmpty()) "No eligible transactions. Check the file format and currency codes." else "$ignored skipped. Transfers and savings movements require a full backup.",color=SleekTextSecondary)
            rows.take(3).forEach{EntryPreview(it)}
            if(rows.isNotEmpty()) {
                Choice("Into account",account.name,b.accounts.map{it.name},Icons.Outlined.AccountBalanceWallet){account=b.accounts[it]}
                ToggleLine("Skip duplicates",skip,"Compare amount, date, category, description and account."){skip=it}
                var added by remember {mutableIntStateOf(0)}
                PrimaryAction("Import transactions",enabled=!n.busy){
                    val destination=account.id;val dedup=skip
                    n.write("",{parse=null;n.message("Imported $added of ${rows.size} transactions")}) {
                        fun fingerprint(t:Expense)=listOf(t.accountId,t.type,t.amountMinor,t.currencyCode,t.date/60000,t.category,t.note.orEmpty().trim())
                        val known=dao.getExpensesSnapshot().mapTo(mutableSetOf(),::fingerprint)
                        val batch=rows.map{it.copy(id=0,accountId=destination,imagePath=null)}.filter{!dedup || known.add(fingerprint(it))}
                        dao.insertEntries(batch);syncAccountBalance(destination);added=batch.size
                    }
                }
            }
        }
    }
    if(erase)Confirm("Erase financial data?","Accounts, transactions, goals, bills, reminders, receipts and recovery snapshots on this device will be erased. This can’t be undone.","Erase",{erase=false}){erase=false;viewModel.clearLedger()}
}
@Composable
private fun EntryPreview(t:Expense){
    val b=book
    Row(Modifier.fillMaxWidth(),verticalAlignment=Alignment.CenterVertically){
        ExpenseIcon(t,34.dp);Spacer(Modifier.width(10.dp));Column(Modifier.weight(1f)){Label(t.displayTitle,color=SleekTextPrimary);Label(UiPrefs.formatDate(t.date),size=12)};Text(b.money(t.amountMinor,t.currencyCode),fontWeight=FontWeight.Medium)
    }
}

@Composable
fun ExportDataScreen(viewModel:FinanceViewModel,onBack:()->Unit){
    val b=book;val n=nav;val ctx=LocalContext.current;val scope=rememberCoroutineScope()
    val formats=listOf("PDF","CSV","JSON","Image")
    val periods=listOf("All time","This month","Last month","Last 30 days","Custom")
    val types=listOf("All transactions","Expenses","Income")
    var format by rememberSaveable {mutableIntStateOf(0)}
    var period by rememberSaveable {mutableIntStateOf(0)}
    var kind by rememberSaveable {mutableIntStateOf(0)}
    var category by rememberSaveable {mutableStateOf("All categories")}
    var details by rememberSaveable {mutableStateOf(true)}
    var busy by remember {mutableStateOf(false)}
    var start by rememberSaveable {mutableLongStateOf(b.month)}
    var end by rememberSaveable {mutableLongStateOf(b.today)}
    val cats=remember(b.items){listOf("All categories")+b.items.map{it.category}.distinct().sorted()}
    val rows=remember(b.history,period,kind,category,start,end,b.today){
        val from=when(period){1->b.month;2->b.month.shift(months=-1);3->b.today.shift(-29);4->start.midnight();else->0L}
        val to=when(period){1->b.month.shift(months=1);2->b.month;3->b.today.shift(1);4->end.midnight().shift(1);else->Long.MAX_VALUE}
        b.history.rows.filter {it.date in from until to && (kind==0 || it.external && it.income==(kind==2)) && (category==cats.first() || category==it.category)}.map { tx ->
            val route=b.history[tx]
            if(route==null) tx else tx.copy(type="TRANSFER",note=listOf(route.title,route.memo).filter {it.isNotBlank()}.joinToString(" · "))
        }
    }
    PreferencesPage("Export & reports",onBack){
        item { PrefCard {
            Text("Format",style=MaterialTheme.typography.titleMedium)
            Segments(formats,format){format=it}
            Choice("Period",periods[period],periods,Symbols.CalendarIcon){period=it}
            if(period==4){DateChoice(start,"From"){start=it;end=maxOf(end,it)};DateChoice(end,"Through"){end=it;start=minOf(it,start)}}
            Choice("Type",types[kind],types,Symbols.Flow){kind=it}
            Choice("Category",category,cats,Icons.Outlined.GridView){category=cats[it]}
            if(format==0)ToggleLine("Include transactions",details){details=it}
        } }
        item {PrefCard {
            Text("${rows.size} transactions",style=MaterialTheme.typography.titleLarge)
            rows.take(3).forEach {EntryPreview(it)}
            if(rows.isEmpty())Text("No entries match these filters.",color=SleekTextSecondary)
            else Text(if(format==3)"The image summarizes this selection and lists recent entries." else "Reports include actual amounts. Only share them with people you trust.",color=SleekTextSecondary)
        }}
        item {PrimaryAction("Share ${formats[format]}",enabled=!busy && rows.isNotEmpty()){
            val range=if(period==4) "${UiPrefs.formatDate(start)} – ${UiPrefs.formatDate(end)}" else periods[period]
            val type=types[kind]
            scope.launch {
                busy=true
                try {
                    withContext(Dispatchers.IO){when(format){
                        0->DataExporter.sharePdfReport(ctx,rows,range,type,category,b.goals.totalSavings(b.code),0,details,b.code)
                        1->DataExporter.exportToCSV(ctx,rows,range,type,category,b.accounts.associate{it.id to it.name})
                        2->DataExporter.exportToJson(ctx,rows,range,type,category,b.code)
                        else->DataExporter.shareImageReport(ctx,rows,range,type,category,b.code)
                    }}
                }catch(_:Exception){n.message("Couldn’t create that report.")}
                finally{busy=false}
            }
        }}
    }
    ProcessingDialog(busy,"Creating report…","Preparing ${rows.size} transactions")
}

@Composable
fun BackupRestoreScreen(viewModel:FinanceViewModel,onBack:()->Unit){
    val ctx=LocalContext.current;val n=nav;val scope=rememberCoroutineScope();val cfg=book.cfg
    val db=viewModel.repository.database
    var pending by remember {mutableStateOf<LedgerBackup?>(null)}
    var codeInput by remember {mutableStateOf(false)}
    var text by remember {mutableStateOf("")}
    var busy by remember {mutableStateOf(false)}
    val clipboard=LocalClipboardManager.current
    fun task(work:suspend ()->Unit){
        if(busy)return
        scope.launch {
            busy=true
            try { work() }
            catch(_:Exception){n.message("Couldn’t process this backup. Check the file or code and try again.")}
            finally {busy=false}
        }
    }
    val export=rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/json")){uri-> if(uri!=null) task {
        val raw=LocalRecoveryManager.portable(ctx,db)
        withContext(Dispatchers.IO){ requireNotNull(ctx.contentResolver.openOutputStream(uri,"wt")).bufferedWriter().use{it.write(raw)} }
        n.message("Backup saved")
    } }
    val picker=rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()){uri-> if(uri!=null) task {
        pending=withContext(Dispatchers.IO){ LocalRecoveryManager.readPortable(readPrivateFile(ctx,uri)) }
    }}
    PreferencesPage("Backup & restore",onBack){
        item {Panel {
            ToggleLine("Daily snapshot",cfg.autoBackupEnabled,"Save one local copy on days you use the app. Keep the last ten copies.") {value ->viewModel.dispatch(AppSettingsIntent.SetAutoBackupEnabled(value)); if(value)task{AutoBackupManager.ensureTodaySnapshot(ctx)}}
            MenuRow(Icons.Outlined.Restore,"Local recovery",SleekPrimary,last=true){n.go(Page.Recovery)}
        }}
        item {PrefCard {
            Text("Portable backup",style=MaterialTheme.typography.titleLarge)
            Text("Includes your accounts, transactions, budgets, goals, reminders, schedules and profile. Photos, receipt files and your passcode stay on this device.",color=SleekTextSecondary)
            Text("The backup isn’t encrypted. Save it somewhere private.",color=ExpenseRed,style=MaterialTheme.typography.bodyMedium)
            PrimaryAction("Save backup file"){viewModel.suppressNextAutoLock();export.launch("Financer-${System.currentTimeMillis().label("yyyy-MM-dd",Locale.US)}.json")}
            TextButton(modifier=Modifier.align(Alignment.CenterHorizontally),onClick={task {
                val code=LocalRecoveryManager.portable(ctx,db,true)
                require(code.length<300000)
                clipboard.setText(AnnotatedString(code));n.message("Private backup code copied")
            }}){Text("Copy backup code")}
        }}
        item {Panel {
            MenuRow(Icons.Rounded.FileOpen,"Restore from file",SleekPrimary){viewModel.suppressNextAutoLock();picker.launch(arrayOf("application/json","text/*","application/octet-stream"))}
            MenuRow(Icons.Rounded.ContentPaste,"Restore from code",IncomeGreen,last=true){codeInput=true}
        }}
    }
    if(codeInput)Sheet("Restore from code",{codeInput=false;text=""}){
        Text("Paste a backup code from Financer Pro. Older portable codes are also supported.",color=SleekTextSecondary)
        OutlinedTextField(text,{text=it},modifier=Modifier.fillMaxWidth().heightIn(min=90.dp,max=160.dp),label={Text("Backup code")},maxLines=6)
        PrimaryAction("Review backup",enabled=text.isNotBlank()) {codeInput=false;val value=text;text="";task {pending=withContext(Dispatchers.Default){LocalRecoveryManager.readPortable(value)}}}
    }
    pending?.let{ copy->Confirm("Replace your ledger?","This backup contains ${copy.accounts.size} accounts and ${copy.expenses.size} transactions. Your current records will be saved as a local snapshot before they’re replaced.","Restore",{pending=null}){
        pending=null
        task{LocalRecoveryManager.restore(ctx,db,copy);viewModel.reloadRecords();n.message("Ledger restored")}
    }}
    ProcessingDialog(busy,"Processing backup…","Please keep Financer Pro open.")
}

internal fun readPrivateFile(context:Context,uri:Uri):String {
    val out=ByteArrayOutputStream()
    requireNotNull(context.contentResolver.openInputStream(uri)).use { stream ->
        val buf=ByteArray(8192)
        while(true){val count=stream.read(buf);if(count<0)break;require(out.size()+count<=24000000);out.write(buf,0,count)}
    }
    return out.toString("UTF-8")
}
