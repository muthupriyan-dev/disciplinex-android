package com.muthu.disciplinex.alarm

import com.muthu.disciplinex.data.tr
import android.app.KeyguardManager
import android.content.Context
import android.content.Intent
import android.os.Build
import android.os.Bundle
import android.provider.Settings
import android.util.Log
import android.view.WindowManager
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.animation.core.Animatable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.IntOffset
import kotlinx.coroutines.launch
import kotlin.math.roundToInt
import androidx.compose.foundation.background
import com.muthu.disciplinex.ui.theme.OrangeStart
import java.text.SimpleDateFormat
import kotlin.math.sin
import kotlin.math.cos
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.draw.drawBehind
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.border
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Alarm
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Lock
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.unit.Dp
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.muthu.disciplinex.MainActivity
import com.muthu.disciplinex.data.ChallengeSession
import com.muthu.disciplinex.data.AppSettings
import com.muthu.disciplinex.data.ExerciseKinds
import com.muthu.disciplinex.ui.theme.OrangeDeep
import com.muthu.disciplinex.ui.theme.OrangeEnd
import com.muthu.disciplinex.ui.theme.SuccessButton
import kotlinx.coroutines.delay
import java.text.DateFormat
import java.util.Date
import java.util.Locale

/**
 * Shown when an alarm fires. Displays over the lock screen with ONE big button
 * and a countdown to the alarm's time limit: finish the challenge in time, or it counts as missed.
 *
 * The sound/vibration itself is owned by [AlarmService] (a foreground
 * service), NOT this Activity — some OEM ROMs (Vivo/OriginOS included) kill
 * backgrounded activities to save battery, which was cutting the alarm sound.
 */
class AlarmRingActivity : ComponentActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        AppSettings.load(this)

        safely("showOverLockScreen") { showOverLockScreen() }

        setContent {
            AlarmRingScreen(
                onStart = {
                    AlarmService.stop(this)
                    val challengeIntent = Intent(this, MainActivity::class.java).apply {
                        putExtra(MainActivity.EXTRA_START_CHALLENGE, true)
                        flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
                    }
                    startActivity(challengeIntent)
                    finish()
                },
                onClose = {
                    AlarmService.stop(this)
                    finish()
                }
            )
        }
    }

    private inline fun safely(label: String, block: () -> Unit) {
        try {
            block()
        } catch (e: Exception) {
            Log.e("AlarmRingActivity", "$label failed", e)
        }
    }

    private fun showOverLockScreen() {
        // Both the modern API and the legacy window flags: on some OEM skins
        // (Vivo/OriginOS included) the newer calls alone are unreliable.
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O_MR1) {
            setShowWhenLocked(true)
            setTurnScreenOn(true)
        }
        @Suppress("DEPRECATION")
        window.addFlags(
            WindowManager.LayoutParams.FLAG_SHOW_WHEN_LOCKED or
                WindowManager.LayoutParams.FLAG_TURN_SCREEN_ON or
                WindowManager.LayoutParams.FLAG_DISMISS_KEYGUARD or
                WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON
        )

        val keyguardManager = getSystemService(Context.KEYGUARD_SERVICE) as? KeyguardManager
        keyguardManager?.requestDismissKeyguard(this, null)
    }

    override fun onBackPressed() {
        // Swallow back button — the alarm can only be answered with the button.
    }
}

// The ring screen always uses this clean white look with a black clock, whatever the
// app theme is. The only accent colour is the app's orange.
private val RingInk = Color.Black
private val RingMuted = Color(0xFF6B6B75)
private val RingBg = Color.White
private val RingBorder = Color(0xFFE2E2E8)
private val RingCard = Color(0xFFF1F1F5)
// Used only for the last-minute warning.
private val RingWarn = Color(0xFFD32F2F)

