package com.agon.app.ui

import androidx.activity.compose.BackHandler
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
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.*
import com.agon.app.data.*
import com.agon.app.ui.theme.*
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import kotlin.math.abs
import kotlin.math.roundToInt
import kotlin.math.roundToLong

@Composable
fun AnalyticsScreen(state:LazyListState) {
    val b=book;val n=nav
    val currency=b.code
    var period by rememberSaveable {mutableIntStateOf(when(b.cfg.defaultAnalyticsPeriod){"30D"->1;"1Y","12M"->2;else->0})}
    var mode by rememberSaveable {mutableIntStateOf(0)}
    var chart by rememberSaveable { mutableIntStateOf(0) }
    var index by rememberSaveable(period,mode,chart) { mutableIntStateOf(-1) }
    var search by rememberSaveable { mutableStateOf(false) }
    var query by rememberSaveable { mutableStateOf("") }
    val term=query.trim()
    val enabled=LocalAnimationsEnabled.current
    val focus=LocalFocusManager.current
    val requester=remember { FocusRequester() }
    val haptic=LocalHapticFeedback.current
    val tactile=LocalHapticsEnabled.current
    val custom by b.vm.categoryIcons.collectAsStateWithLifecycle()
    fun clearSearch() { focus.clearFocus(); query=""; search=false; index=-1 }
    BackHandler(search) { clearSearch() }
    LaunchedEffect(n.analyticsPeriod) {
        n.analyticsPeriod?.let { clearSearch();period=it;mode=0;state.scrollToItem(0);n.analyticsPeriod=null }
    }
    val source=remember(term,b.items,b.accounts) {
        if(term.isEmpty()) b.items else {
            val accounts=b.accounts.associate { it.id to it.name }
            b.items.filter { it.external && it.matchesSearch(term,accounts[it.accountId]) }
        }
    }
    val summary=remember(period,source,b.today,currency){ evaluate(b,period,currency,source) }
    LaunchedEffect(term,period) {
        if(term.isNotEmpty() && summary.items.isNotEmpty() && summary.items.none { it.income==(mode==1) }) mode=1-mode
    }
    val dates=summary.dates
    val values=if(mode==0) summary.spending else summary.income
    val bucket=index.takeIf {chart==1 && it in dates.indices}
    val end=if(period==2) b.month.shift(months=1) else b.today.shift(1)
    val range=if(bucket==null) dates.first() until end else dates[bucket] until (dates.getOrNull(bucket+1) ?: end)
    val priorStart=if(period==2) range.first.shift(months=if(bucket==null) -12 else -1)
        else range.first.shift(if(bucket==null) -dates.size else -1)
    val prior=remember(source,priorStart,range.first,mode,currency) {
        source.sumOf { if(it.external && it.income==(mode==1) && it.date in priorStart until range.first) it.converted(currency) else 0L }
    }
    val entries=remember(summary,mode,range) { summary.items.filter { it.income==(mode==1) && it.date in range } }
    val income=if(bucket==null) summary.income.sum() else summary.income[bucket]
    val spent=if(bucket==null) summary.spending.sum() else summary.spending[bucket]
    val total=if(mode==0) spent else income
    val breakdown=remember(entries,currency) { entries.groupBy { it.category }.mapValues { (_,rows)->rows.sumOf { it.converted(currency) } }.toList().sortedByDescending { it.second } }
    val accent by animateColorAsState(if(mode==0) SleekPrimary else IncomeGreen,appTween(260),label="flow color")
    val types=listOf("Expenses","Income")
    val periods=listOf("7 days","30 days","12 months")
    val comparison=if(bucket==null) periods[period] else if(period==2) "month" else "day"
    val noMatches=term.isNotEmpty() && summary.items.isEmpty()
    LazyColumn(Modifier.fillMaxSize().imePadding(),state,contentPadding=listInsets(),verticalArrangement=Arrangement.spacedBy(15.dp)) {
        item("analytics_header") {
            PageTitle(b.tr("Analytics")) {
                RoundButton(if(search) Icons.Rounded.Close else Icons.Rounded.Search,if(search) "Close search" else "Search analytics") {
                    if(search) clearSearch() else search=true
                }
                RoundButton(Icons.Outlined.IosShare,"Export report") {n.go(Page.Export)}
            }
            AnimatedVisibility(search,enter=expandVertically(appTween(250))+fadeIn(appTween(165)),exit=shrinkVertically(appTween(180))+fadeOut(appTween(125))) {
                Column {
                    SearchField(query,"Payee, category, account or #tag",Modifier.focusRequester(requester)) {query=it;index=-1}
                    LaunchedEffect(Unit) { withFrameNanos { }; requester.requestFocus() }
                    Spacer(Modifier.height(12.dp))
                }
            }
            Segments(periods,period){period=it;index=-1;focus.clearFocus()}
        }
        if(noMatches) item("empty_search") {
            EmptyPanel(Icons.Outlined.SearchOff,"No matches","Try another search or a longer period.","Clear search"){clearSearch()}
        }
        if(!noMatches) {
        if(term.isNotEmpty() && entries.isNotEmpty()) item("matches") {
            Header(if(entries.size==1) "1 match" else "${entries.size} matches",link="See all") {n.activity(mode+1,dates=range,query=term)}
            Spacer(Modifier.height(6.dp)); EntryList(entries.take(2))
        }
        item("analysis") { Panel {
            Column(Modifier.fillMaxWidth().padding(vertical=14.dp)) {
                Row(Modifier.padding(horizontal=17.dp),verticalAlignment=Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Row(verticalAlignment=Alignment.CenterVertically) {
                            Icon(if(mode==0) Symbols.Out else Symbols.In,null,Modifier.size(17.dp).iconLift(tilt=-10f),tint=accent)
                            Spacer(Modifier.width(4.dp))
                            PopMenu(types[mode],types){mode=it;index=-1;focus.clearFocus()}
                        }
                        AmountLabel(b.money(total),31,modifier=Modifier.fillMaxWidth(),privateValue=b.hidden)
                    }
                    ChartSwitch(chart,accent) { chart=it;index=-1;focus.clearFocus() }
                }
                if(!b.hidden) ComparisonLine(total,prior,comparison,mode==1)
                if(values.sum()>0 || chart==1) {
                    AnimatedContent(chart,transitionSpec={
                        if(!enabled) (EnterTransition.None togetherWith ExitTransition.None).using(null)
                        else ((fadeIn(tween(220,65))+slideInVertically(tween(380,easing=AppleDecelerateEasing)){it/9}) togetherWith
                            (fadeOut(tween(125))+scaleOut(tween(165),targetScale=.94f)))
                            .using(SizeTransform { _,_ -> tween(325,easing=AppleDecelerateEasing) })
                    },label="analysis chart") { style ->
                        when(style) {
                            0 -> WebPanel(entries,mode==1,custom,accent)
                            1 -> Column(Modifier.fillMaxWidth().padding(horizontal=18.dp,vertical=18.dp),verticalArrangement=Arrangement.spacedBy(10.dp)) {
                                Distribution(values,index,Modifier.fillMaxWidth().height(167.dp),accent){
                                    if(tactile) haptic.performHapticFeedback(HapticFeedbackType.SegmentFrequentTick)
                                    index=it
                                }
                                Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.SpaceBetween) {
                                    val ticks=when(period){0->dates;1->dates.filterIndexed {i,_->i%6==0 ||i==29};else->dates.filterIndexed{i,_->i%2==0}}
                                    ticks.forEach {Label(it.label(when(period){0->"EEE";1->"d";else->"MMM"}),size=11)}
                                }
                                if(bucket!=null) Header(dates[bucket].label(if(period==2) "MMM yyyy" else "EEE, MMM d"),link="Full period"){index=-1}
                            }
                            else -> DonutChart(entries,breakdown,total)
                        }
                    }
                } else Box(Modifier.fillMaxWidth().padding(28.dp),contentAlignment=Alignment.Center) {
                    Text("No ${types[mode].lowercase()} in this period",color=SleekTextSecondary)
                }
                HorizontalDivider(Modifier.padding(horizontal=16.dp),color=SleekBorder)
                Row(Modifier.padding(horizontal=17.dp).padding(top=14.dp),horizontalArrangement=Arrangement.spacedBy(9.dp)) {
                    listOf("Income" to income,"Expenses" to spent,"Cash flow" to income-spent).forEachIndexed{i,(key,v)->
                        val tap=if(i<2) Modifier.springTap(pulse=true){mode=1-i;index=-1} else Modifier
                        Column(Modifier.weight(1f).then(tap)) {
                            Label(key,size=12);Spacer(Modifier.height(4.dp))
                            AmountLabel(b.money(v),15,when(i){0->IncomeGreen;1->ExpenseRed;else->SleekTextPrimary},Modifier.fillMaxWidth(),b.hidden)
                        }
                    }
                }
            }
        } }
        if(entries.isNotEmpty()) {
            item("highlights") { Header("Highlights",link="Trends"){ n.go(Page.Trends) } }
            item("figures") { Highlights(entries,total,income,spent,mode==1) }
            item("categories") { Header("By category") }
            item("breakdown") { Panel {
                breakdown.forEachIndexed { i,(cat,v) ->
                    if (i>0) HorizontalDivider(Modifier.padding(start=63.dp,end=16.dp),color=SleekBorder)
                    Row(Modifier.fillMaxWidth().clickable { n.activity(mode+1,cat,dates=range,query=term) }.padding(horizontal=16.dp,vertical=12.dp),verticalAlignment=Alignment.CenterVertically) {
                        MiniIcon(transactionGlyph(cat,custom),getCategoryColor(cat),36.dp)
                        Spacer(Modifier.width(11.dp))
                        Column(Modifier.weight(1f).padding(end=14.dp)) {
                            Row(verticalAlignment=Alignment.CenterVertically) {
                                Label(cat,Modifier.weight(1f),SleekTextPrimary,14)
                                if(!b.hidden)Label("%.0f%%".format(v*100.0/total.coerceAtLeast(1)),size=12)
                            }
                            Spacer(Modifier.height(6.dp))
                            ProgressTrack(v.toFloat()/total.coerceAtLeast(1L),getCategoryColor(cat),Modifier.height(5.dp))
                        }
                        Text(b.money(v),style=MaterialTheme.typography.titleSmall,color=SleekTextPrimary)
                        Icon(Icons.Rounded.ChevronRight,null,Modifier.size(18.dp),tint=SleekTextSecondary)
                    }
                }
            } }
            val byAccount=entries.groupBy {it.accountId}
            if(byAccount.size>1) item("accounts") {
                Header("By account");Spacer(Modifier.height(10.dp))
                Panel {
                    val groups=byAccount.entries.sortedByDescending{it.value.sumOf { x -> x.converted(currency) }}
                    groups.forEachIndexed { i,(id,rows) ->
                        MenuRow(Symbols.Wallet,b.accounts.find{it.id==id}?.name ?: "Account",accent,
                            b.money(rows.sumOf{it.converted(currency)}),i==groups.lastIndex) {n.activity(mode+1,account=id,dates=range,query=term)}
                    }
                }
            }
        } else item { Header("More analysis",link="Trends"){n.go(Page.Trends)} }
        item("links") { Panel { MenuRow(Icons.Outlined.FavoriteBorder,"Financial health",IncomeGreen){n.health=true};MenuRow(Icons.Outlined.AccountBalanceWallet,"Net worth & assets",accent){n.go(Page.Assets)};MenuRow(Icons.Outlined.FileDownload,"Export a report",WarningOrange,last=true){n.go(Page.Export)} } }
        if(entries.isNotEmpty() && term.isEmpty()) item("transactions") { Header("Transactions",link="See all"){n.activity(mode+1,dates=range)}; Spacer(Modifier.height(10.dp));EntryList(entries.take(8)) }
        }
    }
}

