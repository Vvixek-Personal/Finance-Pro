package com.agon.app.ui

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.animateContentSize
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.*
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.*
import com.agon.app.BuildConfig
import com.agon.app.R
import com.agon.app.data.*
import com.agon.app.ui.theme.*

@Composable
fun MenuRow(icon:ImageVector,title:String,color:Color,caption:String="",last:Boolean=false,onClick:()->Unit) {
    Row(Modifier.fillMaxWidth().clickable(onClick=onClick).padding(horizontal=15.dp,vertical=12.dp),verticalAlignment=Alignment.CenterVertically) {
        Box(Modifier.size(32.dp).background(SleekInputBg,RoundedCornerShape(9.dp)), contentAlignment=Alignment.Center) { Icon(icon,null,Modifier.size(20.dp),tint=androidx.compose.ui.graphics.lerp(SleekTextPrimary,color,.13f)) }
        Spacer(Modifier.width(13.dp))
        Text(title,Modifier.weight(1f),style=MaterialTheme.typography.bodyLarge,fontWeight=FontWeight.Medium,color=SleekTextPrimary,maxLines=2,overflow=TextOverflow.Ellipsis)
        if(caption.isNotEmpty()) Label(caption,Modifier.widthIn(max=105.dp).padding(start=8.dp))
        Icon(Icons.Rounded.ChevronRight,null,Modifier.size(21.dp),tint=SleekTextSecondary.copy(.66f))
    }
    if(!last) HorizontalDivider(Modifier.padding(start=60.dp),color=SleekBorder,thickness=.7.dp)
}
@Composable
fun ToggleLine(title:String,on:Boolean,description:String="",update:(Boolean)->Unit) {
    val color by animateColorAsState(if(on) SleekPrimary else if(isDarkModeActive) Color(0xFF454852) else Color(0xFFD4D9E0),appTween(180), label="switch track")
    val x by animateDpAsState(if(on) 20.dp else 0.dp,appSpring(.84f,620f),label="switch thumb")
    Row(Modifier.fillMaxWidth().toggleable(value=on,role=Role.Switch,onValueChange=update).padding(horizontal=16.dp,vertical=12.dp),verticalAlignment=Alignment.CenterVertically) {
        Column(Modifier.weight(1f).padding(end=9.dp)) {Text(title,fontWeight=FontWeight.Medium,fontSize=15.sp,color=SleekTextPrimary);if(description.isNotBlank()) Text(description,style=MaterialTheme.typography.bodySmall,color=SleekTextSecondary)}
        Box(Modifier.size(50.dp,30.dp).background(color,CircleShape).padding(2.dp)) { Box(Modifier.offset(x=x).size(26.dp).lift(CircleShape,3.dp).background(Color.White,CircleShape)) }
    }
}
private data class Setting(val name:String,val icon:ImageVector,val page:Page,val tint:Color, val value:String="")
@Composable
fun SettingsScreen(page:Page) {
    val n=nav;val b=book;val vm=b.vm;val c=b.cfg
    var query by rememberSaveable {mutableStateOf("")}
    val blue=Color(0xFF1975FB);val purple=Color(0xFF8663EA);val teal=Color(0xFF12AF9D);val gray=Color(0xFF778092)
    val groups=listOf(
        listOf(Setting("Accounts",Symbols.Wallet,Page.Accounts,blue),Setting("Net worth & assets",Icons.Outlined.DonutLarge,Page.Assets,teal),Setting("Budgets",Symbols.Budget,Page.Budgets,blue),Setting("Savings goals",Symbols.Goal,Page.Goals,blue),Setting("Bills & reminders",Symbols.Bill,Page.Bills,blue),Setting("Calculators",Icons.Outlined.Calculate,Page.Calculators,blue)),
        listOf(Setting("Appearance & motion",Icons.Outlined.Palette,Page.Appearance,purple),Setting("Transactions",Symbols.Flow,Page.TransactionSetup,teal),Setting("Categories & tags",Icons.Outlined.GridView,Page.Categories,blue),Setting("Currency",Icons.Rounded.CurrencyExchange,Page.Currency,blue,b.code),Setting("Language",Icons.Rounded.Language,Page.Language,blue,c.language),Setting("Date & time",Symbols.CalendarIcon,Page.Dates,ExpenseRed),Setting("Streaks & insights",Icons.Rounded.LocalFireDepartment,Page.Streaks,WarningOrange)),
        listOf(Setting("App lock",Icons.Outlined.Lock,Page.Security,blue),Setting("Privacy",Icons.Outlined.Shield,Page.Privacy,teal),Setting("Export & reports",Icons.Outlined.IosShare,Page.Export,IncomeGreen),Setting("Import & storage",Icons.Rounded.Storage,Page.Storage,gray),Setting("Backup & restore",Icons.Outlined.Backup,Page.Backup,purple),Setting("Local recovery",Icons.Rounded.Restore,Page.Recovery,WarningOrange),Setting("About Financer Pro",Icons.Outlined.Info,Page.Help,gray))
    )
    Column(Modifier.fillMaxSize()) {
        SettingsHeaderTitle(when(page){Page.Profile->"Profile";Page.Appearance->"Appearance";Page.Help->"Financer Pro";else->"Settings"},n::back)
        LazyColumn(Modifier.fillMaxSize().navigationBarsPadding().imePadding(),contentPadding=PaddingValues(start=sideInset,end=sideInset,top=8.dp,bottom=24.dp),verticalArrangement=Arrangement.spacedBy(17.dp)) {
            when(page) {
                Page.Profile -> item { ProfileSettings() }
                Page.Appearance -> item { AppearanceSettings() }
                Page.Help -> item { About() }
                else -> {
                    item { SearchField(query,"Search settings"){query=it} }
                    if(query.isBlank()) item { Panel(onClick={n.go(Page.Profile)}) {
                        Row(Modifier.fillMaxWidth().padding(17.dp),verticalAlignment=Alignment.CenterVertically) {
                            ProfileArt(48.dp);Spacer(Modifier.width(13.dp));Column(Modifier.weight(1f)){Text(b.name,style=MaterialTheme.typography.titleLarge,fontWeight=FontWeight.SemiBold,maxLines=1,overflow=TextOverflow.Ellipsis);Label(if(n.sample) "Profile & sample data" else "Edit profile")}; Icon(Icons.Rounded.ChevronRight,null,tint=SleekTextSecondary)
                        }
                    } }
                    groups.map { group -> group.filter { it.name.contains(query,true) || b.tr(it.name).contains(query,true) } }.filter {it.isNotEmpty()}.forEach { section->item {Panel {section.forEachIndexed { i,s -> MenuRow(s.icon,b.tr(s.name),s.tint,s.value,i==section.lastIndex) {n.go(s.page)} } }} }
                    if(groups.flatten().none {it.name.contains(query,true)||b.tr(it.name).contains(query,true)}) item {EmptyPanel(Icons.Rounded.Search,"No settings found","Try another search term.")}
                    if(query.isBlank()) item {Label("Financer Pro  ·  ${BuildConfig.VERSION_NAME}",Modifier.fillMaxWidth().wrapContentWidth())}
                }
            }
        }
    }
}
@Composable
private fun ProfileSettings() {
    val n=nav;val b=book;val vm=b.vm
    val ctx=LocalContext.current
    var name by rememberSaveable {mutableStateOf(vm.userName.value.orEmpty().ifBlank { if(n.sample) b.name else "" })}
    var job by rememberSaveable {mutableStateOf(vm.userJob.value)}
    var confirm by remember {mutableStateOf(false)}
    val photo=rememberLauncherForActivityResult(ActivityResultContracts.GetContent()){uri -> uri?.let {vm.updateUserProfileImageFromUri(ctx,it)}}
    Column(verticalArrangement=Arrangement.spacedBy(16.dp)) {
        Panel {
            Column(Modifier.padding(18.dp),horizontalAlignment=Alignment.CenterHorizontally,verticalArrangement=Arrangement.spacedBy(10.dp)) {
                ProfileArt(94.dp)
                Row {
                    TextButton(onClick={vm.suppressNextAutoLock();photo.launch("image/*")}) {Text("Choose photo")}
                    if(b.photo!=null)TextButton(onClick={vm.removeUserProfileImage(ctx)}) {Text("Remove",color=ExpenseRed)}
                }
                Field(name,"Name",next=true){name=it};Field(job,"Occupation (optional)"){job=it}
                PrimaryAction("Save profile",enabled=name.isNotBlank()){vm.saveUserProfile(name,vm.userDob.value,job.trim(),vm.userMonthlyIncome.value,vm.userGender.value);n.message("Profile updated");n.back()}
            }
        }
        if(n.sample) Panel { Column(Modifier.padding(17.dp),verticalArrangement=Arrangement.spacedBy(10.dp)) {
            Text("Sample data",style=MaterialTheme.typography.titleLarge)
            Text("Remove the examples to see only your own records.",color=SleekTextSecondary)
            TextButton(onClick={confirm=true}){Text("Remove sample data",color=ExpenseRed)}
        } }
        Panel { MenuRow(Icons.Outlined.EmojiEvents,"Badges & milestones",WarningOrange){n.go(Page.Badges)};MenuRow(Symbols.Gear,"Settings",SleekPrimary,last=true){if(Page.Settings in n.routes)n.back() else n.go(Page.Settings)} }
    }
    if(confirm) Confirm("Remove sample data?","This clears the example balances, transactions, category budgets, goals and bills. Entries you added will stay.","Remove",{confirm=false}){
        confirm=false;n.write("Sample data removed",{ n.sample=false;n.go(Page.Home) }) { removeExamples(ctx) }
    }
}
@Composable
private fun AppearanceSettings() {
    val b=book;val c=b.cfg;val vm=b.vm
    Column(verticalArrangement=Arrangement.spacedBy(16.dp)) {
        Panel { Column(Modifier.padding(17.dp),verticalArrangement=Arrangement.spacedBy(14.dp)) {
            Text("Theme",style=MaterialTheme.typography.titleMedium)
            val modes=listOf("light","dark","device")
            Segments(listOf("Light","Dark","System"),modes.indexOf(c.themeMode.lowercase()).let { if(it<0)2 else it }){vm.updateThemeMode(modes[it])}
            var more by rememberSaveable { mutableStateOf(false) }
            Header("Accent color",link=if(more) "Fewer" else "More") {more=!more}
            val palette=if(more) (0..15).toList() else listOf(0,1,2,4,5,c.themeIndex).distinct()
            Column(Modifier.animateContentSize(appTween(260)),verticalArrangement=Arrangement.spacedBy(10.dp)) {
                palette.chunked(if(more) 8 else 6).forEach { row ->
                    Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.SpaceBetween) { row.forEach { i ->
                        val color=getPresetThemeColors(i,c.customThemeHue).first
                        Box(Modifier.size(if(more) 27.dp else 35.dp).springTap(pulse=true){vm.updateTheme(i)}.background(color,CircleShape),contentAlignment=Alignment.Center){if(i==c.themeIndex)Icon(Icons.Rounded.Check,"Selected",Modifier.size(19.dp),tint=Color.White)}
                    } }
                }
            }
            if(c.themeIndex==15) Slider(c.customThemeHue,vm::updateCustomThemeHue,valueRange=0f..360f)
        } }
        Panel {ToggleLine("Animations",c.isAnimationEnabled,"Spring touches, moving charts and transitions",vm::toggleAnimationEnabled);ToggleLine("Haptic feedback",c.hapticsEnabled,update=vm::toggleHaptics);ToggleLine("Card glow",c.cardGlowAnimation,update=vm::toggleCardGlow);ToggleLine("Compact layout",c.compactLayout,update=vm::toggleCompactLayout);ToggleLine("Higher contrast",c.highContrastMode,update=vm::toggleHighContrast)}
        Panel {Column(Modifier.padding(16.dp),verticalArrangement=Arrangement.spacedBy(12.dp)) {
            val sizes=listOf("Small","Normal","Large","Extra Large");val fonts=listOf("Default","Sans Serif","Classic Serif","Tech Monospace")
            Choice("Text size",c.textSize,sizes,Icons.Rounded.TextFields){vm.updateTextSizeOption(sizes[it])}
            Choice("Typeface",if(c.fontFamily=="Default") "Inter" else c.fontFamily,listOf("Inter")+fonts.drop(1),Icons.Rounded.Title){vm.updateFontFamily(fonts[it])}
        } }
        Panel {ToggleLine("Show decimals",c.showCents,update=vm::toggleShowCents);ToggleLine("Show tags",c.showTransactionTags,update=vm::toggleShowTransactionTags);ToggleLine("Hold to edit",c.longPressToEdit,update=vm::toggleLongPressToEdit);ToggleLine("Confirm before closing",c.confirmBeforeExit,update=vm::toggleConfirmBeforeExit)}
    }
}
@Composable
private fun About() {
    Column(Modifier.fillMaxWidth(),horizontalAlignment=Alignment.CenterHorizontally,verticalArrangement=Arrangement.spacedBy(15.dp)) {
        Artwork(R.drawable.app_logo_modern,Modifier.size(85.dp))
        Text("Financer Pro",style=MaterialTheme.typography.headlineMedium)
        Label("Version ${BuildConfig.VERSION_NAME}   ·   Vivek Singh, Glow Labs")
        listOf("Using the dock" to "Tap + to record an expense, income or transfer. Slide across the dock to switch views, or tap the current tab to return to the top.","Tracking spending" to "The balance combines your accounts. Moves between accounts and deposits into goals don’t count as income or expenses. Tap the eye to hide your figures.","Local storage" to "Your ledger is stored on this device. Keep a private backup before clearing data or uninstalling. Exchange rates are estimates and may be outdated until refreshed.","Credits" to "Original project by Vivek Singh. Inter typeface by Rasmus Andersson. Merchant marks are used for identification only.").forEach { (heading,body)->Panel {Column(Modifier.padding(17.dp),verticalArrangement=Arrangement.spacedBy(6.dp)){Text(heading,style=MaterialTheme.typography.titleMedium);Text(body,color=SleekTextSecondary)}} }
    }
}
