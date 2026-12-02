package com.muthu.disciplinex.ui.stats

import android.content.Context
import androidx.annotation.DrawableRes
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.ui.layout.SubcomposeLayout
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Dp
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowBack
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.EmojiEvents
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.State
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.ColorMatrix
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLifecycleOwner
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import com.muthu.disciplinex.R
import com.muthu.disciplinex.data.AppSettings
import com.muthu.disciplinex.data.HistoryStore
import com.muthu.disciplinex.data.StreakStore
import com.muthu.disciplinex.data.tr
import com.muthu.disciplinex.domain.Achievement
import com.muthu.disciplinex.domain.Achievements
import com.muthu.disciplinex.domain.StatsCalculator
import com.muthu.disciplinex.ui.theme.Background
import com.muthu.disciplinex.ui.theme.OrangeDeep
import com.muthu.disciplinex.ui.theme.OrangeEnd
import com.muthu.disciplinex.ui.theme.OrangeStart
import com.muthu.disciplinex.ui.theme.ChipBackground
import com.muthu.disciplinex.ui.theme.Success
import com.muthu.disciplinex.ui.theme.SuccessText
import com.muthu.disciplinex.ui.theme.Surface
import com.muthu.disciplinex.ui.theme.TextMuted
import com.muthu.disciplinex.ui.theme.TextPrimary
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.time.LocalDate
import kotlin.math.cos
import kotlin.math.sin

/**
 * The badges screen. Which badge is unlocked, and every progress number, comes only from
 * [Achievements.evaluate] (real stored activity); this screen just draws the result.
 * The badge artwork is a set of PNG drawables (res/drawable-nodpi/badge_*.png).
 *
 * The only thing this screen stores itself is which unlocked badges it has already
 * celebrated (a small "achievements_ui" preference), so the unlock animation and the haptic
 * tick play once per new badge. That never touches the achievement data.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AchievementsScreen(onBack: () -> Unit) {
    val context = LocalContext.current
    val haptic = LocalHapticFeedback.current

    // Recompute whenever this screen is shown again (back from a completed challenge, or the
    // app returning to the foreground), so the numbers are never stale.
    var refreshTick by remember { mutableIntStateOf(0) }
    val lifecycleOwner = LocalLifecycleOwner.current
    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) refreshTick++
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    val achievements = remember(refreshTick) {
        val stats = StatsCalculator.compute(
            StreakStore.allDays(context),
            HistoryStore.getAll(context),
            LocalDate.now()
        )
        Achievements.evaluate(stats.totalDone, StreakStore.bestStreak(context), stats.totalReps)
    }
    val unlockedIds = remember(achievements) { achievements.filter { it.unlocked }.map { it.id }.toSet() }

    // Badges unlocked since the last time they were celebrated. Drives the pop + burst on the card.
    var newIds by remember { mutableStateOf<Set<String>>(emptySet()) }
    var selectedId by remember { mutableStateOf<String?>(null) }

    // The "already celebrated" set is saved BEFORE the haptic plays, so a badge can never be
    // celebrated twice (not on re-entry, not after a refresh, not if the screen is left early).
    LaunchedEffect(unlockedIds) {
        val previous = loadCelebrated(context) // null on the very first visit: nothing is "new"
        val fresh = if (previous == null) emptySet() else unlockedIds - previous
        saveCelebrated(context, (previous ?: emptySet()) + unlockedIds)
        if (fresh.isNotEmpty()) {
            newIds = newIds + fresh
            delay(450)
            haptic.performHapticFeedback(HapticFeedbackType.LongPress)
        }
    }

    Scaffold(
        containerColor = Background,
        topBar = {
            TopAppBar(
                title = { Text(tr("Achievements", "சாதனைகள்"), fontWeight = FontWeight.Bold) },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.Default.ArrowBack, contentDescription = tr("Back", "பின்செல்"))
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = Background)
            )
        }
    ) { padding ->
        BoxWithConstraints(modifier = Modifier.padding(padding).fillMaxSize()) {
            // Responsive grid: fewer columns on narrow screens and when the system font is large
            // (so titles and numbers always have room); more on tablets.
            val fontScale = LocalDensity.current.fontScale
            val columns = when {
                maxWidth < 340.dp || fontScale >= 1.3f -> 2
                maxWidth >= 600.dp -> 4
                else -> 3
            }
            val imageHeight = if (columns <= 2) 96.dp else 84.dp

            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 16.dp),
                verticalArrangement = Arrangement.spacedBy(GAP)
            ) {
                ProgressBanner(achievements, compact = fontScale >= 1.3f)

                achievements.chunked(columns).forEachIndexed { rowIndex, rowItems ->
                    EqualHeightRow(columns = columns, gap = GAP) {
                        rowItems.forEachIndexed { col, a ->
                            BadgeCard(
                                a = a,
                                index = rowIndex * columns + col,
                                isNew = a.id in newIds,
                                imageHeight = imageHeight,
                                onClick = { selectedId = a.id }
                            )
                        }
                    }
                }

                Spacer(Modifier.height(16.dp))
            }
        }
    }

    achievements.firstOrNull { it.id == selectedId }?.let {
        BadgeDetailDialog(it, onDismiss = { selectedId = null })
    }
}

private val GAP = 10.dp

/**
 * A row of [columns] equal-width cells that are all as tall as the tallest one.
 *
 * The height is found by REALLY measuring every cell once with unlimited height (a probe
 * composition), then laying the visible cells out at exactly that height. Intrinsic-size
 * queries are not used, because they can under-estimate wrapped text and that is what cut off
 * the progress text at the bottom of the English cards. Missing cells at the end of the last
 * row stay empty.
 */
