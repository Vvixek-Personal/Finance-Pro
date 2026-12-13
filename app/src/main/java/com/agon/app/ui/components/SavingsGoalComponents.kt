package com.agon.app.ui

import android.content.Intent
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.*
import androidx.compose.animation.core.*
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.*
import androidx.compose.foundation.shape.CircleShape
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
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.*
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil3.compose.AsyncImage
import androidx.compose.ui.graphics.vector.ImageVector
import com.agon.app.data.*
import com.agon.app.ui.theme.*
import kotlin.math.ceil
import kotlin.math.roundToInt

private val SavingsGoal.complete get() = currentAmountMinor >= targetAmountMinor && targetAmountMinor>0L
private fun SavingsGoal.ratio() = (currentAmountMinor.toFloat()/targetAmountMinor.coerceAtLeast(1L)).coerceIn(0f,1f)
private fun SavingsGoal.tint() = when {
    complete -> IncomeGreen
    iconTag in setOf("✈️","☀️","🛡️") -> if(isDarkModeActive) Color(0xFF79D7C5) else Color(0xFF16796F)
    else -> SleekPrimary
}
private fun Long.asInput(code:String):TextFieldValue {
    val text=if(this>0L) Money.formatPlain(this,code) else ""
    return TextFieldValue(text,TextRange(text.length))
}
private fun weeklyAmount(remaining:Long,intervalMillis:Long): Long {
    val weeks=ceil(intervalMillis/604800000.0).toLong().coerceAtLeast(1L)
    return if(remaining>0L) 1L+(remaining-1L)/weeks else 0L
}

@Composable
fun ProgressTrack(fraction:Float, color:Color, modifier:Modifier=Modifier) {
    val enabled=LocalAnimationsEnabled.current
    val progress=remember {Animatable(if(enabled)0f else fraction)}
    LaunchedEffect(fraction,enabled){progress.animateTo(fraction.coerceIn(0f,1f),appTween(enabled,540))}
    val track=if(isDarkModeActive) color.copy(.20f) else color.copy(.12f)
    Canvas(modifier.fillMaxWidth().height(8.dp)) {
        drawRoundRect(track,cornerRadius=androidx.compose.ui.geometry.CornerRadius(size.height*.5f))
        if(progress.value>0f) drawRoundRect(color,size=size.copy(width=(size.width*progress.value).coerceAtLeast(size.height)),cornerRadius=androidx.compose.ui.geometry.CornerRadius(size.height*.5f))
    }
}

@Composable
fun PlanHero(icon:ImageVector, title:String, amount:String, caption:String, rightText:String, fraction:Float, tint:Color, onClick:(()->Unit)?=null) {
    Panel(Modifier.arrive(),onClick=onClick) {
        Column(Modifier.fillMaxWidth().padding(19.dp),verticalArrangement=Arrangement.spacedBy(14.dp)) {
            Row(verticalAlignment=Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Label(title,size=14)
                    Spacer(Modifier.height(4.dp))
                    AmountLabel(amount,31,modifier=Modifier.fillMaxWidth(),privateValue=book.hidden)
                }
                ShortcutIcon(icon)
            }
            ProgressTrack(fraction,tint)
            Row(verticalAlignment=Alignment.CenterVertically) {Label(caption,Modifier.weight(1f)); Label(rightText,color=tintedChipFg(tint))}
        }
    }
}

