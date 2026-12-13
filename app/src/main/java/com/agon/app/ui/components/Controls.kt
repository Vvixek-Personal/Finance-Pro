package com.agon.app.ui

import android.app.DatePickerDialog
import android.graphics.BitmapFactory
import androidx.annotation.DrawableRes
import androidx.compose.animation.*
import androidx.compose.animation.core.*
import androidx.compose.foundation.*
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.relocation.BringIntoViewRequester
import androidx.compose.foundation.relocation.bringIntoViewRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.dropShadow
import androidx.compose.ui.graphics.*
import androidx.compose.ui.graphics.shadow.Shadow as SurfaceShadow
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.PathParser
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.*
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.*
import androidx.compose.ui.window.Dialog
import com.agon.app.ui.theme.*
import com.agon.app.data.Money
import java.util.Calendar
import kotlinx.coroutines.launch

val CardShape = RoundedCornerShape(18.dp)
val SoftShape = RoundedCornerShape(13.dp)
val overviewBackground: Color get() = if (isDarkModeActive) SleekBg else SleekSurface
val LocalAutoLockSuppressor = compositionLocalOf<() -> Unit> { {} }
val sideInset: Dp @Composable get() = if (LocalConfiguration.current.screenWidthDp <= 355 || LocalCompactLayout.current) 15.dp else 20.dp
val tight: Boolean @Composable get() = LocalCompactLayout.current || LocalConfiguration.current.screenHeightDp < 755

private fun glyph(name: String, data: String, fill: Boolean = false): ImageVector = ImageVector.Builder(name,24.dp,24.dp,24f,24f)
    .addPath(PathParser().parsePathString(data).toNodes(), fill = if(fill) SolidColor(Color.Black) else null, stroke = SolidColor(Color.Black), strokeLineWidth = 1.85f, strokeLineCap = StrokeCap.Round, strokeLineJoin = StrokeJoin.Round).build()
