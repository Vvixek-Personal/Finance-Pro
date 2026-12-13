package com.agon.app.ui

import android.net.Uri
import android.media.AudioManager
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.BackHandler
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.*
import androidx.compose.animation.core.*
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.lazy.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.*
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.*
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.input.*
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.*
import androidx.compose.ui.window.Dialog
import androidx.core.content.FileProvider
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil3.compose.AsyncImage
import com.agon.app.R
import com.agon.app.data.*
import com.agon.app.ui.theme.*
import java.io.File
import kotlinx.coroutines.launch
import kotlin.math.sin

/** A move has one visible amount, even though each account keeps its own posting. */
internal data class MoneyRoute(
    val from: String, val to: String, val label: String,
    val destinationId: Long? = null, val memo: String = ""
) {
    val title get() = "$from → $to"
}

internal class ActivityHistory(entries: List<Expense>, accounts: List<Account>, goals: List<SavingsGoal>) {
    val rows: List<Expense>
    private val routes = mutableMapOf<Long, MoneyRoute>()
    operator fun get(entry: Expense) = routes[entry.id]

    init {
        val names = accounts.associate { it.id to it.name }
        val targets = goals.associate { it.id to it.name }
        val credits = entries.asSequence().filter { it.kind == "TRANSFER_IN" }.associateBy { it.id }
        val paired = mutableSetOf<Long>()
        for (entry in entries) {
            if (entry.external) continue
            val account = names[entry.accountId] ?: "Account"
            val note = entry.note.orEmpty()
            if (entry.saving) {
                val goal = targets[entry.goalId] ?: note.removePrefix("Saved for ").removePrefix("Withdrew from ").ifBlank { "Savings" }
                routes[entry.id] = if (entry.income) MoneyRoute(goal,account,"Goal withdrawal")
                    else MoneyRoute(account,goal,"Goal deposit")
                continue
            }
            // The repository inserts OUT then IN in a single transaction. Don't hide an unmatched leg.
            val credit = credits[entry.id + 1]?.takeIf {
                entry.kind == "TRANSFER_OUT" && it.date == entry.date && it.amountMinor == entry.amountMinor &&
                    it.currencyCode == entry.currencyCode && it.originalAmountMinor == entry.originalAmountMinor &&
                    it.originalCurrencyCode == entry.originalCurrencyCode
            }
            if (credit != null) {
                paired.add(credit.id)
                val memo = if (note.startsWith("Transfer to ") && credit.note?.startsWith("Transfer from ")==true) ""
                    else note.substringBeforeLast(" (➔ ")
                val route = MoneyRoute(account, names[credit.accountId] ?: "Account", "Transfer", credit.accountId, memo)
                routes[entry.id] = route
                routes[credit.id] = route
            } else if (entry.id !in routes) {
                val other = if (entry.income) note.substringAfter("Transfer from ", "") else note.substringAfter("Transfer to ", "")
                val peer = other.ifBlank { "Other account" }
                val memo = if (other.isBlank()) note else ""
                routes[entry.id] = if (entry.income) MoneyRoute(peer,account,"Transfer",memo=memo)
                    else MoneyRoute(account,peer,"Transfer",memo=memo)
            }
        }
        rows = if (paired.isEmpty()) entries else entries.filterNot { it.id in paired }
    }
}

private fun Book.entryAmount(entry: Expense): String {
    if (hidden || UiPrefs.maskRowAmounts) return "••••••"
    val sign = when { !entry.external -> ""; entry.income -> "+"; else -> "−" }
    return sign + money(entry.amountMinor,entry.currencyCode)
}

private val logos = mapOf("starbucks" to R.drawable.merchant_starbucks,"paypal" to R.drawable.merchant_paypal,"apple" to R.drawable.merchant_apple,
    "spotify" to R.drawable.merchant_spotify,"nike" to R.drawable.merchant_nike,"uber" to R.drawable.merchant_uber,"netflix" to R.drawable.merchant_netflix,
    "google" to R.drawable.merchant_google,"airbnb" to R.drawable.merchant_airbnb,"figma" to R.drawable.merchant_figma)
internal fun transactionGlyph(category: String, custom: Map<String,String>): ImageVector {
    if (category in custom) return getCategoryIcon(category, custom)
    return when (category.lowercase()) {
        "food", "dining" -> Symbols.Dining
        "shopping" -> Symbols.Bag
        "groceries" -> Symbols.Basket
        "bills" -> Symbols.Bill
        "rent", "home" -> Symbols.House
        "salary", "income" -> Symbols.Earnings
        "transport" -> Icons.Outlined.DirectionsTransit
        "travel" -> Icons.Outlined.FlightTakeoff
        "health" -> Icons.Outlined.MonitorHeart
        "freelance" -> Icons.Outlined.WorkOutline
        "entertainment" -> Icons.Outlined.LocalActivity
        "subscriptions" -> Icons.Outlined.EventRepeat
        "investments" -> Icons.Outlined.ShowChart
        "others" -> Icons.Outlined.LocalOffer
        else -> getCategoryIcon(category,custom)
    }
}

