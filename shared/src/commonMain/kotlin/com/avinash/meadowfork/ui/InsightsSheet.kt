package com.avinash.meadowfork.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.avinash.meadowfork.ecology.EventKind
import com.avinash.meadowfork.ecology.Fate
import com.avinash.meadowfork.ecology.Insights
import com.avinash.meadowfork.ecology.SpeciesCatalog
import com.avinash.meadowfork.ecology.World

@Composable
fun InsightsContent(session: SandboxSession, modifier: Modifier = Modifier) {
    val world = session.live
    val other = session.alternate?.let { if (session.viewingAlternate) session.primary else it }
    val present = SpeciesCatalog.all.filter { world.everPresent[it.index] }
    Column(modifier, verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Text("Insights", style = MaterialTheme.typography.headlineSmall)
        Text(
            "Day ${world.day} · ${session.statusLine()}",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        if (session.comparing) Comparison(session)

        SectionLabel(if (session.comparing) "Populations · dashed is the other world" else "Populations")
        val markIndex = if (session.comparing) world.history.indexOfFirst { it.day >= session.forkDay } else -1
        TrendChart(
            series = present.map { traits ->
                Series(traits.plural, Tone.of(traits.id), world.history.map { it.count(traits.id) })
            } + present.filter { other != null }.map { traits ->
                Series(traits.plural, Tone.of(traits.id), other!!.history.map { it.count(traits.id) }, dashed = true)
            },
            description = "Population of each species by day: " +
                present.joinToString { "${world.count(it)} ${it.plural.lowercase()}" },
            markDay = markIndex.takeIf { it > 0 },
        )
        Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            for (traits in present) LegendDot(traits.plural, Tone.of(traits.id), "${world.count(traits)}")
        }

        SectionLabel("Grass, browse and water · % of capacity")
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
        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            LegendDot("Grass", Tone.Fern, "${world.grassPercent()}%")
            LegendDot("Browse", Tone.Moss, "${world.browsePercent()}%")
            LegendDot("Water", Tone.Sky, "${world.waterPercent()}%")
        }

        SectionLabel("Births and deaths since day 0")
        val totals = Insights.totals(world, 0)
        for (entry in totals.species) {
            Column(
                Modifier.fillMaxWidth().clip(CardShape).background(MaterialTheme.colorScheme.surfaceContainerLow)
                    .padding(12.dp),
                verticalArrangement = Arrangement.spacedBy(2.dp),
            ) {
                Row {
                    Text(
                        entry.traits.plural,
                        style = MaterialTheme.typography.titleSmall,
                        modifier = Modifier.weight(1f),
                    )
                    Text(
                        if (entry.end == 0) "None left" else "${entry.start} → ${entry.end}",
                        style = MaterialTheme.typography.titleSmall,
                        color = if (entry.end == 0) Tone.Clay else MaterialTheme.colorScheme.onSurface,
                    )
                }
                Text(
                    "${entry.births} born · ${entry.totalDeaths} died",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                val causes = entry.deaths.indices.filter { entry.deaths[it] > 0 }
                    .joinToString(" · ") { "${Fate.entries[it].label} ${entry.deaths[it]}" }
                if (causes.isNotEmpty()) Text(causes, style = MaterialTheme.typography.bodySmall)
            }
        }

        val hunts = killLines(world)
        if (hunts.isNotEmpty()) {
            SectionLabel("Who ate whom")
            for (line in hunts) Text(line, style = MaterialTheme.typography.bodyMedium)
        }

        SectionLabel("Events")
        if (world.events.isEmpty()) {
            Text("Nothing notable yet.", style = MaterialTheme.typography.bodyMedium)
        }
        for (event in world.events.asReversed().take(14)) {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    "Day ${event.day}",
                    style = MaterialTheme.typography.bodySmall,
                    fontWeight = FontWeight.SemiBold,
                    color = when (event.kind) {
                        EventKind.Extinction -> Tone.Clay
                        EventKind.Water -> Tone.Sky
                        EventKind.Change -> Tone.Sun
                        else -> Tone.Leaf
                    },
                )
                Text(event.text, style = MaterialTheme.typography.bodySmall)
            }
        }
    }
}

@Composable
private fun Comparison(session: SandboxSession) {
    val changed = session.alternate ?: return
    val before = Insights.totals(session.primary, session.forkDay)
    val after = Insights.totals(changed, session.forkDay)
    Column(
        Modifier.fillMaxWidth().clip(CardShape).background(MaterialTheme.colorScheme.secondaryContainer).padding(14.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        Tag("What if · from day ${session.forkDay}", Tone.Sun, filled = true)
        Text(session.whatIf?.label.orEmpty(), style = MaterialTheme.typography.titleMedium)
        Row {
            Text("", Modifier.weight(1.4f))
            Text("Original", Modifier.weight(1f), style = MaterialTheme.typography.labelMedium)
            Text("Changed", Modifier.weight(1f), style = MaterialTheme.typography.labelMedium)
        }
        for (entry in (before.species + after.species).map { it.traits }.distinct()) {
            Row {
                Text(entry.plural, Modifier.weight(1.4f), style = MaterialTheme.typography.bodyMedium)
                Text("${before.of(entry.id)?.end ?: 0}", Modifier.weight(1f), fontWeight = FontWeight.SemiBold)
                Text("${after.of(entry.id)?.end ?: 0}", Modifier.weight(1f), fontWeight = FontWeight.SemiBold)
            }
        }
        Row {
            Text("Grass", Modifier.weight(1.4f), style = MaterialTheme.typography.bodyMedium)
            Text("${before.grassPercent}%", Modifier.weight(1f))
            Text("${after.grassPercent}%", Modifier.weight(1f))
        }
        Row {
            Text("Water", Modifier.weight(1.4f), style = MaterialTheme.typography.bodyMedium)
            Text("${before.waterPercent}%", Modifier.weight(1f))
            Text("${after.waterPercent}%", Modifier.weight(1f))
        }
        if (changed.day > session.forkDay) {
            for (line in Insights.explain(before, after)) Text(line, style = MaterialTheme.typography.bodySmall)
        } else {
            Text("Let both worlds run, or skip ahead, to see them diverge.", style = MaterialTheme.typography.bodySmall)
        }
        Text(
            "Both worlds started from the same stored state and use the same seed. " +
                "This is one run of a teaching model, not a prediction.",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSecondaryContainer.copy(alpha = 0.7f),
        )
    }
}

private fun killLines(world: World): List<String> = SpeciesCatalog.all.mapNotNull { predator ->
    val taken = SpeciesCatalog.all.filter { world.kills[predator.index][it.index] > 0 }
    if (taken.isEmpty()) return@mapNotNull null
    "${predator.plural} killed " +
        taken.joinToString(", ") { "${world.kills[predator.index][it.index]} ${it.plural.lowercase()}" }
}
