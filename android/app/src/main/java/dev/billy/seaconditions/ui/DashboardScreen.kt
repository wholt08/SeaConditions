package dev.billy.seaconditions.ui

import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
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
import androidx.compose.ui.platform.LocalContext
import androidx.core.content.ContextCompat
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import dev.billy.seaconditions.data.*
import dev.billy.seaconditions.domain.ConditionsEngine
import kotlinx.coroutines.launch
import java.util.Locale
import kotlin.math.roundToInt

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DashboardScreen(vm: SeaConditionsViewModel) {
    val state by vm.uiState.collectAsState()
    val listState = rememberLazyListState()
    val scope = rememberCoroutineScope()
    var showSettings by remember { mutableStateOf(false) }
    var waveTrigger by remember { mutableIntStateOf(1) }

    val scrollToDay: (Int) -> Unit = { dayIdx ->
        scope.launch {
            // Header items take indices 0..4; day cards start at index 5
            listState.animateScrollToItem(index = 5 + dayIdx)
        }
    }

    Box(modifier = Modifier.fillMaxSize()) {
    Scaffold(
        containerColor = SeaColors.Sand,
        topBar = {
            TopAppBar(
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = SeaColors.Sand,
                    titleContentColor = SeaColors.Ink
                ),
                title = {
                    Column {
                        Text(
                            text = "NORTH COUNTY & LA JOLLA",
                            fontFamily = FontFamily.Monospace,
                            fontSize = 10.sp,
                            fontWeight = FontWeight.Bold,
                            color = SeaColors.Ocean,
                            letterSpacing = 1.sp
                        )
                        Text(
                            text = "SeaConditions",
                            fontWeight = FontWeight.ExtraBold,
                            fontSize = 22.sp
                        )
                    }
                },
                actions = {
                    if (state.lastUpdated != null) {
                        Surface(
                            shape = CircleShape,
                            color = SeaColors.Paper,
                            border = BorderStroke(1.dp, SeaColors.Ink),
                            modifier = Modifier.padding(end = 6.dp)
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier.padding(horizontal = 9.dp, vertical = 4.dp)
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(7.dp)
                                        .clip(CircleShape)
                                        .background(if (state.error != null) SeaColors.Coral else SeaColors.Kelp)
                                )
                                Spacer(Modifier.width(5.dp))
                                Text(
                                    text = state.lastUpdated ?: "",
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    color = SeaColors.Ink
                                )
                            }
                        }
                    }
                    IconButton(onClick = { showSettings = true }) {
                        Icon(Icons.Rounded.Tune, contentDescription = "Schedule & Settings", tint = SeaColors.Ink)
                    }
                    IconButton(onClick = {
                        waveTrigger++
                        vm.refresh()
                    }) {
                        Icon(Icons.Rounded.Refresh, contentDescription = "Refresh", tint = SeaColors.Ink)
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
                    CircularProgressIndicator(color = SeaColors.Ocean)
                    Spacer(Modifier.height(12.dp))
                    Text("Fetching 7-day swell, wind & tide data...", color = SeaColors.InkSoft, fontSize = 14.sp)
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
                // 0: Error or Schedule Summary Pill
                item {
                    if (state.error != null) {
                        Surface(
                            color = Color(0xFFFDE8E4),
                            shape = RoundedCornerShape(12.dp),
                            border = BorderStroke(1.5.dp, SeaColors.Coral),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                modifier = Modifier.padding(12.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text(
                                    text = state.error ?: "API error",
                                    color = Color(0xFF7D1D0C),
                                    fontSize = 13.sp,
                                    modifier = Modifier.weight(1f)
                                )
                                TextButton(onClick = { vm.refresh() }) {
                                    Text("Retry", fontWeight = FontWeight.Bold)
                                }
                            }
                        }
                    } else {
                        state.data?.let { data ->
                            CurrentConditionsCard(data = data, prefs = state.prefs)
                        }
                    }
                }

                // 1: Suggested Best Time to Go Out
                item {
                    state.data?.let { data ->
                        SuggestedBestCard(data = data, onSelectDay = scrollToDay)
                    }
                }

                // 2: At-a-Glance Week Planner
                item {
                    state.data?.let { data ->
                        SectionTitle(
                            title = "At-a-Glance Week",
                            subtitle = "Tap any day to jump to its tide chart"
                        )
                        Spacer(Modifier.height(8.dp))
                        WeekGlanceStrip(days = data.days, onSelectDay = scrollToDay)
                    }
                }

                // 2: Best Upcoming Sessions
                item {
                    state.data?.let { data ->
                        SectionTitle(
                            title = "Best Upcoming Sessions",
                            subtitle = "Top 3 windows per spot • Days 3–7 badged"
                        )
                        Spacer(Modifier.height(8.dp))
                        BestWindowsSection(data = data, onSelectDay = scrollToDay)
                    }
                }

                // 3: 7-Day Field Log Header + Spot Filter Tabs
                item {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        SectionTitle(
                            title = "7-Day Field Log",
                            subtitle = "Shaded = Work hours"
                        )
                    }
                    Spacer(Modifier.height(8.dp))
                    SpotFilterRow(
                        selected = state.spotFilter,
                        onSelect = vm::setSpotFilter
                    )
                }

                // 4+: Day Cards
                val days = state.data?.days.orEmpty()
                items(days, key = { it.day.date.toString() }) { summary ->
                    DayLogCard(
                        summary = summary,
                        prefs = state.prefs,
                        filter = state.spotFilter
                    )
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
            containerColor = SeaColors.Paper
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
private fun SectionTitle(title: String, subtitle: String) {
    Column {
        Text(title, fontWeight = FontWeight.ExtraBold, fontSize = 18.sp, color = SeaColors.Ink)
        Text(subtitle, fontSize = 12.sp, color = SeaColors.InkSoft)
    }
}

@Composable
private fun SuggestedBestCard(data: DashboardData, onSelectDay: (Int) -> Unit) {
    val bestSurf = data.topSurf.firstOrNull()
    val bestSnorkel = data.topSnorkel.firstOrNull()
    val overall = listOfNotNull(bestSurf, bestSnorkel)
        .maxWithOrNull(compareBy<EvaluatedBlock> { it.rating.weight }.thenBy { it.rankScore })
        ?: return

    val isGo = overall.rating == Rating.GO
    val bg = if (isGo) SeaColors.KelpBg else if (overall.rating == Rating.FAIR) SeaColors.AmberBg else SeaColors.Paper
    val borderColor = if (isGo) SeaColors.Kelp else SeaColors.Ink
    val actionLabel = if (overall.spotType == SpotType.SURF) "🏄 Best Time to Surf" else "🤿 Best Time to Snorkel"
    val windowText = if (overall.bestSubRange.isNotEmpty()) "${overall.block.name} (${overall.bestSubRange})" else "${overall.block.name} (${overall.timeRange})"

    Surface(
        color = bg,
        shape = RoundedCornerShape(14.dp),
        border = BorderStroke(2.dp, borderColor),
        modifier = Modifier
            .fillMaxWidth()
            .clickable { onSelectDay(overall.day.dayIndex) }
    ) {
        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "SUGGESTED NEXT SESSION • ${actionLabel.uppercase()}",
                    fontFamily = FontFamily.Monospace,
                    fontSize = 10.sp,
                    fontWeight = FontWeight.Bold,
                    color = if (isGo) SeaColors.KelpText else SeaColors.InkSoft
                )
                RatingStamp(overall.rating)
            }
            Text(
                text = "${overall.day.label} — $windowText",
                fontWeight = FontWeight.ExtraBold,
                fontSize = 17.sp,
                color = SeaColors.Ink
            )
            val detail = if (overall.spotType == SpotType.SURF) {
                "Encinitas: ${String.format(Locale.US, "%.1f", overall.primaryHeightFt)}ft @ ${overall.periodSec.roundToInt()}s • ${overall.windMph.roundToInt()}mph wind • ${overall.tideTrend} • ${overall.skyLabel} ${overall.airTempF.roundToInt()}°F"
            } else {
                "La Jolla: ${String.format(Locale.US, "%.1f", overall.primaryHeightFt)}ft swell • ${overall.windMph.roundToInt()}mph wind • Vis: ${overall.visibilityLabel} • ${overall.tideTrend}"
            }
            Text(detail, fontSize = 12.sp, color = SeaColors.InkSoft)
        }
    }
}

@Composable
private fun CurrentConditionsCard(data: DashboardData, prefs: UserPrefs) {
    val today = data.days.firstOrNull()?.day ?: return
    val nowHour = remember(today) {
        java.time.ZonedDateTime.now(java.time.ZoneId.of("America/Los_Angeles")).hour
    }
    val pt = today.hours.minByOrNull { kotlin.math.abs(it.hour - nowHour) } ?: return
    val enc = pt.encinitas
    val lj = pt.laJolla
    val surfRating = ConditionsEngine.scoreSurfHour(enc, prefs).first
    val snorkelRating = ConditionsEngine.scoreSnorkelHour(lj, prefs).first
    val sky = ConditionsEngine.describeWeather(enc.weatherCode, enc.precipIn)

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

    Surface(
        color = SeaColors.Paper,
        shape = RoundedCornerShape(14.dp),
        border = BorderStroke(1.5.dp, SeaColors.Ink),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "RIGHT NOW (${ConditionsEngine.formatHour(pt.hour).uppercase()}) • $sky ${enc.airTempF.roundToInt()}°F",
                    fontFamily = FontFamily.Monospace,
                    fontSize = 10.5.sp,
                    fontWeight = FontWeight.Bold,
                    color = SeaColors.Ocean
                )
                Text(
                    text = "H₂O ${enc.waterTempF.roundToInt()}°F",
                    fontFamily = FontFamily.Monospace,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Bold,
                    color = SeaColors.Ink
                )
            }
            Text(
                text = "🌊 $tideLevel (${String.format(Locale.US, "%.1f", enc.tideFt)} ft) • $tideDir",
                fontFamily = FontFamily.Monospace,
                fontSize = 11.sp,
                fontWeight = FontWeight.SemiBold,
                color = SeaColors.InkSoft
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Surface(
                    color = SeaColors.Sand,
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    Column(modifier = Modifier.padding(9.dp), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text("🏄 Encinitas", fontWeight = FontWeight.Bold, fontSize = 12.sp)
                            RatingStamp(surfRating)
                        }
                        Text(
                            text = "${String.format(Locale.US, "%.1f", enc.waveFt)}ft @ ${enc.periodSec.roundToInt()}s • ${enc.windMph.roundToInt()}mph",
                            fontFamily = FontFamily.Monospace,
                            fontSize = 11.sp,
                            color = SeaColors.InkSoft
                        )
                    }
                }

                Surface(
                    color = SeaColors.Sand,
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    Column(modifier = Modifier.padding(9.dp), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text("🤿 La Jolla", fontWeight = FontWeight.Bold, fontSize = 12.sp)
                            RatingStamp(snorkelRating)
                        }
                        Text(
                            text = "${String.format(Locale.US, "%.1f", lj.swellFt)}ft swell • ${lj.windMph.roundToInt()}mph",
                            fontFamily = FontFamily.Monospace,
                            fontSize = 11.sp,
                            color = SeaColors.InkSoft
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun WeekGlanceStrip(days: List<DaySummary>, onSelectDay: (Int) -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .horizontalScroll(rememberScrollState()),
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        days.forEach { ds ->
            val isAhead = ds.day.dayIndex >= 2
            Surface(
                color = if (isAhead) SeaColors.AheadTint else SeaColors.Paper,
                shape = RoundedCornerShape(12.dp),
                border = BorderStroke(1.5.dp, SeaColors.Ink),
                modifier = Modifier
                    .width(106.dp)
                    .clickable { onSelectDay(ds.day.dayIndex) }
            ) {
                Column(modifier = Modifier.padding(8.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = if (ds.day.dayIndex == 0) "Today" else ds.day.shortDay,
                            fontWeight = FontWeight.Bold,
                            fontSize = 12.sp
                        )
                        Text(
                            text = ds.day.shortDate,
                            fontFamily = FontFamily.Monospace,
                            fontSize = 11.sp,
                            color = SeaColors.InkSoft
                        )
                    }
                    Spacer(Modifier.height(6.dp))
                    Text("🏄 Surf", fontSize = 10.sp, fontWeight = FontWeight.SemiBold, color = SeaColors.InkSoft)
                    Spacer(Modifier.height(3.dp))
                    ds.surfBlocks.forEach { b ->
                        GlanceChip(b.block.shortName, "${String.format(Locale.US, "%.1f", b.primaryHeightFt)}ft", b.rating)
                        Spacer(Modifier.height(3.dp))
                    }
                    Spacer(Modifier.height(4.dp))
                    Text("🤿 Snorkel", fontSize = 10.sp, fontWeight = FontWeight.SemiBold, color = SeaColors.InkSoft)
                    Spacer(Modifier.height(3.dp))
                    ds.snorkelBlocks.forEach { b ->
                        GlanceChip(b.block.shortName, "${String.format(Locale.US, "%.1f", b.primaryHeightFt)}ft", b.rating)
                        Spacer(Modifier.height(3.dp))
                    }
                }
            }
        }
    }
}

@Composable
private fun GlanceChip(label: String, stat: String, rating: Rating) {
    val (bg, border, fg) = when (rating) {
        Rating.GO -> Triple(SeaColors.KelpBg, SeaColors.Kelp, SeaColors.KelpText)
        Rating.FAIR -> Triple(SeaColors.AmberBg, SeaColors.Amber, SeaColors.AmberText)
        Rating.SKIP -> Triple(SeaColors.SkipBg, SeaColors.Ink.copy(alpha = 0.15f), SeaColors.InkMuted)
    }
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(6.dp))
            .background(bg)
            .border(1.dp, border, RoundedCornerShape(6.dp))
            .padding(horizontal = 6.dp, vertical = 3.dp),
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Text(label, fontSize = 10.sp, fontWeight = FontWeight.Bold, color = fg)
        Text(stat, fontFamily = FontFamily.Monospace, fontSize = 10.sp, color = fg)
    }
}