@Composable
fun ExpenseIcon(tx:Expense,size:Dp=42.dp) {
    val merchant=remember(tx.displayTitle,tx.external) {
        if (tx.external) logos.entries.firstOrNull { tx.displayTitle.startsWith(it.key,ignoreCase=true) }?.value else null
    }
    val motion = LocalAnimationsEnabled.current
    val detail = size >= 54.dp
    val reveal = if (detail) remember(tx.id) { Animatable(if(motion) 0f else 1f) } else null
    if(reveal!=null) LaunchedEffect(motion,tx.id) { reveal.animateTo(1f,appSpring(motion,.68f,285f)) }
    val iconMotion = if (reveal==null) Modifier else Modifier.graphicsLayer {
        scaleX = .78f + .22f * reveal.value; scaleY = scaleX
    }
    Box(Modifier.size(size).then(iconMotion),contentAlignment=Alignment.Center) {
        if (merchant!=null) Artwork(merchant,Modifier.fillMaxSize().clip(CircleShape)) else {
            val icons by book.vm.categoryIcons.collectAsStateWithLifecycle()
            val glyph = when {
                tx.saving -> if (tx.income) Symbols.Withdraw else Symbols.Deposit
                tx.transfer -> Symbols.Exchange
                else -> transactionGlyph(tx.category,icons)
            }
            val ink = when {
                tx.saving || tx.transfer -> SleekPrimary
                tx.income -> IncomeGreen
                else -> lerp(getCategoryColor(tx.category), SleekTextPrimary, if(isDarkModeActive) .5f else .32f)
            }
            Box(Modifier.fillMaxSize().background(tintedChipBg(ink),CircleShape),contentAlignment=Alignment.Center) {
                Icon(glyph,null,Modifier.size(size*.55f),tint=ink)
            }
        }
        if (reveal!=null) {
            val color = when { !tx.external -> SleekPrimary; tx.income -> IncomeGreen; else -> ExpenseRed }
            Box(Modifier.align(Alignment.BottomEnd).size(25.dp).graphicsLayer {
                scaleX=reveal.value; scaleY=reveal.value; rotationZ=(1f-reveal.value)*-32f
            }.background(color,CircleShape).border(2.dp,SleekSurface,CircleShape),contentAlignment=Alignment.Center) {
                Icon(if(tx.income) Symbols.In else Symbols.Out,if(tx.income) "Inflow" else "Outflow",Modifier.size(16.dp),tint=textColorFor(color))
            }
        }
    }
}
@Composable
fun EntryList(list:List<Expense>) {
    Panel { list.forEachIndexed { i,t -> EntryRow(t,i!=list.lastIndex) } }
}
@Composable
fun EntryRow(tx:Expense,line:Boolean=true,grouped:Boolean=false,inset:Dp=16.dp) {
    val b=book;val n=nav
    val move=b.history[tx]
    val amount=b.entryAmount(tx)
    val tags=tx.note?.split(' ','\n')?.filter { it.startsWith("#") }?.joinToString(" ").orEmpty()
    val whenText=if(grouped) tx.date.label("h:mm a") else b.whenText(tx.date)
    val showCategory by b.vm.showCategoryInTransactionList.collectAsStateWithLifecycle()
    val category=move?.label ?: if(showCategory) tx.category else b.accounts.find {it.id==tx.accountId}?.name.orEmpty()
    val source=remember { MutableInteractionSource() }
    val pressed by source.collectIsPressedAsState()
    val haptic=LocalHapticFeedback.current
    val tactile=LocalHapticsEnabled.current
    val scale by animateFloatAsState(if(pressed) .88f else 1f,appSpring(.63f,700f),label="press transaction")
    Row(Modifier.fillMaxWidth().combinedClickable(interactionSource=source,indication=LocalIndication.current,
        onLongClick={ if(b.cfg.longPressToEdit && !tx.transfer && !tx.saving) n.editor=Draft(tx,tx.type,tx.date) else n.detail=tx },
        onClick={ if(tactile) haptic.performHapticFeedback(HapticFeedbackType.ContextClick); n.detail=tx })
        .padding(horizontal=inset,vertical=if(tight) 10.dp else 12.dp),verticalAlignment=Alignment.CenterVertically) {
        Box(Modifier.graphicsLayer { scaleX=scale; scaleY=scale }) { ExpenseIcon(tx,38.dp) }
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f)) {
            Text(move?.title ?: tx.displayTitle,style=MaterialTheme.typography.titleMedium,fontSize=15.sp,color=SleekTextPrimary,maxLines=1,overflow=TextOverflow.Ellipsis)
            Spacer(Modifier.height(2.dp));Label(listOf(category,whenText,if(b.cfg.showTransactionTags) tags else "").filter {it.isNotBlank()}.joinToString(" · "),size=13)
        }
        Spacer(Modifier.width(8.dp))
        Text(amount,style=MaterialTheme.typography.titleMedium,fontSize=if(amount.length>12) 13.sp else 15.sp,
            color=when { move!=null -> SleekPrimary; tx.income -> IncomeGreen; else -> SleekTextPrimary },maxLines=1,overflow=TextOverflow.Ellipsis)
    }
    if(line) HorizontalDivider(Modifier.padding(start=inset+50.dp,end=inset),thickness=.7.dp,color=SleekBorder)
}

