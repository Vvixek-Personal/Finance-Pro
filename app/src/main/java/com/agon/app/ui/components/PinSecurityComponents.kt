package com.agon.app.ui

import android.content.Context
import android.content.ContextWrapper
import androidx.biometric.BiometricManager
import androidx.biometric.BiometricPrompt
import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import androidx.fragment.app.FragmentActivity
import androidx.lifecycle.*
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.agon.app.R
import com.agon.app.data.PinSecurityUtils
import com.agon.app.ui.theme.*
import kotlinx.coroutines.delay

fun Context.findFragmentActivity():FragmentActivity? {
    var c=this
    while(c is ContextWrapper){if(c is FragmentActivity)return c;c=c.baseContext}
    return null
}
private const val authenticator=BiometricManager.Authenticators.BIOMETRIC_WEAK
@Composable
fun rememberBiometricStatus():Int {
    val context=LocalContext.current
    val lifecycle=LocalLifecycleOwner.current.lifecycle
    fun query()=runCatching {BiometricManager.from(context).canAuthenticate(authenticator)}.getOrDefault(BiometricManager.BIOMETRIC_ERROR_NO_HARDWARE)
    var status by remember {mutableIntStateOf(query())}
    DisposableEffect(lifecycle){val listener=LifecycleEventObserver{_,event->if(event==Lifecycle.Event.ON_RESUME)status=query()};lifecycle.addObserver(listener);onDispose{lifecycle.removeObserver(listener)}}
    return status
}