@Composable
private fun EqualHeightRow(columns: Int, gap: Dp, content: @Composable () -> Unit) {
    SubcomposeLayout(modifier = Modifier.fillMaxWidth()) { constraints ->
        val gapPx = gap.roundToPx()
        val cellW = ((constraints.maxWidth - gapPx * (columns - 1)) / columns).coerceAtLeast(0)
        val natural = Constraints(minWidth = cellW, maxWidth = cellW, minHeight = 0, maxHeight = Constraints.Infinity)
        val rowH = subcompose("probe", content).maxOfOrNull { it.measure(natural).height } ?: 0
        val placeables = subcompose("cells", content).map { it.measure(Constraints.fixed(cellW, rowH)) }
        layout(constraints.maxWidth, rowH) {
            placeables.forEachIndexed { i, p -> p.place(i * (cellW + gapPx), 0) }
        }
    }
}

// ---------------------------------------------------------------------------------------------
// Celebration bookkeeping (UI only)
// ---------------------------------------------------------------------------------------------

private const val UI_PREFS = "achievements_ui"
private const val KEY_CELEBRATED = "celebrated_ids"

private fun loadCelebrated(context: Context): Set<String>? {
    val p = context.getSharedPreferences(UI_PREFS, Context.MODE_PRIVATE)
    return if (p.contains(KEY_CELEBRATED)) {
        p.getStringSet(KEY_CELEBRATED, emptySet())?.toSet() ?: emptySet()
    } else {
        null
    }
}

private fun saveCelebrated(context: Context, ids: Set<String>) {
    context.getSharedPreferences(UI_PREFS, Context.MODE_PRIVATE)
        .edit().putStringSet(KEY_CELEBRATED, ids.toSet()).apply()
}

// ---------------------------------------------------------------------------------------------
// Look of each badge: artwork plus a colour identity
// ---------------------------------------------------------------------------------------------

private data class BadgeLook(
    @DrawableRes val image: Int,
    val accent: Color,
    val tintLight: Color
)

private val GreenAccent = Color(0xFF1B9E4B)
private val GreenTint = Color(0xFFD3F7DC)
private val OrangeAccent = Color(0xFFF57C00)
private val OrangeTint = Color(0xFFFFE5C8)
private val BlackAccent: Color get() = if (AppSettings.isDark) Color(0xFFBDBDC6) else Color(0xFF1E1E24)
private val BlackTint = Color(0xFFE4E4E8)