@Composable
private fun GoalsSummary(saved:Long,total:Long,progress:Float) {
    val b=book
    val motion=LocalAnimationsEnabled.current
    val arc=remember { Animatable(if(motion) 0f else progress) }
    LaunchedEffect(progress,motion) { arc.animateTo(progress,appTween(motion,640)) }
    val ink=if(isDarkModeActive) Color(0xFF202D41) else Color(0xFF172942)
    Row(Modifier.fillMaxWidth().arrive().background(ink,CardShape).padding(horizontal=20.dp,vertical=19.dp),
        verticalAlignment=Alignment.CenterVertically,horizontalArrangement=Arrangement.spacedBy(12.dp)) {
        Column(Modifier.weight(1f),verticalArrangement=Arrangement.spacedBy(5.dp)) {
            Label("Total saved",color=Color.White.copy(.82f),size=14)
            AmountLabel(b.money(saved),32,Color.White,Modifier.fillMaxWidth(),b.hidden,softCents=true)
            Label("Target: ${b.money(total)}",color=Color.White.copy(.78f))
        }
        Box(Modifier.sharedShortcut(Symbols.Goal).size(80.dp),contentAlignment=Alignment.Center) {
            Canvas(Modifier.fillMaxSize().padding(5.dp)) {
                val pen=Stroke(7.dp.toPx(),cap=StrokeCap.Round)
                drawCircle(Color.White.copy(.15f),style=pen)
                if(!b.hidden && arc.value>0f) drawArc(Color(0xFF94E2CE),-90f,360*arc.value,false,style=pen)
            }
            if(b.hidden) Icon(Symbols.Goal,null,tint=Color.White) else {
                val percentage by remember { derivedStateOf { (arc.value*100).roundToInt() } }
                Text("$percentage%",style=MaterialTheme.typography.titleLarge,color=Color.White)
            }
        }
    }
}

