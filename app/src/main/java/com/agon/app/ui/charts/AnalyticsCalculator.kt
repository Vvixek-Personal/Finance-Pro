package com.agon.app.ui

import com.agon.app.ui.theme.*
import androidx.compose.animation.*
import androidx.compose.animation.core.*
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.automirrored.filled.TrendingDown
import androidx.compose.material.icons.automirrored.filled.TrendingUp
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.*
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.agon.app.data.*
import java.text.SimpleDateFormat
import java.util.*
import kotlin.math.abs
import kotlin.math.roundToInt

// ==========================================
// 📊 MODELS & DATA STRUCTURES
// ==========================================

enum class AnalyticsViewMode {
    QUICK_STATS,      // Fast at-a-glance scorecard & health gauge
    DEEP_ANALYTICS,   // Category trends, budget variance, account breakdown, day-of-week patterns & anomalies
    TRENDS_CASHFLOW   // Cash-flow waterfall & time-series curves
}

data class PeriodComparisonSummary(
    val currentSpent: Double,
    val previousSpent: Double,
    val spentChangePercent: Double,
    val currentIncome: Double,
    val previousIncome: Double,
    val incomeChangePercent: Double,
    val currentNetFlow: Double,
    val previousNetFlow: Double,
    val netFlowChangePercent: Double,
    val currentSavingsRate: Double,
    val previousSavingsRate: Double,
    val savingsRateDiffPoints: Double,
    val previousPeriodLabel: String
)

data class CategoryTrendSummary(
    val category: String,
    val currentAmount: Double,
    val previousAmount: Double,
    val changePercent: Double,
    val percentageOfTotal: Double,
    val isIncreasing: Boolean,
    val count: Int,
    val transactions: List<Expense>
)

data class AccountAnalyticsSummary(
    val account: Account,
    val balance: Double,
    val totalInflow: Double,
    val totalOutflow: Double,
    val netFlow: Double,
    val percentageOfOutflow: Double,
    val transactions: List<Expense>
)

data class BudgetPerformanceSummary(
    val category: String,
    val limit: Double,
    val actualSpent: Double,
    val variance: Double,
    val percentUsed: Double,
    val isOverBudget: Boolean
)

data class SpendingPatternSummary(
    val peakDayName: String,
    val peakDayTotal: Double,
    val peakDayPercentage: Double,
    val dayAverages: Map<String, Double>,
    val unusualSpikes: List<Expense>,
    val recurringCandidates: List<Expense>
)

data class MetricInspectionData(
    val title: String,
    val primaryValueStr: String,
    val subtitle: String,
    val changePercent: Double?,
    val isPositiveGood: Boolean,
    val metricType: String,
    val currentPeriodExpenses: List<Expense>,
    val previousPeriodExpenses: List<Expense>,
    val dateRangeLabel: String,
    val currencySymbol: String
)

// ==========================================
// 🧮 ANALYTICS CALCULATIONS ENGINE
// ==========================================

/** Each spoke owns its actual rows, including when several categories share the last axis. */
internal data class WebAxis(
    val name: String,
    val rows: List<Expense>,
    val amount: Long,
    val grouped: Boolean = false
)

internal data class WebData(val axes: List<WebAxis>) {
    private val amount = axes.sumOf { it.amount }.coerceAtLeast(1L)
    private val count = axes.sumOf { it.rows.size }.coerceAtLeast(1)
    val amounts = axes.map { it.amount.toFloat() / amount }
    val counts = axes.map { it.rows.size.toFloat() / count }
    // Both polygons use the same linear scale, rounded up to the next ten percent.
    val ceiling = (kotlin.math.ceil(maxOf(amounts.maxOrNull() ?: 0f, counts.maxOrNull() ?: 0f) * 10f) / 10f).coerceIn(.1f, 1f)
}