object Symbols {
    val Bell = glyph("Bell", "M5.4 10C5.4 5.7 8 2.7 12 2.7S18.6 5.7 18.6 10C18.6 12.9 19.2 14 20.1 15.6Q21.1 17.6 18.7 17.6H5.3Q2.9 17.6 3.9 15.6C4.8 14 5.4 12.9 5.4 10ZM9.5 20.4C10.9 21.9 13.1 21.9 14.5 20.4")
    val Gear = glyph("Settings", "M9.6 3.75Q9.8 2 11.25 2H12.75Q14.2 2 14.4 3.75Q14.8 5.6 16.86 5.1Q18.4 4.36 19.3 5.66L20.47 7.55Q21.1 8.8 19.86 9.8Q18 12 19.86 14.2Q21.1 15.2 20.47 16.45L19.3 18.34Q18.4 19.64 16.86 18.9Q14.8 18.4 14.4 20.25Q14.2 22 12.75 22H11.25Q9.8 22 9.6 20.25Q9.2 18.4 7.14 18.9Q5.6 19.64 4.7 18.34L3.53 16.45Q2.9 15.2 4.14 14.2Q6 12 4.14 9.8Q2.9 8.8 3.53 7.55L4.7 5.66Q5.6 4.36 7.14 5.1Q9.2 5.6 9.6 3.75ZM15.55 12A3.55 3.55 0 1 1 8.45 12A3.55 3.55 0 1 1 15.55 12Z")
    val House = glyph("Home", "M3 11Q3 9.4 4.4 8.2L10.1 3.5Q12 2 13.9 3.5L19.6 8.2Q21 9.4 21 11V18.3Q21 21 18.3 21H15.7Q14.4 21 14.4 19.6V16Q14.4 14.3 12.7 14.3H11.3Q9.6 14.3 9.6 16V19.6Q9.6 21 8.3 21H5.7Q3 21 3 18.3Z")
    val Flow = glyph("Activity", "M7.2 3.6L3.2 7.7L7.2 11.7M3.5 7.7H20.2M16.8 12.3L20.8 16.3L16.8 20.4M20.5 16.3H3.8")
    val CalendarIcon = glyph("Calendar", "M6 5H18Q21 5 21 8V18Q21 21 18 21H6Q3 21 3 18V8Q3 5 6 5ZM7.5 2.5V7M16.5 2.5V7M3 10.6H21M7.6 14.3H7.7M12 14.3H12.1M16.4 14.3H16.5M7.6 17.6H7.7M12 17.6H12.1")
    val Stats = glyph("Analytics", "M2.8 12.4Q2.8 11 4.2 11H5.1Q6.5 11 6.5 12.4V19.2Q6.5 20.6 5.1 20.6H4.2Q2.8 20.6 2.8 19.2ZM10.1 4.8Q10.1 3.4 11.5 3.4H12.5Q13.9 3.4 13.9 4.8V19.2Q13.9 20.6 12.5 20.6H11.5Q10.1 20.6 10.1 19.2ZM17.5 9Q17.5 7.6 18.9 7.6H19.8Q21.2 7.6 21.2 9V19.2Q21.2 20.6 19.8 20.6H18.9Q17.5 20.6 17.5 19.2Z")
    val Web = glyph("Spider web", "M12 2L21 7V17L12 22L3 17V7ZM12 6.5L17 9.25V14.75L12 17.5L7 14.75V9.25ZM12 2V6.5M12 17.5V22M3 7L7 9.25M17 14.75L21 17M21 7L17 9.25M7 14.75L3 17")
    val Eye = glyph("Visible", "M1.7 12Q5.8 4.9 12 4.9Q18.2 4.9 22.3 12Q18.2 19.1 12 19.1Q5.8 19.1 1.7 12ZM15.25 12A3.25 3.25 0 1 1 8.75 12A3.25 3.25 0 1 1 15.25 12Z")
    val In = glyph("Income", "M18 6L6 18M6 7V18H17")
    val Out = glyph("Outgoing", "M6 18L18 6M7 6H18V17")
    val Wallet = glyph("Wallet", "M3 7.5C3 6 4 5 5.5 4.7L16 2.6Q18 2.2 18 4.2V7M3 7.2V17.5Q3 21 6.5 21H18Q21 21 21 18V10Q21 7 18 7H3.1M21 12H17.5A2 2 0 0 0 17.5 16H21")
    val Budget = glyph("Budget", "M10.25 3A9.1 9.1 0 1 0 21 13.75H10.25ZM14 2.5V10H21.5A9.1 9.1 0 0 0 14 2.5Z")
    val Goal = glyph("Goal", "M20.95 10.2A9.1 9.1 0 1 1 13.8 3.05M16.95 11.5A5 5 0 1 1 12.5 7.05M12 12L20.8 3.2M17 3.2V7H20.8")
    val Bill = glyph("Bill", "M5 21.25V4.9Q5 2.75 7.25 2.75H16.75Q19 2.75 19 4.9V21.25L15.5 19L12 21.25L8.5 19ZM8.75 8H15.25M8.75 12H13.5")
    val Deposit = glyph("Deposit", "M12 3V14M7.5 9.5L12 14L16.5 9.5M3.5 14V17.5Q3.5 20.5 6.5 20.5H17.5Q20.5 20.5 20.5 17.5V14")
    val Withdraw = glyph("Withdraw", "M12 14V3M7.5 7.5L12 3L16.5 7.5M3.5 14V17.5Q3.5 20.5 6.5 20.5H17.5Q20.5 20.5 20.5 17.5V14")
    val Exchange = glyph("Exchange", "M3 10A9.25 9.25 0 0 1 19 6L21 8M21 3V8H16M21 14A9.25 9.25 0 0 1 5 18L3 16M3 21V16H8")
    val Basket = glyph("Groceries", "M2 9H22M3.5 9L5.25 18Q5.65 20.25 8 20.25H16Q18.35 20.25 18.75 18L20.5 9M6.5 9L10 3M17.5 9L14 3M10 13V16.5M14 13V16.5")
    val Bag = glyph("Shopping", "M6.5 7H17.5Q19 7 19.25 8.75L20.5 18Q20.75 21 17.5 21H6.5Q3.25 21 3.5 18L4.75 8.75Q5 7 6.5 7ZM8.5 10V6A3.5 3.5 0 0 1 15.5 6V10")
    val Dining = glyph("Dining", "M4 3V8A3.25 3.25 0 0 0 10.5 8V3M7.25 3V21M19.5 3C16 4.25 14.75 8.25 14.75 13H19.5M19.5 3V21")
    val Earnings = glyph("Earnings", "M5 5.5H19Q22 5.5 22 8.5V15.5Q22 18.5 19 18.5H5Q2 18.5 2 15.5V8.5Q2 5.5 5 5.5ZM15 12A3 3 0 1 1 9 12A3 3 0 1 1 15 12ZM5.5 12H5.6M18.4 12H18.5")
    val Plus = glyph("Add", "M12 4V20M4 12H20")
    val Down = glyph("Expand", "M5.5 9L12 15.5L18.5 9")
    val Back = glyph("Back", "M15.5 4L7.5 12L15.5 20")
}

