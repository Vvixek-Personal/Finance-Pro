package com.agon.app.ui.components

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.unit.dp
import com.agon.app.data.*
import com.agon.app.ui.*
import com.agon.app.ui.theme.*

@Composable
fun FinancialHealthStudioDialog(viewModel:FinanceViewModel,onDismiss:()->Unit,onNavigateToBudget:()->Unit,onNavigateToGoals:()->Unit) {
    val b=book
    var extra by remember{mutableFloatStateOf(0f)}
    var cut by remember{mutableFloatStateOf(0f)}
    val baseline=remember(b.items,b.accounts,b.goals,b.code,b.cfg.monthlyBudget){viewModel.getFinancialHealthScore()}
    val score=remember(baseline,extra,cut){viewModel.getFinancialHealthScore(extra.toDouble(),cut.toDouble())}
    val color=tintedChipFg(Color(score.ratingColorHex))
    val animated by animateFloatAsState(score.overallScore/100f,appTween(360),label="health")
    val maximum=baseline.monthlyBurn.toFloat().coerceAtLeast(1f)
    Sheet("Financial health",onDismiss){
        Row(Modifier.fillMaxWidth(),verticalAlignment=Alignment.CenterVertically,horizontalArrangement=Arrangement.spacedBy(19.dp)) {
            Box(Modifier.size(92.dp),contentAlignment=Alignment.Center){
                Canvas(Modifier.fillMaxSize().padding(6.dp)) {
                    val stroke=Stroke(8.dp.toPx(),cap=StrokeCap.Round)
                    drawCircle(color.copy(.16f),style=stroke);drawArc(color,-90f,360*animated,false,style=stroke)
                }
                Text("${score.overallScore}",style=MaterialTheme.typography.headlineLarge,color=color)
            }
            Column {Text(score.ratingTitle,style=MaterialTheme.typography.titleLarge);Text("A 30-day estimate from your ledger, not a credit score.",color=SleekTextSecondary)}
        }
        listOf("Budget" to score.budgetScore,"Savings rate" to score.savingsScore,"Cash coverage" to score.runwayScore,"Weekly consistency" to score.stabilityScore).forEach{(name,value)->
            Row(verticalAlignment=Alignment.CenterVertically){Label(name,Modifier.weight(1f));ProgressTrack(value/100f,SleekPrimary,Modifier.weight(1f));Spacer(Modifier.width(9.dp));Label("$value",Modifier.width(28.dp),SleekTextPrimary)}
        }
        score.insights.forEach { Text(it,color=SleekTextSecondary,style=MaterialTheme.typography.bodyMedium) }
        if(baseline.monthlyBurn>0){
            HorizontalDivider(color=SleekBorder)
            Header("What if?",link="Reset"){extra=0f;cut=0f}
            fun amount(value:Float)=b.money(Money.fromDouble(value.toDouble(),b.code))
            Label("Extra savings  ·  ${amount(extra)}",color=SleekTextPrimary)
            Slider(extra,{extra=it},valueRange=0f..maximum,steps=19)
            Label("Reduce expenses by  ·  ${amount(cut)}",color=SleekTextPrimary)
            Slider(cut,{cut=it},valueRange=0f..maximum*.80f,steps=19)
            Label("Exploring these changes won’t affect your ledger.",size=12)
        }
        LineItem(Icons.Outlined.PieChart,"Budgets","",onClick=onNavigateToBudget)
        LineItem(Icons.Outlined.Savings,"Savings goals","",onClick=onNavigateToGoals)
    }
}
