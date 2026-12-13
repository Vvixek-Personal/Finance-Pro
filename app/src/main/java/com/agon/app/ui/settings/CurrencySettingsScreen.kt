package com.agon.app.ui

import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.*
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.agon.app.ui.theme.*
import java.util.Locale

@Composable
fun CurrencySettingsScreen(viewModel:FinanceViewModel,onBack:()->Unit) {
    val b=book
    val refreshed by viewModel.lastExchangeRateUpdate.collectAsStateWithLifecycle()
    val fetching by viewModel.isUpdatingExchangeRates.collectAsStateWithLifecycle()
    val automatic by viewModel.isAutoExchangeRateUpdateEnabled.collectAsStateWithLifecycle()
    var query by rememberSaveable {mutableStateOf("")}
    var ratesOpen by rememberSaveable { mutableStateOf(false) }
    val code=b.code
    val focus = androidx.compose.ui.platform.LocalFocusManager.current
    val choices=remember(query,code,refreshed,fetching) {CurrencyManager.currencies.filter {c->
        listOf(c.country,c.code,c.name,c.symbol).any {it.contains(query.trim(),ignoreCase=true)}
    }.distinctBy{it.code}.sortedBy {if(it.code==code)0 else 1}}
    PreferencesPage("Currency",onBack){
        item {
            Text("One currency for the whole app. Older entries are shown at estimated rates without changing the originals.",color=SleekTextSecondary)
            Spacer(Modifier.height(14.dp))
            SearchField(query,"Currency or country"){query=it}
            if (query.isBlank()) {
                TextButton(onClick={ratesOpen=true}) { Icon(Icons.Rounded.Sync,null,Modifier.size(18.dp));Spacer(Modifier.width(6.dp));Text("Exchange rates") }
            }
        }
        if(choices.isEmpty())item{EmptyPanel(Icons.Rounded.Search,"No currencies found","Try a country name or a currency code.")}
        items(choices,key={it.code}){item->
            Panel(Modifier.testTag("currency_item_${item.code}"),onClick={
                focus.clearFocus()
                viewModel.updateDefaultCurrency(item)
                query=""
            }) {
                Row(Modifier.fillMaxWidth().padding(14.dp),verticalAlignment=Alignment.CenterVertically){
                    Box(Modifier.size(39.dp).background(SleekInputBg,CircleShape),contentAlignment=Alignment.Center){ Text(item.symbol,color=SleekTextPrimary,fontSize=if(item.symbol.length>2) 13.sp else 19.sp, fontWeight=FontWeight.Medium) }
                    Spacer(Modifier.width(12.dp));Column(Modifier.weight(1f)){Label("${item.code} · ${item.name}",color=SleekTextPrimary,size=14);Label(item.country,size=12)}
                    if(code==item.code)Icon(Icons.Rounded.Check,"Selected",tint=SleekPrimary)
                }
            }
        }
    }
    if(ratesOpen) Sheet("Exchange rates",{ratesOpen=false}) {
        Text(if(refreshed=="Not updated") "Using built-in estimates." else "Last updated $refreshed. Missing rates use built-in estimates.",color=SleekTextSecondary)
        ToggleLine("Automatic refresh",automatic,"Check every 10 days when you open the app.",viewModel::toggleAutoExchangeRateUpdate)
        PrimaryAction(if(fetching) "Refreshing…" else "Refresh rates",enabled=!fetching){viewModel.refreshExchangeRates()}
    }
}