// Decoding packaged artwork at source density avoids upscaling a full-width bitmap twice on high-dpi devices.
private val images = object : android.util.LruCache<Int, ImageBitmap>(10*1024) {
    override fun sizeOf(key: Int, value: ImageBitmap) = value.width * value.height / 256
}
internal fun artBitmap(resources:android.content.res.Resources, @DrawableRes id:Int): ImageBitmap =
    images.get(id) ?: BitmapFactory.decodeResource(resources,id, BitmapFactory.Options().apply { inScaled = false }).asImageBitmap().also {
        it.prepareToDraw()
        images.put(id,it)
    }
@Composable
fun Artwork(@DrawableRes id: Int, modifier: Modifier, description: String? = null, scale: ContentScale = ContentScale.Fit) {
    val resources = LocalContext.current.resources
    val bitmap = remember(id) { artBitmap(resources,id) }
    val filter = remember(id) {
        if (id == com.agon.app.R.drawable.ocean_silk) ColorFilter.colorMatrix(ColorMatrix().apply { setToSaturation(.22f) }) else null
    }
    Image(bitmap, description, modifier, contentScale = scale, filterQuality = FilterQuality.Medium, colorFilter = filter)
}

@Composable
internal fun Modifier.sharedShortcut(icon: ImageVector): Modifier {
    val motion = LocalArtworkTransition.current ?: return this
    if (!LocalAnimationsEnabled.current) return this
    return with(motion.shared) {
        sharedElement(rememberSharedContentState("shortcut-${icon.name}"), motion.visibility,
            boundsTransform = BoundsTransform { _, _ -> tween(335, easing = AppleDecelerateEasing) })
    }
}

/** One short hop with a spring landing. Only the artwork moves, never its touch target. */
@Composable
internal fun Modifier.iconLift(active: Boolean = true, delayMs: Int = 0, height: Dp = 6.dp, tilt: Float = 0f): Modifier {
    if (!active || !LocalAnimationsEnabled.current) return this
    val lift = remember { Animatable(0f) }
    LaunchedEffect(Unit) {
        if (delayMs > 0) kotlinx.coroutines.delay(delayMs.toLong())
        lift.animateTo(1f, tween(145, easing=FastOutSlowInEasing))
        lift.animateTo(0f, spring(dampingRatio=.43f, stiffness=400f))
    }
    return graphicsLayer {
        val t = lift.value
        translationY = -height.toPx()*t
        rotationZ = tilt*t
        scaleX = 1f + .1f*t
        scaleY = 1f + .14f*t
    }
}