@Composable
private fun AlarmRingScreen(onStart: () -> Unit, onClose: () -> Unit) {
    val context = LocalContext.current
    var phase by remember { mutableStateOf(ChallengeSession.phase(context)) }
    var msLeft by remember { mutableStateOf(ChallengeSession.msLeftToFinish(context)) }
    val windowMs = remember { ChallengeSession.windowMs(context).coerceAtLeast(1L) }

    // Tick every second so the countdown (and the "missed" state) stay live.
    LaunchedEffect(Unit) {
        while (true) {
            phase = ChallengeSession.phase(context)
            msLeft = ChallengeSession.msLeftToFinish(context)
            delay(1000)
        }
    }

    val exercise = ExerciseKinds.display(ChallengeSession.exercise(context))
    val summary = ChallengeSession.summary(context)
    val label = ChallengeSession.label(context)

    // Current time, in the phone's own 12/24-hour style.
    val now = Date()
    val is24 = android.text.format.DateFormat.is24HourFormat(context)
    val clock = SimpleDateFormat(if (is24) "HH:mm" else "h:mm", AppSettings.locale).format(now)
    val suffix = if (is24) "" else SimpleDateFormat("a", AppSettings.locale).format(now)

    // The content eases in once when the screen opens.
    var shown by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) { shown = true }
    val appear by animateFloatAsState(
        targetValue = if (shown) 1f else 0f,
        animationSpec = tween(500),
        label = "ringAppear"
    )

    BoxWithConstraints(
        modifier = Modifier
            .fillMaxSize()
            .background(RingBg)
            // Status bar, navigation bar and display cut-outs; the buttons never sit under them.
            .windowInsetsPadding(WindowInsets.safeDrawing)
    ) {
        val compactHeight = maxHeight < 640.dp
        // The action area sits a little above the bottom edge (more on tall screens).
        val bottomPad = if (compactHeight) 24.dp else 40.dp
        val contentWidth = maxWidth - 48.dp
        val fontScale = LocalDensity.current.fontScale
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(start = 24.dp, end = 24.dp, top = if (compactHeight) 12.dp else 24.dp, bottom = bottomPad)
                .graphicsLayer {
                    alpha = appear
                    translationY = (1f - appear) * 24.dp.toPx()
                }
        ) {
            // ---- What is happening (scrolls on small screens / long Tamil text) ----
            Column(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center
            ) {
                when (phase) {
                    ChallengeSession.Phase.WAITING -> {
                        // Like a phone's alarm screen: (optional) label, one huge black clock.
                        if (label.isNotBlank()) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(
                                    Icons.Filled.Alarm,
                                    contentDescription = null,
                                    tint = RingMuted,
                                    modifier = Modifier.size(30.dp)
                                )
                                Spacer(modifier = Modifier.width(10.dp))
                                Text(
                                    text = label,
                                    color = RingMuted,
                                    fontSize = 30.sp,
                                    fontWeight = FontWeight.Medium,
                                    textAlign = TextAlign.Center,
                                    modifier = Modifier.weight(1f, fill = false)
                                )
                            }
                            Spacer(modifier = Modifier.height(8.dp))
                        }
                        ClockHero(clock, suffix, contentWidth, fontScale)
                        Spacer(modifier = Modifier.height(20.dp))
                        InfoPill("$exercise \u00b7 $summary")
                        Spacer(modifier = Modifier.height(14.dp))
                        CountdownChip(msLeft)
                    }

                    ChallengeSession.Phase.IN_PROGRESS -> {
                        LiveEyebrow(text = tr("Challenge in progress", "சவால் நடந்துகொண்டிருக்கிறது"), live = true)
                        Spacer(modifier = Modifier.height(16.dp))
                        InfoPill("$exercise \u00b7 $summary")
                        Spacer(modifier = Modifier.height(32.dp))
                        CountdownRing(msLeft = msLeft, windowMs = windowMs, ringSize = minOf(240.dp, contentWidth))
                        if (msLeft / 1000 < 60) {
                            Spacer(modifier = Modifier.height(16.dp))
                            Text(
                                tr("Less than a minute left!", "ஒரு நிமிடத்துக்கும் குறைவான நேரமே உள்ளது!"),
                                color = RingWarn,
                                fontSize = 16.sp,
                                fontWeight = FontWeight.Bold,
                                textAlign = TextAlign.Center
                            )
                        }
                    }

                    ChallengeSession.Phase.MISSED -> {
                        val unlockAt = DateFormat.getTimeInstance(DateFormat.SHORT)
                            .format(Date(ChallengeSession.lockEndsAtMillis(context)))
                        StatusBadge(Icons.Filled.Lock)
                        Spacer(modifier = Modifier.height(24.dp))
                        Text(
                            tr("Challenge missed", "சவால் தவறிவிட்டது"),
                            color = RingInk,
                            fontSize = 30.sp,
                            fontWeight = FontWeight.Bold,
                            textAlign = TextAlign.Center
                        )
                        Spacer(modifier = Modifier.height(12.dp))
                        Text(
                            text = tr(
                                "You didn't finish in time. Your streak is reset and your apps stay locked until $unlockAt.",
                                "நீங்கள் நேரத்துக்குள் முடிக்கவில்லை. தொடர்ச்சியான சாதனை 0 ஆகிவிட்டது; $unlockAt வரை ஆப்கள் பூட்டியே இருக்கும்."
                            ),
                            color = RingMuted,
                            fontSize = 16.sp,
                            lineHeight = 24.sp,
                            textAlign = TextAlign.Center
                        )
                    }

                    ChallengeSession.Phase.IDLE -> {
                        StatusBadge(Icons.Filled.CheckCircle)
                        Spacer(modifier = Modifier.height(24.dp))
                        Text(
                            tr("Nothing pending", "காத்திருப்பது எதுவும் இல்லை"),
                            color = RingInk,
                            fontSize = 28.sp,
                            fontWeight = FontWeight.Bold,
                            textAlign = TextAlign.Center
                        )
                    }
                }
            }

            // ---- Buttons stay in the same place, easy to reach with a thumb ----
            Spacer(modifier = Modifier.height(16.dp))
            when (phase) {
                ChallengeSession.Phase.WAITING -> {
                    // "Start" opens the challenge; sliding to stop does what Dismiss did:
                    // it only stops the sound. The time limit keeps running.
                    PrimaryRingButton(tr("Start", "தொடங்கு"), OrangeEnd, onStart)
                    Spacer(modifier = Modifier.height(14.dp))
                    SlideToStop(onStop = onClose)
                }
                ChallengeSession.Phase.IN_PROGRESS ->
                    PrimaryRingButton(tr("Continue challenge", "சவாலை தொடர்"), OrangeEnd, onStart, Icons.Filled.PlayArrow)
                ChallengeSession.Phase.MISSED ->
                    PrimaryRingButton(tr("OK", "சரி"), OrangeEnd, onClose)
                ChallengeSession.Phase.IDLE ->
                    PrimaryRingButton(tr("Close", "மூடு"), OrangeEnd, onClose)
            }
        }
    }
}