@Composable
private fun DonutChart(entries:List<Expense>,breakdown:List<Pair<String,Long>>,total:Long) {
            val enabled=LocalAnimationsEnabled.current
            val sweep=remember {Animatable(0f)}
            LaunchedEffect(breakdown,enabled){if(enabled) {sweep.snapTo(0f);sweep.animateTo(1f,tween(480,easing=AppleDecelerateEasing))} else sweep.snapTo(1f)}
            Row(Modifier.fillMaxWidth().padding(20.dp),verticalAlignment=Alignment.CenterVertically,horizontalArrangement=Arrangement.spacedBy(23.dp)) {
                Box(Modifier.size(108.dp),contentAlignment=Alignment.Center) {
                    Canvas(Modifier.fillMaxSize().padding(7.dp)) {
                        var angle=-90f
                        for((cat,v) in breakdown) {
                            val degrees=360f*v/total.coerceAtLeast(1)*sweep.value
                            val gap=if(breakdown.size==1) 0f else minOf(degrees*.12f,4f)
                            drawArc(getCategoryColor(cat),angle,degrees-gap,false, style=Stroke(13.dp.toPx(),cap=StrokeCap.Butt));angle+=degrees
                        }
                    }
                    Column(horizontalAlignment=Alignment.CenterHorizontally){Text("${entries.size}",style=MaterialTheme.typography.headlineMedium);Label("entries",size=11)}
                }
                Column(Modifier.weight(1f),verticalArrangement=Arrangement.spacedBy(9.dp)) { breakdown.take(4).forEach { (cat,v)->
                    Row(verticalAlignment=Alignment.CenterVertically){ Box(Modifier.size(9.dp).background(getCategoryColor(cat),CircleShape));Spacer(Modifier.width(7.dp));Label(cat,Modifier.weight(1f),SleekTextPrimary);Label("%.0f%%".format(v*100.0/total.coerceAtLeast(1))) }
                } }
            }
}

