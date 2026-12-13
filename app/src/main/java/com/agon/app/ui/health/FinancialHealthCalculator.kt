package com.agon.app.ui.health

import com.agon.app.data.*
import com.agon.app.ui.realExpense
import com.agon.app.ui.realIncome
import kotlin.math.abs
import kotlin.math.roundToInt

/** A local heuristic. Zero activity never inserts assumed income, expenses or savings. */
class FinancialHealthCalculator {
    data class HealthScoreBreakdown(val overallScore:Int,val ratingTitle:String,val ratingColorHex:Long,val budgetScore:Int,val savingsScore:Int,val runwayScore:Int,val stabilityScore:Int,val runwayMonths:Double,val savingsRatePct:Int,val monthlyBurn:Double,val liquidReserves:Double,val insights:List<String>)
    fun calculateHealthScore(allExpenses:List<Expense>,allGoals:List<SavingsGoal>,allAccounts:List<Account>,budget:Double,currencyCode:String,simulatedMonthlySavingsBoost:Double=0.0,simulatedExpenseCut:Double=0.0):HealthScoreBreakdown {
        val end=System.currentTimeMillis().midnight().shift(1)
        val start=end.shift(-30)
        val rows=allExpenses.filter {it.external && it.date in start until end}
        val spent=rows.realExpense(currencyCode)
        val income=rows.realIncome(currencyCode)
        val reduced=simulatedExpenseCut.coerceIn(0.0,spent)
        val burn=spent-reduced
        val funds=allAccounts.filter { AssetClass.fromAccountType(it.type)!=AssetClass.GROWTH }.sumOf{ Money.toDouble(it.converted(currencyCode),currencyCode) }
        val available=(funds+reduced+simulatedMonthlySavingsBoost).coerceAtLeast(0.0)
        val months=if(burn>0)available/burn else 0.0
        fun pct(ratio:Double)=(ratio.coerceIn(0.0,1.0)*100).roundToInt()
        val saved=if(income>0)(income-burn+simulatedMonthlySavingsBoost)/income else 0.0
        val savingsScore=pct(saved/.20)
        val runwayScore=pct(months/6.0)
        val budgetScore=if(budget>0)pct(1-(burn/budget-0.8).coerceAtLeast(0.0)) else 0
        val weeks=(0..3).map {i->val range=end.shift(-7*(i+1)) until end.shift(-7*i);rows.filter{it.date in range}.realExpense(currencyCode)}
        val mean=weeks.average()
        val stabilityScore=if(mean>0)pct(1-weeks.sumOf {abs(it-mean)}/(4*mean)) else 0
        val measures=listOfNotNull(if(budget>0 && rows.isNotEmpty())budgetScore to 30 else null,if(income>0)savingsScore to 25 else null,if(burn>0)runwayScore to 25 else null,if(mean>0)stabilityScore to 20 else null)
        val score=measures.sumOf {it.first*it.second}/measures.sumOf {it.second}.coerceAtLeast(1)
        val title=when{rows.isEmpty()->"No recent entries";score>=80->"Strong";score>=60->"Steady";else->"Room to improve"}
        val color=when{score>=80->0xFF0EAE78;score>=60->0xFF2D78F8;else->0xFFF49328}
        val notes=buildList {
            if(rows.isEmpty())add("Record income and expenses to start your 30-day review.")
            if(income>0)add("Cash left after spending: ${pct(saved)}% of recorded income.")
            if(burn>0)add("At this pace your accessible balances cover about ${"%.1f".format(months)} months of spending.")
            if(budget>0 && spent>0)add("Your spending over 30 days is ${(burn*100/budget).roundToInt()}% of your monthly limit.")
            if(allGoals.isNotEmpty())add("Money set aside for goals is excluded from accessible balances.")
        }
        return HealthScoreBreakdown(score,title,color,budgetScore,savingsScore,runwayScore,stabilityScore,months,pct(saved),burn,available,notes)
    }
}
