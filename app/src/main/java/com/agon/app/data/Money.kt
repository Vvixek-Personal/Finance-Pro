package com.agon.app.data

import com.agon.app.ui.CurrencyManager
import java.math.BigDecimal
import java.math.RoundingMode
import java.text.DecimalFormatSymbols
import java.text.NumberFormat
import java.util.Currency
import java.util.Locale
import java.util.concurrent.ConcurrentHashMap
import kotlin.math.pow

/** Exact minor-unit arithmetic. Only the chart and legacy import boundaries use doubles. */
object Money {
    private val precision = ConcurrentHashMap<String,Int>()
    private val grouping = Regex("[0-9]{1,3}(?:,[0-9]{3})+|[0-9]{1,2}(?:,[0-9]{2})+,[0-9]{3}")
    fun minorDigits(currencyCode:String):Int = precision.getOrPut(currencyCode) {
        when(currencyCode) {
            "JPY", "KRW", "VND", "CLP" -> 0
            "KWD", "BHD", "OMR", "TND", "LYD", "IQD", "JOD" -> 3
            else -> runCatching { Currency.getInstance(currencyCode).defaultFractionDigits }.getOrNull()?.takeIf { it in 0..4 } ?: 2
        }
    }
    fun factor(currencyCode:String) = 10.0.pow(minorDigits(currencyCode))

    /** Keep incomplete edits visible. Normalize native keypad digits, pasted amounts and separators. */
    fun cleanInput(text:String):String = buildString(text.length) {
        for (ch in text) when {
            ch in '0'..'9' -> append(ch)
            ch.isDigit() -> append(ch.digitToInt())
            ch=='\u066B' -> append('.')
            ch=='\u066C' -> append(',')
            ch=='−' -> append('-')
            !ch.isWhitespace() && ch.category!=CharCategory.CURRENCY_SYMBOL -> append(ch)
        }
    }

    /** Accept locale separators and pasted, grouped amounts but never turn mistyped letters into digits. */
    fun parse(text:String,currencyCode:String,locale:Locale=Locale.getDefault()):Long? {
        if(text.isBlank() || text.length>64) return null
        val value=cleanInput(text)
        val accounting=value.startsWith('(') && value.endsWith(')')
        val num=if(accounting) value.drop(1).dropLast(1) else value.removePrefix("-")
        if(num.isEmpty() || num.any { it !in '0'..'9' && it!='.' && it!=',' }) return null
        val places=minorDigits(currencyCode)
        val separator=DecimalFormatSymbols.getInstance(locale).decimalSeparator
        val last=num.lastIndexOfAny(charArrayOf('.',','))
        val decimal=when {
            last<0 -> null
            '.' in num && ',' in num -> num[last]
            num.count {it==num[last]} > 1 -> null
            num.length-last==4 && num[last]!=separator && places!=3 -> null
            else -> num[last]
        }
        val whole=if(decimal==null) num else num.substring(0,last)
        val fraction=if(decimal==null) "" else num.substring(last+1)
        if(decimal!=null && decimal in whole) return null
        val grouped=whole.replace('.',',')
        if(',' in grouped && !grouped.matches(grouping)) return null
        if(whole.isEmpty() && fraction.isEmpty()) return null
        if(fraction.length>places && fraction.drop(places).any {it!='0'}) return null
        val digits=grouped.replace(",","")+fraction.take(places).padEnd(places,'0')
        val amount=digits.toLongOrNull() ?: return null
        return if(value.startsWith('-') || accounting) -amount else amount
    }

    fun formatPlain(minorUnits:Long,currencyCode:String):String = BigDecimal.valueOf(minorUnits,minorDigits(currencyCode)).toPlainString()
    fun format(minorUnits:Long,currencyCode:String,locale:Locale=Locale.getDefault()):String {
        val scale=minorDigits(currencyCode)
        val fraction=if(UiPrefs.showCents) scale else 0
        val number=NumberFormat.getCurrencyInstance(locale)
        runCatching { number.currency=Currency.getInstance(currencyCode) }
        number.minimumFractionDigits=fraction
        number.maximumFractionDigits=fraction
        return number.format(BigDecimal.valueOf(minorUnits,scale))
    }
    fun toDouble(minorUnits:Long,currencyCode:String)=minorUnits/factor(currencyCode)
    fun fromDouble(amount:Double,currencyCode:String):Long = BigDecimal.valueOf(amount).movePointRight(minorDigits(currencyCode)).setScale(0,RoundingMode.HALF_EVEN).longValueExact()
    fun add(a:Long,b:Long):Long=Math.addExact(a,b)
    fun subtract(a:Long,b:Long):Long=Math.subtractExact(a,b)
    fun multiply(a:Long,b:Long):Long=Math.multiplyExact(a,b)

    sealed class ConversionResult {
        data class Success(val amountMinor:Long, val rateUsed:Double,val timestamp:Long):ConversionResult()
        data class MissingRate(val missingCurrency:String):ConversionResult()
        data class InvalidRate(val rate:Double):ConversionResult()
    }
    fun tryConvert(amountMinor:Long,fromCurrency:String,toCurrency:String,rates:Map<String,Double> = CurrencyManager.getRatesMap()):ConversionResult {
        if(fromCurrency==toCurrency)return ConversionResult.Success(amountMinor,1.0,System.currentTimeMillis())
        val from=rates[fromCurrency] ?: return ConversionResult.MissingRate(fromCurrency)
        val to=rates[toCurrency] ?: return ConversionResult.MissingRate(toCurrency)
        if(from<=0 || !from.isFinite())return ConversionResult.InvalidRate(from)
        if(to<=0 || !to.isFinite())return ConversionResult.InvalidRate(to)
        return try {
            val value=BigDecimal.valueOf(amountMinor,minorDigits(fromCurrency))
                .multiply(BigDecimal.valueOf(to)).movePointRight(minorDigits(toCurrency))
                .divide(BigDecimal.valueOf(from),0,RoundingMode.HALF_EVEN).longValueExact()
            ConversionResult.Success(value,to/from,System.currentTimeMillis())
        } catch(_:ArithmeticException) { ConversionResult.InvalidRate(to/from) }
    }
    fun convertOrNull(amountMinor:Long,fromCurrency:String,toCurrency:String,rates:Map<String,Double> = CurrencyManager.getRatesMap()):Long? {
        if(fromCurrency==toCurrency)return amountMinor
        return (tryConvert(amountMinor,fromCurrency,toCurrency,rates) as? ConversionResult.Success)?.amountMinor
    }
    fun convert(amountMinor:Long,fromCurrency:String,toCurrency:String,rates:Map<String,Double> = CurrencyManager.getRatesMap()):Long =
        convertOrNull(amountMinor,fromCurrency,toCurrency,rates) ?: throw IllegalStateException("No valid conversion from $fromCurrency to $toCurrency")
    fun convertWithFallback(amountMinor:Long,fromCurrency:String,toCurrency:String,rates:Map<String,Double> = CurrencyManager.getRatesMap()):Long =
        convertOrNull(amountMinor,fromCurrency,toCurrency,rates) ?: 0L
}