/** Small red label with a blinking dot, like a "live" indicator. */
@Composable
private fun LiveEyebrow(text: String, live: Boolean) {
    val transition = rememberInfiniteTransition(label = "liveDot")
    val dotAlpha by transition.animateFloat(
        initialValue = 1f,
        targetValue = 0.25f,
        animationSpec = infiniteRepeatable(tween(900), RepeatMode.Reverse),
        label = "liveDotAlpha"
    )
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.Center) {
        Box(
            modifier = Modifier
                .size(8.dp)
                .clip(CircleShape)
                .background(OrangeEnd.copy(alpha = if (live) dotAlpha else 1f))
        )
        Spacer(modifier = Modifier.width(8.dp))
        Text(
            text = text,
            color = OrangeEnd,
            fontSize = 16.sp,
            fontWeight = FontWeight.SemiBold,
            textAlign = TextAlign.Center,
            modifier = Modifier.weight(1f, fill = false)
        )
    }
}

/**
 * The current time, big, like a real alarm clock. The size follows the width that is available
 * (and ignores the system font scale, which would otherwise push "12:45 PM" off narrow screens).
 */
@Composable
private fun ClockHero(clock: String, suffix: String, availableWidth: Dp, fontScale: Float) {
    val suffixDp = if (suffix.isEmpty()) 0f else 8f + suffix.length * 24f * fontScale * 0.65f
    val clockDp = ((availableWidth.value - suffixDp) / (clock.length * 0.5f + 0.3f)).coerceIn(56f, 104f)
    Row(verticalAlignment = Alignment.Bottom) {
        Text(
            text = clock,
            color = RingInk,
            fontSize = (clockDp / fontScale).sp,
            fontWeight = FontWeight.SemiBold,
            letterSpacing = (-3).sp,
            maxLines = 1,
            softWrap = false
        )
        if (suffix.isNotEmpty()) {
            Spacer(modifier = Modifier.width(8.dp))
            Text(
                text = suffix,
                color = RingMuted,
                fontSize = 24.sp,
                fontWeight = FontWeight.Medium,
                maxLines = 1,
                softWrap = false,
                modifier = Modifier.padding(bottom = (clockDp * 0.2f).dp)
            )
        }
    }
}