@Composable
fun ShortcutIcon(icon: ImageVector, diameter: Dp = 50.dp, delayMs: Int = 0) {
    Box(Modifier.sharedShortcut(icon).size(diameter).background(lerp(SleekSurface, SleekPrimary, if (isDarkModeActive) .12f else .075f), CircleShape),
        contentAlignment = Alignment.Center) {
        Icon(icon, null, Modifier.size(diameter * .5f).iconLift(delayMs=delayMs,tilt=if(icon==Symbols.Budget) 22f else -8f), tint = SleekPrimary)
    }
}

fun Modifier.springTap(enabled: Boolean = true, scale: Float = .956f, label: String? = null, pulse: Boolean = false, onClick: () -> Unit) = composed {
    val source = remember { MutableInteractionSource() }
    val held by source.collectIsPressedAsState()
    val motion = LocalAnimationsEnabled.current
    val haptic = LocalHapticFeedback.current
    val buzz = LocalHapticsEnabled.current
    val size by animateFloatAsState(if (held && motion) scale else 1f, appSpring(motion, if(held) .87f else .52f, if(held) 1050f else 590f), label="touch")
    graphicsLayer { scaleX = size; scaleY = size }.clickable(interactionSource = source, indication = null, role = Role.Button, enabled = enabled, onClickLabel = label) {
        if (pulse && buzz) haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
        onClick()
    }
}
fun Modifier.arrive(delayMs: Int = 0, rise: Dp = 10.dp): Modifier = composed {
    val enabled = LocalAnimationsEnabled.current
    val progress = remember { Animatable(if (enabled) 0f else 1f) }
    LaunchedEffect(enabled) {
        if (enabled) progress.animateTo(1f, tween(420,delayMs,AppleDecelerateEasing)) else progress.snapTo(1f)
    }
    graphicsLayer { translationY = (1-progress.value)*rise.toPx(); alpha = .40f+.60f*progress.value }
}
fun Modifier.lift(shape: Shape = CardShape, elevation: Dp = 5.dp, tint: Color = Color(0xFF25335E)): Modifier {
    val (radius, offset, strength) = when {
        elevation >= 16.dp -> Triple(18.dp, 2.dp, .14f)
        elevation >= 10.dp -> Triple(12.dp, 6.dp, .16f)
        elevation >= 7.dp -> Triple(7.dp, 3.dp, .16f)
        elevation >= 6.dp -> Triple(8.dp, 3.dp, .07f)
        else -> Triple(7.dp, 2.dp, .05f)
    }
    return dropShadow(shape, SurfaceShadow(radius=radius, offset=DpOffset(0.dp,offset), spread=if (elevation==13.dp) (-4).dp else (-1).dp, color=tint.copy(alpha=strength)))
}