@Composable
private fun ChartSwitch(chart:Int,accent:Color,choose:(Int)->Unit) {
    val icons=listOf(Symbols.Web,Symbols.Stats,Icons.Outlined.DonutLarge)
    val names=listOf("Spider web","Bar chart","Donut chart")
    val offset by animateDpAsState(40.dp*chart,appSpring(.78f,490f),label="chart switch")
    val motion=LocalAnimationsEnabled.current
    Box(Modifier.background(SleekInputBg,SoftShape).padding(3.dp)) {
        Box(Modifier.offset(x=offset).size(40.dp,36.dp).lift(SoftShape,3.dp).background(SleekSurface,SoftShape))
        Row {
            icons.forEachIndexed { i,icon ->
                val active=i==chart
                val tint by animateColorAsState(if(active) accent else SleekTextSecondary,appTween(motion,180),label="chart type")
                Box(Modifier.size(40.dp,36.dp).semantics {selected=active}.springTap(scale=.88f,pulse=true){choose(i)},contentAlignment=Alignment.Center) {
                    Icon(icon,names[i],Modifier.size(21.dp).iconLift(active,height=4.dp,tilt=if(i==0)24f else -9f),tint=tint)
                }
            }
        }
    }
}

@Composable
private fun ComparisonLine(total:Long,prior:Long,period:String,incoming:Boolean) {
    val down=total<prior
    val tint=when {prior==0L || total==prior -> SleekTextSecondary; down!=incoming -> IncomeGreen;else->ExpenseRed}
    Row(Modifier.padding(start=17.dp,end=14.dp,top=4.dp),verticalAlignment=Alignment.CenterVertically) {
        if(prior>0L) {
            if(prior!=total) key(down){Icon(if(down) Symbols.In else Symbols.Out,null,Modifier.size(16.dp).iconLift(height=3.dp),tint=tint)}
            Text("%.1f%%".format(abs(total.toDouble()/prior-1)*100),style=MaterialTheme.typography.labelMedium,color=tint,fontWeight=FontWeight.SemiBold)
            Spacer(Modifier.width(5.dp));Label("vs previous $period",size=12)
        } else Label(if(total==0L) "No activity to compare" else "No entries in the previous $period",size=12)
    }
}