@Composable
private fun BestWindowsSection(data: DashboardData, onSelectDay: (Int) -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Text("🏄 Encinitas Surf", fontWeight = FontWeight.Bold, fontSize = 14.sp, color = SeaColors.Ocean)
        data.topSurf.forEachIndexed { idx, item ->
            SessionTicket(rank = idx + 1, item = item, onClick = { onSelectDay(item.day.dayIndex) })
        }
        Spacer(Modifier.height(4.dp))
        Text("🤿 La Jolla Snorkel", fontWeight = FontWeight.Bold, fontSize = 14.sp, color = SeaColors.Kelp)
        data.topSnorkel.forEachIndexed { idx, item ->
            SessionTicket(rank = idx + 1, item = item, onClick = { onSelectDay(item.day.dayIndex) })
        }
    }
}

@Composable
private fun SessionTicket(rank: Int, item: EvaluatedBlock, onClick: () -> Unit) {
    Surface(
        color = if (item.planAhead) SeaColors.AheadTint else SeaColors.Paper,
        shape = RoundedCornerShape(12.dp),
        border = BorderStroke(1.5.dp, SeaColors.Ink),
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
    ) {
        Row(
            modifier = Modifier.padding(12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(30.dp)
                    .clip(CircleShape)
                    .background(SeaColors.Sand)
                    .border(1.5.dp, SeaColors.Ink, CircleShape),
                contentAlignment = Alignment.Center
            ) {
                Text("$rank", fontWeight = FontWeight.ExtraBold, fontSize = 13.sp)
            }

            Column(modifier = Modifier.weight(1f)) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(
                        text = "${item.day.label} • ${item.block.name} (${item.timeRange})",
                        fontWeight = FontWeight.Bold,
                        fontSize = 13.sp
                    )
                    if (item.planAhead) {
                        Surface(
                            color = SeaColors.KelpBg,
                            shape = RoundedCornerShape(4.dp),
                            border = BorderStroke(1.dp, SeaColors.Kelp)
                        ) {
                            Text(
                                text = "Day ${item.day.dayIndex + 1}",
                                fontFamily = FontFamily.Monospace,
                                fontSize = 9.sp,
                                fontWeight = FontWeight.Bold,
                                color = SeaColors.KelpText,
                                modifier = Modifier.padding(horizontal = 5.dp, vertical = 1.dp)
                            )
                        }
                    }
                }
                val summary = if (item.spotType == SpotType.SURF) {
                    "${String.format(Locale.US, "%.1f", item.primaryHeightFt)}ft @ ${item.periodSec.roundToInt()}s • ${item.windMph.roundToInt()}mph • ${item.skyLabel} ${item.airTempF.roundToInt()}°F (H₂O ${item.waterTempF.roundToInt()}°F)"
                } else {
                    "${String.format(Locale.US, "%.1f", item.primaryHeightFt)}ft swell • ${item.windMph.roundToInt()}mph • Vis: ${item.visibilityLabel} • ${item.skyLabel}"
                }
                Text(summary, fontSize = 11.sp, color = SeaColors.InkSoft)
            }

            RatingStamp(item.rating)
        }
    }
}