@Composable
fun Panel(modifier: Modifier = Modifier, onClick: (() -> Unit)? = null, content: @Composable ColumnScope.() -> Unit) {
    val shape = CardShape
    val tap = if(onClick == null) Modifier else Modifier.springTap(scale=.983f, onClick=onClick)
    Column(modifier.fillMaxWidth().then(tap).clip(shape).background(SleekSurface)
        .then(if (isHighContrastActive) Modifier.border(1.dp, SleekBorder, shape) else Modifier), content=content)
}
@Composable
fun RoundButton(icon: ImageVector, description: String, modifier: Modifier = Modifier, dot: Boolean = false, tint: Color = SleekTextPrimary, onClick: () -> Unit) {
    Box(modifier.size(44.dp).springTap(scale=.9f,label=description,pulse=true,onClick=onClick), contentAlignment = Alignment.Center) {
        Icon(icon,description,Modifier.size(if (icon == Symbols.Back) 21.dp else 23.dp)
            .iconLift(icon==Symbols.Bell && dot,delayMs=240,height=2.dp,tilt=20f),tint=tint)
        if (dot) Box(Modifier.align(Alignment.TopEnd).padding(top=10.dp,end=10.dp).size(8.dp).background(ExpenseRed,CircleShape).border(1.dp,SleekSurface,CircleShape))
    }
}
@Composable
fun Label(text: String, modifier: Modifier = Modifier, color: Color = SleekTextSecondary, size: Int = 13) {
    Text(text,modifier,style=MaterialTheme.typography.labelMedium,color=color,fontSize=size.sp, maxLines=1,overflow=TextOverflow.Ellipsis)
}
@Composable
fun Header(title: String, modifier: Modifier = Modifier, link: String? = null, onClick: () -> Unit = {}) {
    Row(modifier.fillMaxWidth(),verticalAlignment=Alignment.CenterVertically) {
        Text(title,Modifier.weight(1f),style=MaterialTheme.typography.titleLarge,color=SleekTextPrimary,fontWeight=FontWeight.SemiBold,maxLines=1,overflow=TextOverflow.Ellipsis)
        if (link != null) Text(link,Modifier.springTap(onClick=onClick).padding(start=8.dp,top=5.dp,bottom=5.dp),color=SleekPrimary,fontWeight=FontWeight.Medium,fontSize=14.sp)
    }
}
@Composable
fun PageTitle(text: String, action: @Composable RowScope.() -> Unit = {}) {
    Row(Modifier.fillMaxWidth().padding(top=10.dp,bottom=18.dp),verticalAlignment=Alignment.CenterVertically,horizontalArrangement=Arrangement.spacedBy(10.dp)) {
        Text(text,Modifier.weight(1f),style=MaterialTheme.typography.headlineLarge,color=SleekTextPrimary,maxLines=1,overflow=TextOverflow.Ellipsis)
        action()
    }
}
@Composable
fun SettingsHeaderTitle(title: String,onBack: () -> Unit,subtitle: String? = null,trailing: (@Composable () -> Unit)? = null) {
    Row(Modifier.fillMaxWidth().background(SleekBg).statusBarsPadding().padding(start=6.dp,end=10.dp,top=9.dp,bottom=7.dp),verticalAlignment=Alignment.CenterVertically) {
        RoundButton(Symbols.Back,"Back",tint=SleekPrimary,onClick=onBack)
        Spacer(Modifier.width(3.dp))
        Column(Modifier.weight(1f)) {
            Text(title,style=MaterialTheme.typography.titleLarge,color=SleekTextPrimary,maxLines=2,overflow=TextOverflow.Ellipsis)
            if(!subtitle.isNullOrBlank()) Text(subtitle,style=MaterialTheme.typography.bodySmall,color=SleekTextSecondary,maxLines=2,overflow=TextOverflow.Ellipsis)
        }
        trailing?.invoke()
    }
}
@Composable
fun PrimaryAction(text: String, modifier: Modifier = Modifier, enabled: Boolean = true, destructive: Boolean = false, onClick: () -> Unit) {
    val bg = if(destructive) ExpenseRed else SleekPrimary
    val color by animateColorAsState(if(enabled) bg else SleekNeutralLight,appTween(180),label="button")
    Box(modifier.fillMaxWidth().heightIn(min=52.dp).springTap(enabled,.975f,text,true,onClick).background(color,SoftShape).padding(12.dp),contentAlignment=Alignment.Center) {
        Text(text, color = if (!enabled) SleekTextSecondary else textColorFor(bg), style=MaterialTheme.typography.titleMedium)
    }
}
@Composable
fun MiniIcon(icon: ImageVector, color: Color, size: Dp = 40.dp) {
    Box(Modifier.size(size).background(tintedChipBg(color),CircleShape), contentAlignment=Alignment.Center) { Icon(icon,null,Modifier.size(size*.55f),tint=tintedChipFg(color)) }
}
@Composable
fun EmptyPanel(icon: ImageVector, title: String, info: String, button: String? = null, action: () -> Unit = {}) {
    Panel { Column(Modifier.fillMaxWidth().padding(23.dp),horizontalAlignment=Alignment.CenterHorizontally,verticalArrangement=Arrangement.spacedBy(8.dp)) {
        MiniIcon(icon,SleekPrimary,48.dp)
        Text(title,style=MaterialTheme.typography.titleMedium,textAlign=TextAlign.Center,color=SleekTextPrimary)
        Text(info,color=SleekTextSecondary,textAlign=TextAlign.Center)
        if(button!=null) TextButton(onClick=action) { Text(button) }
    } }
}
@Composable
fun Segments(options: List<String>, current: Int, modifier: Modifier = Modifier, icons: List<ImageVector> = emptyList(), onChoose:(Int)->Unit) {
    val target by animateFloatAsState(current.toFloat(),appSpring(.86f,520f),label="switch")
    BoxWithConstraints(modifier.fillMaxWidth().background(SleekNeutralLight,RoundedCornerShape(14.dp)).padding(3.dp)) {
        val width = maxWidth / options.size
        Box(Modifier.width(width).height(34.dp).graphicsLayer { translationX = width.toPx()*target }.lift(RoundedCornerShape(11.dp),3.dp).background(SleekSurface,RoundedCornerShape(11.dp)))
        Row { options.forEachIndexed { index, option ->
            val active = index == current
            Row(Modifier.weight(1f).height(34.dp).springTap(pulse=true) { onChoose(index) },
                verticalAlignment=Alignment.CenterVertically,horizontalArrangement=Arrangement.Center) {
                val glyph = icons.getOrNull(index)
                if (glyph != null && width.value >= 89f * LocalDensity.current.fontScale) {
                    val tint = when (glyph) {
                        Symbols.Out, Symbols.Withdraw -> ExpenseRed
                        Symbols.In, Symbols.Deposit -> IncomeGreen
                        else -> SleekPrimary
                    }
                    val color by animateColorAsState(if(active) tint else SleekTextSecondary, appTween(180),label="type tint")
                    val scale by animateFloatAsState(if(active) 1.09f else .93f, appSpring(.59f,520f),label="type selection")
                    Icon(glyph,null,Modifier.size(17.dp).iconLift(active,height=4.dp,tilt=if(glyph==Symbols.Exchange) 38f else -8f)
                        .graphicsLayer {scaleX=scale;scaleY=scale},tint=color)
                    Spacer(Modifier.width(4.dp))
                }
                Text(option,color=if(active) SleekTextPrimary else SleekTextSecondary,fontWeight=if(active) FontWeight.SemiBold else FontWeight.Medium,fontSize=13.sp,maxLines=1,overflow=TextOverflow.Ellipsis)
            }
        } }
    }
}
@Composable
fun PopMenu(title: String, choices: List<String>, modifier: Modifier = Modifier, glass: Boolean = false, onChoose: (Int)->Unit) {
    var open by remember { mutableStateOf(false) }
    val foreground = if(glass) Color.White.copy(.9f) else SleekTextSecondary
    Box(modifier) {
        Row(Modifier.springTap { open=true }.padding(vertical=6.dp),verticalAlignment=Alignment.CenterVertically) {
            Text(title,style=MaterialTheme.typography.labelMedium,color=foreground,maxLines=1)
            Spacer(Modifier.width(5.dp)); Icon(Symbols.Down,null,Modifier.size(15.dp),tint=foreground)
        }
        DropdownMenu(open,{open=false},shape=RoundedCornerShape(19.dp),containerColor=SleekSurface) {
            choices.forEachIndexed { index, name -> DropdownMenuItem(text={Text(name,color=if(name==title) SleekPrimary else SleekTextPrimary)},onClick={open=false;onChoose(index)}) }
        }
    }
}
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun Sheet(title:String, close:()->Unit, content:@Composable ColumnScope.()->Unit) {
    val state = rememberModalBottomSheetState(skipPartiallyExpanded=true)
    val scope = rememberCoroutineScope()
    ModalBottomSheet(onDismissRequest=close,sheetState=state, containerColor=SleekSurface, shape=RoundedCornerShape(topStart=29.dp,topEnd=29.dp),dragHandle=null, scrimColor=Color(0x75101932)) {
        Column(Modifier.fillMaxWidth().imePadding().verticalScroll(rememberScrollState()).padding(horizontal=20.dp).padding(bottom=24.dp),verticalArrangement=Arrangement.spacedBy(14.dp)) {
            Box(Modifier.padding(top=9.dp).size(38.dp,5.dp).align(Alignment.CenterHorizontally).background(SleekBorder,CircleShape))
            Row(Modifier.fillMaxWidth(),verticalAlignment=Alignment.CenterVertically) {
                Text(title,Modifier.weight(1f),style=MaterialTheme.typography.headlineSmall,color=SleekTextPrimary)
                Box(Modifier.size(33.dp).springTap { scope.launch { state.hide(); close() } }.background(SleekInputBg,CircleShape),contentAlignment=Alignment.Center) { Icon(Icons.Rounded.Close,"Close",Modifier.size(20.dp),tint=SleekTextSecondary) }
            }
            content()
        }
    }
}
@Composable
fun Field(value:String, hint:String, modifier: Modifier=Modifier, numeric:Boolean=false, next:Boolean=false, onText:(String)->Unit) {
    val focus = LocalFocusManager.current
    val bring = remember { BringIntoViewRequester() }
    var focused by remember { mutableStateOf(false) }
    val keyboardUp = WindowInsets.ime.getBottom(LocalDensity.current) > 0
    val code = book.code
    val invalid = numeric && value.isNotBlank() && Money.parse(value,code) == null
    LaunchedEffect(focused,keyboardUp) {
        if (focused && keyboardUp) { withFrameNanos { }; bring.bringIntoView() }
    }
    OutlinedTextField(
        value=value,
        onValueChange={ raw -> onText(if (numeric) Money.cleanInput(raw).take(24) else raw.take(250)) },
        modifier=modifier.fillMaxWidth().bringIntoViewRequester(bring).onFocusChanged { focused=it.isFocused },
        textStyle=MaterialTheme.typography.bodyLarge,
        label={ Text(hint,maxLines=1,overflow=TextOverflow.Ellipsis) },
        singleLine=true,shape=SoftShape,isError=invalid,
        supportingText=if(invalid) ({ Text("Check the amount. Example: ${Money.formatPlain(Money.fromDouble(125.5,code),code)}") }) else null,
        trailingIcon=if(focused && value.isNotEmpty()) ({
            IconButton(onClick={onText("")}) {Icon(Icons.Rounded.Cancel,"Clear $hint",Modifier.size(19.dp),tint=SleekTextSecondary)}
        }) else null,
        colors=OutlinedTextFieldDefaults.colors(
            focusedTextColor=SleekTextPrimary,unfocusedTextColor=SleekTextPrimary,
            focusedBorderColor=SleekPrimary,focusedLabelColor=SleekPrimary,cursorColor=SleekPrimary,
            unfocusedBorderColor=lerp(SleekBorder,SleekTextSecondary,.26f),unfocusedLabelColor=SleekTextSecondary),
        keyboardOptions=KeyboardOptions(keyboardType=if(numeric) KeyboardType.Decimal else KeyboardType.Text,imeAction=if(next)ImeAction.Next else ImeAction.Done),
        keyboardActions=KeyboardActions(onDone={focus.clearFocus()})
    )
}
@Composable
fun Choice(title:String, value:String, items: List<String>, icon:ImageVector, modifier: Modifier = Modifier, optionIcon: ((String) -> ImageVector)? = null, onChoose:(Int)->Unit) {
    var show by remember { mutableStateOf(false) }
    val haptic = LocalHapticFeedback.current
    val tactile = LocalHapticsEnabled.current && optionIcon != null
    Box(modifier) {
        LineItem(icon,title,value) { show=true }
        DropdownMenu(show,{show=false},Modifier.heightIn(max=354.dp),shape=SoftShape,containerColor=SleekSurface) {
            items.forEachIndexed { i, text ->
                val selected = text == value
                DropdownMenuItem(
                    text={Text(text,color=if(selected) SleekPrimary else SleekTextPrimary)},
                    leadingIcon=optionIcon?.let { resolve -> { Icon(resolve(text),null,Modifier.size(21.dp),tint=if(selected) SleekPrimary else SleekTextSecondary) } },
                    trailingIcon=if (selected && optionIcon!=null) ({ Icon(Icons.Rounded.Check,null,Modifier.size(18.dp),tint=SleekPrimary) }) else null,
                    onClick={
                        show=false
                        if (tactile && !selected) haptic.performHapticFeedback(HapticFeedbackType.SegmentTick)
                        onChoose(i)
                    })
            }
        }
    }
}
@Composable
fun LineItem(icon:ImageVector,title:String,value:String,modifier:Modifier=Modifier,onClick:()->Unit) {
    Row(modifier.fillMaxWidth().springTap(onClick=onClick).background(SleekInputBg,SoftShape).padding(14.dp), verticalAlignment=Alignment.CenterVertically) {
        key(icon) { Icon(icon,null,Modifier.size(21.dp).iconLift(height=4.dp,tilt=-9f),tint=SleekPrimary) }
        Spacer(Modifier.width(9.dp))
        Text(title,color=SleekTextPrimary,fontWeight=FontWeight.Medium)
        Spacer(Modifier.width(8.dp))
        Text(value,Modifier.weight(1f),color=SleekTextSecondary,maxLines=1,overflow=TextOverflow.Ellipsis,textAlign=TextAlign.End)
        Icon(Icons.Rounded.ChevronRight,null,Modifier.size(18.dp),tint=SleekTextSecondary)
    }
}
@Composable
fun DateChoice(time:Long, label:String, onPicked:(Long)->Unit) {
    val context = LocalContext.current
    LineItem(Symbols.CalendarIcon,label,com.agon.app.data.UiPrefs.formatDate(time)) {
        val cal = Calendar.getInstance().apply { timeInMillis = time }
        DatePickerDialog(context,{_,y,m,d -> cal.set(y,m,d); onPicked(cal.timeInMillis) },cal.get(Calendar.YEAR),cal.get(Calendar.MONTH),cal.get(Calendar.DAY_OF_MONTH)).show()
    }
}
@Composable
fun Confirm(title:String, info:String, action:String, cancel:()->Unit, danger:Boolean = true, confirm:()->Unit) {
    AlertDialog(onDismissRequest=cancel,containerColor=SleekSurface,shape=CardShape,
        title={Text(title,style=MaterialTheme.typography.headlineSmall)},text={Text(info,color=SleekTextSecondary)},
        confirmButton={TextButton(onClick=confirm) {Text(action,color=if(danger) ExpenseRed else SleekPrimary)}},dismissButton={TextButton(onClick=cancel){Text("Cancel")}})
}
@Composable
fun ProcessingDialog(isOpen:Boolean,message:String,subtitle:String) {
    if (isOpen) Dialog(onDismissRequest={}) {
        Panel { Column(Modifier.padding(24.dp),horizontalAlignment=Alignment.CenterHorizontally,verticalArrangement=Arrangement.spacedBy(12.dp)) {
            CircularProgressIndicator(Modifier.size(30.dp)); Text(message,style=MaterialTheme.typography.titleMedium); Text(subtitle,color=SleekTextSecondary)
        } }
    }
}
