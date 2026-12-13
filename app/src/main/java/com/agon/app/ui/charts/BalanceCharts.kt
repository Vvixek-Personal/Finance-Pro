package com.agon.app.ui

import androidx.compose.animation.core.*
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.MoreHoriz
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.*
import androidx.compose.ui.graphics.*
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.semantics.*
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.toSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.roundToInt
import kotlin.math.sin
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import com.agon.app.data.*
import com.agon.app.ui.theme.*

data class Summary(val dates:List<Long>,val spending:List<Long>,val income:List<Long>,val prior:Long,val items:List<Expense>)
fun evaluate(b:Book,period:Int,code:String=b.code,source:List<Expense> = b.items):Summary {
    val days=when(period){0->7;1->30;else->12}
    val months=period==2
    val end=if(months) b.month.shift(months=1) else b.today.shift(1)
    fun fromEnd(n:Int)=if(months) end.shift(months=-n) else end.shift(-n)
    val dates=List(days){fromEnd(days-it)}
    val out=LongArray(days);val income=LongArray(days);val entries=mutableListOf<Expense>()
    var previous=0L
    val start=fromEnd(days*2)
    source.forEach { x ->
        if (x.external && x.date in start until end) {
            val value=x.converted(code)
            if(x.date<dates.first()) { if(!x.income) previous+=value }
            else {
                entries.add(x)
                val idx=dates.binarySearch(x.date).let { if(it<0) -it-2 else it }.coerceIn(0,days-1)
                if(x.income) income[idx]+=value else out[idx]+=value
            }
        }
    }
    return Summary(dates,out.toList(),income.toList(),previous,entries)
}

