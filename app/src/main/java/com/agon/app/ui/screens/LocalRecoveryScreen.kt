package com.agon.app.ui

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import com.agon.app.data.LocalRecoveryManager
import com.agon.app.data.SnapshotMeta
import com.agon.app.ui.theme.*
import kotlinx.coroutines.*

@Composable
fun LocalRecoveryScreen(viewModel:FinanceViewModel,onBack:()->Unit) {
    val context=LocalContext.current;val n=nav
    val db=viewModel.repository.database
    val scope=rememberCoroutineScope()
    var snapshots by remember {mutableStateOf<List<SnapshotMeta>?>(null)}
    var selection by remember {mutableStateOf<SnapshotMeta?>(null)}
    var restore by remember {mutableStateOf(false)}
    var busy by remember {mutableStateOf(false)}
    suspend fun refresh(){ snapshots=withContext(Dispatchers.IO){LocalRecoveryManager.listSnapshots(context)} }
    LaunchedEffect(Unit){refresh()}
    PreferencesPage("Local recovery",onBack) {
        item {PrefCard {
            MiniIcon(Icons.Outlined.Restore,SleekPrimary,46.dp)
            Text("Recovery snapshots",style=MaterialTheme.typography.titleLarge)
            Text("Keep up to ten copies of this ledger on this device. Uninstalling the app also removes these snapshots.",color=SleekTextSecondary)
            PrimaryAction("Create snapshot",enabled=!busy){scope.launch{
                busy=true
                val ok=LocalRecoveryManager.createSnapshot(context,db)
                refresh();busy=false;n.message(if(ok)"Snapshot saved" else "Couldn’t save a snapshot")
            }}
        }}
        if(snapshots==null)item{Box(Modifier.fillMaxWidth().padding(16.dp),contentAlignment=Alignment.Center){CircularProgressIndicator()}}
        else if(snapshots.isNullOrEmpty())item {EmptyPanel(Icons.Outlined.FolderOpen,"No snapshots yet","Create one before making major changes to your ledger.")}
        else items(snapshots.orEmpty(),key={it.fileName}){copy->
            Panel(Modifier.animateItem()){
                Row(Modifier.fillMaxWidth().padding(start=16.dp,end=6.dp,top=12.dp,bottom=8.dp),verticalAlignment=Alignment.CenterVertically){
                    Column(Modifier.weight(1f)) {
                        Text(copy.createdAt.label("MMM d, yyyy · h:mm a"),style=MaterialTheme.typography.titleMedium)
                        Label(if(copy.isValid)"${copy.accountsCount} accounts · ${copy.expensesCount} transactions" else "Damaged snapshot")
                    }
                    IconButton(onClick={restore=false;selection=copy}){Icon(Icons.Outlined.Delete,"Delete snapshot",tint=ExpenseRed)}
                }
                if(copy.isValid)TextButton(onClick={restore=true;selection=copy},modifier=Modifier.padding(horizontal=8.dp)){Text("Restore this copy")}
            }
        }
    }
    selection?.let {copy ->
        Confirm(if(restore)"Restore this snapshot?" else "Delete this snapshot?",if(restore)"This replaces your ledger with the copy from ${UiPrefsDate(copy.createdAt)}. A safety copy of your current records will be saved first." else "This action can’t be undone. Your ledger will not change.",if(restore)"Restore" else "Delete",{selection=null}){
            selection=null
            scope.launch {
                busy=true
                val ok=if(restore) LocalRecoveryManager.restoreSnapshot(context,db,copy.fileName){_,_,_,_->} else withContext(Dispatchers.IO){LocalRecoveryManager.deleteSnapshot(context,copy.fileName)}
                busy=false
                if(ok && restore) viewModel.reloadRecords() else refresh()
                n.message(when{!ok->"Couldn’t update snapshots";restore->"Snapshot restored";else->"Snapshot deleted"})
            }
        }
    }
    ProcessingDialog(busy,"Updating snapshots…","Please keep Financer Pro open.")
}
private fun UiPrefsDate(time:Long)=com.agon.app.data.UiPrefs.formatDateTime(time)
private fun Long.label(pattern:String)=java.text.SimpleDateFormat(pattern,java.util.Locale.getDefault()).format(java.util.Date(this))
