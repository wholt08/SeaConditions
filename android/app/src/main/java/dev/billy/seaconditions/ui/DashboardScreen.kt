package dev.billy.seaconditions.ui

import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import dev.billy.seaconditions.data.*
import dev.billy.seaconditions.domain.ConditionsEngine
import kotlinx.coroutines.launch
import java.time.ZoneId
import java.time.ZonedDateTime
import java.util.Locale
import kotlin.math.abs
import kotlin.math.roundToInt

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DashboardScreen(vm: SeaConditionsViewModel) {
    val state by vm.uiState.collectAsState()
    val listState = rememberLazyListState()
    val scope = rememberCoroutineScope()
    var showSettings by remember { mutableStateOf(false) }
    var waveTrigger by remember { mutableIntStateOf(1) }
    var activeTab by remember { mutableStateOf(SpotType.SURF) }

    val scrollToDay: (Int) -> Unit = { dayIdx ->
        scope.launch {
            listState.animateScrollToItem(index = 4 + dayIdx)
        }
    }

    Box(modifier = Modifier.fillMaxSize()) {
        Scaffold(
            containerColor = SeaColors.Bg,
            topBar = {
                TopAppBar(
                    colors = TopAppBarDefaults.topAppBarColors(
                        containerColor = SeaColors.Bg,
                        titleContentColor = SeaColors.Text
                    ),
                    title = {
                        Column {
                            Text(
                                text = "NORTH COUNTY & LA JOLLA",
                                fontFamily = FontFamily.Monospace,
                                fontSize = 10.sp,
                                fontWeight = FontWeight.Bold,
                                color = SeaColors.Gold,
                                letterSpacing = 1.sp
                            )
                            Text(
                                text = "SeaConditions",
                                fontWeight = FontWeight.ExtraBold,
                                fontSize = 21.sp,
                                color = SeaColors.Text
                            )
                        }
                    },
                    actions = {
                        if (state.lastUpdated != null) {
                            Text(
                                text = state.lastUpdated ?: "",
                                fontSize = 11.sp,
                                color = SeaColors.TextMuted,
                                modifier = Modifier.padding(end = 4.dp)
                            )
                        }
                        IconButton(onClick = { showSettings = true }) {
                            Icon(Icons.Rounded.Tune, contentDescription = "Settings", tint = SeaColors.TextSoft)
                        }
                        IconButton(onClick = {
                            waveTrigger++
                            vm.refresh()
                        }) {
                            Icon(Icons.Rounded.Refresh, contentDescription = "Refresh", tint = SeaColors.Gold)
                        }
                    }
                )
            }
        ) { padding ->
            if (state.isLoading && state.data == null) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(padding),
                    contentAlignment = Alignment.Center
                ) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        CircularProgressIndicator(color = SeaColors.Gold)
                        Spacer(Modifier.height(12.dp))
                        Text("Loading live swell, wind & water temp...", color = SeaColors.TextSoft, fontSize = 14.sp)
                    }
                }
            } else {
                LazyColumn(
                    state = listState,
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(padding),
                    contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
                    verticalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    // 0: Compact Right Now Strip (at the very top)
                    item {
                        if (state.error != null) {
                            Surface(
                                color = SeaColors.Coral.copy(alpha = 0.16f),
                                shape = RoundedCornerShape(14.dp),
                                border = BorderStroke(1.dp, SeaColors.Coral),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Row(
                                    modifier = Modifier.padding(12.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Text(state.error ?: "API Error", color = SeaColors.Text, fontSize = 13.sp, modifier = Modifier.weight(1f))
                                    TextButton(onClick = { vm.refresh() }) {
                                        Text("Retry", color = SeaColors.Gold, fontWeight = FontWeight.Bold)
                                    }
                                }
                            }
                        } else {
                            state.data?.let { data ->
                                RightNowCard(data = data)
                            }
                        }
                    }

                    // 1: Surf / Snorkel Tab Switcher (defaults to Surf)
                    item {
                        SpotTabBar(selected = activeTab, onSelect = { activeTab = it })
                    }

                    // 2: Hero Summary Card ("THIS WEEK IN THE WATER")
                    item {
                        state.data?.let { data ->
                            HeroSummaryCard(data = data, activeTab = activeTab, onSelectDay = scrollToDay)
                        }
                    }

                    // 3: "Day by day" Heading
                    item {
                        Text(
                            text = "Day by day",
                            fontWeight = FontWeight.ExtraBold,
                            fontSize = 20.sp,
                            color = SeaColors.Text
                        )
                    }

                    // 4+: Clean Day Cards (details collapsed by default)
                    val days = state.data?.days.orEmpty()
                    items(days, key = { it.day.date.toString() }) { summary ->
                        DaySummaryCard(summary = summary, prefs = state.prefs, activeTab = activeTab)
                    }

                    item { Spacer(Modifier.height(24.dp)) }
                }
            }
        }

        WaveCrashOverlay(triggerKey = waveTrigger)
    }

    if (showSettings) {
        ModalBottomSheet(
            onDismissRequest = { showSettings = false },
            containerColor = SeaColors.Card
        ) {
            SettingsSheetContent(
                prefs = state.prefs,
                onWorkStart = vm::updateWorkStart,
                onWorkEnd = vm::updateWorkEnd,
                onWetsuit = vm::updateWetsuit,
                onSurfWave = vm::updateSurfMaxWave,
                onSurfWind = vm::updateSurfMaxWind,
                onSnorkelSwell = vm::updateSnorkelMaxSwell,
                onSnorkelWind = vm::updateSnorkelMaxWind,
                onNotifyEnabled = vm::updateNotifyEnabled,
                onNotifyDay = vm::updateNotifyDay,
                onNotifyHour = vm::updateNotifyHour,
                onNotifySurf = vm::updateNotifySurf,
                onNotifySnorkel = vm::updateNotifySnorkel,
                onSendTest = vm::sendTestNotification,
                onReset = vm::resetDefaults,
                onClose = { showSettings = false }
            )
        }
    }
}

