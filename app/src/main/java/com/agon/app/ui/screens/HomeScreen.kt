package com.agon.app.ui

import androidx.compose.animation.*
import androidx.compose.animation.core.*
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.*
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.layout.ContentScale
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.*
import coil3.compose.AsyncImage
import com.agon.app.data.*
import com.agon.app.ui.insights.*
import com.agon.app.ui.theme.*
import java.util.Calendar
import kotlin.math.abs

@Composable
fun ProfileArt(size: Dp) {
    val b=book
    Box(Modifier.size(size).clip(CircleShape).background(SleekPrimaryContainer),contentAlignment=Alignment.Center) {
        when {
            b.photo!=null -> AsyncImage(model=b.photo,contentDescription="Profile photo",modifier=Modifier.fillMaxSize(),contentScale=ContentScale.Crop)
            !nav.sample && b.name=="My profile" -> Icon(Icons.Rounded.PersonOutline,null,Modifier.size(size*.56f),tint=SleekPrimary)
            else -> Text(b.name.split(' ').mapNotNull{it.firstOrNull()?.uppercase()}.joinToString("").take(2),fontSize=(size.value*.34f).sp,fontWeight=FontWeight.SemiBold,color=SleekPrimary)
        }
    }
}

@Composable
fun HomeScreen(state: LazyListState) {
    val b=book;val n=nav
    val bars = WindowInsets.systemBars.asPaddingValues()
    val available = LocalConfiguration.current.screenHeightDp.dp - bars.calculateTopPadding() - bars.calculateBottomPadding()
    val small = tight || available < 820.dp
    val gap = if (available < 750.dp) 14.dp else 21.dp
    val recent = b.history.rows.take(if (available < 726.dp) 2 else 3)
    val insights by b.vm.moneyInsights.collectAsStateWithLifecycle()
    val streak by b.vm.streakSnapshot.collectAsStateWithLifecycle()
    val preview by b.vm.billShowUpcomingDashboard.collectAsStateWithLifecycle()
    val days by b.vm.billUpcomingDays.collectAsStateWithLifecycle()
    val upcoming=remember(b.pending,days,b.today) {val end=b.today.shift(days+1);b.pending.filter { it.nextDueDate<end }}
    val date = remember(b.today,b.cfg.language) { b.today.label("EEEE, d MMMM") }
    Box(Modifier.fillMaxSize().background(overviewBackground).statusBarsPadding()) {
        LazyColumn(Modifier.fillMaxSize(),state,contentPadding=listInsets()) {
            item("header") {
                Row(Modifier.fillMaxWidth().padding(top=if(small) 7.dp else 12.dp,bottom=if(small) 13.dp else 18.dp),verticalAlignment=Alignment.CenterVertically) {
                    Row(Modifier.weight(1f).springTap(label="Open profile") { n.go(Page.Profile) },verticalAlignment=Alignment.CenterVertically) {
                        ProfileArt(41.dp)
                        Spacer(Modifier.width(11.dp))
                        Column(verticalArrangement=Arrangement.spacedBy(1.dp)) {
                            Text(b.name,style=MaterialTheme.typography.titleMedium,fontSize=17.sp,color=SleekTextPrimary,maxLines=1,overflow=TextOverflow.Ellipsis)
                            Label(date,size=12)
                        }
                    }
                    RoundButton(Symbols.Bell,"Notifications",dot=b.reminders.any { !it.isCompleted } || b.pending.any { it.nextDueDate<b.today.shift(7) }) { n.go(Page.Reminders) }
                    RoundButton(Symbols.Gear,"Settings") {n.go(Page.Settings)}
                }
            }
            item("balance") { BalanceCard(small) }
            item("actions") {
                Row(Modifier.fillMaxWidth().padding(vertical=gap)) {
                    val actions=remember { listOf(Triple(Symbols.Wallet,"Accounts",Page.Accounts),Triple(Symbols.Budget,"Budgets",Page.Budgets),Triple(Symbols.Goal,"Goals",Page.Goals),Triple(Symbols.Bill,"Bills",Page.Bills)) }
                    actions.forEachIndexed { index,(icon,name,destination) ->
                        Column(Modifier.weight(1f).springTap(scale=.94f,pulse=true) { n.go(destination) },horizontalAlignment=Alignment.CenterHorizontally) {
                            ShortcutIcon(icon,if(small) 46.dp else 50.dp,delayMs=60+index*65)
                            Spacer(Modifier.height(7.dp))
                            Text(b.tr(name),style=MaterialTheme.typography.labelMedium,color=SleekTextPrimary,maxLines=1,overflow=TextOverflow.Ellipsis)
                        }
                    }
                }
                HorizontalDivider(color=SleekBorder,thickness=.8.dp)
            }
            item("spending") { SpendingPreview(small) }
            item("recent") {
                Header("Recent transactions",Modifier.padding(top=if(small) 11.dp else 15.dp,bottom=4.dp),"See all") { n.activity() }
                if(b.items.isEmpty()) EmptyPanel(Icons.Rounded.ReceiptLong,"No transactions yet","Record an expense or income to start tracking your balance.","Add transaction") {n.add()}
                else recent.forEachIndexed { index, tx ->
                    EntryRow(tx, line=index<recent.lastIndex, inset=0.dp)
                }
            }
            if(upcoming.isNotEmpty() && preview) item("upcoming") {
                Header("Upcoming bills",Modifier.padding(top=gap,bottom=4.dp),"All bills") { n.go(Page.Bills) }
                upcoming.take(2).forEach { bill -> BillRow(bill, inset=0.dp) { n.go(Page.Bills) } }
            }
            if(b.cfg.insightsOnDashboard && insights.isNotEmpty() && !b.hidden) item("insights") {
                Spacer(Modifier.height(gap))
                MoneyInsightsCard(insights,{ a -> when(a) {
                    InsightAction.OPEN_ANALYTICS -> n.go(Page.Analytics)
                    InsightAction.OPEN_BUDGETS -> n.go(Page.Budgets)
                    InsightAction.OPEN_BILLS -> n.go(Page.Bills)
                    InsightAction.OPEN_CATEGORIES -> n.go(Page.Categories)
                    InsightAction.OPEN_GOALS -> n.go(Page.Goals)
                    InsightAction.ADD_TRANSACTION -> n.add()
                    else -> n.go(Page.Streaks)
                } },b.vm::dismissInsight,{n.go(Page.Streaks)})
            }
            if(b.cfg.showDashboardStreak) item("streak") {
                HorizontalDivider(Modifier.padding(top=gap),color=SleekBorder,thickness=.8.dp)
                Row(Modifier.fillMaxWidth().springTap { n.streak=true }.padding(vertical=16.dp),verticalAlignment=Alignment.CenterVertically) {
                    Icon(Icons.Rounded.LocalFireDepartment,null,Modifier.size(21.dp),tint=SleekPrimary)
                    Spacer(Modifier.width(9.dp))
                    Text("Daily streak",Modifier.weight(1f),style=MaterialTheme.typography.titleSmall)
                    Label("${streak.current} ${if(streak.current==1) "day" else "days"}")
                    Icon(Icons.Rounded.ChevronRight,null,Modifier.size(18.dp),tint=SleekTextSecondary)
                }
            }
            if(n.sample) item("example") {
                TextButton(onClick={n.go(Page.Profile)},modifier=Modifier.fillMaxWidth()) { Text("Manage sample data",color=SleekTextSecondary) }
            }
        }
    }
}