@Composable
fun SearchField(query:String,hint:String,modifier: Modifier=Modifier,update:(String)->Unit) {
    val focus=LocalFocusManager.current
    BasicTextField(query,update,modifier.fillMaxWidth().testTag("search_field"),
        textStyle=MaterialTheme.typography.bodyLarge.copy(color=SleekTextPrimary),singleLine=true,
        cursorBrush=SolidColor(SleekPrimary),keyboardOptions=KeyboardOptions(imeAction=ImeAction.Search),
        keyboardActions=KeyboardActions(onSearch={focus.clearFocus()}),
        decorationBox={ inner ->
            Row(Modifier.fillMaxWidth().background(SleekSurface,SoftShape).heightIn(min=49.dp).padding(start=14.dp,end=6.dp),verticalAlignment=Alignment.CenterVertically) {
                Icon(Icons.Rounded.Search,null,Modifier.size(23.dp),tint=SleekTextSecondary)
                Spacer(Modifier.width(9.dp))
                Box(Modifier.weight(1f),contentAlignment=Alignment.CenterStart) {
                    if(query.isEmpty()) Text(hint,color=SleekTextSecondary,fontSize=15.sp,maxLines=1)
                    inner()
                }
                if(query.isNotEmpty()) IconButton(onClick={update("")}) {Icon(Icons.Rounded.Cancel,"Clear",Modifier.size(20.dp),tint=SleekTextSecondary)}
            }
        })
}
internal fun Expense.matchesSearch(query:String,accountName:String?):Boolean = query.isBlank() ||
    category.contains(query,true) || note?.contains(query,true)==true || accountName?.contains(query,true)==true ||
    Money.formatPlain(amountMinor,currencyCode).contains(query.replace(",",""))

@Composable
fun TransactionsScreen(state:LazyListState) {
    val n=nav;val b=book
    var q by rememberSaveable { mutableStateOf("") }
    var type by rememberSaveable { mutableIntStateOf(0) }
    var account by rememberSaveable { mutableStateOf<Long?>(null) }
    var category by rememberSaveable { mutableStateOf<String?>(null) }
    var period by rememberSaveable { mutableIntStateOf(0) }
    var from by rememberSaveable {mutableLongStateOf(b.month)}
    var to by rememberSaveable {mutableLongStateOf(b.today)}
    var filters by remember { mutableStateOf(false) }
    val periods=listOf("All time","This month","Last month","Last 7 days","Custom range")
    fun reset() {q="";type=0;account=null;category=null;period=0}
    LaunchedEffect(n.filterReset){
        if(n.filterReset>0){
            q=n.activityQuery;account=n.activityAccount;category=n.activityCategory;type=n.activityType
            val dates=n.activityRange
            if(dates!=null){from=dates.first;to=dates.last}
            period=when { dates==null -> 0; from==b.month && to==b.month.shift(months=1)-1 -> 1;from==b.month.shift(months=-1) && to==b.month-1 -> 2;else -> 4 }
            state.scrollToItem(0);n.filterReset=0
        }
    }
    val results=remember(q,type,account,category,period,b.history,b.today,from,to) {
        val start=when(period) {1->b.month;2->b.month.shift(months=-1);3->b.today.shift(-6);4->from.midnight();else->0L}
        val end=when(period) {1->b.month.shift(months=1);2->b.month;3->b.today.shift(1);4->to.midnight().shift(1);else->Long.MAX_VALUE}
        val names=b.accounts.associate { it.id to it.name }
        b.history.rows.filter { t ->
            val move=b.history[t]
            (account==null || t.accountId==account || move?.destinationId==account) && (category==null || t.category==category) && t.date>=start && t.date<end &&
            when(type) {1-> !t.income && t.external;2->t.income && t.external;3->!t.external;else->true} &&
                (t.matchesSearch(q.trim(),names[t.accountId]) || move?.title?.contains(q,true)==true || move?.label?.contains(q,true)==true)
        }
    }
    val groups=remember(results,b.cfg.groupByDate) { if(b.cfg.groupByDate) results.groupBy {it.date.midnight()} else mapOf(0L to results) }
    LazyColumn(Modifier.fillMaxSize().imePadding(),state,contentPadding=listInsets()) {
        item {
            PageTitle(b.tr("Transactions")) { RoundButton(Icons.Rounded.Tune,"Filters",dot=period!=0||account!=null||category!=null) {filters=true} }
            SearchField(q,"Search transactions or tags"){q=it}
            Spacer(Modifier.height(15.dp))
            Segments(listOf("All","Expenses","Income","Transfers"),type) {type=it}
            if(period!=0 || category!=null || account!=null) Row(Modifier.fillMaxWidth().padding(top=12.dp),verticalAlignment=Alignment.CenterVertically) {
                Label(listOfNotNull(when(period){0->null;4->"${from.label("MMM d")} – ${to.label("MMM d")}";else->periods[period]},category,b.accounts.find {it.id==account}?.name).joinToString(" · "),Modifier.weight(1f))
                Text("Clear filters",Modifier.springTap {reset()},color=SleekPrimary)
            }
        }
        if(results.isEmpty()) item { Spacer(Modifier.height(18.dp)); EmptyPanel(Icons.Outlined.ReceiptLong,if(b.items.isEmpty()) "No transactions" else "No matches",if(b.items.isEmpty()) "Use + to record your first transaction." else "Try a different search or clear the filters.",if(b.items.isEmpty()) "Add transaction" else "Clear filters"){if(b.items.isEmpty()) n.add() else reset()} }
        else groups.forEach { (date,entries) ->
            item("day$date") { Text(if(date==0L) "All transactions" else b.whenText(date),Modifier.padding(top=21.dp,bottom=9.dp),style=MaterialTheme.typography.titleMedium,color=SleekTextPrimary) }
            itemsIndexed(entries,key={_,t->t.id}) { i,tx ->
                val top=if(i==0) 18.dp else 0.dp;val bottom=if(i==entries.lastIndex) 18.dp else 0.dp
                val scope=rememberCoroutineScope()
                val swipe=rememberSwipeToDismissBoxState(positionalThreshold={it*.44f})
                SwipeToDismissBox(state=swipe,modifier=Modifier.animateItem().clip(RoundedCornerShape(top,top,bottom,bottom)),
                    enableDismissFromStartToEnd=false,gesturesEnabled=!tx.saving,
                    backgroundContent={Box(Modifier.fillMaxSize().background(if(swipe.dismissDirection==SwipeToDismissBoxValue.Settled) SleekSurface else ExpenseRed).padding(end=25.dp),contentAlignment=Alignment.CenterEnd){Icon(Icons.Outlined.Delete,"Delete",tint=Color.White)}},
                    onDismiss={n.requestDelete(listOf(tx));scope.launch{swipe.reset()}}) {
                    Column(Modifier.fillMaxWidth().background(SleekSurface)) { EntryRow(tx,i<entries.lastIndex,date!=0L) }
                }
            }
        }
    }
    if(filters) Sheet("Filters",{filters=false}) {
        val accounts=b.accounts;val categories=b.items.map {it.category}.distinct().sorted()
        Choice("Period",periods[period],periods,Symbols.CalendarIcon) {period=it}
        if(period==4) {DateChoice(from,"From"){from=it;if(it>to)to=it};DateChoice(to,"Through"){to=it;if(it<from)from=it}}
        Choice("Account",accounts.find {it.id==account}?.name ?: "All accounts",listOf("All accounts")+accounts.map {it.name},Icons.Outlined.AccountBalanceWallet){account=accounts.getOrNull(it-1)?.id}
        Choice("Category",category ?: "All categories",listOf("All categories")+categories,Icons.Outlined.GridView){category=categories.getOrNull(it-1)}
        PrimaryAction("Show ${results.size} ${if(results.size==1) "transaction" else "transactions"}") {filters=false}
        TextButton(onClick={reset();filters=false},modifier=Modifier.align(Alignment.CenterHorizontally)){Text("Reset filters")}
    }
}
/** A single flight illustrates direction, then settles into a static arrow. */
@Composable
private fun TransferJourney(tx: Expense) {
    val motion=LocalAnimationsEnabled.current
    val flight=remember(tx.id) { Animatable(if(motion) 0f else 1f) }
    LaunchedEffect(motion,tx.id) { flight.animateTo(1f,appTween(motion,710,FastOutSlowInEasing)) }
    val tint=SleekPrimary
    Box(Modifier.size(176.dp,76.dp),contentAlignment=Alignment.BottomCenter) {
        Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.SpaceBetween,verticalAlignment=Alignment.CenterVertically) {
            MiniIcon(if(tx.saving && tx.income) Symbols.Goal else Symbols.Wallet,tint,48.dp)
            Icon(Icons.Rounded.East,"Transfer direction",Modifier.size(26.dp).graphicsLayer {
                alpha=((flight.value-.75f)*4f).coerceIn(0f,1f)
            },tint=tint)
            Box(Modifier.iconLift(delayMs=530,height=5.dp,tilt=8f)) {
                MiniIcon(if(tx.saving && !tx.income) Symbols.Goal else Icons.Outlined.AccountBalance,tint,48.dp)
            }
        }
        if(motion) Icon(Symbols.Earnings,null,Modifier.padding(bottom=12.dp).size(24.dp).graphicsLayer {
            val p=flight.value
            val arc=sin(p*Math.PI).toFloat()
            translationX=(p-.5f)*128.dp.toPx()
            translationY=-37.dp.toPx()*arc
            rotationZ=22f*(2*p-1)*arc
            alpha=(arc*3).coerceIn(0f,1f)
        },tint=tint)
    }
}