@Composable
fun SavingGoalsFullScreen(viewModel:FinanceViewModel,onBack:()->Unit) {
    val n=nav;val b=book
    var status by rememberSaveable { mutableIntStateOf(0) }
    var category by rememberSaveable { mutableStateOf("All categories") }
    var editing by remember { mutableStateOf<SavingsGoal?>(null) }
    var selected by rememberSaveable { mutableStateOf<Long?>(null) }
    var manage by rememberSaveable { mutableStateOf<Long?>(null) }
    var allocate by rememberSaveable { mutableStateOf(false) }
    val motion=LocalAnimationsEnabled.current
    val haptic=LocalHapticFeedback.current
    val tactile=LocalHapticsEnabled.current
    val saved=b.goals.totalSavingsMinor(b.code)
    val total=b.goals.sumOf {Money.convert(it.targetAmountMinor,it.currencyCode,b.code)}
    val progress=(saved.toFloat()/total.coerceAtLeast(1)).coerceIn(0f,1f)
    val categories=listOf("All categories")+b.goals.map{it.category}.distinct().sorted()
    val filtered=b.goals.filter { (category==categories.first() || it.category==category) && when(status){1->!it.complete;2->it.complete;else->true} }
    val active=b.goals.filterNot { it.complete }
    fun create() {editing=SavingsGoal(name="",category="Saving",currencyCode=b.code)}
    Column(Modifier.fillMaxSize()) {
        SettingsHeaderTitle("Savings goals",onBack,trailing={RoundButton(Symbols.Plus,"Add goal",tint=SleekPrimary){create()}})
        LazyColumn(Modifier.fillMaxSize().navigationBarsPadding(),contentPadding=PaddingValues(horizontal=sideInset,vertical=12.dp),verticalArrangement=Arrangement.spacedBy(13.dp)) {
            if(b.goals.isNotEmpty()) {
                item("summary") { GoalsSummary(saved,total,progress) }
                item("status") { Segments(listOf("All goals","Active","Completed"),status){status=it} }
                item("filter") {
                    Row(Modifier.fillMaxWidth(),verticalAlignment=Alignment.CenterVertically) {
                        Box(Modifier.weight(1f)) { PopMenu(category,categories){
                            if(tactile)haptic.performHapticFeedback(HapticFeedbackType.SegmentTick)
                            category=categories[it]
                        } }
                        if(active.isNotEmpty()) Text("Allocate funds",Modifier.springTap(pulse=true) {allocate=true}.padding(vertical=6.dp),style=MaterialTheme.typography.titleSmall,color=SleekPrimary)
                    }
                }
            }
            if(filtered.isEmpty()) item {EmptyPanel(Icons.Outlined.Flag,when{b.goals.isEmpty()->"Your first goal";status==2->"No completed goals";else->"No matching goals"},if(b.goals.isEmpty()) "Pick a target, then set money aside from one of your accounts." else "Choose another filter to view your other goals.",if(b.goals.isEmpty()) "Create a goal" else "Show all goals"){if(b.goals.isEmpty()) create() else {status=0;category=categories.first()}}}
            itemsIndexed(filtered,key={_,g->g.id}) { i,goal ->
                val tint by animateColorAsState(goal.tint(),appTween(240),label="goal status")
                val remaining=(goal.targetAmountMinor-goal.currentAmountMinor).coerceAtLeast(0L)
                val ratio=goal.ratio()
                val openAmount = {
                    if(tactile) haptic.performHapticFeedback(HapticFeedbackType.ContextClick)
                    selected=goal.id
                }
                val enter = if(motion) Modifier.animateItem().arrive(35*i.coerceAtMost(4),8.dp) else Modifier
                Panel(enter.testTag("savings_goal_item_${goal.id}"),onClick=openAmount) {
                    Column(Modifier.fillMaxWidth().padding(horizontal=17.dp,vertical=14.dp),verticalArrangement=Arrangement.spacedBy(10.dp)) {
                        Row(verticalAlignment=Alignment.CenterVertically) {
                            GoalSymbol(goal)
                            Spacer(Modifier.width(12.dp))
                            Column(Modifier.weight(1f)) {
                                Text(goal.name,style=MaterialTheme.typography.titleMedium,fontSize=17.sp,maxLines=1,overflow=TextOverflow.Ellipsis)
                                Label(when {goal.complete -> "Goal reached";goal.targetDate==0L -> goal.category;goal.targetDate<b.today -> "Past target date";else -> "By ${goal.targetDate.label("MMM d, yyyy")}"},color=if(goal.complete) IncomeGreen else SleekTextSecondary)
                            }
                            RoundButton(Icons.Rounded.MoreHoriz,"Manage ${goal.name}",tint=SleekTextSecondary){manage=goal.id}
                        }
                        Row(verticalAlignment=Alignment.CenterVertically) {
                            AmountLabel(b.money(goal.currentAmountMinor),17,modifier=Modifier.widthIn(max=146.dp),privateValue=b.hidden)
                            Label(" of ${b.money(goal.targetAmountMinor)}",Modifier.weight(1f))
                            if(!b.hidden) Label("${(ratio*100f).roundToInt()}%",color=tint)
                        }
                        ProgressTrack(ratio,tint)
                        Row(verticalAlignment=Alignment.CenterVertically, horizontalArrangement=Arrangement.spacedBy(8.dp)) {
                            val pace=when {
                                goal.complete -> "Fully funded"
                                b.hidden -> goal.category
                                goal.targetDate>b.today -> "${b.money(weeklyAmount(remaining,goal.targetDate-b.today))} / week"
                                else -> "${b.money(remaining)} left"
                            }
                            Icon(if(goal.complete) Icons.Rounded.CheckCircle else if(goal.targetDate>b.today) Symbols.CalendarIcon else Symbols.Goal,null,Modifier.size(16.dp),tint=if(goal.complete) IncomeGreen else SleekTextSecondary)
                            Label(pace,Modifier.weight(1f))
                            Row(Modifier.testTag("deposit_${goal.id}").springTap(onClick=openAmount).heightIn(min=39.dp).background(tintedChipBg(tint),CircleShape).padding(horizontal=14.dp),verticalAlignment=Alignment.CenterVertically) {
                                Icon(if(goal.complete) Symbols.Withdraw else Symbols.Deposit,null,Modifier.size(17.dp),tint=tint)
                                Spacer(Modifier.width(6.dp))
                                Text(if(goal.complete) "Withdraw" else "Deposit",style=MaterialTheme.typography.titleSmall,color=tint)
                            }
                        }
                    }
                }
            }
        }
    }
    editing?.let { goal -> GoalEditor(goal,close={editing=null},saved={editing=null;status=0;category=categories.first()}) }
    b.goals.firstOrNull {it.id==selected}?.let { goal -> key(goal.id) { GoalFunds(goal){selected=null} } }
    b.goals.firstOrNull {it.id==manage}?.let { goal ->
        GoalDetails(goal,close={manage=null},edit={manage=null;editing=goal},fund={manage=null;selected=goal.id})
    }
    if(allocate) AllocateSavings(active){allocate=false}
}

