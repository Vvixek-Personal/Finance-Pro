package com.agon.app.ui

import androidx.compose.runtime.Composable
import com.agon.app.data.label

@Composable
fun DateTimeScreen(viewModel:FinanceViewModel,onBack:()->Unit) {
    val b=book
    PreferencesPage("Date & time",onBack){
        item {Header("Date format")}
        item {Panel { listOf("dd/MM/yyyy","MM/dd/yyyy","yyyy-MM-dd").forEach { pattern->
            SettingsRadioRow(b.today.label(pattern),pattern,b.cfg.dateFormat==pattern){viewModel.updateDateFormat(pattern)}
        }}}
        item {Header("Start of week")}
        item {Panel {listOf("Monday","Sunday","Saturday").forEach {day->SettingsRadioRow(day,null,b.cfg.firstDayOfWeek==day){viewModel.updateFirstDayOfWeek(day)}} }}
    }
}