@Composable
private fun SpotTabBar(selected: SpotType, onSelect: (SpotType) -> Unit) {
    Surface(
        color = SeaColors.Card,
        shape = RoundedCornerShape(14.dp),
        border = BorderStroke(1.dp, SeaColors.Border),
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier.padding(4.dp),
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            listOf(
                SpotType.SURF to "🏄 Encinitas Surf",
                SpotType.SNORKEL to "🤿 La Jolla Snorkel"
            ).forEach { (type, label) ->
                val active = type == selected
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .clip(RoundedCornerShape(10.dp))
                        .background(if (active) SeaColors.Gold else Color.Transparent)
                        .clickable { onSelect(type) }
                        .padding(vertical = 9.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = label,
                        fontSize = 13.sp,
                        fontWeight = FontWeight.ExtraBold,
                        color = if (active) SeaColors.GoldDark else SeaColors.TextSoft
                    )
                }
            }
        }
    }
}

@Composable
private fun HeroSummaryCard(data: DashboardData, activeTab: SpotType, onSelectDay: (Int) -> Unit) {
    val pick = if (activeTab == SpotType.SURF) data.topSurf.firstOrNull() else data.topSnorkel.firstOrNull()
    pick ?: return

    Surface(
        color = SeaColors.CardHero,
        shape = RoundedCornerShape(18.dp),
        border = BorderStroke(1.dp, SeaColors.Border),
        modifier = Modifier
            .fillMaxWidth()
            .clickable { onSelectDay(pick.day.dayIndex) }
    ) {
        Box(modifier = Modifier.fillMaxWidth()) {
            Canvas(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(28.dp)
                    .align(Alignment.BottomCenter)
            ) {
                val w = size.width
                val h = size.height
                val p1 = Path().apply {
                    moveTo(0f, h * 0.45f)
                    cubicTo(w * 0.25f, h * 0.1f, w * 0.55f, h * 0.7f, w, h * 0.35f)
                    lineTo(w, h)
                    lineTo(0f, h)
                    close()
                }
                drawPath(p1, color = SeaColors.TextSoft.copy(alpha = 0.15f))
                val p2 = Path().apply {
                    moveTo(0f, h * 0.65f)
                    cubicTo(w * 0.3f, h * 0.35f, w * 0.7f, h * 0.85f, w, h * 0.6f)
                    lineTo(w, h)
                    lineTo(0f, h)
                    close()
                }
                drawPath(p2, color = SeaColors.TextSoft.copy(alpha = 0.22f))
            }

            Column(
                modifier = Modifier
                    .padding(horizontal = 18.dp, vertical = 16.dp)
                    .padding(bottom = 18.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Text(
                    text = if (activeTab == SpotType.SURF) "ENCINITAS • THIS WEEK IN THE WATER" else "LA JOLLA • THIS WEEK IN THE WATER",
                    fontSize = 11.sp,
                    fontWeight = FontWeight.ExtraBold,
                    letterSpacing = 1.sp,
                    color = SeaColors.Gold
                )

                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = if (activeTab == SpotType.SURF) "BEST SURF • BEGINNER-FRIENDLY" else "BEST SNORKEL",
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold,
                        color = SeaColors.TextSoft
                    )
                    ScorePill(pick.rating, pick.rankScore)
                }

                Text(
                    text = if (activeTab == SpotType.SURF) {
                        "${pick.day.label}: Moonlight / Cardiff (${pick.timeRange})"
                    } else {
                        "${pick.day.label}: La Jolla Cove (${pick.timeRange})"
                    },
                    fontWeight = FontWeight.ExtraBold,
                    fontSize = 18.sp,
                    color = Color.White
                )

                Text(
                    text = if (activeTab == SpotType.SURF) {
                        "${String.format(Locale.US, "%.1f", pick.primaryHeightFt)} ft faces • ${pick.periodSec.roundToInt()}s period • ${describeWind(pick.windMph)} • ${pick.skyLabel} ${pick.airTempF.roundToInt()}°F"
                    } else {
                        "Vis: ${pick.visibilityLabel} • ${String.format(Locale.US, "%.1f", pick.primaryHeightFt)} ft swell • ${describeWind(pick.windMph)}"
                    },
                    fontSize = 13.sp,
                    color = SeaColors.TextSoft
                )

                if (activeTab == SpotType.SURF && pick.wetsuitTip != null) {
                    val tip = pick.wetsuitTip
                    Surface(
                        color = if (tip.warn) SeaColors.Gold.copy(alpha = 0.14f) else Color.White.copy(alpha = 0.08f),
                        shape = CircleShape,
                        border = BorderStroke(
                            1.dp,
                            if (tip.warn) SeaColors.Gold.copy(alpha = 0.45f) else SeaColors.TextSoft.copy(alpha = 0.2f)
                        )
                    ) {
                        Text(
                            text = tip.text,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = if (tip.warn) SeaColors.Gold else SeaColors.Text,
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
                        )
                    }
                } else if (activeTab == SpotType.SNORKEL) {
                    val rainText = if (pick.rain48hIn <= 0.001) {
                        "0.00 in 48h runoff • Water is ${pick.waterTempF.roundToInt()}°F."
                    } else {
                        "${String.format(Locale.US, "%.2f", pick.rain48hIn)} in 48h rainfall — reduced clarity."
                    }
                    Surface(
                        color = if (pick.rain48hIn >= 0.05) SeaColors.Gold.copy(alpha = 0.14f) else Color.White.copy(alpha = 0.08f),
                        shape = CircleShape,
                        border = BorderStroke(1.dp, SeaColors.TextSoft.copy(alpha = 0.2f))
                    ) {
                        Text(
                            text = rainText,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = if (pick.rain48hIn >= 0.05) SeaColors.Gold else SeaColors.Text,
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun RightNowCard(data: DashboardData) {
    val today = data.days.firstOrNull()?.day ?: return
    val nowHour = remember(today) {
        ZonedDateTime.now(ZoneId.of("America/Los_Angeles")).hour
    }
    val pt = today.hours.minByOrNull { abs(it.hour - nowHour) } ?: return
    val enc = pt.encinitas
    val lj = pt.laJolla

    val minT = today.hours.minOfOrNull { it.encinitas.tideFt } ?: enc.tideFt
    val maxT = today.hours.maxOfOrNull { it.encinitas.tideFt } ?: enc.tideFt
    val spanT = (maxT - minT).takeIf { it > 0.1 } ?: 1.0
    val tidePos = (enc.tideFt - minT) / spanT
    val tideLevel = when {
        tidePos >= 0.70 -> "High Tide"
        tidePos <= 0.30 -> "Low Tide"
        else -> "Mid Tide"
    }
    val ptIdx = today.hours.indexOf(pt)
    val delta = when {
        ptIdx in 0 until today.hours.lastIndex -> today.hours[ptIdx + 1].encinitas.tideFt - enc.tideFt
        ptIdx > 0 -> enc.tideFt - today.hours[ptIdx - 1].encinitas.tideFt
        else -> 0.0
    }
    val tideDir = when {
        delta > 0.12 -> "Rising ↑"
        delta < -0.12 -> "Falling ↓"
        else -> "Slack →"
    }
    val sky = ConditionsEngine.describeWeather(enc.weatherCode, enc.precipIn)

    Surface(
        color = SeaColors.Card,
        shape = RoundedCornerShape(14.dp),
        border = BorderStroke(1.dp, SeaColors.Border),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(5.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "Right Now (${ConditionsEngine.formatHour(pt.hour).uppercase()}) • $sky ${enc.airTempF.roundToInt()}°F",
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Bold,
                    color = SeaColors.Text
                )
                Text(
                    text = "H₂O ${enc.waterTempF.roundToInt()}°F",
                    fontFamily = FontFamily.Monospace,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Bold,
                    color = SeaColors.Gold
                )
            }
            Text(
                text = "🌊 $tideLevel (${String.format(Locale.US, "%.1f", enc.tideFt)} ft, $tideDir)  •  🏄 ${String.format(Locale.US, "%.1f", enc.waveFt)}ft @ ${enc.periodSec.roundToInt()}s  •  🤿 ${String.format(Locale.US, "%.1f", lj.swellFt)}ft",
                fontSize = 12.sp,
                color = SeaColors.TextSoft
            )
        }
    }
}

@Composable
private fun DaySummaryCard(summary: DaySummary, prefs: UserPrefs, activeTab: SpotType) {
    val day = summary.day
    val isToday = day.dayIndex == 0
    val isSurf = activeTab == SpotType.SURF
    var expanded by remember { mutableStateOf(false) }

    val blocks = if (isSurf) summary.surfBlocks else summary.snorkelBlocks
    val pick = blocks.filterNot { it.isPast }.maxByOrNull { it.rankScore }
        ?: blocks.maxByOrNull { it.rankScore }

    val daylight = remember(day) { day.hours.filter { it.hour in 6..18 } }
    val minH = daylight.minOfOrNull { if (isSurf) it.encinitas.waveFt else it.laJolla.swellFt } ?: 0.0
    val maxH = daylight.maxOfOrNull { if (isSurf) it.encinitas.waveFt else it.laJolla.swellFt } ?: 0.0

    val workHoursSurf = if (isSurf && !day.isWeekend) {
        daylight.filter { it.hour in prefs.workStartHour until prefs.workEndHour }
            .maxByOrNull { ConditionsEngine.scoreSurfHour(it.encinitas, prefs).second }
    } else null
    val workScore = workHoursSurf?.let { ConditionsEngine.scoreSurfHour(it.encinitas, prefs).second } ?: 0.0
    val showWorkNote = workHoursSurf != null && pick != null && workScore >= pick.rankScore + 8

    Surface(
        color = SeaColors.Card,
        shape = RoundedCornerShape(16.dp),
        border = BorderStroke(if (isToday) 1.5.dp else 1.dp, if (isToday) SeaColors.Coral else SeaColors.Border),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(
                        text = if (isToday) "Today" else day.shortDay,
                        fontWeight = FontWeight.ExtraBold,
                        fontSize = 17.sp,
                        color = SeaColors.Text
                    )
                    Text(
                        text = day.shortDate,
                        fontSize = 13.sp,
                        color = SeaColors.TextMuted
                    )
                }
                Surface(
                    color = Color.White.copy(alpha = 0.06f),
                    shape = CircleShape,
                    border = BorderStroke(1.dp, SeaColors.Border)
                ) {
                    Text(
                        text = (if (isSurf) "Waves " else "Swell ") + "${String.format(Locale.US, "%.1f", minH)}–${String.format(Locale.US, "%.1f", maxH)} ft",
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold,
                        color = SeaColors.Gold,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                    )
                }
            }

            if (pick != null) {
                HorizontalDivider(color = SeaColors.TextSoft.copy(alpha = 0.14f))
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(
                        text = if (isSurf) "SURF" else "SNORKEL",
                        fontSize = 10.sp,
                        fontWeight = FontWeight.ExtraBold,
                        color = SeaColors.Gold,
                        modifier = Modifier.width(58.dp).padding(top = 3.dp)
                    )
                    Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            val spotName = if (isSurf) "Moonlight" else "La Jolla Cove"
                            Text(
                                text = "$spotName · ${pick.timeRange}" + if (pick.isPast) " (Passed)" else "",
                                fontWeight = FontWeight.Bold,
                                fontSize = 14.sp,
                                color = if (pick.isPast) SeaColors.TextMuted else SeaColors.Text
                            )
                            ScorePill(pick.rating, pick.rankScore)
                        }
                        Text(
                            text = if (isSurf) {
                                "${String.format(Locale.US, "%.1f", pick.primaryHeightFt)} ft faces · ${pick.periodSec.roundToInt()}s period · ${describeWind(pick.windMph)} · ${pick.skyLabel} ${pick.airTempF.roundToInt()}°F"
                            } else {
                                "Vis: ${pick.visibilityLabel} · ${String.format(Locale.US, "%.1f", pick.primaryHeightFt)} ft swell · ${describeWind(pick.windMph)} · 48h rain ${String.format(Locale.US, "%.2f", pick.rain48hIn)} in"
                            },
                            fontSize = 12.sp,
                            color = SeaColors.TextSoft
                        )
                    }
                }
            }

            if (showWorkNote) {
                Text(
                    text = "Best waves are around ${ConditionsEngine.formatHour(workHoursSurf!!.hour)}, while you're at work — the pick above is your best window outside work hours.",
                    fontSize = 11.5.sp,
                    fontStyle = FontStyle.Italic,
                    color = SeaColors.TextMuted
                )
            }

            Text(
                text = if (expanded) "Hide details ▲" else "Tides, wind & waves by hour ▾",
                fontSize = 12.5.sp,
                fontWeight = FontWeight.Bold,
                color = SeaColors.Gold,
                modifier = Modifier
                    .clickable { expanded = !expanded }
                    .padding(vertical = 2.dp)
            )

            if (expanded) {
                HorizontalDivider(color = SeaColors.TextSoft.copy(alpha = 0.14f))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(3.dp)
                ) {
                    daylight.forEach { h ->
                        val isWork = !day.isWeekend && h.hour in prefs.workStartHour until prefs.workEndHour
                        val rating = if (isSurf) {
                            ConditionsEngine.scoreSurfHour(h.encinitas, prefs).first
                        } else {
                            ConditionsEngine.scoreSnorkelHour(h.laJolla, prefs).first
                        }
                        val color = when {
                            isWork -> SeaColors.Coral
                            rating == Rating.GO -> SeaColors.GoBg
                            rating == Rating.FAIR -> SeaColors.FairBg
                            else -> SeaColors.SkipBg
                        }
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .height(16.dp)
                                .clip(RoundedCornerShape(3.dp))
                                .background(color)
                        )
                    }
                }

                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    daylight.forEach { h ->
                        val call = if (isSurf) {
                            ConditionsEngine.scoreSurfHour(h.encinitas, prefs).first.label
                        } else {
                            ConditionsEngine.scoreSnorkelHour(h.laJolla, prefs).first.label
                        }
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(ConditionsEngine.formatHour(h.hour), fontFamily = FontFamily.Monospace, fontSize = 11.sp, color = SeaColors.TextSoft, modifier = Modifier.width(34.dp))
                            if (isSurf) {
                                Text("${String.format(Locale.US, "%.1f", h.encinitas.waveFt)}ft/${h.encinitas.periodSec.roundToInt()}s", fontFamily = FontFamily.Monospace, fontSize = 11.sp, color = SeaColors.Text)
                                Text("${h.encinitas.windMph.roundToInt()}m", fontFamily = FontFamily.Monospace, fontSize = 11.sp, color = SeaColors.TextSoft)
                                Text("${String.format(Locale.US, "%.1f", h.encinitas.tideFt)}ft", fontFamily = FontFamily.Monospace, fontSize = 11.sp, color = SeaColors.TextSoft)
                            } else {
                                Text("${String.format(Locale.US, "%.1f", h.laJolla.swellFt)}ft swell", fontFamily = FontFamily.Monospace, fontSize = 11.sp, color = SeaColors.Text)
                                Text("${h.laJolla.windMph.roundToInt()}m", fontFamily = FontFamily.Monospace, fontSize = 11.sp, color = SeaColors.TextSoft)
                                Text("${String.format(Locale.US, "%.2f", h.laJolla.rain48hIn)}in", fontFamily = FontFamily.Monospace, fontSize = 11.sp, color = SeaColors.TextSoft)
                            }
                            Text(call, fontFamily = FontFamily.Monospace, fontSize = 11.sp, fontWeight = FontWeight.Bold, color = SeaColors.Gold)
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun ScorePill(rating: Rating, score: Double) {
    val (bg, fg, label) = when (rating) {
        Rating.GO -> Triple(SeaColors.GoBg, SeaColors.GoText, "Great")
        Rating.FAIR -> Triple(SeaColors.FairBg, SeaColors.FairText, "Fair")
        Rating.SKIP -> Triple(SeaColors.SkipBg, SeaColors.SkipText, "Skip")
    }
    Surface(color = bg, shape = CircleShape) {
        Text(
            text = "$label · ${score.roundToInt().coerceIn(10, 99)}",
            fontSize = 11.sp,
            fontWeight = FontWeight.ExtraBold,
            color = fg,
            modifier = Modifier.padding(horizontal = 9.dp, vertical = 2.dp)
        )
    }
}

private fun describeWind(mph: Double): String = when {
    mph < 5.0 -> "glassy calm"
    mph < 9.0 -> "light breeze"
    mph < 14.0 -> "moderate wind"
    else -> "strong wind"
}

@Composable
private fun SettingsSheetContent(
    prefs: UserPrefs,
    onWorkStart: (Int) -> Unit,
    onWorkEnd: (Int) -> Unit,
    onWetsuit: (WetsuitType) -> Unit,
    onSurfWave: (Double) -> Unit,
    onSurfWind: (Int) -> Unit,
    onSnorkelSwell: (Double) -> Unit,
    onSnorkelWind: (Int) -> Unit,
    onNotifyEnabled: (Boolean) -> Unit,
    onNotifyDay: (Int) -> Unit,
    onNotifyHour: (Int) -> Unit,
    onNotifySurf: (Boolean) -> Unit,
    onNotifySnorkel: (Boolean) -> Unit,
    onSendTest: () -> Unit,
    onReset: () -> Unit,
    onClose: () -> Unit
) {
    val context = LocalContext.current
    val notifLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) onNotifyEnabled(true)
    }

    val ensureNotifPermissionAndRun: (() -> Unit) -> Unit = { action ->
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
            ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
        ) {
            notifLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
        } else {
            action()
        }
    }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 20.dp, vertical = 8.dp)
            .padding(bottom = 28.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text("Schedule, Wetsuit & Alerts", fontWeight = FontWeight.ExtraBold, fontSize = 18.sp, color = SeaColors.Text)
            TextButton(onClick = onReset) { Text("Reset", color = SeaColors.Gold) }
        }

        Text("Mon–Fri Work Hours (Blocked)", fontWeight = FontWeight.Bold, fontSize = 13.sp, color = SeaColors.Text)
        Row(horizontalArrangement = Arrangement.spacedBy(12.dp), modifier = Modifier.fillMaxWidth()) {
            Column(modifier = Modifier.weight(1f)) {
                Text("Start: ${ConditionsEngine.formatHour(prefs.workStartHour)}", fontSize = 12.sp, color = SeaColors.TextSoft)
                Slider(
                    value = prefs.workStartHour.toFloat(),
                    onValueChange = { onWorkStart(it.roundToInt()) },
                    valueRange = 6f..13f,
                    steps = 6
                )
            }
            Column(modifier = Modifier.weight(1f)) {
                Text("End: ${ConditionsEngine.formatHour(prefs.workEndHour)}", fontSize = 12.sp, color = SeaColors.TextSoft)
                Slider(
                    value = prefs.workEndHour.toFloat(),
                    onValueChange = { onWorkEnd(it.roundToInt()) },
                    valueRange = 11f..19f,
                    steps = 7
                )
            }
        }

        Text("Your Wetsuit", fontWeight = FontWeight.Bold, fontSize = 13.sp, color = SeaColors.Text)
        Row(
            modifier = Modifier.horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            WetsuitType.entries.forEach { suit ->
                FilterChip(
                    selected = suit == prefs.wetsuit,
                    onClick = { onWetsuit(suit) },
                    label = { Text(suit.label, fontSize = 12.sp) }
                )
            }
        }

        HorizontalDivider(color = SeaColors.Border)

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text("Weekly Planning Alerts", fontWeight = FontWeight.Bold, fontSize = 14.sp, color = SeaColors.Text)
                Text("Fires on your chosen day with upcoming GO days", fontSize = 11.sp, color = SeaColors.TextSoft)
            }
            Switch(
                checked = prefs.notifyEnabled,
                onCheckedChange = { checked ->
                    if (checked) ensureNotifPermissionAndRun { onNotifyEnabled(true) }
                    else onNotifyEnabled(false)
                }
            )
        }

        if (prefs.notifyEnabled) {
            val dayOptions = listOf(7 to "Sun", 1 to "Mon", 3 to "Wed", 5 to "Fri", 0 to "Daily")
            Row(
                modifier = Modifier.horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                dayOptions.forEach { (dow, label) ->
                    FilterChip(
                        selected = prefs.notifyDayOfWeek == dow,
                        onClick = { onNotifyDay(dow) },
                        label = { Text(label, fontSize = 12.sp) }
                    )
                }
            }

            Text("Alert Time: ${ConditionsEngine.formatHour(prefs.notifyHour)}", fontSize = 12.sp, fontWeight = FontWeight.SemiBold, color = SeaColors.Text)
            Slider(
                value = prefs.notifyHour.toFloat(),
                onValueChange = { onNotifyHour(it.roundToInt()) },
                valueRange = 6f..21f,
                steps = 14
            )

            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                FilterChip(
                    selected = prefs.notifySurf,
                    onClick = { onNotifySurf(!prefs.notifySurf) },
                    label = { Text("🏄 Surf Alerts", fontSize = 12.sp) }
                )
                FilterChip(
                    selected = prefs.notifySnorkel,
                    onClick = { onNotifySnorkel(!prefs.notifySnorkel) },
                    label = { Text("🤿 Snorkel Alerts", fontSize = 12.sp) }
                )
            }

            OutlinedButton(
                onClick = { ensureNotifPermissionAndRun { onSendTest() } },
                modifier = Modifier.fillMaxWidth()
            ) {
                Text("Send Test Alert Now", color = SeaColors.Gold)
            }
        }

        HorizontalDivider(color = SeaColors.Border)

        Text("Surf Max Wave (Go): ${String.format(Locale.US, "%.1f", prefs.surfMaxWaveFt)} ft", fontSize = 12.sp, fontWeight = FontWeight.SemiBold, color = SeaColors.Text)
        Slider(
            value = prefs.surfMaxWaveFt.toFloat(),
            onValueChange = { onSurfWave(((it * 2).roundToInt() / 2.0)) },
            valueRange = 1.5f..6.0f,
            steps = 8
        )

        Text("Surf Max Wind (Go): ${prefs.surfMaxWindMph} mph", fontSize = 12.sp, fontWeight = FontWeight.SemiBold, color = SeaColors.Text)
        Slider(
            value = prefs.surfMaxWindMph.toFloat(),
            onValueChange = { onSurfWind(it.roundToInt()) },
            valueRange = 5f..20f
        )

        Text("Snorkel Max Swell (Go): ${String.format(Locale.US, "%.1f", prefs.snorkelMaxSwellFt)} ft", fontSize = 12.sp, fontWeight = FontWeight.SemiBold, color = SeaColors.Text)
        Slider(
            value = prefs.snorkelMaxSwellFt.toFloat(),
            onValueChange = { onSnorkelSwell(((it * 2).roundToInt() / 2.0)) },
            valueRange = 1.0f..4.0f,
            steps = 5
        )

        Text("Snorkel Max Wind (Go): ${prefs.snorkelMaxWindMph} mph", fontSize = 12.sp, fontWeight = FontWeight.SemiBold, color = SeaColors.Text)
        Slider(
            value = prefs.snorkelMaxWindMph.toFloat(),
            onValueChange = { onSnorkelWind(it.roundToInt()) },
            valueRange = 4f..16f
        )

        Button(
            onClick = onClose,
            modifier = Modifier.fillMaxWidth(),
            colors = ButtonDefaults.buttonColors(containerColor = SeaColors.Gold, contentColor = SeaColors.GoldDark)
        ) {
            Text("Done", fontWeight = FontWeight.Bold)
        }
    }
}

