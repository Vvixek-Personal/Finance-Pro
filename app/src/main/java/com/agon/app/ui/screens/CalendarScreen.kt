package com.agon.app.ui

import androidx.compose.animation.*
import androidx.compose.foundation.*
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.*
import com.agon.app.data.*
import com.agon.app.ui.theme.*
import java.util.Calendar
import kotlin.math.abs

@Composable
fun CalendarScreen(state:LazyListState) {
    val b=book;val n=nav
    var day by rememberSaveable { mutableLongStateOf(b.today) }
    var agenda by rememberSaveable {mutableStateOf(false)}
    val month=day.monthStart();val end=month.shift(months=1)
    val move=LocalAnimationsEnabled.current
    val grouped=remember(b.history,month){b.history.rows.filter {it.date in month until end}.groupBy {it.date.midnight()} }
    val hasTransfers=remember(grouped){grouped.values.any { entries -> entries.any { !it.external } }}
    val bills=remember(b.pending,month) { b.pending.filter{it.nextDueDate in month until end}.groupBy {it.nextDueDate.midnight()} }
    fun turn(d:Int) {day=day.shift(months=d)}
    LazyColumn(Modifier.fillMaxSize(),state,contentPadding=listInsets()) {
        item {
            PageTitle(b.tr("Calendar")) { RoundButton(if(agenda) Symbols.CalendarIcon else Icons.Rounded.FormatListBulleted,if(agenda) "Show month" else "Show agenda"){agenda=!agenda}; RoundButton(Symbols.Bell,"Bills and reminders",dot=b.pending.isNotEmpty()){n.go(Page.Bills)} }
            Panel {
                Column(Modifier.fillMaxWidth().padding(horizontal=12.dp).padding(top=11.dp,bottom=12.dp).pointerInput(month) {
                    var travel=0f
                    detectHorizontalDragGestures(onDragStart={travel=0f}, onDragEnd={if(abs(travel)>45.dp.toPx())turn(if(travel>0)-1 else 1)}) {change,dx->travel+=dx;change.consume()}
                }) {
                    Row(Modifier.fillMaxWidth().padding(start=6.dp),verticalAlignment=Alignment.CenterVertically) {
                        Text(month.label("MMMM yyyy"),Modifier.weight(1f),style=MaterialTheme.typography.titleLarge,color=SleekTextPrimary)
                        TextButton(onClick={day=b.today}){Text("Today")}
                        IconButton(onClick={turn(-1)},modifier=Modifier.size(36.dp)){ Icon(Symbols.Back,"Previous month",Modifier.size(19.dp),tint=SleekPrimary) }
                        IconButton(onClick={turn(1)},modifier=Modifier.size(36.dp)){ Icon(Icons.Rounded.ChevronRight,"Next month",tint=SleekPrimary) }
                    }
                    AnimatedVisibility(!agenda) {
                        AnimatedContent(month,transitionSpec={
                            val dir=if(targetState>initialState) 1 else -1
                            if(!move) (EnterTransition.None togetherWith ExitTransition.None).using(null)
                            else (slideInHorizontally(appTween(true,300)) {it/4*dir}+fadeIn()) togetherWith (slideOutHorizontally(appTween(true,230)) {-it/4*dir}+fadeOut())
                        },label="month") { target ->
                            val calendar=remember(target) {Calendar.getInstance().apply {timeInMillis=target}}
                            val pos=(calendar.get(Calendar.DAY_OF_WEEK)-UiPrefs.firstDayOfWeekConstant()+7)%7
                            val count=calendar.getActualMaximum(Calendar.DAY_OF_MONTH)
                            Column {
                                Row(Modifier.padding(vertical=9.dp)) { repeat(7) { i -> Box(Modifier.weight(1f),contentAlignment=Alignment.Center) { Label(target.shift(i-pos).label("EEE"),size=12) } } }
                                repeat((count+pos+6)/7) { week -> Row(Modifier.fillMaxWidth()) {
                                    repeat(7) { d ->
                                        val number=week*7+d-pos+1
                                        val date=target.shift(number-1)
                                        val active=day==date
                                        val color by animateColorAsState(if(active) SleekPrimary else if(date==b.today) SleekPrimaryContainer else Color.Transparent,appTween(160),label="selected day")
                                        Box(Modifier.weight(1f).height(if(tight) 42.dp else 48.dp).springTap {day=date},contentAlignment=Alignment.Center) {
                                            Column(Modifier.size(39.dp).background(color,CircleShape),verticalArrangement=Arrangement.Center,horizontalAlignment=Alignment.CenterHorizontally) {
                                                Spacer(Modifier.height(5.dp));Text(date.label("d"),fontSize=14.sp,fontWeight=if(active || date==b.today) FontWeight.Bold else FontWeight.Medium,color=if(active) onAccentColor else if(number in 1..count) SleekTextPrimary else SleekTextSecondary.copy(.42f))
                                                Row(Modifier.height(7.dp),horizontalArrangement=Arrangement.spacedBy(2.dp),verticalAlignment=Alignment.CenterVertically) {
                                                    val list=grouped[date].orEmpty()
                                                    if(list.any {it.external && it.income}) Dot(if(active) Color.White else IncomeGreen)
                                                    if(list.any {it.external && !it.income}) Dot(if(active) Color.White else ExpenseRed)
                                                    if(list.any {!it.external}) Dot(if(active) Color.White else SleekPrimary)
                                                    if(bills.containsKey(date)) Dot(WarningOrange)
                                                }
                                            }
                                        }
                                    }
                                } }
                                Row(Modifier.fillMaxWidth().padding(top=13.dp,bottom=4.dp),horizontalArrangement=Arrangement.SpaceEvenly) {
                                    val legend=listOfNotNull("Income" to IncomeGreen,"Expenses" to ExpenseRed,if(hasTransfers) "Transfers" to SleekPrimary else null,"Bills" to WarningOrange)
                                    legend.forEach{(name,c)-> Row(verticalAlignment=Alignment.CenterVertically){Dot(c);Spacer(Modifier.width(5.dp));Label(name,size=12)} }
                                }
                            }
                        }
                    }
                }
            }
        }
        val days=if(agenda) (grouped.keys+bills.keys).sortedDescending() else listOf(day)
        if(days.isEmpty()) item { Spacer(Modifier.height(16.dp));EmptyPanel(Symbols.CalendarIcon,"No entries this month","Choose another month or add a transaction.","Add transaction"){n.add(time=day)} }
        days.forEach { stamp ->
            item(stamp) {
                Header(stamp.label("EEE, MMM d"),Modifier.padding(top=19.dp,bottom=11.dp),"+ Add"){n.add(time=if(stamp==b.today) System.currentTimeMillis() else stamp+43200000)}
                bills[stamp]?.let { due -> Panel { due.forEach { bill -> BillRow(bill) { n.go(Page.Bills) } } };Spacer(Modifier.height(10.dp)) }
                if(!grouped[stamp].isNullOrEmpty()) EntryList(grouped.getValue(stamp))
                else if(bills[stamp].isNullOrEmpty()) EmptyPanel(Icons.Outlined.EventNote,"Nothing recorded","Select a marked date or add a transaction for this day.")
            }
        }
    }
}
@Composable
private fun Dot(color:Color) = Box(Modifier.size(4.dp).background(color,CircleShape))