@Composable
fun EntryDetail(tx:Expense) {
    val b=book;val n=nav
    var zoom by remember {mutableStateOf(false)}
    val receipt = tx.imagePath
    val move=b.history[tx]
    Sheet(move?.label ?: "Transaction",{n.detail=null}) {
        Column(Modifier.fillMaxWidth(),horizontalAlignment=Alignment.CenterHorizontally,verticalArrangement=Arrangement.spacedBy(7.dp)) {
            if(move!=null) TransferJourney(tx) else {
                ExpenseIcon(tx,64.dp)
                Text(tx.displayTitle,style=MaterialTheme.typography.titleLarge,color=SleekTextPrimary)
            }
            Text(b.entryAmount(tx),style=MaterialTheme.typography.displaySmall,color=if(tx.external && tx.income) IncomeGreen else SleekTextPrimary)
        }
        val notes=move?.memo ?: tx.note.orEmpty().substringAfter('\n',"")
        val labels=if(move!=null) listOf("From" to move.from,"To" to move.to) else
            listOf("Category" to tx.category,"Account" to (b.accounts.find { it.id==tx.accountId }?.name ?: "Account"))
        (labels+listOf("Date" to UiPrefs.formatDateTime(tx.date),"Notes" to notes)).filter{it.second.isNotBlank()}.forEach { (name,value) ->
            Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.spacedBy(16.dp)) { Text(name,color=SleekTextSecondary); Text(value,Modifier.weight(1f),color=SleekTextPrimary,textAlign=TextAlign.End,fontWeight=FontWeight.Medium) }
        }
        if(!receipt.isNullOrBlank()) { AsyncImage(model=receipt,contentDescription="Open receipt",modifier=Modifier.fillMaxWidth().height(128.dp).clip(SoftShape).clickable {zoom=true},contentScale=ContentScale.Crop) }
        if(tx.saving) PrimaryAction("Manage goals"){n.detail=null;n.go(Page.Goals)}
        else {
            if(!tx.transfer) Row(horizontalArrangement=Arrangement.spacedBy(10.dp)) {
                PrimaryAction("Edit",Modifier.weight(1f)) { n.detail=null;n.editor=Draft(existing=tx,type=tx.type,date=tx.date) }
                Box(Modifier.weight(1f).heightIn(min=52.dp).springTap { n.detail=null;n.editor=Draft(type=tx.type,copy=tx) }.background(SleekInputBg,SoftShape),contentAlignment=Alignment.Center) { Text("Duplicate",style=MaterialTheme.typography.titleMedium,color=SleekPrimary) }
            }
            TextButton(onClick={n.detail=null;n.requestDelete(listOf(tx))},modifier=Modifier.align(Alignment.CenterHorizontally)){Text(if(tx.transfer) "Delete transfer" else "Delete transaction",color=ExpenseRed)}
        }
    }
    if(zoom) Dialog(onDismissRequest={zoom=false}) { AsyncImage(model=receipt,contentDescription="Receipt",modifier=Modifier.fillMaxWidth().clickable {zoom=false}) }
}