// Match the saved identifiers without changing existing goals or custom covers.
private val goalSymbols = linkedMapOf(
    "🎯" to Symbols.Goal, "✈️" to Icons.Outlined.FlightTakeoff, "🏠" to Symbols.House,
    "🚗" to Icons.Outlined.DirectionsCar, "💻" to Icons.Outlined.LaptopMac, "🎓" to Icons.Outlined.School,
    "🛡️" to Icons.Outlined.Shield, "☀️" to Icons.Outlined.WbSunny, "📷" to Icons.Outlined.PhotoCamera,
    "🎧" to Icons.Outlined.Headphones
)

@Composable
private fun GoalSymbol(goal:SavingsGoal) {
    val tint=goal.tint()
    SavingsGoalCelebrationPulse(goal.complete,tint) {
        Box(Modifier.size(44.dp).background(tintedChipBg(tint),CircleShape)
            .iconLift(!goal.complete,delayMs=130,height=5.dp,tilt=if(goal.iconTag=="✈️") -12f else 5f),contentAlignment=Alignment.Center) {
            if(!goal.imageUri.isNullOrBlank()) AsyncImage(model=goal.imageUri,contentDescription=goal.name,modifier=Modifier.size(44.dp).clip(CircleShape),contentScale=ContentScale.Crop)
            else goalSymbols[goal.iconTag.ifBlank {"🎯"}]?.let { Icon(it,null,Modifier.size(23.dp),tint=tint) }
                ?: Text(goal.iconTag,fontSize=22.sp)
        }
    }
}

@Composable
private fun GoalEditor(goal:SavingsGoal,close:()->Unit,saved:()->Unit) {
    val b=book;val n=nav;val ctx=LocalContext.current
    val editing=goal.id!=0L
    val code=goal.currencyCode
    var name by rememberSaveable {mutableStateOf(goal.name)}
    var amount by rememberSaveable {mutableStateOf(if(editing) Money.formatPlain(goal.targetAmountMinor,code) else "")}
    var initial by rememberSaveable {mutableStateOf("")}
    var addingInitial by rememberSaveable {mutableStateOf(false)}
    var deadline by rememberSaveable {mutableStateOf(goal.targetDate.takeIf{it>0L})}
    var category by rememberSaveable {mutableStateOf(goal.category)}
    var icon by rememberSaveable {mutableStateOf(goal.iconTag)}
    var photo by rememberSaveable {mutableStateOf(goal.imageUri)}
    var from by remember {mutableStateOf(b.accounts.first())}
    val categories by b.vm.goalCategories.collectAsStateWithLifecycle()
    val imagePicker=rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if(uri!=null) runCatching {ctx.contentResolver.takePersistableUriPermission(uri,Intent.FLAG_GRANT_READ_URI_PERMISSION);photo=uri.toString()}.onFailure {n.message("Choose a photo on this device.")}
    }
    val target=Money.parse(amount,code)
    val start=if(initial.isBlank()) 0L else Money.parse(initial,code)
    val enough=start!=null && start>=0L && (start==0L || from.balanceMinor>=Money.convert(start,code,from.currencyCode))
    if (addingInitial) {
        DepositAmount("First deposit",initial,code,{addingInitial=false}) {initial=it;addingInitial=false}
        return
    }
    Sheet(if(editing) "Edit goal" else "New goal",close) {
        LazyRow(horizontalArrangement=Arrangement.spacedBy(10.dp)) {
            item { Box(Modifier.size(45.dp).background(SleekInputBg,CircleShape).springTap {b.vm.suppressNextAutoLock();imagePicker.launch(arrayOf("image/*"))},contentAlignment=Alignment.Center){
                if(photo!=null) AsyncImage(model=photo,contentDescription="Change cover",modifier=Modifier.fillMaxSize().clip(CircleShape),contentScale=ContentScale.Crop) else Icon(Icons.Outlined.AddPhotoAlternate,"Add cover photo",tint=SleekPrimary)
            } }
            items(goalSymbols.keys.toList()) { item ->
                val selected = photo==null && icon==item
                val tint by animateColorAsState(if(selected) SleekPrimary else SleekInputBg,appTween(180),label="goal icon")
                Box(Modifier.size(45.dp).springTap(pulse=true) {icon=item;photo=null}.background(tint,CircleShape),contentAlignment=Alignment.Center) {
                    Icon(goalSymbols.getValue(item),item,Modifier.size(22.dp),tint=if(selected) onAccentColor else SleekTextSecondary)
                }
            }
        }
        Field(name,"Goal name",next=true){name=it}
        Field(amount,"Target amount ($code)",numeric=true){amount=it}
        if(!editing) {
            LineItem(Symbols.Deposit,"First deposit",if(initial.isBlank()) "Optional" else b.money(start?:0L,code)){addingInitial=true}
            if(initial.isNotBlank()) {
                Choice("From",from.name,b.accounts.map {it.name},Icons.Outlined.AccountBalanceWallet){from=b.accounts[it]}
                if(!enough) Text("Check the amount and your account balance.",color=ExpenseRed)
            }
        }
        Choice("Category",category,categories,Icons.Outlined.Category){category=categories[it]}
        ToggleLine("Target date",deadline!=null){deadline=if(it)b.today.shift(months=6) else null}
        deadline?.let { date->
            DateChoice(date,"Save by"){deadline=it}
            val remaining=((target ?: 0L)-goal.currentAmountMinor-(start?:0)).coerceAtLeast(0)
            if(date>b.today && remaining>0L) Text("Around ${b.money(weeklyAmount(remaining,date-b.today),code)} per week to reach this goal.",color=SleekTextSecondary)
        }
        PrimaryAction(if(editing) "Save goal" else "Create goal",enabled=!n.busy && name.isNotBlank() && enough && (target?:0)>0L) {
            val changed=goal.copy(name=name.trim(),targetAmountMinor=target!!,targetAmount=Money.toDouble(target,code),iconTag=icon,category=category,imageUri=photo,targetDate=deadline?:0L)
            n.write(if(editing) "Goal updated" else "Goal created",saved,goalSymbols[icon] ?: Symbols.Goal){
                if(editing) updateSavingsGoal(changed) else {
                    val id=insertSavingsGoal(changed)
                    if(start!=null && start>0L) moveSavings(id,from.id,start,code)
                }
            }
        }
    }
}

