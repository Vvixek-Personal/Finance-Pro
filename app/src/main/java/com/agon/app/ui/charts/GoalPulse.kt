package com.agon.app.ui

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.Box
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import kotlin.math.sin

@Composable
fun SavingsGoalCelebrationPulse(isCompleted:Boolean,accentColor:Color,content:@Composable ()->Unit) {
    val progress = remember { Animatable(1f) }
    val enabled = LocalAnimationsEnabled.current
    val glow = LocalGlowEffectsEnabled.current
    LaunchedEffect(enabled,isCompleted) {
        if(isCompleted && enabled) {
            progress.snapTo(0f)
            progress.animateTo(1f, tween(680))
        } else progress.snapTo(1f)
    }
    Box(Modifier.graphicsLayer {
        val pulse = sin(progress.value * Math.PI).toFloat()
        scaleX = 1f + .12f*pulse
        scaleY = scaleX
    }.drawBehind {
        if(glow && progress.value<1f) drawCircle(accentColor.copy(alpha=.22f*(1-progress.value)),size.minDimension*(.5f+progress.value*.22f))
    }) { content() }
}