/** Amount share (solid) and share of entries (dashed). Geometry stays cached during the spring. */
@Composable
internal fun SpiderWeb(
    data: WebData, weekdays: Boolean, custom: Map<String,String>, selected: Int,
    amountColor: Color, countColor: Color, choose: (Int) -> Unit
) {
    val n = data.axes.size
    if (n < 3) return
    val motion = LocalAnimationsEnabled.current
    val haptic = LocalHapticFeedback.current
    val tactile = LocalHapticsEnabled.current
    val units = remember(n) { List(n) { i ->
        val angle = 2.0 * PI * i / n
        Offset(sin(angle).toFloat(), -cos(angle).toFloat())
    } }
    val money = remember(n) { List(n) { Animatable(0f) } }
    val counts = remember(n) { List(n) { Animatable(0f) } }
    LaunchedEffect(data,motion) {
        for (i in units.indices) launch {
            if (motion) delay(25L*i)
            launch { money[i].animateTo(data.amounts[i]/data.ceiling, appSpring(motion,.74f,215f)) }
            counts[i].animateTo(data.counts[i]/data.ceiling,appSpring(motion,.83f,175f))
        }
    }
    val current by rememberUpdatedState(selected)
    val update by rememberUpdatedState(choose)
    val feedback by rememberUpdatedState(tactile)
    val grid = lerp(SleekSurface,SleekTextSecondary,if(isDarkModeActive) .34f else .24f)
    val bg = SleekSurface
    val highlight by animateFloatAsState(if(selected>=0) 1f else 0f,appSpring(.73f,440f),label="web selection")
    fun select(index:Int) {
        if(index==current) return
        if(feedback) haptic.performHapticFeedback(HapticFeedbackType.SegmentTick)
        update(index)
    }
    fun spoke(point:Offset): Int = ((atan2(point.x,-point.y) * n / (2*PI)).roundToInt()+n)%n
    BoxWithConstraints(Modifier.fillMaxWidth(),contentAlignment=Alignment.Center) {
        val scale = LocalDensity.current.fontScale
        val reserve = if(weekdays) 46.dp else (68f * scale.coerceIn(.95f,1.3f)).dp
        val widthFactor = units.maxOf { abs(it.x) }
        val radius = minOf(if(tight) 92.dp else 104.dp, (maxWidth/2-reserve)/widthFactor).coerceAtLeast(58.dp)
        val cap = if(weekdays) 30.dp else (43f * scale.coerceIn(1f,1.3f)).dp
        val half = maxWidth/2
        val outer = radius + cap
        Box(Modifier.fillMaxWidth().height(outer*2),contentAlignment=Alignment.Center) {
            Spacer(Modifier.size(radius*2).testTag("analytics_web").semantics {
                contentDescription="Spider web comparing amount and transaction shares"
            }.pointerInput(n) {
                detectTapGestures { p ->
                    val vector = p - size.toSize().center
                    val next = spoke(vector)
                    select(if (next==current || vector.getDistance()<9.dp.toPx()) -1 else next)
                }
            }.pointerInput(n) {
                detectHorizontalDragGestures { change,_ ->
                    val vector = change.position-size.toSize().center
                    if(vector.getDistance()>9.dp.toPx()) select(spoke(vector))
                    change.consume()
                }
            }.drawWithCache {
                val r = size.minDimension*.48f
                fun dot(i:Int, ratio:Float) = center+units[i]*(r*ratio)
                fun polygon(path:Path, value:(Int)->Float) {
                    path.reset()
                    for(i in units.indices) {
                        val v = dot(i,value(i))
                        if(i==0) path.moveTo(v.x,v.y) else path.lineTo(v.x,v.y)
                    }
                    path.close()
                }
                val web = List(5) { level -> Path().apply {polygon(this) { (level+1)/5f }} }
                val solid=Path(); val dashed=Path()
                val edge=Stroke(2.3.dp.toPx(),join=StrokeJoin.Round)
                val compare=Stroke(1.8.dp.toPx(),cap=StrokeCap.Round,join=StrokeJoin.Round,
                    pathEffect=PathEffect.dashPathEffect(floatArrayOf(4.dp.toPx(),3.dp.toPx())))
                val shade = Brush.verticalGradient(listOf(amountColor.copy(.31f),amountColor.copy(.09f)))
                onDrawBehind {
                    drawPath(web.last(),amountColor.copy(.035f))
                    web.forEach { drawPath(it,grid,style=Stroke(.85.dp.toPx())) }
                    for (i in units.indices) {
                        val strong=i==selected
                        drawLine(if(strong) amountColor else grid,center,dot(i,1f),if(strong) 1.7.dp.toPx() else .85.dp.toPx())
                    }
                    polygon(solid){money[it].value}
                    polygon(dashed){counts[it].value}
                    drawPath(solid,shade)
                    drawPath(dashed,countColor.copy(.08f))
                    drawPath(dashed,countColor,style=compare)
                    drawPath(solid,amountColor,style=edge)
                    for (i in units.indices) {
                        if(data.counts[i] > 0f) drawCircle(countColor,2.5.dp.toPx(),dot(i,counts[i].value))
                        if(data.amounts[i] > 0f || selected==i) {
                            val p=dot(i,money[i].value)
                            val weight=if(i==selected)highlight else 0f
                            if(weight>0) drawCircle(amountColor.copy(.18f),12.dp.toPx()*weight,p)
                            drawCircle(bg,(5f+weight*2).dp.toPx(),p)
                            drawCircle(amountColor,(3.6f+weight*2).dp.toPx(),p)
                        }
                    }
                }
            })
            data.axes.forEachIndexed { i,axis ->
                val direction=units[i]
                val vertical=abs(direction.x)<.01f
                val labelWidth=if(vertical) half*1.25f else (half-radius*abs(direction.x)-2.dp).coerceIn(42.dp,95.dp)
                val x=when {vertical->0.dp; direction.x<0 -> -radius*abs(direction.x)-labelWidth/2;else -> radius*direction.x+labelWidth/2}
                val y=if(vertical) (radius+cap/2)*direction.y else radius*direction.y
                val active=selected==i
                val tone=when {active -> amountColor; axis.rows.isEmpty()->SleekTextSecondary; else->SleekTextPrimary}
                val reading="${axis.name}, ${(data.amounts[i]*100).roundToInt()} percent of amount, ${axis.rows.size} entries"
                Column(Modifier.offset(x,y).width(labelWidth).heightIn(min=44.dp)
                    .testTag("web_axis_$i").semantics { this.selected=active;contentDescription=reading }
                    .springTap { select(if(active) -1 else i) },
                    horizontalAlignment=Alignment.CenterHorizontally,verticalArrangement=Arrangement.Center) {
                    if(!weekdays) {
                        val icon=if(axis.grouped) Icons.Rounded.MoreHoriz else transactionGlyph(axis.name,custom)
                        Icon(icon,null,Modifier.size(19.dp).iconLift(active, height=4.dp,tilt=8f),tint=if(active)amountColor else SleekTextSecondary)
                        Spacer(Modifier.height(2.dp))
                    }
                    Text(axis.name,style=MaterialTheme.typography.labelMedium,fontSize=12.sp,color=tone,
                        fontWeight=if(active) FontWeight.Bold else FontWeight.Medium,maxLines=1,overflow=TextOverflow.Ellipsis)
                }
            }
        }
    }
}