/** White pill with a soft shadow, e.g. "Squats - 10 reps". */
@Composable
private fun InfoPill(text: String) {
    val shape = RoundedCornerShape(50)
    Row(
        modifier = Modifier
            .shadow(3.dp, shape, ambientColor = Color(0x22000000), spotColor = Color(0x22000000))
            .background(RingCard, shape)
            .border(1.dp, RingBorder, shape)
            .padding(horizontal = 16.dp, vertical = 9.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            modifier = Modifier
                .size(8.dp)
                .clip(CircleShape)
                .background(OrangeEnd)
        )
        Spacer(modifier = Modifier.width(8.dp))
        Text(text, color = RingInk, fontSize = 15.sp, fontWeight = FontWeight.SemiBold, textAlign = TextAlign.Center)
    }
}

/** True when the phone's animation scale is switched off ("remove animations"). */
@Composable
private fun reduceMotion(): Boolean {
    val context = LocalContext.current
    return remember {
        try {
            Settings.Global.getFloat(context.contentResolver, Settings.Global.ANIMATOR_DURATION_SCALE, 1f) == 0f
        } catch (e: Exception) {
            false
        }
    }
}

/** 0..1 breathing value while [active]; steady (0.6) with reduced motion; 0 when inactive. */
@Composable
private fun warningPulse(active: Boolean): Float {
    if (!active) return 0f
    if (reduceMotion()) return 0.6f
    val transition = rememberInfiniteTransition(label = "warn")
    val v by transition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(tween(700), RepeatMode.Reverse),
        label = "warnValue"
    )
    return v
}

/**
 * The time left, shown before the challenge is started: big digits in a rounded box.
 * In the last 60 seconds the box turns red and pulses, and says so in words.
 */
@Composable
private fun CountdownChip(msLeft: Long) {
    val sec = (msLeft / 1000).toInt().coerceAtLeast(0)
    val warn = sec < 60
    val pulse = warningPulse(warn)
    val color = if (warn) RingWarn else RingInk
    val shape = RoundedCornerShape(22.dp)
    val spoken = tr("${timeLeftText(msLeft)} left to finish", "முடிக்க ${timeLeftText(msLeft)} மீதம்")
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = Modifier
            .clip(shape)
            .background(if (warn) RingWarn.copy(alpha = 0.06f + 0.08f * pulse) else RingCard)
            .border(if (warn) 2.dp else 1.dp, if (warn) RingWarn else RingBorder, shape)
            .padding(horizontal = 28.dp, vertical = 12.dp)
            .semantics(mergeDescendants = true) { contentDescription = spoken }
    ) {
        Text(
            text = timeLeftText(msLeft),
            color = color,
            fontSize = 42.sp,
            fontWeight = FontWeight.Bold,
            letterSpacing = (-1).sp,
            maxLines = 1,
            softWrap = false
        )
        Text(
            text = tr("left to finish", "முடிக்க மீதம்"),
            color = if (warn) RingWarn else RingMuted,
            fontSize = 14.sp,
            textAlign = TextAlign.Center
        )
        if (warn) {
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = tr("Less than a minute left!", "ஒரு நிமிடத்துக்கும் குறைவான நேரமே உள்ளது!"),
                color = RingWarn,
                fontSize = 14.sp,
                fontWeight = FontWeight.Bold,
                textAlign = TextAlign.Center
            )
        }
    }
}

/**
 * The time left, as a thin gradient ring that shrinks with a glowing dot at its end.
 * In the last 60 seconds the whole ring turns red and glows, so red means "hurry".
 */