object AnalyticsCalculator {
    internal fun categoryWeb(rows: List<Expense>, code: String, categories: List<String>): WebData {
        val ranked = rows.filter { it.external }.groupBy { it.category }.map { (name, group) ->
            WebAxis(name, group, group.sumOf { it.converted(code) })
        }.sortedWith(compareByDescending<WebAxis> { it.amount }.thenBy { it.name })
        val axes = when {
            ranked.size > 6 -> {
                val rest = ranked.drop(5)
                val name = if (ranked.take(5).any { it.name.equals("Other",true) }) "Remaining" else "Other"
                ranked.take(5) + WebAxis(name, rest.flatMap { it.rows }.sortedByDescending { it.date }, rest.sumOf { it.amount }, true)
            }
            ranked.size < 5 -> {
                // A quiet category is a zero, not a fabricated minimum value.
                val unused = categories.distinct().filterNot { name -> ranked.any { it.name == name } }
                ranked + unused.take(5 - ranked.size).map { WebAxis(it, emptyList(), 0L) }
            }
            else -> ranked
        }
        return WebData(axes)
    }

    internal fun weekdayWeb(rows: List<Expense>, code: String, firstDay: Int): WebData {
        val clock = Calendar.getInstance()
        val labels = java.text.DateFormatSymbols.getInstance().shortWeekdays
        val grouped = rows.filter { it.external }.groupBy { entry ->
            clock.timeInMillis = entry.date
            clock.get(Calendar.DAY_OF_WEEK)
        }
        return WebData(List(7) { offset ->
            val day = (firstDay - 1 + offset) % 7 + 1
            val group = grouped[day].orEmpty()
            WebAxis(labels[day], group, group.sumOf { it.converted(code) })
        })
    }

    /**
     * Converts an expense amount to the statistics currency for multi-currency integrity
     */
    fun normalize(expense: Expense, statsCurrencyCode: String): Double {
        val minor = Money.convert(expense.amountMinor, expense.currencyCode, statsCurrencyCode)
        return Money.toDouble(minor, statsCurrencyCode)
    }

    /**
     * Computes the immediately preceding comparative period of identical length
     */
    fun computePreviousDateRange(startMs: Long, endMs: Long): Pair<Long, Long> {
        val durationMs = (endMs - startMs).coerceAtLeast(86400000L)
        val prevEnd = startMs - 1L
        val prevStart = prevEnd - durationMs + 1L
        return Pair(prevStart, prevEnd)
    }

    /**
     * Full Period Comparison (Current vs Previous)
     */
    fun computeComparison(
        currentExpenses: List<Expense>,
        previousExpenses: List<Expense>,
        statsCurrencyCode: String,
        prevLabel: String
    ): PeriodComparisonSummary {
        val curSpent = currentExpenses
            .filter { it.type != "INCOME" && it.kind != "INCOME" && it.kind != "SAVINGS_LOCK" && it.kind != "SAVINGS_RELEASE" && it.category != "Locked Savings" && it.category != "Transfer" }
            .sumOf { normalize(it, statsCurrencyCode) }

        val prevSpent = previousExpenses
            .filter { it.type != "INCOME" && it.kind != "INCOME" && it.kind != "SAVINGS_LOCK" && it.kind != "SAVINGS_RELEASE" && it.category != "Locked Savings" && it.category != "Transfer" }
            .sumOf { normalize(it, statsCurrencyCode) }

        val curIncome = currentExpenses
            .filter { (it.type == "INCOME" || it.kind == "INCOME") && it.kind != "SAVINGS_LOCK" && it.kind != "SAVINGS_RELEASE" && it.category != "Goal Withdrawal" && it.category != "Transfer" }
            .sumOf { normalize(it, statsCurrencyCode) }

        val prevIncome = previousExpenses
            .filter { (it.type == "INCOME" || it.kind == "INCOME") && it.kind != "SAVINGS_LOCK" && it.kind != "SAVINGS_RELEASE" && it.category != "Goal Withdrawal" && it.category != "Transfer" }
            .sumOf { normalize(it, statsCurrencyCode) }

        val curNet = curIncome - curSpent
        val prevNet = prevIncome - prevSpent

        val curSavingsRate = if (curIncome > 0) ((curNet / curIncome) * 100.0).coerceIn(-100.0, 100.0) else 0.0
        val prevSavingsRate = if (prevIncome > 0) ((prevNet / prevIncome) * 100.0).coerceIn(-100.0, 100.0) else 0.0

        val spentPct = if (prevSpent > 0) ((curSpent - prevSpent) / prevSpent) * 100.0 else if (curSpent > 0) 100.0 else 0.0
        val incomePct = if (prevIncome > 0) ((curIncome - prevIncome) / prevIncome) * 100.0 else if (curIncome > 0) 100.0 else 0.0
        val netPct = if (abs(prevNet) > 0) ((curNet - prevNet) / abs(prevNet)) * 100.0 else 0.0

        return PeriodComparisonSummary(
            currentSpent = curSpent,
            previousSpent = prevSpent,
            spentChangePercent = spentPct,
            currentIncome = curIncome,
            previousIncome = prevIncome,
            incomeChangePercent = incomePct,
            currentNetFlow = curNet,
            previousNetFlow = prevNet,
            netFlowChangePercent = netPct,
            currentSavingsRate = curSavingsRate,
            previousSavingsRate = prevSavingsRate,
            savingsRateDiffPoints = curSavingsRate - prevSavingsRate,
            previousPeriodLabel = prevLabel
        )
    }