@Composable
private fun RatingStamp(rating: Rating) {
    val (bg, border, fg) = when (rating) {
        Rating.GO -> Triple(SeaColors.KelpBg, SeaColors.Kelp, SeaColors.KelpText)
        Rating.FAIR -> Triple(SeaColors.AmberBg, SeaColors.Amber, SeaColors.AmberText)
        Rating.SKIP -> Triple(SeaColors.SkipBg, SeaColors.Ink.copy(alpha = 0.25f), SeaColors.InkMuted)
    }
    Surface(
        color = bg,
        shape = RoundedCornerShape(7.dp),
        border = BorderStroke(1.5.dp, border)
    ) {
        Text(
            text = rating.label,
            fontFamily = FontFamily.Monospace,
            fontWeight = FontWeight.Bold,
            fontSize = 11.sp,
            color = fg,
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
        )
    }
}

@Composable
private fun SpotFilterRow(selected: SpotFilter, onSelect: (SpotFilter) -> Unit) {
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        SpotFilter.entries.forEach { filter ->
            val active = filter == selected
            Surface(
                color = if (active) SeaColors.Ink else SeaColors.Paper,
                shape = RoundedCornerShape(9.dp),
                border = BorderStroke(1.5.dp, SeaColors.Ink),
                modifier = Modifier.clickable { onSelect(filter) }
            ) {
                Text(
                    text = filter.label,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Bold,
                    color = if (active) SeaColors.Paper else SeaColors.Ink,
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
                )
            }
        }
    }
}