@Composable
fun SparkLine(values:List<Long>,modifier:Modifier,color: Color=SleekPrimary) {
    val progress=remember { Animatable(0f) }
    val animate=LocalAnimationsEnabled.current
    val max=(values.maxOrNull() ?: 0L).coerceAtLeast(1L).toFloat()
    val line=remember(values) { values.map { it/max } }
    LaunchedEffect(values,animate) {
        if(animate) { progress.snapTo(.03f); progress.animateTo(1f,tween(600,easing=CubicBezierEasing(.22f,.68f,.25f,1f))) } else progress.snapTo(1f)
    }
    val bg=SleekSurface
    if(line.size<2)return
    Spacer(modifier.semantics {contentDescription="Spending trend"}.drawWithCache {
        val inset=7.dp.toPx(); val height=size.height-inset*2
        val width=size.width-inset*1.4f
        val step=width/line.lastIndex
        fun point(i:Int)=Offset(inset*.30f+i*step,inset+height*(1-line[i]))
        val curve=Path().apply {
            val first=point(0);moveTo(first.x,first.y)
            for(i in 1..line.lastIndex) {
                val a=point(i-1);val b=point(i)
                val p=point((i-2).coerceAtLeast(0));val q=point((i+1).coerceAtMost(line.lastIndex))
                cubicTo(a.x+step*.42f,a.y+(b.y-p.y)*.16f,b.x-step*.42f,b.y-(q.y-a.y)*.16f,b.x,b.y)
            }
        }
        val last=point(line.lastIndex)
        val fill=Path().apply { addPath(curve);lineTo(last.x,size.height);lineTo(point(0).x,size.height);close() }
        val gradient=Brush.verticalGradient(listOf(color.copy(.31f),color.copy(.1f),color.copy(0f)))
        onDrawBehind {
        clipRect(right=size.width*progress.value) {
            drawPath(fill,gradient)
            drawPath(curve,color,style=Stroke(width=2.65.dp.toPx(),cap=StrokeCap.Round,join=StrokeJoin.Round))
            drawCircle(color.copy(.15f),7.4.dp.toPx(),last)
            drawCircle(bg,5.6.dp.toPx(),last)
            drawCircle(color,4.0.dp.toPx(),last)
        }
        }
    })
}

@Composable
fun Distribution(values:List<Long>,selected:Int,modifier:Modifier,active:Color=SleekPrimary,choose:(Int)->Unit) {
    val max=(values.maxOrNull()?:1L).coerceAtLeast(1L).toFloat()
    val secondary=active.copy(.32f);val muted=SleekNeutralLight
    val animation=remember { Animatable(0f) }
    val enable=LocalAnimationsEnabled.current
    LaunchedEffect(values,enable){ if(enable) {animation.snapTo(.08f);animation.animateTo(1f,spring(.86f,180f))} else animation.snapTo(1f) }
    val update by rememberUpdatedState(choose)
    val current by rememberUpdatedState(selected)
    val peak=values.maxOrNull()
    Canvas(modifier.pointerInput(values) { detectTapGestures { p->
        val i=(p.x * values.size/size.width).toInt().coerceIn(values.indices);update(if(i==current) -1 else i)
    } }.pointerInput(values){detectHorizontalDragGestures { change,_->
        val i=(change.position.x*values.size/size.width).toInt().coerceIn(values.indices)
        change.consume();if(i!=current)update(i)
    }}) {
        val cell=size.width/values.size;val bar=cell*.60f
        for(i in 0..3) drawLine(muted, Offset(0f,size.height*i/3), Offset(size.width,size.height*i/3),1.dp.toPx())
        values.forEachIndexed { i,v ->
            val h=(size.height*v/max*animation.value).coerceAtLeast(3.dp.toPx())
            val left=cell*i+(cell-bar)/2
            drawRoundRect(if(v==0L) muted else if(i==selected || (selected<0 && v==peak)) active else secondary,topLeft=Offset(left,size.height-h),size=Size(bar,h),cornerRadius=CornerRadius(minOf(8.dp.toPx(),bar*.5f)))
        }
    }
}