    /**
     * Category Trends Comparison (Increasing vs Decreasing categories)
     */
    fun computeCategoryTrends(
        currentExpenses: List<Expense>,
        previousExpenses: List<Expense>,
        statsCurrencyCode: String
    ): List<CategoryTrendSummary> {
        val curNonIncome = currentExpenses.filter { it.type != "INCOME" && it.kind != "INCOME" && it.kind != "SAVINGS_LOCK" && it.kind != "SAVINGS_RELEASE" && it.category != "Locked Savings" && it.category != "Transfer" }
        val prevNonIncome = previousExpenses.filter { it.type != "INCOME" && it.kind != "INCOME" && it.kind != "SAVINGS_LOCK" && it.kind != "SAVINGS_RELEASE" && it.category != "Locked Savings" && it.category != "Transfer" }

        val totalCurSpent = curNonIncome.sumOf { normalize(it, statsCurrencyCode) }.coerceAtLeast(1.0)

        val curByCat = curNonIncome.groupBy { it.category }
        val prevByCat = prevNonIncome.groupBy { it.category }

        val allCategories = (curByCat.keys + prevByCat.keys).distinct()

        return allCategories.map { cat ->
            val curTxns = curByCat[cat] ?: emptyList()
            val prevTxns = prevByCat[cat] ?: emptyList()

            val curAmount = curTxns.sumOf { normalize(it, statsCurrencyCode) }
            val prevAmount = prevTxns.sumOf { normalize(it, statsCurrencyCode) }

            val changePct = if (prevAmount > 0) {
                ((curAmount - prevAmount) / prevAmount) * 100.0
            } else if (curAmount > 0) {
                100.0
            } else {
                0.0
            }

            CategoryTrendSummary(
                category = cat,
                currentAmount = curAmount,
                previousAmount = prevAmount,
                changePercent = changePct,
                percentageOfTotal = (curAmount / totalCurSpent) * 100.0,
                isIncreasing = curAmount > prevAmount,
                count = curTxns.size,
                transactions = curTxns.sortedByDescending { it.date }
            )
        }.sortedByDescending { it.currentAmount }
    }