@Composable
private fun DepositAmount(title:String,initial:String,code:String,close:()->Unit,apply:(String)->Unit) {
    var input by rememberSaveable(stateSaver=TextFieldValue.Saver) { mutableStateOf(TextFieldValue(initial,TextRange(initial.length))) }
    val value=Money.parse(input.text,code)
    Sheet(title,close) {
        AmountSteps(input,code,false,{input=it},{apply(input.text)},null,value!=null && value in 1L..99999999999999L) { }
        if(initial.isNotEmpty()) TextButton(onClick={apply("")},modifier=Modifier.align(Alignment.CenterHorizontally)) { Text("Remove amount",color=ExpenseRed) }
    }
}

@Composable
private fun GoalFunds(goal:SavingsGoal,close:()->Unit) {
    val b=book;val n=nav
    val tactile=LocalHapticsEnabled.current
    val haptic=LocalHapticFeedback.current
    var withdraw by rememberSaveable { mutableStateOf(goal.complete) }
    var review by rememberSaveable { mutableStateOf(false) }
    var input by rememberSaveable(stateSaver=TextFieldValue.Saver) { mutableStateOf(TextFieldValue()) }
    var accountId by rememberSaveable { mutableLongStateOf(b.accounts.firstOrNull {it.name==b.cfg.defaultPaymentMode}?.id ?: b.accounts.first().id) }
    val account=b.accounts.find { it.id==accountId } ?: b.accounts.first()
    val code=goal.currencyCode
    val value=Money.parse(input.text,code)
    val positive=value!=null && value in 1L..99999999999999L
    val available=if(withdraw) goal.currentAmountMinor else account.converted(code).coerceAtLeast(0L)
    val remaining=(goal.targetAmountMinor-goal.currentAmountMinor).coerceAtLeast(0L)
    val valid=positive && value!=null && value<=available
    val signed=if(!valid || value==null) 0L else if(withdraw) -value else value
    val after=goal.currentAmountMinor+signed
    val reached=!goal.complete && after>=goal.targetAmountMinor
    Sheet(goal.name,{if(!n.busy)close()}) {
        val focus=LocalFocusManager.current
        Segments(listOf("Deposit","Withdraw"),if(withdraw)1 else 0,icons=listOf(Symbols.Deposit,Symbols.Withdraw)) {
            if(!n.busy && (it==1)!=withdraw) { focus.clearFocus();withdraw=it==1;review=false;input=TextFieldValue() }
        }
        AmountSteps(input,code,review,{input=it},{review=true},{review=false},positive,shortcut={
            val preset=if(withdraw) goal.currentAmountMinor else remaining
            if(preset>0L && !b.hidden) {
                Box(Modifier.fillMaxWidth(),contentAlignment=Alignment.Center) {
                    Text((if(withdraw) "Withdraw all" else "Fill remaining")+" · "+b.money(preset,code),
                        Modifier.springTap(pulse=true){input=preset.asInput(code)}.padding(vertical=5.dp),style=MaterialTheme.typography.labelMedium,color=SleekPrimary)
                }
            }
        }) {
            Choice(if(withdraw) "To" else "From",account.name,b.accounts.map {it.name},Symbols.Wallet) {
                if (tactile && b.accounts[it].id!=accountId) haptic.performHapticFeedback(HapticFeedbackType.SegmentTick)
                accountId=b.accounts[it].id
            }
            Label(if(withdraw) "Saved: ${b.money(available,code)}" else "Available: ${b.money(available,code)}")
            if(positive && !valid) Text(if(withdraw) "This is more than you’ve saved." else "Choose another account or enter a smaller amount.",color=ExpenseRed)
            HorizontalDivider(color=SleekBorder)
            Row(Modifier.fillMaxWidth(),verticalAlignment=Alignment.CenterVertically) {
                Label(if(!valid) "Saved" else if(withdraw) "After withdrawal" else "After deposit",Modifier.weight(1f))
                AmountLabel(b.money(after,code),19,modifier=Modifier.widthIn(max=170.dp),privateValue=b.hidden)
            }
            ProgressTrack((after.toFloat()/goal.targetAmountMinor.coerceAtLeast(1L)).coerceIn(0f,1f),if(reached) IncomeGreen else goal.tint())
            PrimaryAction(if(n.busy) "Saving…" else if(withdraw) "Withdraw" else "Deposit",enabled=valid && !n.busy,modifier=Modifier.testTag("confirm_savings")) {
                focus.clearFocus()
                val badge=if(reached) Symbols.Goal else if(withdraw) Symbols.Withdraw else Symbols.Deposit
                n.write(if(reached) "Goal reached: ${goal.name}" else if(withdraw) "Money returned to ${account.name}" else "Deposit saved",icon=badge,done={
                    if(tactile) haptic.performHapticFeedback(if(reached) HapticFeedbackType.LongPress else HapticFeedbackType.Confirm)
                    close()
                }) { moveSavings(goal.id,account.id,signed,code) }
            }
        }
    }
}

