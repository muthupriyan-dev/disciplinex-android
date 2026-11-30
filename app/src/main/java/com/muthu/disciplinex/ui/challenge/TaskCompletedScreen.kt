package com.muthu.disciplinex.ui.challenge

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.muthu.disciplinex.data.StreakStore
import com.muthu.disciplinex.data.tr
import com.muthu.disciplinex.ui.components.PrimaryPillButton
import com.muthu.disciplinex.ui.theme.Background
import com.muthu.disciplinex.ui.theme.OrangeEnd
import com.muthu.disciplinex.ui.theme.OrangeStart
import com.muthu.disciplinex.ui.theme.Success
import com.muthu.disciplinex.ui.theme.SuccessButton
import com.muthu.disciplinex.ui.theme.TextMuted
import com.muthu.disciplinex.ui.theme.TextPrimary
import java.time.LocalDate

/**
 * Full-screen "Task Completed!" page shown when the challenge is finished:
 * a green check with a little confetti around it, a title, one line about the app,
 * and a single "Unlock phone" button.
 */
@Composable
fun TaskCompletedScreen(onUnlock: () -> Unit) {
    val context = LocalContext.current
    val streak = remember {
        val before = StreakStore.currentStreak(context)
        val counted = StreakStore.status(context, LocalDate.now()) == StreakStore.DayStatus.DONE
        if (counted) before else before + 1
    }

    val pop = remember { Animatable(0.3f) }
    val confetti = remember { Animatable(0f) }
    LaunchedEffect(Unit) {
        pop.animateTo(1f, spring(dampingRatio = Spring.DampingRatioMediumBouncy))
    }
    LaunchedEffect(Unit) {
        confetti.animateTo(1f, tween(700))
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Background)
            .statusBarsPadding()
            .navigationBarsPadding()
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 24.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {
            Box(modifier = Modifier.size(200.dp), contentAlignment = Alignment.Center) {
                ConfettiRing(progress = confetti.value)
                Box(
                    modifier = Modifier
                        .size(104.dp)
                        .scale(pop.value)
                        .clip(CircleShape)
                        .background(Success),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        Icons.Filled.Check,
                        contentDescription = null,
                        tint = Color.White,
                        modifier = Modifier.size(60.dp)
                    )
                }
            }

            Spacer(modifier = Modifier.height(28.dp))
            Text(
                tr("Task Completed!", "சவால் முடிந்தது!"),
                color = TextPrimary,
                fontSize = 26.sp,
                fontWeight = FontWeight.Bold,
                textAlign = TextAlign.Center
            )
            Spacer(modifier = Modifier.height(10.dp))
            Text(
                tr(
                    "You beat your alarm. Your streak grows and your phone is yours again.",
                    "நீங்கள் அலாரத்தை வென்றுவிட்டீர்கள். உங்கள் தொடர்ச்சியான சாதனை கூடியது, போன் மீண்டும் உங்களுடையது."
                ),
                color = TextMuted,
                fontSize = 16.sp,
                lineHeight = 23.sp,
                textAlign = TextAlign.Center
            )
            Spacer(modifier = Modifier.height(14.dp))
            Text(
                "\uD83D\uDD25 " + tr("$streak day streak", "$streak நாள் தொடர்ச்சியான சாதனை"),
                color = OrangeEnd,
                fontSize = 15.sp,
                fontWeight = FontWeight.SemiBold,
                textAlign = TextAlign.Center
            )
        }

        PrimaryPillButton(
            text = tr("Unlock phone", "போனை திற"),
            onClick = onUnlock,
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .fillMaxWidth()
                .padding(start = 24.dp, end = 24.dp, bottom = 24.dp)
        )
    }
}

/** Small confetti pieces (dots and tiny bars) around the check, in the app colours. */
@Composable
private fun ConfettiRing(progress: Float) {
    val colors = remember {
        listOf(SuccessButton, OrangeEnd, OrangeStart, Color(0xFF1E1E24), Success, OrangeEnd)
    }
    Canvas(modifier = Modifier.fillMaxSize().graphicsLayer { alpha = progress }) {
        val pieces = 14
        val radius = size.minDimension / 2f * (0.72f + 0.28f * progress)
        for (i in 0 until pieces) {
            val angle = Math.toRadians(i * 360.0 / pieces - 90.0 + (if (i % 2 == 0) 0.0 else 6.0))
            val r = if (i % 3 == 0) radius else radius * 0.9f
            val c = Offset(
                center.x + (r * Math.cos(angle)).toFloat(),
                center.y + (r * Math.sin(angle)).toFloat()
            )
            val color = colors[i % colors.size]
            if (i % 3 == 1) {
                // small rotated bar
                rotate(degrees = i * 37f, pivot = c) {
                    drawRoundRect(
                        color = color,
                        topLeft = Offset(c.x - 4.dp.toPx(), c.y - 2.dp.toPx()),
                        size = Size(8.dp.toPx(), 4.dp.toPx()),
                        cornerRadius = CornerRadius(2.dp.toPx())
                    )
                }
            } else {
                drawCircle(color = color, radius = (if (i % 2 == 0) 4.dp else 3.dp).toPx(), center = c)
            }
        }
    }
}