    /**
     * Day of week and anomaly detection pattern analysis
     */
    fun computeSpendingPatterns(
        expenses: List<Expense>,
        statsCurrencyCode: String
    ): SpendingPatternSummary {
        val nonIncome = expenses.filter { 
            it.type != "INCOME" && 
            it.kind != "INCOME" && 
            it.kind != "SAVINGS_LOCK" && 
            it.kind != "SAVINGS_RELEASE" && 
            it.category != "Locked Savings" && 
            it.category != "Transfer" 
        }
        val totalSpent = nonIncome.sumOf { normalize(it, statsCurrencyCode) }

        val dayNames = listOf("Mon", "Tue", "Wed", "Thu", "Fri", "Sat", "Sun")
        val daySums = mutableMapOf<String, Double>()
        val weekdayDates = mutableMapOf<String, MutableSet<String>>()
        dayNames.forEach { 
            daySums[it] = 0.0 
            weekdayDates[it] = mutableSetOf()
        }

        val cal = Calendar.getInstance()
        nonIncome.forEach { exp ->
            cal.timeInMillis = exp.date
            val dayOfWeek = cal.get(Calendar.DAY_OF_WEEK)
            val dateKey = "${cal.get(Calendar.YEAR)}-${cal.get(Calendar.DAY_OF_YEAR)}"
            val name = when (dayOfWeek) {
                Calendar.MONDAY -> "Mon"
                Calendar.TUESDAY -> "Tue"
                Calendar.WEDNESDAY -> "Wed"
                Calendar.THURSDAY -> "Thu"
                Calendar.FRIDAY -> "Fri"
                Calendar.SATURDAY -> "Sat"
                Calendar.SUNDAY -> "Sun"
                else -> "Mon"
            }
            daySums[name] = (daySums[name] ?: 0.0) + normalize(exp, statsCurrencyCode)
            weekdayDates[name]?.add(dateKey)
        }

        val dayAverages = mutableMapOf<String, Double>()
        dayNames.forEach { name ->
            val count = weekdayDates[name]?.size ?: 0
            dayAverages[name] = if (count > 0) (daySums[name] ?: 0.0) / count else 0.0
        }

        val peakDay = daySums.maxByOrNull { it.value } ?: java.util.AbstractMap.SimpleEntry("Fri", 0.0)
        val peakDayName = peakDay.key
        val peakDayTotal = peakDay.value
        val peakDayPct = if (totalSpent > 0.0) (peakDayTotal / totalSpent) * 100.0 else 0.0

        // Daily average for anomaly detection
        val uniqueDaysCount = nonIncome.map {
            val c = Calendar.getInstance().apply { timeInMillis = it.date }
            "${c.get(Calendar.YEAR)}-${c.get(Calendar.DAY_OF_YEAR)}"
        }.distinct().size.coerceAtLeast(1)

        val dailyAvg = if (totalSpent > 0.0) totalSpent / uniqueDaysCount else 0.0
        // Currency-aware anomaly threshold: scaled dynamically to 2.5x daily average or currency base unit floor
        val minAnomalyFloor = Money.factor(statsCurrencyCode) * 5.0
        val anomalyThreshold = maxOf(dailyAvg * 2.5, minAnomalyFloor)
        val spikes = if (totalSpent > 0.0) {
            nonIncome.filter { normalize(it, statsCurrencyCode) >= anomalyThreshold }
                .sortedByDescending { normalize(it, statsCurrencyCode) }
                .take(5)
        } else {
            emptyList()
        }

        // Recurring candidate detection: matching notes/amounts
        val recurring = nonIncome.groupBy { (it.note ?: it.category).lowercase().trim() }
            .filter { it.value.size >= 2 }
            .flatMap { it.value }
            .distinctBy { it.id }
            .take(4)

        return SpendingPatternSummary(
            peakDayName = peakDayName,
            peakDayTotal = peakDayTotal,
            peakDayPercentage = peakDayPct,
            dayAverages = dayAverages,
            unusualSpikes = spikes,
            recurringCandidates = recurring
        )
    }

    /**
     * Budget planned vs actual variance
     */
    fun computeBudgetPerformance(
        expenses: List<Expense>,
        budgets: List<Budget>,
        statsCurrencyCode: String
    ): List<BudgetPerformanceSummary> {
        val nonIncome = expenses.filter { it.type != "INCOME" && it.category != "Locked Savings" }
        val curByCat = nonIncome.groupBy { it.category }

        return budgets.map { b ->
            val spent = (curByCat[b.category] ?: emptyList()).sumOf { normalize(it, statsCurrencyCode) }
            val variance = b.amountLimit - spent
            val pct = if (b.amountLimit > 0) (spent / b.amountLimit) * 100.0 else 0.0
            BudgetPerformanceSummary(
                category = b.category,
                limit = b.amountLimit,
                actualSpent = spent,
                variance = variance,
                percentUsed = pct,
                isOverBudget = spent > b.amountLimit
            )
        }.sortedByDescending { it.percentUsed }
    }
}