@Composable
private fun GoalDetails(goal:SavingsGoal,close:()->Unit,edit:()->Unit,fund:()->Unit) {
    val b=book;val n=nav
    var account by remember {mutableStateOf(b.accounts.first())}
    var deleting by remember {mutableStateOf(false)}
    val list=b.items.filter {it.goalId==goal.id && it.saving}
    Sheet(goal.name,close) {
        Row(verticalAlignment=Alignment.CenterVertically) {
            GoalSymbol(goal);Spacer(Modifier.width(14.dp))
            Column(Modifier.weight(1f)) {
                AmountLabel(b.money(goal.currentAmountMinor,goal.currencyCode),24,modifier=Modifier.fillMaxWidth(),privateValue=b.hidden)
                Label("Target: ${b.money(goal.targetAmountMinor,goal.currencyCode)}")
            }
            TextButton(onClick=edit){Text("Edit")}
        }
        ProgressTrack(goal.ratio(),goal.tint())
        PrimaryAction(if(goal.complete) "Withdraw" else "Deposit",onClick=fund)
        if(list.isNotEmpty()) {
            Text("Latest deposits & withdrawals",style=MaterialTheme.typography.titleMedium)
            list.take(4).forEach { e -> Row(verticalAlignment=Alignment.CenterVertically) {
                ExpenseIcon(e,34.dp); Spacer(Modifier.width(10.dp))
                Column(Modifier.weight(1f)) {
                    val accountName=b.accounts.find {it.id==e.accountId}?.name ?: "Account"
                    Text(if(e.income) "To $accountName" else "From $accountName",style=MaterialTheme.typography.titleSmall,maxLines=1,overflow=TextOverflow.Ellipsis)
                    Label((if(e.income) "Withdrawal" else "Deposit")+" · "+b.whenText(e.date),size=12)
                }
                Text(b.money(e.amountMinor,e.currencyCode),style=MaterialTheme.typography.titleSmall,color=SleekPrimary)
            } }
        }
        TextButton(modifier=Modifier.align(Alignment.CenterHorizontally),onClick={deleting=true}){Text("Delete goal",color=ExpenseRed)}
    }
    if(deleting) AlertDialog(
        onDismissRequest={deleting=false},containerColor=SleekSurface,shape=CardShape,
        title={Text("Delete ${goal.name}?",style=MaterialTheme.typography.headlineSmall)},
        text={
            Column(verticalArrangement=Arrangement.spacedBy(12.dp)) {
                if(goal.currentAmountMinor>0L) {
                    Text("Your saved ${b.money(goal.currentAmountMinor)} will return to the account you choose.")
                    Choice("Account",account.name,b.accounts.map {it.name},Symbols.Wallet){account=b.accounts[it]}
                } else Text("Your transaction history will stay intact.")
            }
        },
        dismissButton={TextButton(onClick={deleting=false}){Text("Cancel")}},
        confirmButton={TextButton(enabled=!n.busy,onClick={
            deleting=false
            n.write("Goal deleted",close){
                val saved=dao.getGoal(goal.id) ?: return@write
                if(saved.currentAmountMinor>0L)moveSavings(saved.id,account.id,-saved.currentAmountMinor)
                deleteSavingsGoal(saved)
            }
        }){Text("Delete",color=ExpenseRed)}}
    )
}