@Composable
private fun PasscodeKeys(input:String,enabled:Boolean,inverted:Boolean,change:(String)->Unit) {
    val color=if(inverted)Color.White else SleekTextPrimary
    val bg=if(inverted)Color.White.copy(.17f) else SleekInputBg
    val size=if(tight)55.dp else 63.dp
    Column(Modifier.widthIn(max=290.dp).fillMaxWidth(),horizontalAlignment=Alignment.CenterHorizontally,verticalArrangement=Arrangement.spacedBy(12.dp)) {
        Row(Modifier.padding(10.dp),horizontalArrangement=Arrangement.spacedBy(15.dp)) {
            repeat(4){i->
                val tint by animateColorAsState(if(i<input.length)color else Color.Transparent,appTween(95),label="digit")
                Box(Modifier.size(14.dp).background(tint,CircleShape).border(1.5.dp,color.copy(.84f),CircleShape))
            }
        }
        repeat(4){r->Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.SpaceEvenly) {
            repeat(3){c->
                val number=r*3+c+1
                when(number){
                    10->Spacer(Modifier.size(size))
                    12->Box(Modifier.size(size).springTap(enabled=enabled&&input.isNotEmpty(),pulse=true){change(input.dropLast(1))},contentAlignment=Alignment.Center){Icon(Icons.Outlined.Backspace,"Delete digit",tint=color)}
                    else->Box(Modifier.size(size).springTap(enabled=enabled&&input.length<4,scale=.88f,pulse=true){change(input+if(number==11)0 else number)}.background(bg,CircleShape),contentAlignment=Alignment.Center){Text(if(number==11)"0" else number.toString(),color=color,fontSize=25.sp,fontWeight=FontWeight.Medium)}
                }
            }
        }}
    }
}
@Composable
fun PinLockScreen(viewModel:FinanceViewModel) {
    val context=LocalContext.current
    val config=book.cfg
    val host=remember(context){context.findFragmentActivity()}
    val status=rememberBiometricStatus()
    var text by remember {mutableStateOf("")}
    var info by remember {mutableStateOf("")}
    var busy by remember {mutableStateOf(false)}
    var reset by remember {mutableStateOf(false)}
    var remaining by remember {mutableLongStateOf(0L)}
    LaunchedEffect(config.pinLockoutUntil){
        do {remaining=(viewModel.appSettingsManager.getLockoutStatus().remainingMs+999L)/1000L;if(remaining>0)delay(1000)}while(remaining>0)
    }
    val biometric=remember(host){host?.let {activity->
        BiometricPrompt(activity,ContextCompat.getMainExecutor(activity),object:BiometricPrompt.AuthenticationCallback(){
            override fun onAuthenticationSucceeded(result:BiometricPrompt.AuthenticationResult){viewModel.unlockWithBiometrics()}
            override fun onAuthenticationFailed(){info="Try again or enter your passcode."}
        })
    }}
    val useBiometric=config.biometricEnabled && status==BiometricManager.BIOMETRIC_SUCCESS && biometric!=null
    fun useSensor(){
        if(!useBiometric)return
        runCatching{biometric?.authenticate(BiometricPrompt.PromptInfo.Builder().setTitle("Unlock Financer Pro").setNegativeButtonText("Cancel").setAllowedAuthenticators(authenticator).build())}.onFailure{info="Biometrics unavailable."}
    }
    LaunchedEffect(useBiometric){if(useBiometric && remaining==0L){delay(250);useSensor()}}
    LaunchedEffect(text){
        if(text.length!=4)return@LaunchedEffect
        busy=true
        info=when(viewModel.verifyPasscode(text,true)){
            PinSecurityUtils.PinVerifyResult.Success->""
            PinSecurityUtils.PinVerifyResult.KeystoreKeyCorrupted->"The device key is unavailable. Use an enabled biometric or reset the app."
            PinSecurityUtils.PinVerifyResult.Failed->"Incorrect passcode. Try again."
        }
        busy=false;text=""
    }
    Box(Modifier.fillMaxSize().background(Color(0xFF071C5D)),contentAlignment=Alignment.Center){
        Artwork(R.drawable.ocean_silk,Modifier.matchParentSize(),scale=ContentScale.Crop)
        Box(Modifier.matchParentSize().background(Color(0x8A071434)))
        Column(Modifier.systemBarsPadding().verticalScroll(rememberScrollState()).padding(22.dp),horizontalAlignment=Alignment.CenterHorizontally,verticalArrangement=Arrangement.spacedBy(10.dp)) {
            Icon(Icons.Outlined.Lock,null,tint=Color.White,modifier=Modifier.size(36.dp));Text("Financer Pro",style=MaterialTheme.typography.headlineMedium,color=Color.White)
            Text(when {remaining>0->"Try again in $remaining seconds";info.isNotEmpty()->info;config.appPin!=null->"Enter your passcode";else->"Use biometrics to unlock"},color=Color.White,textAlign=TextAlign.Center)
            if(config.appPin!=null)PasscodeKeys(text,!busy && remaining==0L,true){text=it;info=""}
            if(useBiometric && remaining==0L)IconButton(onClick={useSensor()}){Icon(Icons.Outlined.Fingerprint,"Use biometrics",Modifier.size(36.dp),tint=Color.White)}
            TextButton(onClick={reset=true}){Text("Forgot passcode?",color=Color.White)}
        }
    }
    if(reset) Confirm("Erase this ledger?","Your passcode can’t be recovered. Resetting removes all local financial records, photos and recovery snapshots. Only continue if you’re prepared to lose them.","Erase and reset",{reset=false}){reset=false;viewModel.clearLedger(true)}
    val message by viewModel.appLoadingMessage.collectAsState()
    ProcessingDialog(message!=null,message.orEmpty(),"Please keep Financer Pro open.")
}
@Composable
fun ChangePinDialog(vm:FinanceViewModel,close:()->Unit) {
    val existing=remember{!vm.appSettingsManager.state.value.appPin.isNullOrBlank()}
    var step by remember{mutableIntStateOf(if(existing)0 else 1)}
    var first by remember{mutableStateOf("")}
    var entry by remember{mutableStateOf("")}
    var error by remember{mutableStateOf("")}
    var busy by remember{mutableStateOf(false)}
    var remove by remember{mutableStateOf(false)}
    var clear by remember{mutableStateOf(false)}
    val n=nav
    LaunchedEffect(entry,clear){
        if(entry.length!=4 && !clear)return@LaunchedEffect
        busy=true
        try {
            when {
                clear->{vm.savePasscode(null);close();n.message("Passcode removed")}
                step==0->{
                    val status=vm.appSettingsManager.getLockoutStatus()
                    if(status.isLocked)error="Try again in ${(status.remainingMs+999)/1000} seconds."
                    else if(vm.verifyPasscode(entry,false).isSuccess)step=1 else error="Incorrect passcode. Try again."
                }
                step==1->{first=entry;step=2}
                first==entry->{vm.savePasscode(entry);close();n.message("Passcode saved")}
                else->{error="Passcodes didn’t match. Choose it again.";first="";step=1}
            }
        }catch(_:Exception){error="Couldn’t update the passcode."}
        busy=false;entry=""
    }
    Sheet(when(step){0->"Current passcode";1->"New passcode";else->"Confirm passcode"},{if(!busy)close()}){
        Text(if(error.isNotEmpty()) error else if(busy)"Checking…" else when(step){0->"Enter your current four digits.";1->"Choose a four-digit passcode.";else->"Enter the same passcode again."},color=if(error.isNotEmpty())ExpenseRed else SleekTextSecondary)
        Box(Modifier.fillMaxWidth(),contentAlignment=Alignment.Center){PasscodeKeys(entry,!busy,false){entry=it;error=""}}
        if(existing && step==1) TextButton(onClick={remove=true},modifier=Modifier.align(Alignment.CenterHorizontally)){Text("Turn off passcode",color=ExpenseRed)}
    }
    if(remove) Confirm("Remove your passcode?","Financer Pro will no longer require authentication.","Turn off",{remove=false}){remove=false;clear=true}
}