@Composable
private fun WebPanel(entries:List<Expense>,income:Boolean,custom:Map<String,String>,accent:Color) {
    val b=book
    val catalog by (if(income)b.vm.incomeCategories else b.vm.expenseCategories).collectAsStateWithLifecycle()
    val categories=remember(entries,b.code,catalog){AnalyticsCalculator.categoryWeb(entries,b.code,catalog)}
    var group by rememberSaveable { mutableIntStateOf(0) }
    val dayView=group==1 || categories.axes.size<3
    val data=if(dayView) remember(entries,b.cfg.firstDayOfWeek,b.code,b.cfg.language) {
        AnalyticsCalculator.weekdayWeb(entries,b.code,UiPrefs.firstDayOfWeekConstant())
    } else categories
    var selection by remember(data) { mutableIntStateOf(-1) }
    var showScale by remember {mutableStateOf(false)}
    var inspect by remember(data) {mutableStateOf(false)}
    val axis=data.axes.getOrNull(selection)
    val second=if(income) SleekPrimary else if(isDarkModeActive) Color(0xFF5CD5BD) else Color(0xFF118575)
    val motion=LocalAnimationsEnabled.current
    val names=listOf("Category web","Weekday web")
    Column(Modifier.padding(top=10.dp)) {
        SpiderWeb(data,dayView,custom,selection,accent,second) { selection=it }
        Row(Modifier.fillMaxWidth().padding(start=17.dp,end=6.dp,bottom=5.dp),verticalAlignment=Alignment.CenterVertically) {
            Box(Modifier.weight(1f)) {
                if(categories.axes.size<3) Label(names[1]) else PopMenu(names[group],names){group=it}
            }
            WebKey(accent,false,"Amount")
            Spacer(Modifier.width(10.dp)); WebKey(second,true,"Count")
            IconButton(onClick={showScale=true},modifier=Modifier.size(36.dp)) { Icon(Icons.Outlined.Info,"How to read the web",Modifier.size(18.dp),tint=SleekTextSecondary) }
        }
        androidx.compose.animation.AnimatedVisibility(axis!=null,enter=expandVertically(appTween(motion,250))+fadeIn(appTween(motion,160)),exit=shrinkVertically(appTween(motion,150))+fadeOut(appTween(motion,120))) {
            if(axis!=null) Row(Modifier.fillMaxWidth().padding(horizontal=15.dp).padding(bottom=13.dp)
                .springTap(enabled=axis.rows.isNotEmpty(),pulse=true){inspect=true}.background(tintedChipBg(accent),SoftShape).padding(12.dp),verticalAlignment=Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Label(axis.name,color=SleekTextPrimary,size=14)
                    Label("${axis.rows.size} of ${entries.size} entries · %.1f%%".format(data.amounts[selection]*100f),size=12)
                }
                Text(b.money(axis.amount),style=MaterialTheme.typography.titleMedium,color=accent)
                if(axis.rows.isNotEmpty()) Icon(Icons.Rounded.ChevronRight,null,Modifier.size(18.dp),tint=accent)
            }
        }
    }
    if(showScale) Sheet("How to read the web",{showScale=false}) {
        Text("Each spoke shows one ${if(dayView) "weekday" else "category"}. The outer ring represents ${(data.ceiling*100).roundToInt()}% on both scales.")
        WebKey(accent,false,"Amount · share of the money")
        WebKey(second,true,"Count · share of the transactions")
        Text("Where the solid line reaches farther, the average transaction is larger. Tap a spoke to see its amount and entries.",color=SleekTextSecondary)
        if(data.axes.any{it.grouped}) Text("The last spoke combines categories outside the top five.",color=SleekTextSecondary)
        data.axes.forEachIndexed { i,a -> Row(Modifier.fillMaxWidth(),verticalAlignment=Alignment.CenterVertically) {
            Label(a.name,Modifier.weight(1f),SleekTextPrimary,14)
            Label("%.1f%%".format(data.amounts[i]*100),Modifier.width(74.dp),accent)
            Label("%.1f%%".format(data.counts[i]*100),color=second)
        } }
    }
    if(inspect && axis!=null) Sheet(axis.name,{inspect=false}) {
        AmountLabel(b.money(axis.amount),28,privateValue=b.hidden)
        LazyColumn(Modifier.fillMaxWidth().heightIn(max=390.dp)) { itemsIndexed(axis.rows,key={_,e->e.id}) {i,e-> EntryRow(e,i<axis.rows.lastIndex,inset=0.dp) } }
    }
}

