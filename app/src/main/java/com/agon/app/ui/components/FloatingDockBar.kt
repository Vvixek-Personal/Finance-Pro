package com.agon.app.ui

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.*
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.*
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.*
import androidx.compose.ui.semantics.*
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.*
import com.agon.app.ui.theme.*

/** Five fixed hit zones: the active lens moves without ever shifting the other targets. */
@Composable
fun FloatingDockBar(selectedPage:Page) {
    val n=nav
    val b=book
    val actions=remember { listOf(Page.Home,Page.Activity,null,Page.Analytics,Page.Calendar) }
    val icons=listOf(Symbols.House,Symbols.Flow,Symbols.Plus,Symbols.Stats,Symbols.CalendarIcon)
    val titles=listOf(b.tr("Home"),if(b.cfg.language=="English") "Activity" else b.tr("Transactions"),"Add",b.tr("Analytics"),b.tr("Calendar"))
    val haptics=LocalHapticFeedback.current
    val hapticsOn=LocalHapticsEnabled.current
    val expanded=n.editor!=null
    val angle by animateFloatAsState(if(expanded)45f else 0f,appSpring(.48f,395f),label="add to close")
    var hover by remember { mutableIntStateOf(-1) }
    val selected=if(hover==-1) actions.indexOf(selectedPage) else hover
    val lens by animateFloatAsState(selected.toFloat(),appSpring(.79f,505f),label="dock lens")
    val lifted by animateFloatAsState(if(hover==-1) 0f else 1f,appSpring(.76f,485f),label="lens lift")
    val dark=isDarkModeActive
    val slim=LocalConfiguration.current.screenWidthDp < 360
    val dockHeight=if (slim) 62.dp else 65.dp
    val backdrop=if(selectedPage==Page.Home) overviewBackground else SleekBg
    Box(Modifier.fillMaxWidth().background(Brush.verticalGradient(0f to backdrop.copy(0f),.18f to backdrop,1f to backdrop)).navigationBarsPadding().padding(start=if(slim) 10.dp else 16.dp,end=if(slim) 10.dp else 16.dp,top=18.dp,bottom=10.dp),contentAlignment=Alignment.Center) {
        BoxWithConstraints(Modifier.widthIn(max=480.dp).fillMaxWidth().height(dockHeight).lift(CircleShape,18.dp,Color(0xFF172339)).clip(CircleShape)
            .background(SleekSurface)
            .border(.8.dp,if(dark) Color.White.copy(.09f) else SleekBorder, CircleShape).padding(5.dp)
            .pointerInput(hapticsOn) {
                detectHorizontalDragGestures(onDragCancel={hover=-1},onDragEnd={ actions.getOrNull(hover)?.let(n::go); hover=-1 }) { event,_ ->
                    event.consume()
                    val target=(event.position.x / (size.width/5f)).toInt().coerceIn(0,4)
                    if(target!=2 && target!=hover) { hover=target; if(hapticsOn) haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove) }
                }
            }) {
            val w=maxWidth/5
            Box(Modifier.width(w).fillMaxHeight().graphicsLayer {
                translationX=w.toPx()*lens
                scaleX=1f+lifted*.07f
                scaleY=1f+lifted*.06f
            }.background(SleekPrimary.copy(if(dark) .14f else .075f),CircleShape))
            Row(Modifier.fillMaxSize(),verticalAlignment=Alignment.CenterVertically) {
                actions.forEachIndexed { i, page ->
                    val active=i==selected
                    val tint by animateColorAsState(if(active) SleekPrimary else SleekTextSecondary,appTween(200),label="icon tint")
                    val scale by animateFloatAsState(if(active) 1.08f else 1f,appSpring(.64f,470f),label="icon bounce")
                    Box(Modifier.fillMaxHeight().weight(1f),contentAlignment=Alignment.Center) {
                        if(page==null) {
                            val size=minOf(48.dp,w-4.dp,dockHeight-12.dp)
                            Box(Modifier.size(size).testTag("add_transaction").springTap(scale=.9f, pulse=true) { n.add() }
                                .background(SleekPrimary,CircleShape),contentAlignment=Alignment.Center) { Icon(Symbols.Plus,"Add transaction",Modifier.size(27.dp).iconLift(!expanded,height=5.dp).graphicsLayer {rotationZ=angle},tint=onAccentColor) }
                        } else {
                            Column(Modifier.fillMaxSize().testTag("nav_item_${page.name.lowercase()}").semantics { this.selected=active; role=Role.Tab }.springTap(scale=.9f,pulse=true) { n.go(page) },horizontalAlignment=Alignment.CenterHorizontally,verticalArrangement=Arrangement.Center) {
                                val tilt=when(page){ Page.Activity -> -14f; Page.Calendar -> 10f; else -> 0f }
                                Icon(icons[i],null,Modifier.size(22.dp).iconLift(active && hover<0,height=7.dp,tilt=tilt)
                                    .graphicsLayer { scaleX=scale; scaleY=scale },tint=tint)
                                Spacer(Modifier.height(3.dp))
                                Text(titles[i],style=MaterialTheme.typography.labelSmall,fontSize=if(slim || LocalDensity.current.fontScale>1.16f) 10.sp else 11.sp,fontWeight=if(active) FontWeight.SemiBold else FontWeight.Medium,color=tint,maxLines=1,overflow=TextOverflow.Ellipsis)
                            }
                        }
                    }
                }
            }
        }
    }
}
