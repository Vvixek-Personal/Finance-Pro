package com.agon.app.ui.screens

import androidx.compose.animation.*
import androidx.compose.animation.core.*
import androidx.compose.foundation.*
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.items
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
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.*
import com.agon.app.data.*
import com.agon.app.ui.*
import com.agon.app.ui.theme.*
import kotlin.math.atan2

private val AssetClass.label get()=when(this){AssetClass.LIQUID->"Cash & checking";AssetClass.RESERVES->"Savings & goals";AssetClass.GROWTH->"Investments";AssetClass.LIABILITIES->"Liabilities"}
private val AssetClass.icon get()=when(this){AssetClass.LIQUID->Icons.Outlined.AccountBalanceWallet;AssetClass.RESERVES->Icons.Outlined.Savings;AssetClass.GROWTH->Icons.Rounded.ShowChart;AssetClass.LIABILITIES->Icons.Outlined.CreditCard}

@Composable
fun NetWorthAssetsScreen(viewModel:FinanceViewModel,onBack:()->Unit) {
    val b=book;val n=nav
    val summary=remember(b.accounts,b.goals,b.code,b.balance){viewModel.getNetWorthSummary(b.code)}
    val groups=summary.breakdowns
    var selected by rememberSaveable {mutableStateOf<AssetClass?>(null)}
    val focused=groups.firstOrNull {it.assetClass==selected}
    val motion=LocalAnimationsEnabled.current
    val colors=groups.map{Color(it.assetClass.colorHex)}
    fun select(item:AssetClass){selected=if(item==selected)null else item}
    fun amount(v:Double)=b.money(Money.fromDouble(v,b.code))
    PreferencesPage("Net worth & assets",onBack) {
        item { PrefCard {
            Box(Modifier.fillMaxWidth().padding(6.dp),contentAlignment=Alignment.Center){
                val intro=remember { Animatable(if(motion)0f else 1f) }
                LaunchedEffect(summary,motion){intro.animateTo(1f,appTween(motion,590))}
                val focus=groups.map{animateFloatAsState(if(it==focused) 1f else 0f,appSpring(.84f,485f),label="asset slice")}
                val track=SleekNeutralLight
                val wedges=groups.map{ if(it.assetClass==AssetClass.LIABILITIES)0f else (it.percentageOfAssets.toFloat()/100f)*360 }
                Canvas(Modifier.size(216.dp).padding(15.dp).semantics {contentDescription="Asset allocation"}.pointerInput(wedges,selected) {
                    detectTapGestures {pt ->
                        val dx=pt.x-size.width*.5f;val dy=pt.y-size.height*.5f
                        if(dx*dx+dy*dy < size.width*size.width*.115f) {selected=null;return@detectTapGestures}
                        var angle=(Math.toDegrees(atan2(dy.toDouble(),dx.toDouble()))+450.0)%360.0
                        for(i in wedges.indices){angle-=wedges[i];if(angle<0){select(groups[i].assetClass);break}}
                    }
                }){
                    drawCircle(track,style=Stroke(17.dp.toPx()))
                    var start=-90f
                    wedges.forEachIndexed{ index, arc->
                        if(arc<=0f)return@forEachIndexed
                        val active=focus[index].value
                        val visible=(360f*intro.value-(start+90f)).coerceIn(0f,arc)
                        val gap=if(arc>=359.98f)0f else minOf(arc*.12f,3.1f)
                        val color=colors[index].copy(alpha=if(selected==null || selected==AssetClass.LIABILITIES)1f else .41f+.59f*active.coerceIn(0f,1f))
                        drawArc(color,start+gap/2,(visible-gap).coerceAtLeast(0f),false,style=Stroke((17f+6*active).dp.toPx(),cap=StrokeCap.Butt))
                        start+=arc
                    }
                }
                Column(Modifier.width(153.dp),horizontalAlignment=Alignment.CenterHorizontally){
                    Label(focused?.assetClass?.label ?: "Net worth")
                    Spacer(Modifier.height(4.dp))
                    AmountLabel(amount(focused?.totalAmount ?: summary.netWorth),24,modifier=Modifier.widthIn(max=149.dp),privateValue=b.hidden)
                    if(focused!=null && selected!=AssetClass.LIABILITIES)Label("%.1f%% of assets".format(focused.percentageOfAssets),size=12)
                }
            }
            HorizontalDivider(color=SleekBorder)
            Row(Modifier.fillMaxWidth()){listOf("Total assets" to summary.totalAssets,"Liabilities" to summary.totalLiabilities).forEachIndexed {i,(label,value)->
                Column(Modifier.weight(1f),horizontalAlignment=Alignment.CenterHorizontally) {Label(label);Spacer(Modifier.height(5.dp));AmountLabel(amount(value),18,if(i==0)IncomeGreen else ExpenseRed,privateValue=b.hidden)}
            }}
        }}
        item { Header("Breakdown",link="Accounts"){if(Page.Accounts in n.routes)n.back() else n.go(Page.Accounts)} }
        items(groups,key={it.assetClass.name}) { group ->
            val asset=group.assetClass;val opened=group==focused
            val angle by animateFloatAsState(if(opened)180f else 0f,appTween(220),label="expand")
            Panel(onClick={select(asset)}) {
                Row(Modifier.fillMaxWidth().padding(16.dp),verticalAlignment=Alignment.CenterVertically) {
                    MiniIcon(asset.icon,Color(asset.colorHex));Spacer(Modifier.width(12.dp))
                    Column(Modifier.weight(1f)) {Label(asset.label,color=SleekTextPrimary,size=15);Label("${group.accountsCount} ${if(group.accountsCount==1) "item" else "items"}",size=12)}
                    Text(amount(group.totalAmount),style=MaterialTheme.typography.titleSmall)
                    Icon(Symbols.Down,null,Modifier.padding(start=7.dp).size(17.dp).then(Modifier).rotateAsset(angle),tint=SleekTextSecondary)
                }
                AnimatedVisibility(opened, enter=expandVertically(appTween(motion,300))+fadeIn(appTween(motion,200)),exit=shrinkVertically(appTween(motion,250))+fadeOut(appTween(motion,190))) {
                    Column(Modifier.fillMaxWidth().padding(horizontal=18.dp).padding(bottom=18.dp),verticalArrangement=Arrangement.spacedBy(12.dp)) {
                        HorizontalDivider(color=SleekBorder)
                        if(group.accounts.isEmpty())Text("No records in this group.",color=SleekTextSecondary)
                        group.accounts.forEach {item -> Row(Modifier.fillMaxWidth(),verticalAlignment=Alignment.CenterVertically) {
                            Label(item.account.name,Modifier.weight(1f));Text(amount(item.convertedBalance),fontWeight=FontWeight.Medium)
                        }}
                    }
                }
            }
        }
        item {PrefCard {
            Text("Balance sheet",style=MaterialTheme.typography.titleLarge)
            listOf("Liquid share" to summary.liquidityRatio,"Debt to assets" to summary.debtToAssetRatio).forEach { (label,value)->Row{Label(label,Modifier.weight(1f));Text(if(summary.totalAssets>0)"%.1f%%".format(value*100) else "—",fontWeight=FontWeight.SemiBold)}}
            Text(summary.healthAdvice.joinToString(" "),color=SleekTextSecondary)
        }}
    }
}
private fun Modifier.rotateAsset(value: Float):Modifier = graphicsLayer { rotationZ=value }
