package com.agon.app.ui

import androidx.compose.foundation.*
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.*
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.unit.*
import com.agon.app.data.*
import com.agon.app.ui.theme.*
import java.util.Calendar
import kotlin.math.roundToInt

private data class Period(val start:Long,val end:Long,val income:Long,val spend:Long,val rows:List<Expense>)
@Composable
fun SpendingTrendsScreen() {
    val b=book;val n=nav
    val currency=b.code
    var monthly by rememberSaveable {mutableStateOf(false)}
    var lines by rememberSaveable {mutableStateOf(true)}
    var weeks by rememberSaveable {mutableIntStateOf(8)}
    var months by rememberSaveable {mutableIntStateOf(6)}
    val count=if(monthly)months else weeks
    val periods=remember(b.items,b.today,monthly,count,b.cfg.firstDayOfWeek,currency) {
        val firstDay=Calendar.getInstance().apply {timeInMillis=b.today}.get(Calendar.DAY_OF_WEEK)
        val offset=(firstDay-UiPrefs.firstDayOfWeekConstant()+7)%7
        val start=if(monthly)b.month else b.today.shift(-offset)
        fun shift(i:Int)=if(monthly)start.shift(months=i) else start.shift(days=i*7)
        val bounds=List(count+2){shift(it-count)}
        val grouped=List(count+1){mutableListOf<Expense>()}
        b.items.forEach{tx->
            if(tx.external && tx.date in bounds.first() until bounds.last()) {
                val i=bounds.binarySearch(tx.date).let {if(it<0)-it-2 else it}
                grouped[i].add(tx)
            }
        }
        List(count+1){i->val rows=grouped[i];Period(bounds[i],bounds[i+1],rows.realIncomeMinor(currency),rows.realExpenseMinor(currency),rows)}
    }
    var selected by rememberSaveable(monthly,count){mutableIntStateOf(count)}
    val index=selected.coerceIn(1,count)
    val current=periods[index];val prior=periods[index-1]
    val values=periods.drop(1).map{it.spend}
    val options=if(monthly)listOf(6,12) else listOf(4,8,12,26)
    val range=if(monthly)"months" else "weeks"
    val title=if(monthly)current.start.label("MMMM yyyy") else current.start.label("MMM d")+" – "+(current.end-1).label("MMM d")
    val changes=remember(current,prior,currency){AnalyticsCalculator.computeCategoryTrends(current.rows,prior.rows,currency)}
    val patterns=remember(current,currency){AnalyticsCalculator.computeSpendingPatterns(current.rows,currency)}
    fun amount(v:Double)=b.money(Money.fromDouble(v,currency),currency)
    PreferencesPage("Spending trends",n::back,action={RoundButton(if(lines) Symbols.Stats else Icons.Rounded.ShowChart,"Switch chart",tint=SleekPrimary){lines=!lines}}){
        item {Segments(listOf("Weekly","Monthly"),if(monthly)1 else 0){monthly=it==1}}
        item {PrefCard {
            Row(verticalAlignment=Alignment.CenterVertically){
                Column(Modifier.weight(1f)) { Label(title);AmountLabel(b.money(current.spend,currency),27,modifier=Modifier.fillMaxWidth(),privateValue=b.hidden) }
                PopMenu("$count $range",options.map{"$it $range"}){if(monthly)months=options[it] else weeks=options[it]}
            }
            val plot=Modifier.fillMaxWidth().height(144.dp)
            if(lines) {
                val accent=SleekPrimary;val max=(values.maxOrNull() ?: 1).coerceAtLeast(1)
                Box(plot.pointerInput(count){
                    detectHorizontalDragGestures{change,_->change.consume();selected=1+(change.position.x/size.width*(count-1)).roundToInt().coerceIn(0,count-1)}
                }.pointerInput(count){detectTapGestures{p->selected=1+(p.x/size.width*(count-1)).roundToInt().coerceIn(0,count-1)}}) {
                    SparkLine(values,Modifier.fillMaxSize())
                    Canvas(Modifier.matchParentSize()){
                        val unit=7.dp.toPx();val x=unit*.3f+(size.width-unit*1.4f)*(index-1)/(count-1)
                        val y=unit+(size.height-2*unit)*(1-current.spend.toFloat()/max)
                        drawLine(accent.copy(.36f),Offset(x,0f),Offset(x,size.height),1.dp.toPx())
                        drawCircle(accent,5.dp.toPx(),Offset(x,y))
                    }
                }
            } else Distribution(values,index-1,plot){if(it>=0)selected=it+1}
            Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.SpaceBetween){
                listOf(1,count/2,count).forEach { i->Label(periods[i].start.label(if(monthly)"MMM yy" else "MMM d"),size=12)}
            }
            HorizontalDivider(color=SleekBorder)
            Row(horizontalArrangement=Arrangement.spacedBy(12.dp)) {
                Column(Modifier.weight(1f)){Label("Income");AmountLabel(b.money(current.income,currency),18,IncomeGreen,Modifier.fillMaxWidth(),b.hidden)}
                Column(Modifier.weight(1f)){Label("Cash flow");AmountLabel(b.money(current.income-current.spend,currency),18,modifier=Modifier.fillMaxWidth(),privateValue=b.hidden)}
            }
            Text("Drag across the chart to select a ${if(monthly)"month" else "week"}.",style=MaterialTheme.typography.bodySmall,color=SleekTextSecondary)
        }}
        item { Header("Spending changes") }
        if(changes.isNotEmpty()) item {PrefCard {
            Label(if(monthly)"Compared with the previous month" else "Compared with the previous week")
            changes.forEach {change->Row(Modifier.fillMaxWidth().springTap{n.activity(1,change.category,dates=current.start until current.end)},verticalAlignment=Alignment.CenterVertically){
                MiniIcon(getCategoryIcon(change.category),getCategoryColor(change.category),34.dp);Spacer(Modifier.width(10.dp))
                Column(Modifier.weight(1f)){Label(change.category,color=SleekTextPrimary,size=14);Label("Previous: ${amount(change.previousAmount)}",size=12)}
                Column(horizontalAlignment=Alignment.End){Text(amount(change.currentAmount),style=MaterialTheme.typography.titleSmall);if(!b.hidden)Label(if(change.previousAmount==0.0)"New" else "%+.1f%%".format(change.changePercent),color=if(change.isIncreasing)ExpenseRed else IncomeGreen,size=12)}
            }}
        }} else item {EmptyPanel(Symbols.Stats,"No expenses to compare","Pick another period to explore spending changes.")}
        item { PrefCard {
            Text("Across $count $range",style=MaterialTheme.typography.titleLarge)
            listOf("Average" to values.average().toLong(),"Highest" to (values.maxOrNull()?:0L),"Total spent" to values.sum()).forEach { (name,value)->Row{Label(name,Modifier.weight(1f));Text(b.money(value,currency),style=MaterialTheme.typography.titleSmall)} }
            if(current.spend>0L)Text("Most spending in the selected period: ${patterns.peakDayName} (${amount(patterns.peakDayTotal)}).",color=SleekTextSecondary)
        }}
        if(patterns.unusualSpikes.isNotEmpty()) item {Header("Larger than usual");Spacer(Modifier.height(9.dp));EntryList(patterns.unusualSpikes)}
        if(current.rows.isNotEmpty())item{Header("Transactions",link="See all"){n.activity(dates=current.start until current.end)};Spacer(Modifier.height(10.dp));EntryList(current.rows.take(5))}
    }
}