private data class WaterDrop(val xFrac: Float, val yFrac: Float, val radiusDp: Float, val speed: Float)

@Composable
private fun WaveCrashOverlay(triggerKey: Int) {
    val progress = remember { Animatable(0f) }
    var visible by remember { mutableStateOf(false) }

    val drops = remember {
        listOf(
            WaterDrop(0.14f, 0.28f, 5.5f, 0.08f),
            WaterDrop(0.28f, 0.42f, 8.0f, 0.12f),
            WaterDrop(0.45f, 0.22f, 4.5f, 0.07f),
            WaterDrop(0.62f, 0.36f, 9.0f, 0.14f),
            WaterDrop(0.79f, 0.26f, 6.0f, 0.09f),
            WaterDrop(0.88f, 0.48f, 7.5f, 0.11f),
            WaterDrop(0.21f, 0.62f, 6.5f, 0.10f),
            WaterDrop(0.38f, 0.54f, 5.0f, 0.08f),
            WaterDrop(0.55f, 0.68f, 8.5f, 0.13f),
            WaterDrop(0.73f, 0.58f, 5.5f, 0.09f),
            WaterDrop(0.11f, 0.78f, 7.0f, 0.10f),
            WaterDrop(0.48f, 0.82f, 6.0f, 0.09f)
        )
    }

    LaunchedEffect(triggerKey) {
        visible = true
        progress.snapTo(0f)
        progress.animateTo(
            targetValue = 1f,
            animationSpec = tween(durationMillis = 1200, easing = FastOutSlowInEasing)
        )
        visible = false
    }

    if (!visible) return

    Canvas(modifier = Modifier.fillMaxSize()) {
        val p = progress.value
        val w = size.width
        val h = size.height

        if (p < 0.65f) {
            val waveT = (p / 0.65f)
            val crestY = if (waveT < 0.5f) {
                h - (waveT * 2f) * (h * 0.75f)
            } else {
                (h * 0.25f) + ((waveT - 0.5f) * 2f) * (h * 0.85f)
            }
            val alpha = (1f - waveT).coerceIn(0f, 0.72f)

            val wavePath = Path().apply {
                moveTo(0f, h)
                lineTo(0f, crestY + 40f)
                cubicTo(w * 0.25f, crestY - 70f, w * 0.60f, crestY + 55f, w, crestY - 25f)
                lineTo(w, h)
                close()
            }
            drawPath(wavePath, color = SeaColors.Border.copy(alpha = alpha * 0.7f))

            val foamPath = Path().apply {
                moveTo(0f, crestY + 40f)
                cubicTo(w * 0.25f, crestY - 70f, w * 0.60f, crestY + 55f, w, crestY - 25f)
            }
            drawPath(
                foamPath,
                color = SeaColors.Text.copy(alpha = alpha),
                style = Stroke(width = 14f, cap = StrokeCap.Round)
            )
        }

        if (p > 0.22f) {
            val dropT = ((p - 0.22f) / 0.78f).coerceIn(0f, 1f)
            val dropAlpha = (1f - dropT * dropT).coerceIn(0f, 0.85f)
            drops.forEach { d ->
                val cx = d.xFrac * w
                val cy = d.yFrac * h + (dropT * d.speed * h)
                val r = d.radiusDp.dp.toPx()
                drawCircle(color = SeaColors.TextSoft.copy(alpha = dropAlpha * 0.24f), radius = r, center = Offset(cx, cy))
                drawCircle(color = Color.White.copy(alpha = dropAlpha * 0.7f), radius = r, center = Offset(cx, cy), style = Stroke(width = 2.2f))
                drawCircle(color = Color.White.copy(alpha = dropAlpha * 0.9f), radius = r * 0.28f, center = Offset(cx - r * 0.3f, cy - r * 0.3f))
            }
        }
    }
}