// Only the app colours: orange, green and black (on white / dark cards).
private fun lookFor(id: String): BadgeLook = when (id) {
    "first" -> BadgeLook(R.drawable.badge_first, GreenAccent, GreenTint)
    "streak3" -> BadgeLook(R.drawable.badge_streak3, OrangeAccent, OrangeTint)
    "streak7" -> BadgeLook(R.drawable.badge_streak7, GreenAccent, GreenTint)
    "streak14" -> BadgeLook(R.drawable.badge_streak14, BlackAccent, BlackTint)
    "streak30" -> BadgeLook(R.drawable.badge_streak30, OrangeAccent, OrangeTint)
    "streak50" -> BadgeLook(R.drawable.badge_streak50, GreenAccent, GreenTint)
    "streak100" -> BadgeLook(R.drawable.badge_streak100, BlackAccent, BlackTint)
    "done50" -> BadgeLook(R.drawable.badge_done50, GreenAccent, GreenTint)
    "done100" -> BadgeLook(R.drawable.badge_done100, BlackAccent, BlackTint)
    "done250" -> BadgeLook(R.drawable.badge_done250, OrangeAccent, OrangeTint)
    "reps1000" -> BadgeLook(R.drawable.badge_reps1000, GreenAccent, GreenTint)
    else -> BadgeLook(R.drawable.badge_reps500, OrangeAccent, OrangeTint)
}

/** Vibrant for unlocked badges, muted for locked ones. */
private fun badgeFilter(unlocked: Boolean): ColorFilter? =
    if (unlocked) null else ColorFilter.colorMatrix(ColorMatrix().apply { setToSaturation(0.25f) })

/** "1 day" / "3 days", "1 challenge" / "100 challenges", "1 rep" / "500 reps". */
private fun unitText(a: Achievement, n: Int): String =
    if (n == 1) {
        tr(
            a.unitEn.removeSuffix("s"),
            when (a.unitTa) {
                "நாட்கள்" -> "நாள்"
                "சவால்கள்" -> "சவால்"
                else -> a.unitTa
            }
        )
    } else {
        tr(a.unitEn, a.unitTa)
    }

// ---------------------------------------------------------------------------------------------
// Banner and tip
// ---------------------------------------------------------------------------------------------

@Composable
private fun ProgressBanner(achievements: List<Achievement>, compact: Boolean) {
    val total = achievements.size
    val unlocked = achievements.count { it.unlocked }
    val next = achievements.filter { !it.unlocked }.maxByOrNull { it.fraction }
    val barTarget = if (total == 0) 0f else unlocked.toFloat() / total
    var started by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) { started = true }
    val bar = animateFloatAsState(if (started) barTarget else 0f, tween(800), label = "banner")

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(24.dp))
            .background(
                Brush.horizontalGradient(
                    listOf(OrangeStart, OrangeEnd, OrangeDeep)
                )
            )
            .padding(horizontal = 16.dp, vertical = 18.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(
            Icons.Default.EmojiEvents,
            contentDescription = null,
            tint = Color.White,
            modifier = Modifier.size(if (compact) 44.dp else 72.dp)
        )
        Spacer(Modifier.width(if (compact) 10.dp else 14.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                tr("Your Progress Journey", "உங்கள் முன்னேற்றப் பயணம்"),
                color = Color.White,
                fontSize = 19.sp,
                fontWeight = FontWeight.Bold
            )
            Spacer(Modifier.height(2.dp))
            Text(
                if (next == null) {
                    tr("All badges unlocked. Amazing!", "எல்லா பதக்கங்களும் திறக்கப்பட்டன. அருமை!")
                } else {
                    tr(
                        "Next: ${next.titleEn} \u00b7 ${next.goal - next.progress} ${unitText(next, next.goal - next.progress)} to go",
                        "அடுத்தது: ${next.titleTa} \u00b7 இன்னும் ${next.goal - next.progress} ${unitText(next, next.goal - next.progress)}"
                    )
                },
                color = Color.White.copy(alpha = 0.9f),
                fontSize = 13.sp
            )
            Spacer(Modifier.height(10.dp))
            FillBar(bar, Color.White, Color.White.copy(alpha = 0.18f), 8.dp)
            Spacer(Modifier.height(8.dp))
            Text(
                "\uD83D\uDD25 " + tr(
                    "$unlocked / $total Badges Unlocked",
                    "$total-ல் $unlocked பதக்கம் திறக்கப்பட்டது"
                ),
                color = Color.White,
                fontSize = 13.sp,
                fontWeight = FontWeight.SemiBold
            )
        }
    }
}