@Composable
private fun CountdownRing(msLeft: Long, windowMs: Long, ringSize: Dp) {
    val progress = (msLeft.toFloat() / windowMs).coerceIn(0f, 1f)
    val sec = (msLeft / 1000).toInt().coerceAtLeast(0)
    val warn = sec < 60
    val pulse = warningPulse(warn)
    val ringColor = if (warn) RingWarn else OrangeEnd
    val glow = if (warn) 0.08f + 0.14f * pulse else 0f
    val timeText = timeLeftText(msLeft)
    val spoken = tr("$timeText left to finish", "முடிக்க $timeText மீதம்")

    Box(
        modifier = Modifier
            .size(ringSize)
            .semantics(mergeDescendants = true) { contentDescription = spoken },
        contentAlignment = Alignment.Center
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val stroke = 12.dp.toPx()
            val diameter = size.minDimension - stroke * 2
            val topLeft = Offset((size.width - diameter) / 2f, (size.height - diameter) / 2f)
            val arcSize = Size(diameter, diameter)

            if (glow > 0f) {
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(ringColor.copy(alpha = glow), Color.Transparent),
                        center = center,
                        radius = size.minDimension * 0.62f
                    )
                )
            }
            // Track
            drawArc(
                color = ringColor.copy(alpha = 0.10f),
                startAngle = -90f,
                sweepAngle = 360f,
                useCenter = false,
                topLeft = topLeft,
                size = arcSize,
                style = Stroke(width = stroke, cap = StrokeCap.Round)
            )
            if (progress > 0f) {
                // Progress: starts at the top and runs clockwise.
                rotate(degrees = -90f, pivot = center) {
                    drawArc(
                        brush = Brush.sweepGradient(
                            if (warn) listOf(RingWarn, RingWarn, RingWarn) else listOf(OrangeStart, OrangeEnd, OrangeStart),
                            center = center
                        ),
                        startAngle = 0f,
                        sweepAngle = 360f * progress,
                        useCenter = false,
                        topLeft = topLeft,
                        size = arcSize,
                        style = Stroke(width = stroke, cap = StrokeCap.Round)
                    )
                }
                // Glowing dot at the end of the arc.
                val angle = Math.toRadians((-90f + 360f * progress).toDouble())
                val radius = diameter / 2f
                val head = Offset(
                    center.x + (radius * cos(angle)).toFloat(),
                    center.y + (radius * sin(angle)).toFloat()
                )
                drawCircle(color = Color.White, radius = stroke * 0.85f, center = head)
                drawCircle(color = ringColor, radius = stroke * 0.45f, center = head)
            }
        }
        Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.padding(horizontal = 28.dp)) {
            Text(
                text = timeText,
                color = if (warn) RingWarn else RingInk,
                fontSize = if (ringSize < 220.dp) 38.sp else 48.sp,
                fontWeight = FontWeight.SemiBold,
                letterSpacing = (-1).sp,
                maxLines = 1,
                softWrap = false
            )
            Text(
                text = tr("left to finish", "முடிக்க மீதம்"),
                color = RingMuted,
                fontSize = 14.sp,
                textAlign = TextAlign.Center
            )
        }
    }
}

/** One quiet line under the ring: what happens if you miss it. */
@Composable
private fun LockCaption(text: String) {
    Row(
        modifier = Modifier.padding(horizontal = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.Center
    ) {
        Icon(Icons.Filled.Lock, contentDescription = null, tint = RingMuted, modifier = Modifier.size(16.dp))
        Spacer(modifier = Modifier.width(8.dp))
        Text(
            text = text,
            color = RingMuted,
            fontSize = 13.sp,
            lineHeight = 18.sp,
            modifier = Modifier.weight(1f, fill = false)
        )
    }
}

/** A big round icon for the "missed" and "nothing pending" screens. */
@Composable
private fun StatusBadge(icon: ImageVector) {
    Box(
        modifier = Modifier
            .size(96.dp)
            .clip(CircleShape)
            .background(OrangeEnd.copy(alpha = 0.10f)),
        contentAlignment = Alignment.Center
    ) {
        Box(
            modifier = Modifier
                .size(68.dp)
                .clip(CircleShape)
                .background(OrangeEnd),
            contentAlignment = Alignment.Center
        ) {
            Icon(icon, contentDescription = null, tint = Color.White, modifier = Modifier.size(34.dp))
        }
    }
}

/**
 * The main action: tall, rounded. It shrinks slightly and darkens while pressed, and grows taller
 * (never clips) when the text wraps because of a large font or long Tamil text.
 */
@Composable
private fun PrimaryRingButton(text: String, color: Color, onClick: () -> Unit, icon: ImageVector? = null) {
    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    val scale by animateFloatAsState(if (pressed) 0.96f else 1f, tween(90), label = "pressScale")
    Button(
        onClick = onClick,
        interactionSource = interaction,
        shape = RoundedCornerShape(36.dp),
        colors = ButtonDefaults.buttonColors(
            containerColor = if (pressed) androidx.compose.ui.graphics.lerp(color, Color.Black, 0.14f) else color,
            contentColor = Color.White
        ),
        elevation = null,
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 72.dp)
            .graphicsLayer {
                scaleX = scale
                scaleY = scale
            }
    ) {
        if (icon != null) {
            Icon(icon, contentDescription = null, modifier = Modifier.size(22.dp))
            Spacer(modifier = Modifier.width(8.dp))
        }
        Text(text, fontSize = 22.sp, fontWeight = FontWeight.Bold, textAlign = TextAlign.Center)
    }
}