// The amount is always a real editor: keyboard, paste, selection and the keypad operate on the same value.
@Composable
private fun AmountInput(
    input: TextFieldValue, code: String, compact: Boolean, showPad: (() -> Unit)?,
    change: (TextFieldValue) -> Unit, done: () -> Unit
) {
    val symbol = CurrencyManager.getSymbol(code)
    val focus = LocalFocusManager.current
    val enabled = LocalAnimationsEnabled.current
    val length = input.text.length + symbol.length
    val fontSize by animateFloatAsState(
        when { length>13 -> 21f; length>10 -> 26f; compact -> 33f; length>7 -> 36f; else -> 44f },
        appSpring(enabled,.92f,440f),label="amount size"
    )
    val style = MaterialTheme.typography.displayMedium.copy(
        fontSize=fontSize.sp,lineHeight=(fontSize*1.2f).sp,letterSpacing=(-fontSize*.035f).sp,
        color=SleekTextPrimary,textAlign=TextAlign.Center
    )
    val prefix = remember(symbol) { VisualTransformation { raw ->
        if(raw.isEmpty()) TransformedText(raw,OffsetMapping.Identity) else
            TransformedText(AnnotatedString(symbol)+raw,object:OffsetMapping {
                override fun originalToTransformed(offset:Int)=offset+symbol.length
                override fun transformedToOriginal(offset:Int)=(offset-symbol.length).coerceAtLeast(0)
            })
    } }
    Box(Modifier.fillMaxWidth(),contentAlignment=Alignment.Center) {
        BasicTextField(value=input,onValueChange={ incoming ->
            val cleaned=Money.cleanInput(incoming.text)
            if(cleaned.length<=20 || cleaned.length<input.text.length) {
                change(if(cleaned==incoming.text) incoming else TextFieldValue(cleaned,TextRange(cleaned.length)))
            }
        }, modifier=Modifier.fillMaxWidth().testTag("transaction_amount").semantics {contentDescription="Amount in $code"},
            textStyle=style, singleLine=true, visualTransformation=prefix, cursorBrush=SolidColor(SleekPrimary),
            keyboardOptions=KeyboardOptions(keyboardType=KeyboardType.Decimal,imeAction=ImeAction.Done),
            keyboardActions=KeyboardActions(onDone={focus.clearFocus();done()}),
            decorationBox={inner->
                Box(Modifier.fillMaxWidth().heightIn(min=if(compact)52.dp else 76.dp).padding(horizontal=36.dp),contentAlignment=Alignment.Center) {
                    if(input.text.isEmpty()) Text(symbol+Money.formatPlain(0,code),style=style,color=SleekTextSecondary.copy(.62f))
                    inner()
                }
            })
        if(showPad!=null) IconButton(onClick={focus.clearFocus();showPad()},modifier=Modifier.align(Alignment.CenterEnd).size(40.dp)) {
            Icon(Icons.Outlined.Dialpad,"Edit amount",tint=SleekPrimary,modifier=Modifier.size(21.dp))
        } else if(input.text.isNotEmpty()) IconButton(onClick={change(TextFieldValue())},modifier=Modifier.align(Alignment.CenterEnd).size(40.dp)) {
            Icon(Icons.Rounded.Cancel,"Clear amount",tint=SleekTextSecondary,modifier=Modifier.size(20.dp))
        }
    }
}

