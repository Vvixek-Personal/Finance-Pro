package com.agon.app

import android.app.Application
import android.content.Intent
import android.graphics.Color as NativeColor
import android.os.Build
import android.os.Bundle
import android.view.WindowManager
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.compose.foundation.background
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.fragment.app.FragmentActivity
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.compose.viewModel
import com.agon.app.data.*
import com.agon.app.ui.*
import com.agon.app.ui.theme.*
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

// Defer WorkManager initialization until the first background operation needs it.
class FinancerApp : Application(), androidx.work.Configuration.Provider {
    override val workManagerConfiguration by lazy { androidx.work.Configuration.Builder().build() }
}

class OpenLedger(app: Application) : AndroidViewModel(app) {
    var result by mutableStateOf<Result<FinanceRepository>?>(null)
        private set
    init { open() }
    fun open() {
        result = null
        viewModelScope.launch {
            val app = getApplication<Application>()
            result = withContext(Dispatchers.IO) { runCatching { openFinanceFile(app) } }
        }
    }
}

class MainActivity : FragmentActivity() {
    private val ledger: OpenLedger by viewModels()
    private var shortcut by mutableStateOf<String?>(null)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        shortcut = takeShortcut(intent)
        setContent {
            val repository = ledger.result?.getOrNull()
            val vm = if (repository != null) viewModel<FinanceViewModel>(factory = FinanceViewModelFactory(application, repository)) else null
            val dark = when (themeModeState.lowercase()) {
                "dark" -> true
                "light" -> false
                else -> isSystemInDarkTheme()
            }
            val secure = vm?.screenshotProtection?.collectAsStateWithLifecycle()?.value == true
            LaunchedEffect(dark) {
                val bars = if (dark) SystemBarStyle.dark(NativeColor.TRANSPARENT) else SystemBarStyle.light(NativeColor.TRANSPARENT, NativeColor.TRANSPARENT)
                enableEdgeToEdge(statusBarStyle = bars, navigationBarStyle = bars)
            }
            DisposableEffect(secure) {
                if (secure) window.addFlags(WindowManager.LayoutParams.FLAG_SECURE) else window.clearFlags(WindowManager.LayoutParams.FLAG_SECURE)
                if (Build.VERSION.SDK_INT >= 33) setRecentsScreenshotEnabled(!secure)
                onDispose { }
            }
            FinancerTheme(dark) {
                if (vm != null) {
                    LaunchedEffect(shortcut) { shortcut?.let { vm.setPendingShortcutAction(it); shortcut = null } }
                    FinanceAppScreen(vm)
                } else Box(Modifier.fillMaxSize().background(SleekBg), contentAlignment = Alignment.Center) {
                    if (ledger.result?.isFailure == true) {
                        Column(Modifier.padding(32.dp), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(16.dp)) {
                            Text("Unable to open your ledger", style = MaterialTheme.typography.titleLarge)
                            Text("Check the available space on this device and try again. Your records haven’t been cleared.", color = SleekTextSecondary)
                            Button(onClick = ledger::open) { Text("Try again") }
                        }
                    } else CircularProgressIndicator(Modifier.size(30.dp), strokeWidth = 3.dp)
                }
            }
        }
    }

    private fun takeShortcut(intent: Intent): String? = intent.getStringExtra("action_shortcut")?.also { intent.removeExtra("action_shortcut") }
    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        shortcut = takeShortcut(intent)
    }
}
