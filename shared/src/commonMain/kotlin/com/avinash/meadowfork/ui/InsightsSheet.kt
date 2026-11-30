package com.avinash.meadowfork.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.avinash.meadowfork.ecology.DayRecord
import com.avinash.meadowfork.ecology.Fate
import com.avinash.meadowfork.ecology.Insights
import com.avinash.meadowfork.ecology.SpeciesCatalog
import com.avinash.meadowfork.ecology.Traits
import kotlinx.coroutines.launch
import kotlin.math.abs

private const val REPEAT_SEEDS = 10

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun InsightsContent(session: SandboxSession, modifier: Modifier = Modifier) {
    val world = session.live
    val present = SpeciesCatalog.all.filter { world.everPresent[it.index] }
    Column(modifier, verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Text("Insights", style = MaterialTheme.typography.headlineSmall)
        Text(
            "Day ${world.day} · ${session.statusLine()}",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        if (session.comparing) Comparison(session)

        SectionLabel("Populations")
        TrendChart(
            series = present.map { traits ->
                Series(traits.plural, Tone.of(traits.id), world.history.map { it.count(traits.id) })
            },
            description = "Population of each species by day: " +
                present.joinToString { "${world.count(it)} ${it.plural.lowercase()}" },
        )
        FlowRow(horizontalArrangement = Arrangement.spacedBy(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            for (traits in present) LegendDot(traits.plural, Tone.of(traits.id), "${world.count(traits)}")
        }

        SectionLabel("Species health")
        for (traits in present) SpeciesHealth(session, traits)

        SectionLabel("Grass, browse and water · % full")
        TrendChart(
            series = listOf(
                Series("Grass", Tone.Fern, world.history.map { it.grassPercent }),
                Series("Browse", Tone.Moss, world.history.map { it.browsePercent }),
                Series("Water", Tone.Sky, world.history.map { it.waterPercent }),
            ),
            description = "Grass ${world.grassPercent()}%, browse ${world.browsePercent()}%, " +
                "water ${world.waterPercent()}% of capacity",
            maxValue = 100,
        )
        FlowRow(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            LegendDot("Grass", Tone.Fern, "${world.grassPercent()}%")
            LegendDot("Browse", Tone.Moss, "${world.browsePercent()}%")
            LegendDot("Water", Tone.Sky, "${world.waterPercent()}%")
        }
        Text(
            "Grass and browse are measured against what the land can grow now, water against the waterholes' " +
                "normal size. What-if comparisons use tonnes and cubic metres instead.",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )

        val hunts = SpeciesCatalog.all.flatMap { predator ->
            SpeciesCatalog.all.filter { world.kills[predator.index][it.index] > 0 }
                .map { prey -> Triple(predator, prey, world.kills[predator.index][prey.index]) }
        }
        if (hunts.isNotEmpty()) {
            SectionLabel("Who ate whom · kills since day 0")
            val most = hunts.maxOf { it.third }
            for ((predator, prey, count) in hunts) {
                BarRow("${predator.plural} → ${prey.plural.lowercase()}", count, most, Tone.of(predator.id))
            }
        }

        SectionLabel("Recent sightings")
        val recent = session.sightings.asReversed().take(10)
        if (recent.isEmpty() && world.events.isEmpty()) {
            Text("Nothing notable yet.", style = MaterialTheme.typography.bodyMedium)
        }
        for (found in recent) EventLine(found.day, found.text, Tone.of(found.speciesId))
        for (event in world.events.asReversed().take(6)) EventLine(event.day, event.text, Tone.Sun)
    }
}

@Composable
private fun SpeciesHealth(session: SandboxSession, traits: Traits) {
    val world = session.live
    var open by remember(traits.id) { mutableStateOf(false) }
    val count = world.count(traits)
    val members = world.animals.filter { it.species === traits && !it.dead }
    val energy = if (members.isEmpty()) 0 else members.sumOf { it.energy * 100 / traits.maxEnergy } / members.size
    val water = if (members.isEmpty()) 0 else members.sumOf { it.hydration * 100 / traits.maxHydration } / members.size
    val tenDaysAgo = world.history.getOrNull(world.history.size - 11)?.count(traits.id)
    val (status, color) = when {
        count == 0 -> "None left" to Tone.Clay
        count <= 2 -> "Very few" to Tone.Clay
        tenDaysAgo != null && count * 10 < tenDaysAgo * 7 -> "Falling fast" to Tone.Clay
        energy < 40 || water < 40 -> "Stressed" to Tone.Sun
        else -> "Stable" to Tone.Leaf
    }
    val totals = Insights.totals(world, 0).of(traits.id)
    Column(
        Modifier.fillMaxWidth().clip(CardShape).background(MaterialTheme.colorScheme.surfaceContainerLow)
            .clickable(
                role = Role.Button,
                onClickLabel = if (open) "Hide births and deaths" else "Show births and deaths",
            ) {
                open = !open
            }
            .semantics { stateDescription = if (open) "Expanded" else "Collapsed" }
            .padding(horizontal = 12.dp, vertical = 10.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            Box(Modifier.size(10.dp).clip(CircleShape).background(Tone.of(traits.id)))
            Column(Modifier.weight(1f)) {
                Text(traits.plural, style = MaterialTheme.typography.titleSmall)
                Text(
                    if (count == 0) "No animals left" else "Energy $energy% · water $water% on average",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            TrendChart(
                series = listOf(
                    Series(traits.plural, Tone.of(traits.id), world.history.takeLast(30).map { it.count(traits.id) }),
                ),
                description = "${traits.plural} over the last 30 days",
                modifier = Modifier.width(64.dp),
                height = 28.dp,
                showGrid = false,
            )
            Text("$count", style = MaterialTheme.typography.titleMedium, modifier = Modifier.width(32.dp))
            Tag(status, color)
        }
        if (open && totals != null) {
            Text(
                "${totals.births} born · ${totals.totalDeaths} died" +
                    (if (totals.introduced > 0) " · ${totals.introduced} introduced" else "") +
                    (if (totals.removed > 0) " · ${totals.removed} removed" else "") + " since day 0",
                style = MaterialTheme.typography.bodySmall,
            )
            val causes = Fate.entries.filter { totals.deaths(it) > 0 }
                .joinToString(" · ") { "${it.label} ${totals.deaths(it)}" }
            if (causes.isNotEmpty()) {
                Text(
                    causes,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
}

@Composable
private fun BarRow(label: String, value: Int, max: Int, color: Color) {
    Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
        Row {
            Text(label, Modifier.weight(1f), style = MaterialTheme.typography.bodySmall)
            Text("$value", style = MaterialTheme.typography.bodySmall, fontWeight = FontWeight.SemiBold)
        }
        Box(Modifier.fillMaxWidth().height(6.dp).clip(PillShape).background(color.copy(alpha = 0.15f))) {
            Box(
                Modifier.fillMaxWidth(value / max.coerceAtLeast(1).toFloat()).height(6.dp).clip(PillShape)
                    .background(color),
            )
        }
    }
}

@Composable
private fun EventLine(day: Int, text: String, color: Color) {
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        Box(Modifier.size(8.dp).clip(CircleShape).background(color))
        Text("Day $day", style = MaterialTheme.typography.bodySmall, fontWeight = FontWeight.SemiBold)
        Text(text, style = MaterialTheme.typography.bodySmall)
    }
}

private val resourceMetrics = listOf("grass" to "Grass (t)", "water" to "Water (m³)")

private fun DayRecord.metric(key: String): Int = when (key) {
    "grass" -> grassKilograms / 1000
    "water" -> waterCubicMetres
    else -> count(key)
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun Comparison(session: SandboxSession) {
    val today = session.live.day
    val changed = session.alternate ?: return
    val original = session.primary
    val forkDay = session.forkDay
    val before = Insights.totals(original, forkDay, session.forkBaseline)
    val after = Insights.totals(changed, forkDay, session.forkBaseline)
    val species = (before.species + after.species).map { it.traits }.distinct()
    var metric by remember { mutableStateOf(species.firstOrNull()?.id ?: "grass") }
    val elapsed = today - forkDay
    Column(
        Modifier.fillMaxWidth().clip(CardShape).background(MaterialTheme.colorScheme.secondaryContainer).padding(14.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Tag("What if · from day $forkDay", Tone.Sun, filled = true)
        Text(session.whatIf?.label.orEmpty(), style = MaterialTheme.typography.titleMedium)
        Text(
            if (elapsed > 0) {
                "$elapsed days after the change"
            } else {
                "Let both worlds run, or skip ahead, to see them diverge."
            },
            style = MaterialTheme.typography.bodySmall,
        )
        Row(horizontalArrangement = Arrangement.spacedBy(14.dp)) {
            LegendDot("Original", Tone.Muted)
            LegendDot("Changed", Tone.Clay)
        }
        val largest = species.maxOfOrNull { maxOf(before.of(it.id)?.end ?: 0, after.of(it.id)?.end ?: 0) } ?: 1
        for (traits in species) {
            DifferenceRow(traits.plural, before.of(traits.id)?.end ?: 0, after.of(traits.id)?.end ?: 0, largest)
        }
        DifferenceRow(
            "Grass",
            before.grassKilograms,
            after.grassKilograms,
            maxOf(before.grassKilograms, after.grassKilograms),
            ::tonnes,
        )
        DifferenceRow(
            "Water",
            before.waterCubicMetres,
            after.waterCubicMetres,
            maxOf(before.waterCubicMetres, after.waterCubicMetres),
            ::cubicMetres,
        )

        SectionLabel("Follow one measure over time")
        FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            for ((key, label) in species.map { it.id to it.plural } + resourceMetrics) {
                FilterChip(
                    selected = metric == key,
                    onClick = { metric = key },
                    label = { Text(label, style = MaterialTheme.typography.labelMedium) },
                )
            }
        }
        val from = original.history.indexOfFirst { it.day >= forkDay }.coerceAtLeast(0)
        val originalDays = original.history.drop(from)
        val changedDays = changed.history.drop(from)
        val originalValues = originalDays.map { it.metric(metric) }
        val changedValues = changedDays.map { it.metric(metric) }
        val metricLabel = when (metric) {
            "grass" -> "Grass in tonnes"
            "water" -> "Water in cubic metres"
            else -> SpeciesCatalog.find(metric)?.plural ?: metric
        }
        TrendChart(
            series = listOf(
                Series("Original", Tone.Muted, originalValues),
                Series("Changed", Tone.Clay, changedValues),
            ),
            description = comparisonChartDescription(
                metricLabel,
                originalDays.firstOrNull()?.day ?: forkDay,
                originalDays.lastOrNull()?.day ?: today,
                originalValues,
                changedValues,
            ),
            maxValue = null,
        )

        SectionLabel("Recorded in the two runs")
        if (elapsed > 0) {
            for (line in Insights.explain(before, after)) Text(line, style = MaterialTheme.typography.bodySmall)
        }
        Text(
            "These are counts the model recorded, not causes. One pair of runs can differ by chance as well as " +
                "because of the change, so check how often the difference repeats.",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSecondaryContainer.copy(alpha = 0.75f),
        )
        RepeatPanel(session, species)
    }
}

@Composable
private fun DifferenceRow(
    label: String,
    original: Int,
    changed: Int,
    max: Int,
    format: (Int) -> String = Int::toString,
) {
    val delta = changed - original
    Column(
        Modifier.semantics { contentDescription = "$label: original ${format(original)}, changed ${format(changed)}" },
        verticalArrangement = Arrangement.spacedBy(3.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(label, Modifier.weight(1f), style = MaterialTheme.typography.bodyMedium)
            Text(
                "${format(original)} → ${format(changed)}",
                style = MaterialTheme.typography.bodyMedium,
                fontWeight = FontWeight.SemiBold,
            )
            Text(
                when {
                    delta > 0 -> "+${format(delta)}"
                    delta < 0 -> "−${format(-delta)}"
                    else -> "same"
                },
                Modifier.padding(start = 8.dp).widthIn(min = 52.dp),
                style = MaterialTheme.typography.labelLarge,
                color = when {
                    delta > 0 -> Tone.Leaf
                    delta < 0 -> Tone.Clay
                    else -> Tone.Muted
                },
            )
        }
        val scale = max.coerceAtLeast(1).toFloat()
        Box(Modifier.fillMaxWidth().height(5.dp).clip(PillShape).background(Tone.Muted.copy(alpha = 0.15f))) {
            Box(Modifier.fillMaxWidth(original / scale).height(5.dp).clip(PillShape).background(Tone.Muted))
        }
        Box(Modifier.fillMaxWidth().height(5.dp).clip(PillShape).background(Tone.Clay.copy(alpha = 0.15f))) {
            Box(Modifier.fillMaxWidth(changed / scale).height(5.dp).clip(PillShape).background(Tone.Clay))
        }
    }
}

@Composable
private fun RepeatPanel(session: SandboxSession, species: List<Traits>) {
    val today = session.live.day
    val scope = rememberCoroutineScope()
    val results = session.repeat
    SectionLabel("Repeat with other seeds")
    when {
        session.repeating -> {
            Text(
                "Running $REPEAT_SEEDS paired worlds… ${session.repeatProgress}%",
                style = MaterialTheme.typography.bodySmall,
            )
            LinearProgressIndicator(
                progress = { session.repeatProgress / 100f },
                modifier = Modifier.fillMaxWidth(),
                color = Tone.Sun,
            )
        }
        results == null -> {
            Text(
                "Replays the same setup and the same change with $REPEAT_SEEDS seeds, including this one, up to " +
                    "day $today.",
                style = MaterialTheme.typography.bodySmall,
            )
            Button(
                onClick = { scope.launch { session.repeatAcrossSeeds(REPEAT_SEEDS) } },
                enabled = today > session.forkDay,
            ) {
                Text("Repeat with $REPEAT_SEEDS seeds")
            }
        }
        else -> {
            Text(
                "Changed minus original on day ${session.repeatDay}, one dot per seed",
                style = MaterialTheme.typography.bodySmall,
            )
            for (traits in species) {
                val differences = results.map { it.difference(traits) }
                val more = differences.count { it > 0 }
                val fewer = differences.count { it < 0 }
                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text(
                        "${traits.plural}: more in $more, fewer in $fewer, " +
                            "same in ${differences.size - more - fewer} " +
                            "of ${differences.size}",
                        style = MaterialTheme.typography.bodySmall,
                    )
                    DotStrip(differences, Tone.of(traits.id), traits.plural)
                }
            }
            if (session.repeatDay != today) {
                Button(onClick = { scope.launch { session.repeatAcrossSeeds(REPEAT_SEEDS) } }) {
                    Text("Run again to day $today")
                }
            }
        }
    }
}

@Composable
private fun DotStrip(values: List<Int>, color: Color, label: String) {
    val reach = values.maxOfOrNull { abs(it) }?.coerceAtLeast(1) ?: 1
    val axis = MaterialTheme.colorScheme.outline
    Canvas(
        Modifier.fillMaxWidth().height(22.dp).semantics {
            contentDescription = if (values.isEmpty()) {
                "$label. No seed results yet."
            } else {
                "$label, changed minus original per seed: " +
                    values.joinToString { if (it > 0) "+$it" else "$it" }
            }
        },
    ) {
        val middle = size.width / 2f
        drawLine(axis, Offset(middle, 0f), Offset(middle, size.height), 1.dp.toPx())
        drawLine(
            axis.copy(alpha = 0.4f),
            Offset(0f, size.height / 2f),
            Offset(size.width, size.height / 2f),
            1.dp.toPx(),
        )
        values.forEachIndexed { index, value ->
            val x = middle + value / reach.toFloat() * (middle - 8.dp.toPx())
            val y = size.height / 2f + ((index % 3) - 1) * 5.dp.toPx()
            drawCircle(color, 4.dp.toPx(), Offset(x, y))
        }
    }
}

internal fun comparisonChartDescription(
    measure: String,
    firstDay: Int,
    lastDay: Int,
    original: List<Int>,
    changed: List<Int>,
): String {
    if (original.isEmpty() && changed.isEmpty()) return "$measure. No daily samples yet."
    fun describe(label: String, values: List<Int>): String = if (values.isEmpty()) {
        "$label: no daily samples"
    } else {
        "$label: ${values.first()} to ${values.last()}, range ${values.min()} to ${values.max()}"
    }
    return "$measure, days $firstDay to $lastDay. ${describe("Original", original)}. " +
        "${describe("Changed", changed)}."
}

private fun tonnes(kilograms: Int): String = "${kilograms / 1000}.${kilograms % 1000 / 100} t"

private fun cubicMetres(volume: Int): String =
    volume.toString().reversed().chunked(3).joinToString(",").reversed() + " m³"