@Composable
private fun AmountPad(input:TextFieldValue,code:String,change:(TextFieldValue)->Unit) {
    val places=Money.minorDigits(code)
    val haptic=LocalHapticFeedback.current
    val tactile=LocalHapticsEnabled.current
    val keyHeight=if(tight) 49.dp else 55.dp
    fun press(key:String) {
        val text=input.text
        val end=input.selection.max
        val start=if(key=="delete" && input.selection.collapsed) (end-1).coerceAtLeast(0) else input.selection.min
        val digits=when { key=="delete" -> ""; key=="." && start==0 -> "0."; else -> key }
        val next=text.replaceRange(start,end,digits)
        val rejected=key!="delete" && (next.length>16 || next.substringAfter('.',"").length>places || Money.parse(next,code)==null)
        if(tactile) haptic.performHapticFeedback(if(rejected) HapticFeedbackType.Reject else HapticFeedbackType.KeyboardTap)
        if(!rejected) change(TextFieldValue(next,TextRange(start+digits.length)))
    }
    Column(verticalArrangement=Arrangement.spacedBy(8.dp)) {
        listOf("1","2","3","4","5","6","7","8","9",if(places>0) "." else "00","0","delete").chunked(3).forEach { row ->
            Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.spacedBy(9.dp)) {
                row.forEach { key ->
                    Box(Modifier.weight(1f).height(keyHeight).testTag("amount_key_$key")
                        .springTap(scale=.92f){press(key)}.background(SleekInputBg,SoftShape),contentAlignment=Alignment.Center) {
                        if(key=="delete") Icon(Icons.Outlined.Backspace,"Delete digit",Modifier.size(22.dp),tint=SleekTextPrimary)
                        else Text(key,style=MaterialTheme.typography.headlineSmall,fontWeight=FontWeight.Medium,color=SleekTextPrimary)
                    }
                }
            }
        }
    }
}

/** Shared keypad and slide-up review step for transactions and savings. */
@Composable
internal fun AmountSteps(
    input: TextFieldValue,
    code: String,
    expanded: Boolean,
    change: (TextFieldValue) -> Unit,
    onContinue: () -> Unit,
    onEdit: (() -> Unit)?,
    canContinue: Boolean,
    shortcut: (@Composable () -> Unit)? = null,
    review: @Composable ColumnScope.() -> Unit
) {
    val focus = LocalFocusManager.current
    val animate = LocalAnimationsEnabled.current
    val keyboardUp = WindowInsets.ime.getBottom(LocalDensity.current)>0
    val haptic = LocalHapticFeedback.current
    val tactile = LocalHapticsEnabled.current
    val minor = Money.parse(input.text,code)
    BackHandler(enabled=expanded && onEdit!=null && !keyboardUp) { focus.clearFocus(); onEdit?.invoke() }
    AmountInput(input,code,expanded,if(expanded) onEdit else null,change) {
        if (!expanded && canContinue) {
            if (tactile) haptic.performHapticFeedback(HapticFeedbackType.KeyboardTap)
            onContinue()
        }
    }
    if(input.text.isNotBlank() && !canContinue && (minor!=0L || expanded)) {
        Text(when {
            minor==null -> "Check the amount and decimal places."
            minor<=0 -> "Enter an amount greater than zero."
            Money.convertOrNull(minor,code,book.code)==0L -> "This is too small to convert to ${book.code}."
            else -> "Enter a smaller amount."
        },color=ExpenseRed,style=MaterialTheme.typography.bodyMedium)
    }
    AnimatedContent(expanded,modifier=Modifier.fillMaxWidth(),transitionSpec={
        if(!animate) (EnterTransition.None togetherWith ExitTransition.None).using(null)
        else {
            val direction=if(targetState) 1 else -1
            ((slideInVertically(tween(390,easing=AppleDecelerateEasing)){direction*it}+fadeIn(tween(195))) togetherWith
                (fadeOut(tween(115))+slideOutVertically(tween(175)){-direction*it/5}))
                .using(SizeTransform { _,_-> tween(325,easing=AppleDecelerateEasing) })
        }
    },label="amount steps") { showReview ->
        Column(Modifier.fillMaxWidth(),verticalArrangement=Arrangement.spacedBy(13.dp)) {
            if(showReview) review() else {
                shortcut?.invoke()
                if(!keyboardUp) AmountPad(input,code,change)
                PrimaryAction("Continue",enabled=canContinue) { focus.clearFocus();onContinue() }
            }
        }
    }
}