/**
 * A progress bar whose fill is drawn straight from [fraction] in the draw phase, so animating it
 * does not recompose or re-measure anything.
 */
@Composable
private fun FillBar(fraction: State<Float>, color: Color, track: Color, height: Dp) {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(height)
            .clip(RoundedCornerShape(height / 2))
            .background(track)
            .drawBehind {
                drawRect(color = color, size = Size(size.width * fraction.value.coerceIn(0f, 1f), size.height))
            }
    )
}

// ---------------------------------------------------------------------------------------------
// Badge card
// ---------------------------------------------------------------------------------------------

@Composable
private fun BadgeCard(
    a: Achievement,
    index: Int,
    isNew: Boolean,
    imageHeight: Dp,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val look = lookFor(a.id)

    // Gentle entrance, staggered by position.
    var started by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) { started = true }
    val enter by animateFloatAsState(
        if (started) 1f else 0f,
        tween(durationMillis = 380, delayMillis = index * 60),
        label = "enter"
    )

    // A badge that was just unlocked pops, with a soft ring and a few sparks around it (once).
    val pop = remember { Animatable(1f) }
    val burst = remember { Animatable(0f) }
    LaunchedEffect(isNew) {
        if (isNew) {
            delay(450)
            launch { burst.animateTo(1f, tween(800)) }
            pop.animateTo(1.18f, tween(200))
            pop.animateTo(1f, spring(dampingRatio = Spring.DampingRatioMediumBouncy))
        }
    }

    val top = if (AppSettings.isDark) lerp(Surface, look.accent, 0.20f) else look.tintLight
    val brush = if (a.unlocked) {
        Brush.verticalGradient(listOf(top, Surface))
    } else {
        Brush.verticalGradient(listOf(lerp(Surface, top, 0.45f), Surface))
    }

    Column(
        modifier = modifier
            .graphicsLayer {
                alpha = enter
                scaleX = 0.94f + 0.06f * enter
                scaleY = 0.94f + 0.06f * enter
            }
            .clip(RoundedCornerShape(20.dp))
            .background(brush)
            .clickable(onClick = onClick)
            .padding(horizontal = 8.dp, vertical = 12.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(imageHeight)
                .drawBehind {
                    val p = burst.value
                    if (p > 0f && p < 1f) {
                        val fade = 1f - p
                        val base = size.minDimension / 2f
                        drawCircle(
                            color = look.accent.copy(alpha = 0.5f * fade),
                            radius = base * (0.7f + 0.6f * p),
                            style = Stroke(width = 2.dp.toPx())
                        )
                        for (k in 0 until 8) {
                            val ang = Math.toRadians(k * 45.0 + 22.5)
                            val r = base * (0.65f + 0.75f * p)
                            drawCircle(
                                color = look.accent.copy(alpha = fade),
                                radius = 3.dp.toPx() * (1f - 0.5f * p),
                                center = Offset(center.x + (r * cos(ang)).toFloat(), center.y + (r * sin(ang)).toFloat())
                            )
                        }
                    }
                }
        ) {
            Image(
                painter = painterResource(look.image),
                contentDescription = null,
                contentScale = ContentScale.Fit,
                colorFilter = badgeFilter(a.unlocked),
                alpha = if (a.unlocked) 1f else 0.9f,
                modifier = Modifier
                    .fillMaxSize()
                    .graphicsLayer {
                        scaleX = pop.value
                        scaleY = pop.value
                    }
            )
        }
        Spacer(Modifier.height(8.dp))
        Text(
            tr(a.titleEn, a.titleTa),
            color = TextPrimary,
            fontSize = 13.sp,
            lineHeight = 17.sp,
            fontWeight = FontWeight.Bold,
            textAlign = TextAlign.Center,
            minLines = 2
        )
        Spacer(Modifier.height(2.dp))
        Text(
            tr(a.descEn, a.descTa),
            color = TextMuted,
            fontSize = 11.sp,
            lineHeight = 14.sp,
            textAlign = TextAlign.Center,
            minLines = 2
        )
        // Any spare height (the tallest card in the row decides it) goes here, so the status pill
        // and the progress block always sit at the bottom of every card.
        Spacer(Modifier.weight(1f))
        Spacer(Modifier.height(10.dp))
        StatusPill(a.unlocked)
        Spacer(Modifier.height(8.dp))
        ProgressBlock(a, look.accent)
    }
}