@Composable
private fun AllocateSavings(goals:List<SavingsGoal>,close:()->Unit) {
    val b=book;val n=nav
    var account by remember {mutableStateOf(b.accounts.first())}
    var amounts by remember {mutableStateOf(emptyMap<Long,String>())}
    val split=amounts.mapValues { (_,value)-> Money.parse(value,b.code) ?: 0L }
    val total=goals.sumOf {Money.convert(split[it.id]?:0L,it.currencyCode,account.currencyCode)}
    val valid=amounts.all { (id,text)->text.isBlank() || split.getValue(id)>0L }
    var selected by remember {mutableStateOf<Long?>(null)}
    val target=goals.firstOrNull{it.id==selected}
    if(target!=null) {
        DepositAmount(target.name,amounts[target.id].orEmpty(),b.code,{selected=null}) {
            amounts=amounts+(target.id to it);selected=null
        }
        return
    }
    Sheet("Allocate funds",close) {
        Choice("From",account.name,b.accounts.map { it.name },Icons.Outlined.AccountBalanceWallet){account=b.accounts[it]}
        Label("Available: ${b.money(account.balanceMinor,account.currencyCode)}")
        goals.forEach {g -> key(g.id) {
            val amount=split[g.id]?:0L
            LineItem(goalSymbols[g.iconTag]?:Symbols.Goal,g.name,if(amount>0L)b.money(amount) else "Set amount"){selected=g.id}
        } }
        if(total>account.balanceMinor) Text("This is more than the account balance.",color=ExpenseRed)
        PrimaryAction("Allocate ${b.money(total,account.currencyCode)}",enabled=valid && !n.busy && total in 1..account.balanceMinor) {
            n.write("Deposits saved",close,Symbols.Deposit){split.filterValues {it>0}.forEach { (id,value)->moveSavings(id,account.id,value,b.code) }}
        }
    }
}
