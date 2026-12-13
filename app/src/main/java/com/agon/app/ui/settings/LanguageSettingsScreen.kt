package com.agon.app.ui

import androidx.compose.foundation.layout.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Language
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import com.agon.app.ui.theme.*

@Composable
fun LanguageScreen(viewModel:FinanceViewModel,onBack:()->Unit){
    var search by rememberSaveable {mutableStateOf("")}
    val current=book.cfg.language
    val languages=LanguageManager.supportedLanguages.filter {it.nativeName.contains(search,true) || it.engName.contains(search,true)||it.code.contains(search,true)}
    PreferencesPage("Language",onBack){
        item {SearchField(search,"Search languages"){search=it}}
        item {Text("Sets the date language and available translations for navigation and labels. Some screens remain in English.",color=SleekTextSecondary)}
        if(languages.isEmpty())item{EmptyPanel(Icons.Rounded.Language,"No language found","Try the English name or language code.")}
        else item {Panel {languages.forEach { language -> SettingsRadioRow("${language.flag}   ${language.nativeName}",language.engName,LanguageManager.getLanguageCode(current)==language.code){viewModel.updateLanguage(language.nativeName)} } }}
    }
}