/** "Unlocked" / "Locked". Wraps instead of clipping when the cell is narrow or the font is large. */
@Composable
private fun StatusPill(unlocked: Boolean) {
    val color = if (unlocked) SuccessText else TextMuted
    Row(
        modifier = Modifier
            .clip(RoundedCornerShape(50))
            .background(if (unlocked) Success.copy(alpha = 0.18f) else ChipBackground)
            .padding(horizontal = 8.dp, vertical = 5.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(
            if (unlocked) Icons.Default.CheckCircle else Icons.Default.Lock,
            contentDescription = null,
            tint = color,
            modifier = Modifier.size(13.dp)
        )
        Spacer(Modifier.width(4.dp))
        Text(
            if (unlocked) tr("Unlocked", "திறக்கப்பட்டது") else tr("Locked", "பூட்டப்பட்டது"),
            color = color,
            fontSize = 11.sp,
            fontWeight = FontWeight.Bold,
            textAlign = TextAlign.Center,
            modifier = Modifier.weight(1f, fill = false)
        )
    }
}

/**
 * The progress bar and the count under it; identical for every badge. The number ("40 / 100") and
 * its unit ("challenges") are two short lines, each of which may wrap but is never cut off.
 */
@Composable
private fun ProgressBlock(a: Achievement, accent: Color) {
    var started by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) { started = true }
    val fraction = animateFloatAsState(
        if (started) a.fraction else 0f,
        tween(durationMillis = 700, delayMillis = 200),
        label = "progress"
    )
    val barColor = if (a.unlocked) Success else accent
    val numbers = "${minOf(a.progress, a.goal)} / ${a.goal}"
    val unit = if (a.unlocked) tr("Completed", "நிறைவு") else unitText(a, a.goal)
    Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.fillMaxWidth()) {
        FillBar(fraction, barColor, ChipBackground, 8.dp)
        Spacer(Modifier.height(4.dp))
        Text(
            numbers,
            color = if (a.unlocked) SuccessText else TextPrimary,
            fontSize = 12.sp,
            fontWeight = FontWeight.Bold,
            textAlign = TextAlign.Center
        )
        Text(
            unit,
            color = if (a.unlocked) SuccessText else TextMuted,
            fontSize = 11.sp,
            lineHeight = 14.sp,
            textAlign = TextAlign.Center
        )
    }
}

// ---------------------------------------------------------------------------------------------
// Detail dialog
// ---------------------------------------------------------------------------------------------