@Composable
private fun DayLogCard(summary: DaySummary, prefs: UserPrefs, filter: SpotFilter) {
    val day = summary.day
    var showHourly by remember { mutableStateOf(false) }

    Surface(
        color = SeaColors.Paper,
        shape = RoundedCornerShape(14.dp),
        border = BorderStroke(1.5.dp, SeaColors.Ink),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(day.label, fontWeight = FontWeight.ExtraBold, fontSize = 16.sp)
                val pill = when {
                    day.dayIndex == 0 -> "Today"
                    day.isWeekend -> "Weekend"
                    day.dayIndex >= 2 -> "Day ${day.dayIndex + 1} • Ahead"
                    else -> "Day ${day.dayIndex + 1}"
                }
                Surface(
                    color = SeaColors.Sand,
                    shape = CircleShape,
                    border = BorderStroke(1.dp, SeaColors.Ink.copy(alpha = 0.2f))
                ) {
                    Text(
                        text = pill,
                        fontFamily = FontFamily.Monospace,
                        fontSize = 10.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = SeaColors.InkSoft,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                    )
                }
            }

            // Daylight Wave & Tide Chart with shaded work hours
            DaylightTideChart(day = day, prefs = prefs)

            if (filter == SpotFilter.BOTH || filter == SpotFilter.SURF) {
                Text(
                    text = "🏄 ENCINITAS SURF",
                    fontFamily = FontFamily.Monospace,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Bold,
                    color = SeaColors.Ocean
                )
                summary.surfBlocks.forEach { b -> BlockDetailCard(b) }
            }

            if (filter == SpotFilter.BOTH || filter == SpotFilter.SNORKEL) {
                Text(
                    text = "🤿 LA JOLLA SNORKEL",
                    fontFamily = FontFamily.Monospace,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Bold,
                    color = SeaColors.Kelp
                )
                summary.snorkelBlocks.forEach { b -> BlockDetailCard(b) }
            }

            Text(
                text = if (showHourly) "Hide hourly breakdown" else "Show hourly breakdown",
                fontFamily = FontFamily.Monospace,
                fontSize = 11.sp,
                fontWeight = FontWeight.SemiBold,
                color = SeaColors.Ocean,
                modifier = Modifier
                    .clickable { showHourly = !showHourly }
                    .padding(vertical = 2.dp)
            )

            if (showHourly) {
                val daylight = day.hours.filter { it.hour in 6..18 }
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(SeaColors.Sand, RoundedCornerShape(8.dp))
                        .padding(8.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    daylight.forEach { h ->
                        val sf = ConditionsEngine.scoreSurfHour(h.encinitas, prefs).first.label
                        val sn = ConditionsEngine.scoreSnorkelHour(h.laJolla, prefs).first.label
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(ConditionsEngine.formatHour(h.hour), fontFamily = FontFamily.Monospace, fontSize = 11.sp, modifier = Modifier.width(34.dp))
                            Text("${String.format(Locale.US, "%.1f", h.encinitas.waveFt)}ft/${h.encinitas.periodSec.roundToInt()}s", fontFamily = FontFamily.Monospace, fontSize = 11.sp)
                            Text("${h.encinitas.windMph.roundToInt()}m", fontFamily = FontFamily.Monospace, fontSize = 11.sp)
                            Text("${h.encinitas.airTempF.roundToInt()}°/${h.encinitas.waterTempF.roundToInt()}°", fontFamily = FontFamily.Monospace, fontSize = 11.sp)
                            Text("S:$sf", fontFamily = FontFamily.Monospace, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                            Text("Sn:$sn", fontFamily = FontFamily.Monospace, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun DaylightTideChart(day: DayForecast, prefs: UserPrefs) {
    val daylight = remember(day) { day.hours.filter { it.hour in 6..18 } }
    if (daylight.isEmpty()) return

    val minT = daylight.minOf { it.encinitas.tideFt }
    val maxT = daylight.maxOf { it.encinitas.tideFt }
    val spanT = (maxT - minT).takeIf { it > 0.01 } ?: 1.0
    val maxW = maxOf(4.0, daylight.maxOf { it.encinitas.waveFt })

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .background(SeaColors.Sand, RoundedCornerShape(10.dp))
            .border(1.dp, SeaColors.Ink.copy(alpha = 0.15f), RoundedCornerShape(10.dp))
            .padding(horizontal = 10.dp, vertical = 8.dp)
    ) {
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Text(
                text = "6 AM – 7 PM Wave & Tide" + if (!day.isWeekend) " (Shaded = Work)" else "",
                fontSize = 10.sp,
                fontWeight = FontWeight.SemiBold,
                color = SeaColors.InkSoft
            )
            Text(
                text = "${String.format(Locale.US, "%.1f", minT)}–${String.format(Locale.US, "%.1f", maxT)} ft",
                fontFamily = FontFamily.Monospace,
                fontSize = 10.sp,
                color = SeaColors.InkSoft
            )
        }
        Spacer(Modifier.height(4.dp))
        Canvas(
            modifier = Modifier
                .fillMaxWidth()
                .height(48.dp)
        ) {
            val w = size.width
            val h = size.height

            if (!day.isWeekend) {
                val x1 = ((prefs.workStartHour - 6) / 13f) * w
                val x2 = ((prefs.workEndHour - 6) / 13f) * w
                drawRect(
                    color = SeaColors.Ink.copy(alpha = 0.10f),
                    topLeft = Offset(x1, 0f),
                    size = Size((x2 - x1).coerceAtLeast(0f), h)
                )
            }

            val barSlot = w / daylight.size
            daylight.forEachIndexed { idx, pt ->
                val bh = ((pt.encinitas.waveFt / maxW).toFloat() * (h - 8f)).coerceAtLeast(3f)
                drawRoundRect(
                    color = SeaColors.Ocean.copy(alpha = 0.24f),
                    topLeft = Offset(idx * barSlot, h - bh),
                    size = Size((barSlot - 4f).coerceAtLeast(2f), bh),
                    cornerRadius = CornerRadius(4f, 4f)
                )
            }

            val path = Path()
            daylight.forEachIndexed { idx, pt ->
                val x = (idx.toFloat() / (daylight.size - 1).coerceAtLeast(1)) * w
                val y = h - 6f - (((pt.encinitas.tideFt - minT) / spanT).toFloat() * (h - 14f))
                if (idx == 0) path.moveTo(x, y) else path.lineTo(x, y)
            }
            drawPath(
                path = path,
                color = SeaColors.Kelp,
                style = Stroke(width = 4.5f, cap = StrokeCap.Round, join = StrokeJoin.Round)
            )
        }
    }
}

@Composable
private fun BlockDetailCard(b: EvaluatedBlock) {
    val accent = when (b.rating) {
        Rating.GO -> SeaColors.Kelp
        Rating.FAIR -> SeaColors.Amber
        Rating.SKIP -> Color(0xFFCBD5E1)
    }
    Surface(
        color = Color.White,
        shape = RoundedCornerShape(10.dp),
        border = BorderStroke(1.dp, SeaColors.Ink.copy(alpha = 0.16f)),
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(modifier = Modifier.height(IntrinsicSize.Min)) {
            Box(
                modifier = Modifier
                    .width(4.dp)
                    .fillMaxHeight()
                    .background(accent)
            )
            Column(
                modifier = Modifier
                    .padding(10.dp)
                    .weight(1f),
                verticalArrangement = Arrangement.spacedBy(5.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "${b.block.name}  ${b.timeRange}" + if (b.isPast) " (Passed)" else "",
                        fontWeight = FontWeight.Bold,
                        fontSize = 13.sp,
                        color = if (b.isPast) SeaColors.InkMuted else SeaColors.Ink
                    )
                    RatingStamp(b.rating)
                }

                val metrics = if (b.spotType == SpotType.SURF) {
                    "Wave ${String.format(Locale.US, "%.1f", b.primaryHeightFt)}ft • ${b.periodSec.roundToInt()}s • Wind ${b.windMph.roundToInt()}mph • ${b.tideTrend} • Air ${b.airTempF.roundToInt()}°F ${b.skyLabel} • H₂O ${b.waterTempF.roundToInt()}°F"
                } else {
                    "Swell ${String.format(Locale.US, "%.1f", b.primaryHeightFt)}ft • 48h Rain ${String.format(Locale.US, "%.2f", b.rain48hIn)}in • Wind ${b.windMph.roundToInt()}mph • ${b.tideTrend} • Vis: ${b.visibilityLabel} • H₂O ${b.waterTempF.roundToInt()}°F"
                }
                Text(metrics, fontSize = 11.5.sp, color = SeaColors.InkSoft)

                if (b.rainy || b.wetsuitTip?.warn == true) {
                    val tipText = buildString {
                        if (b.rainy) append("🌧️ Rain expected during this window (watch for runoff). ")
                        if (b.wetsuitTip?.warn == true) append(b.wetsuitTip.text)
                    }
                    Surface(
                        color = SeaColors.AmberBg,
                        shape = RoundedCornerShape(6.dp)
                    ) {
                        Text(
                            text = tipText,
                            fontSize = 11.sp,
                            color = SeaColors.AmberText,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 5.dp)
                        )
                    }
                }
            }
        }
    }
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
            Text("Schedule, Wetsuit & Alerts", fontWeight = FontWeight.ExtraBold, fontSize = 18.sp)
            TextButton(onClick = onReset) { Text("Reset") }
        }

        Text("Mon–Fri Work Hours (Blocked)", fontWeight = FontWeight.Bold, fontSize = 13.sp)
        Row(horizontalArrangement = Arrangement.spacedBy(12.dp), modifier = Modifier.fillMaxWidth()) {
            Column(modifier = Modifier.weight(1f)) {
                Text("Start: ${ConditionsEngine.formatHour(prefs.workStartHour)}", fontSize = 12.sp, color = SeaColors.InkSoft)
                Slider(
                    value = prefs.workStartHour.toFloat(),
                    onValueChange = { onWorkStart(it.roundToInt()) },
                    valueRange = 6f..13f,
                    steps = 6
                )
            }
            Column(modifier = Modifier.weight(1f)) {
                Text("End: ${ConditionsEngine.formatHour(prefs.workEndHour)}", fontSize = 12.sp, color = SeaColors.InkSoft)
                Slider(
                    value = prefs.workEndHour.toFloat(),
                    onValueChange = { onWorkEnd(it.roundToInt()) },
                    valueRange = 11f..19f,
                    steps = 7
                )
            }
        }

        Text("Your Wetsuit", fontWeight = FontWeight.Bold, fontSize = 13.sp)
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

        HorizontalDivider(color = SeaColors.Ink.copy(alpha = 0.12f))

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text("Weekly Planning Alerts", fontWeight = FontWeight.Bold, fontSize = 14.sp)
                Text("Fires on your chosen day with upcoming GO days", fontSize = 11.sp, color = SeaColors.InkSoft)
            }
            Switch(
                checked = prefs.notifyEnabled,
                onCheckedChange = { checked ->
                    if (checked) {
                        ensureNotifPermissionAndRun { onNotifyEnabled(true) }
                    } else {
                        onNotifyEnabled(false)
                    }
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

            Text("Alert Time: ${ConditionsEngine.formatHour(prefs.notifyHour)}", fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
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
                Text("Send Test Alert Now")
            }
        }

        HorizontalDivider(color = SeaColors.Ink.copy(alpha = 0.12f))

        Text("Surf Max Wave (Go): ${String.format(Locale.US, "%.1f", prefs.surfMaxWaveFt)} ft", fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
        Slider(
            value = prefs.surfMaxWaveFt.toFloat(),
            onValueChange = { onSurfWave(((it * 2).roundToInt() / 2.0)) },
            valueRange = 1.5f..6.0f,
            steps = 8
        )

        Text("Surf Max Wind (Go): ${prefs.surfMaxWindMph} mph", fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
        Slider(
            value = prefs.surfMaxWindMph.toFloat(),
            onValueChange = { onSurfWind(it.roundToInt()) },
            valueRange = 5f..20f
        )

        Text("Snorkel Max Swell (Go): ${String.format(Locale.US, "%.1f", prefs.snorkelMaxSwellFt)} ft", fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
        Slider(
            value = prefs.snorkelMaxSwellFt.toFloat(),
            onValueChange = { onSnorkelSwell(((it * 2).roundToInt() / 2.0)) },
            valueRange = 1.0f..4.0f,
            steps = 5
        )

        Text("Snorkel Max Wind (Go): ${prefs.snorkelMaxWindMph} mph", fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
        Slider(
            value = prefs.snorkelMaxWindMph.toFloat(),
            onValueChange = { onSnorkelWind(it.roundToInt()) },
            valueRange = 4f..16f
        )

        Button(
            onClick = onClose,
            modifier = Modifier.fillMaxWidth(),
            colors = ButtonDefaults.buttonColors(containerColor = SeaColors.Ink)
        ) {
            Text("Done")
        }
    }
}

private data class WaterDrop(val xFrac: Float, val yFrac: Float, val radiusDp: Float, val speed: Float)

@Composable
private fun WaveCrashOverlay(triggerKey: Int) {
    val progress = remember { androidx.compose.animation.core.Animatable(0f) }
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
            WaterDrop(0.48f, 0.82f, 6.0f, 0.09f),
            WaterDrop(0.68f, 0.76f, 7.5f, 0.11f),
            WaterDrop(0.85f, 0.72f, 4.5f, 0.07f)
        )
    }

    LaunchedEffect(triggerKey) {
        visible = true
        progress.snapTo(0f)
        progress.animateTo(
            targetValue = 1f,
            animationSpec = androidx.compose.animation.core.tween(
                durationMillis = 1250,
                easing = androidx.compose.animation.core.FastOutSlowInEasing
            )
        )
        visible = false
    }

    if (!visible) return

    Canvas(modifier = Modifier.fillMaxSize()) {
        val p = progress.value
        val w = size.width
        val h = size.height

        // Phase 1 (0..0.6): Wave sweeps upward & recedes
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
                cubicTo(
                    w * 0.25f, crestY - 70f,
                    w * 0.60f, crestY + 55f,
                    w, crestY - 25f
                )
                lineTo(w, h)
                close()
            }
            drawPath(wavePath, color = SeaColors.Ocean.copy(alpha = alpha * 0.65f))

            val foamPath = Path().apply {
                moveTo(0f, crestY + 40f)
                cubicTo(
                    w * 0.25f, crestY - 70f,
                    w * 0.60f, crestY + 55f,
                    w, crestY - 25f
                )
            }
            drawPath(
                foamPath,
                color = SeaColors.Paper.copy(alpha = alpha),
                style = Stroke(width = 16f, cap = StrokeCap.Round)
            )
        }

        // Phase 2 (0.25..1.0): Water droplets bead on the screen and drip/fade
        if (p > 0.22f) {
            val dropT = ((p - 0.22f) / 0.78f).coerceIn(0f, 1f)
            val dropAlpha = (1f - dropT * dropT).coerceIn(0f, 0.85f)
            drops.forEach { d ->
                val cx = d.xFrac * w
                val cy = d.yFrac * h + (dropT * d.speed * h)
                val r = d.radiusDp.dp.toPx()
                drawCircle(
                    color = SeaColors.Ocean.copy(alpha = dropAlpha * 0.28f),
                    radius = r,
                    center = Offset(cx, cy)
                )
                drawCircle(
                    color = Color.White.copy(alpha = dropAlpha * 0.7f),
                    radius = r,
                    center = Offset(cx, cy),
                    style = Stroke(width = 2.5f)
                )
                drawCircle(
                    color = Color.White.copy(alpha = dropAlpha * 0.9f),
                    radius = r * 0.28f,
                    center = Offset(cx - r * 0.3f, cy - r * 0.3f)
                )
            }
        }
    }
}

