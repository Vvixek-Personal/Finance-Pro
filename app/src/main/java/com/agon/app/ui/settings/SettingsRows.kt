package com.agon.app.ui

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.selection.selectable
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.*
import com.agon.app.ui.theme.*

@Composable
fun SettingsSectionCard(sectionIcon:ImageVector,sectionIconBg:Color,sectionIconTint:Color,title:String,subtitle:String,content:@Composable ColumnScope.()->Unit){
    Panel {
        Row(Modifier.fillMaxWidth().padding(16.dp),verticalAlignment=Alignment.CenterVertically,horizontalArrangement=Arrangement.spacedBy(12.dp)){
            MiniIcon(sectionIcon,sectionIconTint);Column {Text(title,style=MaterialTheme.typography.titleLarge);Text(subtitle,style=MaterialTheme.typography.bodySmall,color=SleekTextSecondary)}
        }
        HorizontalDivider(color=SleekBorder,thickness=.7.dp);content()
    }
}
@Composable
fun SettingsGroupLabel(text:String){Text(text,Modifier.padding(start=16.dp,end=16.dp,top=19.dp,bottom=5.dp),style=MaterialTheme.typography.labelMedium,color=SleekTextSecondary)}
@Composable
fun SettingsRadioRow(title:String,subtitle:String?,selected:Boolean,onSelect:()->Unit){
    Row(Modifier.fillMaxWidth().selectable(selected,role=Role.RadioButton,onClick=onSelect).padding(16.dp),verticalAlignment=Alignment.CenterVertically){
        Column(Modifier.weight(1f).padding(end=9.dp)) {
            Text(title,color=if(selected)SleekPrimary else SleekTextPrimary,style=MaterialTheme.typography.bodyLarge,fontWeight=FontWeight.Medium)
            if(!subtitle.isNullOrBlank())Text(subtitle,style=MaterialTheme.typography.bodySmall,color=SleekTextSecondary)
        }
        AnimatedVisibility(selected){Icon(Icons.Rounded.Check,null,tint=SleekPrimary)}
    }
}
@Composable
fun SettingsSwitchRow(icon:ImageVector,iconBg:Color,iconTint:Color,title:String,subtitle:String,checked:Boolean,onCheckedChange:(Boolean)->Unit)=ToggleLine(title,checked,subtitle,onCheckedChange)
@Composable
fun SettingsItemRow(icon:ImageVector,iconBg:Color,iconTint:Color,title:String,subtitle:String,valueText:String,onClick:()->Unit){
    Row(Modifier.fillMaxWidth().clickable(onClick=onClick).padding(16.dp),verticalAlignment=Alignment.CenterVertically,horizontalArrangement=Arrangement.spacedBy(10.dp)){
        MiniIcon(icon,iconTint,32.dp)
        Column(Modifier.weight(1f)){Text(title,style=MaterialTheme.typography.titleSmall);Text(subtitle,style=MaterialTheme.typography.bodySmall,color=SleekTextSecondary)}
        if(valueText.isNotBlank())Label(valueText,color=SleekPrimary)
        Icon(Icons.Rounded.ChevronRight,null,tint=SleekTextSecondary)
    }
}