@Composable
private fun BadgeDetailDialog(a: Achievement, onDismiss: () -> Unit) {
    val look = lookFor(a.id)
    val top = if (AppSettings.isDark) lerp(Surface, look.accent, 0.22f) else look.tintLight
    val isStreak = a.id.startsWith("streak")

    val config = LocalConfiguration.current
    val maxHeight = (config.screenHeightDp * 0.9f).dp
    val imageHeight = if (config.screenHeightDp < 640) 100.dp else 150.dp

    val completed = minOf(a.progress, a.goal)
    val remaining = (a.goal - a.progress).coerceAtLeast(0)
    val percent = (a.fraction * 100).toInt()

    // The badge settles into place when the dialog opens.
    val settle = remember { Animatable(0.85f) }
    LaunchedEffect(Unit) { settle.animateTo(1f, spring(dampingRatio = Spring.DampingRatioMediumBouncy)) }
    val bar = remember { Animatable(0f) }
    LaunchedEffect(a.fraction) { bar.animateTo(a.fraction, tween(600)) }

    Dialog(onDismissRequest = onDismiss) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(max = maxHeight)
                .clip(RoundedCornerShape(28.dp))
                .background(Brush.verticalGradient(listOf(top, Surface))),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            // Everything scrolls (small screens, large fonts, long Tamil text); Close stays pinned.
            Column(
                modifier = Modifier
                    .weight(1f, fill = false)
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
                    .padding(start = 20.dp, end = 20.dp, top = 20.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Image(
                    painter = painterResource(look.image),
                    contentDescription = tr(a.titleEn, a.titleTa),
                    contentScale = ContentScale.Fit,
                    colorFilter = badgeFilter(a.unlocked),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(imageHeight)
                        .graphicsLayer {
                            scaleX = settle.value
                            scaleY = settle.value
                        }
                )
                Spacer(Modifier.height(10.dp))
                Text(
                    tr(a.titleEn, a.titleTa),
                    color = TextPrimary,
                    fontSize = 20.sp,
                    fontWeight = FontWeight.Bold,
                    textAlign = TextAlign.Center
                )
                Spacer(Modifier.height(4.dp))
                Text(
                    tr(a.descEn, a.descTa),
                    color = TextMuted,
                    fontSize = 14.sp,
                    textAlign = TextAlign.Center
                )
                Spacer(Modifier.height(14.dp))
                StatusPill(a.unlocked)
                Spacer(Modifier.height(14.dp))

                DetailLine(tr("Requirement", "தேவை"), "${a.goal} " + unitText(a, a.goal))
                Spacer(Modifier.height(8.dp))
                DetailLine(
                    tr("Completed", "முடிந்தது"),
                    "$completed " + unitText(a, completed),
                    if (a.unlocked) SuccessText else TextPrimary
                )
                Spacer(Modifier.height(8.dp))
                DetailLine(
                    tr("Remaining", "மீதம்"),
                    if (remaining == 0) tr("Nothing \u2014 unlocked!", "எதுவும் இல்லை \u2014 திறக்கப்பட்டது!")
                    else "$remaining " + unitText(a, remaining),
                    if (remaining == 0) SuccessText else TextPrimary
                )
                Spacer(Modifier.height(12.dp))
                FillBar(bar.asState(), if (a.unlocked) Success else look.accent, ChipBackground, 10.dp)
                Spacer(Modifier.height(4.dp))
                Text(
                    "$percent%",
                    color = TextMuted,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.SemiBold
                )
                if (isStreak) {
                    Spacer(Modifier.height(8.dp))
                    Text(
                        tr(
                            "Counted from your best streak.",
                            "உங்கள் அதிகபட்ச தொடர்ச்சியான சாதனையிலிருந்து கணக்கிடப்படும்."
                        ),
                        color = TextMuted,
                        fontSize = 12.sp,
                        textAlign = TextAlign.Center
                    )
                }
                Spacer(Modifier.height(8.dp))
            }
            TextButton(onClick = onDismiss, modifier = Modifier.padding(bottom = 8.dp)) {
                Text(tr("Close", "மூடு"), fontWeight = FontWeight.SemiBold)
            }
        }
    }
}

/** Label on the left, value on the right; both wrap instead of clipping. */
@Composable
private fun DetailLine(label: String, value: String, valueColor: Color = TextPrimary) {
    Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.Top) {
        Text(label, color = TextMuted, fontSize = 14.sp, modifier = Modifier.weight(1f))
        Spacer(Modifier.width(12.dp))
        Text(
            value,
            color = valueColor,
            fontSize = 14.sp,
            fontWeight = FontWeight.SemiBold,
            textAlign = TextAlign.End,
            modifier = Modifier.weight(1.3f)
        )
    }
}