@Composable
private fun BalanceCard(small:Boolean) {
    val b=book;val n=nav
    var range by rememberSaveable { mutableIntStateOf(0) }
    val labels=listOf("This month","Last month","This year","All time")
    val window=remember(range,b.today) {
        val start=when(range) { 0 -> b.month; 1 -> b.month.shift(months=-1); 2 -> Calendar.getInstance().apply { timeInMillis=b.month;set(Calendar.MONTH,0) }.timeInMillis;else -> 0L }
        val end=when(range){0->b.month.shift(months=1);1->b.month;2->start.shift(months=12);else->Long.MAX_VALUE}
        start until end
    }
    val summary=remember(window,b.items,b.balance,b.code) {
        val period=b.items.filter {it.date in window && it.external}
        val later=if(range==1) b.items.filter {it.date>window.last}.sumOf { if(it.income) it.converted(b.code) else -it.converted(b.code) } else 0L
        Triple(b.balance-later,period.realIncomeMinor(b.code),period.realExpenseMinor(b.code))
    }
    val shape=RoundedCornerShape(21.dp)
    val ink=if (isDarkModeActive) Color(0xFF202D41) else Color(0xFF172942)
    Box(Modifier.fillMaxWidth().springTap(scale=.986f,label="View accounts") { n.go(Page.Accounts) }
        .then(if(LocalGlowEffectsEnabled.current) Modifier.lift(shape,6.dp,ink) else Modifier)
        .background(ink,shape)) {
        Column(Modifier.fillMaxWidth().padding(horizontal=if(small) 18.dp else 21.dp).padding(top=if(small) 12.dp else 15.dp,bottom=if(small) 16.dp else 19.dp)) {
            Row(Modifier.fillMaxWidth(),verticalAlignment=Alignment.CenterVertically) {
                Row(Modifier.weight(1f).springTap(label=if(b.hidden) "Show balance" else "Hide balance") {
                    if(!b.cfg.privacyModeEnabled) b.vm.togglePrivacyModeEnabled(true) else b.vm.togglePrivacyReveal()
                },verticalAlignment=Alignment.CenterVertically) {
                    Text(if(b.cfg.language=="English") "Total balance" else b.tr("Total Balance"),style=MaterialTheme.typography.labelMedium,fontSize=14.sp,color=Color.White.copy(.82f),maxLines=1)
                    Spacer(Modifier.width(8.dp)); Icon(if(b.hidden) Icons.Rounded.VisibilityOff else Symbols.Eye,if(b.hidden) "Show balance" else "Hide balance",Modifier.size(18.dp),tint=Color.White.copy(.90f))
                }
                PopMenu(labels[range],labels,glass=true){ range=it }
            }
            Spacer(Modifier.height(if(small) 1.dp else 3.dp))
            AmountLabel(b.money(summary.first),if(small) 36 else 39,Color.White,Modifier.fillMaxWidth(),b.hidden,softCents=true)
            Spacer(Modifier.height(if(small) 11.dp else 17.dp))
            HorizontalDivider(color=Color.White.copy(.16f),thickness=.75.dp)
            Spacer(Modifier.height(if(small) 11.dp else 16.dp))
            Row(Modifier.fillMaxWidth(),verticalAlignment=Alignment.CenterVertically) {
                BalanceHalf(true,summary.second,Modifier.weight(1f)) { n.activity(type=2,dates=window.takeIf{range!=3}) }
                Spacer(Modifier.width(12.dp))
                BalanceHalf(false,summary.third,Modifier.weight(1f)) { n.activity(type=1,dates=window.takeIf{range!=3}) }
            }
        }
    }
}
@Composable
private fun BalanceHalf(income:Boolean,value:Long,modifier:Modifier,click:()->Unit) {
    val b=book
    Column(modifier.springTap(onClick=click)) {
        Row(verticalAlignment=Alignment.CenterVertically) {
            Icon(if(income) Symbols.In else Symbols.Out,null,Modifier.size(16.dp),tint=if(income) Color(0xFF9BDFC5) else Color(0xFFFFBAB1))
            Spacer(Modifier.width(5.dp))
            Label(if(income) b.tr("Income") else b.tr("Expenses"),color=Color.White.copy(.8f),size=13)
        }
        Spacer(Modifier.height(4.dp))
        AmountLabel(b.money(value),if(tight) 16 else 18,Color.White,Modifier.fillMaxWidth(),b.hidden)
    }
}
@Composable
fun AmountLabel(value:String, size:Int, color:Color=SleekTextPrimary, modifier:Modifier=Modifier, privateValue:Boolean=false, softCents:Boolean=false) {
    val enabled=LocalAnimationsEnabled.current
    BoxWithConstraints(modifier) {
        val max=if(maxWidth.value.isFinite()) maxWidth.value else 999f
        val fit=minOf(size.toFloat(), (max / ((value.length *.61f).coerceAtLeast(1f)*LocalDensity.current.fontScale)).coerceAtLeast(11f))
        AnimatedContent(value,transitionSpec={
            if(!enabled || privateValue) EnterTransition.None togetherWith ExitTransition.None
            else (slideInVertically(tween(260,easing=AppleDecelerateEasing)){it/3}+fadeIn(tween(180))) togetherWith (slideOutVertically(tween(200)){-it/3}+fadeOut(tween(110)))
        },label="balance") { text ->
            val label=buildAnnotatedString {
                append(text)
                val decimal=text.lastIndexOf('.')
                if(softCents && decimal>0) addStyle(SpanStyle(color=color.copy(.72f),fontSize=(fit*.76f).sp),decimal,text.length)
            }
            Text(label,style=MaterialTheme.typography.titleLarge,fontSize=fit.sp,lineHeight=(fit*1.19f).sp,letterSpacing=(-fit*.025f).sp,color=color,fontWeight=FontWeight.SemiBold,maxLines=1,overflow=TextOverflow.Ellipsis)
        }
    }
}
@Composable
private fun SpendingPreview(small:Boolean) {
    val n=nav;val b=book
    var period by rememberSaveable { mutableIntStateOf(0) }
    val labels=listOf("Last 7 days","Last 30 days","Last 12 months")
    val summary=remember(period,b.items,b.today,b.code) { evaluate(b,period) }
    val amount=summary.spending.sum()
    val delta=if(summary.prior==0L) null else (amount.toDouble()/summary.prior-1.0)*100
    Column(Modifier.fillMaxWidth()) {
        Column(Modifier.fillMaxWidth().springTap(scale=.99f){n.analyticsPeriod=period;n.go(Page.Analytics)}.padding(top=if(small) 9.dp else 15.dp,bottom=if(small) 13.dp else 20.dp)) {
            Row(Modifier.fillMaxWidth(),verticalAlignment=Alignment.CenterVertically) {
                Text("Spending",Modifier.weight(1f),style=MaterialTheme.typography.titleLarge,fontWeight=FontWeight.SemiBold,color=SleekTextPrimary)
                PopMenu(labels[period],labels) {period=it}
            }
            Spacer(Modifier.height(if(small) 5.dp else 8.dp))
            Row(verticalAlignment=Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    AmountLabel(b.money(amount),if(small) 25 else 28,modifier=Modifier.fillMaxWidth(),privateValue=b.hidden)
                    Spacer(Modifier.height(6.dp))
                    if(delta!=null && !b.hidden && delta.isFinite()) {
                        val tint=if(delta<=0) IncomeGreen else ExpenseRed
                        Row(verticalAlignment=Alignment.CenterVertically) {
                            Icon(if(delta<=0) Icons.Rounded.SouthEast else Icons.Rounded.NorthEast,null,Modifier.size(14.dp),tint=tint)
                            Spacer(Modifier.width(2.dp))
                            Text("%.1f%%".format(abs(delta)),fontSize=12.sp,fontWeight=FontWeight.SemiBold,color=tint)
                            Spacer(Modifier.width(5.dp)); Label(listOf("vs last week","vs prior month","vs prior year")[period],size=12)
                        }
                    } else Label(if(b.hidden) "Spending hidden" else "No prior spending",size=12)
                }
                Spacer(Modifier.width(6.dp))
                SparkLine(summary.spending,Modifier.weight(1.12f).height(if(small) 54.dp else 61.dp))
            }
        }
        HorizontalDivider(color=SleekBorder,thickness=.8.dp)
    }
}