/** "14:32" or "1:02:10". */
private fun timeLeftText(msLeft: Long): String {
    val sec = (msLeft / 1000).toInt().coerceAtLeast(0)
    return if (sec >= 3600) {
        String.format(Locale.US, "%d:%02d:%02d", sec / 3600, (sec % 3600) / 60, sec % 60)
    } else {
        String.format(Locale.US, "%02d:%02d", sec / 60, sec % 60)
    }
}

/**
 * "slide to stop": drag the round knob to the right end. Let go before the end and it
 * springs back; reach the end and [onStop] runs (it stops the alarm sound, like the old Dismiss).
 */
@Composable
private fun SlideToStop(onStop: () -> Unit) {
    val scope = rememberCoroutineScope()
    val offset = remember { Animatable(0f) }
    var done by remember { mutableStateOf(false) }
    var dragging by remember { mutableStateOf(false) }
    val knobScale by animateFloatAsState(if (dragging) 1.08f else 1f, tween(100), label = "knobScale")
    val knob = 64.dp
    val pad = 6.dp

    BoxWithConstraints(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = knob + pad * 2)
            .clip(RoundedCornerShape(50))
            .background(RingCard)
            // Screen-reader users can't drag: a double-tap on the control stops the alarm too.
            .semantics(mergeDescendants = true) {
                role = Role.Button
                contentDescription = tr("Slide to stop the alarm", "அலாரத்தை நிறுத்த ஸ்லைடு செய்க")
                onClick(label = tr("Stop the alarm", "அலாரத்தை நிறுத்து")) {
                    if (!done) {
                        done = true
                        onStop()
                    }
                    true
                }
            }
    ) {
        val density = LocalDensity.current
        val maxPx = with(density) { (maxWidth - knob - pad * 2).toPx() }.coerceAtLeast(1f)
        val progress = (offset.value / maxPx).coerceIn(0f, 1f)

        Text(
            text = tr("slide to stop", "நிறுத்த ஸ்லைடு செய்க"),
            color = RingMuted.copy(alpha = 1f - progress),
            fontSize = 20.sp,
            fontWeight = FontWeight.Medium,
            textAlign = TextAlign.Center,
            // Keeps clear of the knob; wraps onto a second line for long Tamil text / big fonts.
            modifier = Modifier
                .align(Alignment.Center)
                .padding(start = knob + pad * 2, end = 16.dp, top = 12.dp, bottom = 12.dp)
        )

        Box(
            modifier = Modifier
                .offset { IntOffset((offset.value + pad.toPx()).roundToInt(), 0) }
                .align(Alignment.CenterStart)
                .size(knob)
                .graphicsLayer {
                    scaleX = knobScale
                    scaleY = knobScale
                }
                .clip(CircleShape)
                .background(Brush.verticalGradient(listOf(Color(0xFF4A4A50), Color(0xFF2A2A2E))))
                .border(1.dp, OrangeEnd.copy(alpha = 0.55f), CircleShape)
                .pointerInput(maxPx) {
                    detectHorizontalDragGestures(
                        onDragStart = { dragging = true },
                        onDragEnd = {
                            dragging = false
                            if (done) return@detectHorizontalDragGestures
                            if (offset.value >= maxPx * 0.8f) {
                                done = true
                                scope.launch {
                                    offset.animateTo(maxPx, tween(120))
                                    onStop()
                                }
                            } else {
                                scope.launch { offset.animateTo(0f, tween(220)) }
                            }
                        },
                        onDragCancel = {
                            dragging = false
                            scope.launch { offset.animateTo(0f, tween(220)) }
                        },
                        onHorizontalDrag = { change, dragAmount ->
                            change.consume()
                            if (!done) scope.launch { offset.snapTo((offset.value + dragAmount).coerceIn(0f, maxPx)) }
                        }
                    )
                },
            contentAlignment = Alignment.Center
        ) {
            Box(
                modifier = Modifier
                    .size(26.dp)
                    .clip(RoundedCornerShape(5.dp))
                    .background(Color.White)
            )
        }
    }
}