@Composable
private fun WebKey(tone:Color,dashed:Boolean,text:String) {
    Row(verticalAlignment=Alignment.CenterVertically) {
        Canvas(Modifier.size(17.dp,10.dp)) {
            val y=center.y
            if(dashed) repeat(3){ i -> val start=size.width*i/3;drawLine(tone,Offset(start,y),Offset(start+size.width*.19f,y),1.8.dp.toPx(),StrokeCap.Round) }
            else {drawLine(tone,Offset(0f,y),Offset(size.width,y),2.dp.toPx(),StrokeCap.Round);drawCircle(tone,3.dp.toPx())}
        }
        Spacer(Modifier.width(5.dp));Label(text,size=12)
    }
}

@Composable
private fun Highlights(entries:List<Expense>,total:Long,income:Long,spent:Long,incoming:Boolean) {
    val b=book;val n=nav
    val largest=remember(entries,b.code){entries.maxBy { it.converted(b.code) }}
    val peak=remember(entries,b.code){ entries.groupBy{it.date.midnight()}.mapValues{(_,rows)->rows.sumOf{it.converted(b.code)}}.maxBy{it.value} }
    val average=(total.toDouble()/entries.size).roundToLong()
    Panel(Modifier.arrive(30)) {
        Row(Modifier.fillMaxWidth().padding(16.dp),verticalAlignment=Alignment.CenterVertically) {
            Column(Modifier.weight(1f),verticalArrangement=Arrangement.spacedBy(5.dp)) {
                Row(verticalAlignment=Alignment.CenterVertically){Icon(Icons.Outlined.ReceiptLong,null,Modifier.size(17.dp).iconLift(tilt=-8f),tint=SleekPrimary);Spacer(Modifier.width(6.dp));Label("Average entry")}
                AmountLabel(b.money(average),20,modifier=Modifier.fillMaxWidth(),privateValue=b.hidden)
                Label(if(entries.size==1) "1 transaction" else "${entries.size} transactions",size=12)
            }
            VerticalDivider(Modifier.height(55.dp).padding(horizontal=14.dp),color=SleekBorder)
            Column(Modifier.weight(1f),verticalArrangement=Arrangement.spacedBy(5.dp)) {
                Row(verticalAlignment=Alignment.CenterVertically){Icon(Symbols.CalendarIcon,null,Modifier.size(17.dp).iconLift(delayMs=60,tilt=9f),tint=SleekPrimary);Spacer(Modifier.width(6.dp));Label("Peak day")}
                AmountLabel(b.money(peak.value),20,modifier=Modifier.fillMaxWidth(),privateValue=b.hidden)
                Label(peak.key.label("EEE, d MMM"),size=12)
            }
        }
        HorizontalDivider(Modifier.padding(horizontal=16.dp),color=SleekBorder)
        Row(Modifier.fillMaxWidth().clickable {n.detail=largest}.padding(16.dp),verticalAlignment=Alignment.CenterVertically) {
            ExpenseIcon(largest,36.dp);Spacer(Modifier.width(11.dp))
            Column(Modifier.weight(1f)){Label(if(incoming) "Largest income" else "Largest expense",size=12);Label(largest.displayTitle,color=SleekTextPrimary,size=15)}
            Text(b.money(largest.converted(b.code)),style=MaterialTheme.typography.titleSmall)
            Icon(Icons.Rounded.ChevronRight,null,Modifier.size(18.dp),tint=SleekTextSecondary)
        }
        if(income>0 && !b.hidden) {
            HorizontalDivider(Modifier.padding(horizontal=16.dp),color=SleekBorder)
            val left=income-spent
            Row(Modifier.fillMaxWidth().padding(16.dp),verticalAlignment=Alignment.CenterVertically) {
                Icon(Symbols.Wallet,null,Modifier.size(20.dp),tint=SleekPrimary);Spacer(Modifier.width(9.dp))
                Label(if(left>=0) "Share of income left" else "Spending over income",Modifier.weight(1f),SleekTextPrimary,14)
                Text("%.1f%%".format(abs(left.toDouble())*100/income),style=MaterialTheme.typography.titleMedium,color=if(left>=0) IncomeGreen else ExpenseRed)
            }
        }
    }
}
