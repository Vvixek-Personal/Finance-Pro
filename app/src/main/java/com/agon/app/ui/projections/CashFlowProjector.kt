package com.agon.app.ui.projections

import com.agon.app.data.*
import com.agon.app.ui.realExpenseMinor

/** Forecast uses calendar days, not substring matches against a formatted due date. */
object CashFlowProjector {
    data class Day(val date:Long,val balance:Long,val income:Long,val bills:Long,val scheduled:List<String>)
    fun forecast(items:List<Expense>,rules:List<RecurringRule>,balance:Long,today:Long,code:String,days:Int=30):List<Day> {
        val window=today.shift(-30) until today
        val daily=items.filter{it.date in window && it.kind!="RECURRING"}.realExpenseMinor(code)/30
        val end=today.shift(days)
        val events=mutableMapOf<Long,MutableList<RecurringRule>>()
        for(rule in rules.filter {it.isActive}) {
            var stamp=rule.nextDueDate
            if(stamp<today) continue
            while(stamp<end){
                events.getOrPut(stamp.midnight()){mutableListOf()}.add(rule)
                stamp=RecurringProcessor.next(rule,stamp) ?: break
            }
        }
        var remaining=balance
        return List(days) { index->
            val date=today.shift(index)
            val due=events[date].orEmpty()
            val (income,bills)=due.partition {it.note?.contains("[TYPE:INCOME]")==true}
            val credit=income.sumOf{Money.convert(it.amountMinor,it.currencyCode,code)}
            val debit=bills.sumOf{Money.convert(it.amountMinor,it.currencyCode,code)}
            remaining+=credit-debit-daily
            Day(date,remaining,credit,debit,due.map {it.title})
        }
    }
}