@Composable
fun EntryEditor(draft:Draft) {
    val b=book;val n=nav;val vm=b.vm;val ctx=LocalContext.current
    val source=draft.existing ?: draft.copy
    val editing=draft.existing!=null
    val haptic=LocalHapticFeedback.current
    val tactile=LocalHapticsEnabled.current
    val customIcons by vm.categoryIcons.collectAsStateWithLifecycle()
    val incomeChoices by vm.incomeCategories.collectAsStateWithLifecycle()
    val expenseChoices by vm.expenseCategories.collectAsStateWithLifecycle()
    val types=if(editing) listOf("Expense","Income") else listOf("Expense","Income","Exchange")
    var type by rememberSaveable { mutableIntStateOf(when(draft.type.uppercase()) {"INCOME"->1;"TRANSFER","EXCHANGE"->if(editing)0 else 2;else->0}) }
    var details by rememberSaveable { mutableStateOf(editing) }
    var exchangeUnit by rememberSaveable { mutableStateOf(b.code) }
    var selectUnit by remember { mutableStateOf(false) }
    val code=if(type==2) exchangeUnit else b.code
    val choices=(if(type==1) incomeChoices else expenseChoices).ifEmpty {listOf("Others")}
    var input by rememberSaveable(stateSaver=TextFieldValue.Saver) {
        val initial=source?.let {Money.formatPlain(it.converted(code),code)}.orEmpty()
        mutableStateOf(TextFieldValue(initial,TextRange(initial.length)))
    }
    val amount=input.text
    var name by rememberSaveable {mutableStateOf(source?.note?.substringBefore('\n').orEmpty())}
    var note by rememberSaveable {mutableStateOf(source?.note?.substringAfter('\n',"").orEmpty())}
    var time by rememberSaveable {mutableLongStateOf(draft.date)}
    var category by rememberSaveable(type) { mutableStateOf(source?.category?.takeIf {type==(if(source.income)1 else 0)} ?: (if(b.cfg.rememberLastCategory) (if(type==0)vm.lastUsedExpenseCategory.value else vm.lastUsedIncomeCategory.value) else null)) }
    val suggested=remember(name,choices) { if(b.cfg.autoSuggestCategory) suggestCategoryFromNote(name,choices) else null }
    val current=category?.takeIf{it in choices || it==source?.category} ?: suggested ?: choices.first()
    var categoryDialog by remember {mutableStateOf(false)}
    var accountId by rememberSaveable {mutableLongStateOf(source?.accountId ?: draft.account ?: b.accounts.firstOrNull {it.name==b.cfg.defaultPaymentMode}?.id ?: b.accounts.first().id)}
    var secondId by rememberSaveable {mutableStateOf(b.accounts.firstOrNull{it.id!=accountId}?.id)}
    val from=b.accounts.find {it.id==accountId}
    val other=b.accounts.filterNot {it.id==accountId}
    val destination=other.find {it.id==secondId} ?: other.firstOrNull()
    var photo by rememberSaveable {mutableStateOf(draft.existing?.imagePath)}
    var capture by rememberSaveable {mutableStateOf("")}
    val picker=rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri -> if(uri!=null) {
        runCatching { ctx.contentResolver.takePersistableUriPermission(uri,android.content.Intent.FLAG_GRANT_READ_URI_PERMISSION); photo=uri.toString() }.onFailure {n.message("Couldn’t attach that image.")}
    } }
    val camera=rememberLauncherForActivityResult(ActivityResultContracts.TakePicture()) { saved -> if(saved) photo=capture }
    val minor=Money.parse(amount,code)
    val localAmount=minor?.let { Money.convertOrNull(it,code,b.code) }
    val hasAmount=minor!=null && minor in 1..99999999999999L && localAmount!=null && localAmount>0
    val valid=hasAmount && from!=null && (type!=2 || destination!=null)
    var showWarning by remember {mutableStateOf(false)}
    fun save() {
        val value=minor ?: return
        val text=listOf(name.trim().ifBlank {if(note.isNotBlank()) current else ""},note.trim()).filter {it.isNotEmpty()}.joinToString("\n")
        val savedIcon=if(type==2) Symbols.Exchange else transactionGlyph(current,customIcons)
        n.write(if(editing) "Transaction updated" else "${types[type]} saved",icon=savedIcon,done={
            if(tactile) haptic.performHapticFeedback(HapticFeedbackType.Confirm)
            n.editor=null
            if(type!=2) vm.rememberEntry(type,current)
            if(b.cfg.soundFeedbackEnabled) (ctx.getSystemService(android.content.Context.AUDIO_SERVICE) as? AudioManager)?.playSoundEffect(AudioManager.FX_KEY_CLICK)
        }) {
            if(type==2) transferBetweenAccounts(accountId,destination!!.id,Money.toDouble(value,code),time,text,code)
            else {
                val tx=(draft.existing ?: Expense(category=current,date=time)).copy(amount=Money.toDouble(value,code),amountMinor=value,category=current,date=time,note=text.ifBlank{null},imagePath=photo,
                    type=if(type==1)"INCOME" else "EXPENSE",currencyCode=code,accountId=accountId,
                    originalAmountMinor=draft.existing?.originalAmountMinor?.takeIf{value==draft.existing.amountMinor},
                    originalCurrencyCode=draft.existing?.originalCurrencyCode?.takeIf{value==draft.existing.amountMinor},
                    kind=if(draft.existing?.kind=="RECURRING")"RECURRING" else "REGULAR")
                if(editing) {
                    // Editing notes, category or date must not revalue an existing foreign entry.
                    val saved = getExpenseById(tx.id)
                    if(saved!=null && value==draft.existing?.amountMinor) updateExpense(tx.copy(
                        amount=saved.amount,amountMinor=saved.amountMinor,currencyCode=saved.currencyCode,
                        originalAmountMinor=saved.originalAmountMinor,originalCurrencyCode=saved.originalCurrencyCode))
                    else updateExpense(tx)
                } else insertExpense(tx)
            }
        }
    }
    Sheet(if(editing) "Edit transaction" else "New transaction",{if(!n.busy)n.editor=null}) {
        val focus=LocalFocusManager.current
        Segments(types,type,icons=listOf(Symbols.Out,Symbols.In,Symbols.Exchange)){
            if(type!=it) {focus.clearFocus(); type=it; exchangeUnit=b.code}
        }
        AmountSteps(input,code,details,{input=it},{details=true},if(editing) null else ({details=false}),hasAmount) {
        Field(name,if(type==2) "Exchange note (optional)" else "Payee or description",Modifier.testTag("transaction_name")){name=it}
        if(type!=2) {
            Column(Modifier.fillMaxWidth().background(SleekInputBg,SoftShape)) {
                Choice("Category",current,choices+"New category…",transactionGlyph(current,customIcons),optionIcon={
                    if(it=="New category…") Symbols.Plus else transactionGlyph(it,customIcons)
                }){ if(it==choices.size) categoryDialog=true else category=choices[it] }
                HorizontalDivider(Modifier.padding(start=44.dp,end=14.dp),thickness=.75.dp,color=SleekBorder)
                Choice("Account",from?.name ?: "Select account",b.accounts.map {it.name},Symbols.Wallet){accountId=b.accounts[it].id}
                HorizontalDivider(Modifier.padding(start=44.dp,end=14.dp),thickness=.75.dp,color=SleekBorder)
                DateChoice(time,"Date"){time=it}
            }
        } else {
            Choice("From",from?.name ?: "Select account",b.accounts.map {it.name},Symbols.Wallet){accountId=b.accounts[it].id}
            if(destination!=null) {
                Row(verticalAlignment=Alignment.CenterVertically) {
                    Choice("To",destination.name,other.map{it.name},Icons.Outlined.AccountBalance,Modifier.weight(1f)){secondId=other[it].id}
                    var turns by remember { mutableIntStateOf(0) }
                    val rotation by animateFloatAsState(turns*180f,appSpring(.78f,490f),label="swap accounts")
                    IconButton(onClick={
                        if (tactile) haptic.performHapticFeedback(HapticFeedbackType.SegmentTick)
                        turns++;secondId=accountId;accountId=destination.id
                    }) {Icon(Symbols.Exchange,"Swap accounts",Modifier.graphicsLayer {rotationZ=rotation},tint=SleekPrimary)}
                }
                LineItem(Icons.Rounded.CurrencyExchange,"Amount currency",code){focus.clearFocus();selectUnit=true}
                Text(if (code==b.code) "Move money between accounts without changing your total balance."
                    else "Estimated value: ${b.money(localAmount?:0L)}. Both accounts use this rate.",color=SleekTextSecondary,style=MaterialTheme.typography.bodySmall)
            } else LineItem(Icons.Rounded.Add,"Add another account","") {n.editor=null;n.go(Page.Accounts)}
            DateChoice(time,"Date") {time=it}
        }
        if(type!=2) {
            Field(note,"Notes and #tags (optional)",Modifier.testTag("transaction_note")){note=it}
            var tagsOpen by rememberSaveable { mutableStateOf(false) }
            AnimatedVisibility(tagsOpen) {
                val tags by vm.allTags.collectAsStateWithLifecycle()
                LazyRow(horizontalArrangement=Arrangement.spacedBy(7.dp)) { items(tags){tag->
                    val value="#$tag";val active=note.split(' ').contains(value)
                    FilterChip(selected=active,label={Text(value)},onClick={note=if(active) note.split(' ').filter{it!=value}.joinToString(" ") else "$note $value".trim()})
                } }
            }
            Row(Modifier.fillMaxWidth(),verticalAlignment=Alignment.CenterVertically,horizontalArrangement=Arrangement.SpaceBetween) {
                TextButton(onClick={tagsOpen=!tagsOpen}) {
                    Icon(Icons.Rounded.Tag,null,Modifier.size(18.dp));Spacer(Modifier.width(4.dp));Text("Tags",style=MaterialTheme.typography.labelMedium)
                }
                if(photo!=null) { AsyncImage(model=photo,contentDescription="Receipt",modifier=Modifier.size(48.dp).clip(SoftShape),contentScale=ContentScale.Crop); TextButton(onClick={photo=null}){Text("Remove receipt",color=ExpenseRed)} }
                else {
                    TextButton(onClick={vm.suppressNextAutoLock();picker.launch(arrayOf("image/*"))}) {Icon(Icons.Rounded.AttachFile,null,Modifier.size(18.dp));Spacer(Modifier.width(4.dp));Text("Receipt",style=MaterialTheme.typography.labelMedium)}
                    TextButton(onClick={ runCatching {
                        val dir=File(ctx.filesDir,"receipts").apply{mkdirs()}
                        val file=File.createTempFile("receipt_",".jpg",dir)
                        val uri=FileProvider.getUriForFile(ctx,ctx.packageName+".provider",file)
                        capture=uri.toString(); vm.suppressNextAutoLock();camera.launch(uri)
                    }.onFailure {n.message("No camera available. Choose an image instead.")} }) { Icon(Icons.Outlined.PhotoCamera,null,Modifier.size(18.dp));Spacer(Modifier.width(4.dp));Text("Camera",style=MaterialTheme.typography.labelMedium) }
                }
            }
        }
        PrimaryAction(if(n.busy) "Saving…" else if(editing) "Save changes" else "Save ${types[type].lowercase()}",enabled=valid&&!n.busy) {
            focus.clearFocus()
            if(b.cfg.highAmountWarningEnabled && Money.toDouble(localAmount!!,b.code)>b.cfg.highAmountThreshold) showWarning=true else save()
        }
        }
    }
    if(selectUnit) CurrencyPickerDialog("Amount currency",CurrencyManager.currencies,exchangeUnit,{exchangeUnit=it.code;selectUnit=false},{selectUnit=false})
    if(showWarning) Confirm("Check the amount","This is above your warning threshold. Save this transaction?","Save",{showWarning=false},false){showWarning=false;save()}
    if(categoryDialog) {
        var custom by remember {mutableStateOf("")}
        AlertDialog(onDismissRequest={categoryDialog=false},title={Text("New category")},text={Field(custom,"Category name"){custom=it}},confirmButton={TextButton(enabled=custom.isNotBlank(),onClick={vm.addCustomCategory(custom.trim(),if(type==0)"EXPENSE" else "INCOME"); category=custom.trim();categoryDialog=false}){Text("Add")}},dismissButton={TextButton(onClick={categoryDialog=false}){Text("Cancel")}})
    }
}
