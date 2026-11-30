package com.avinash.meadowfork.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SheetState
import androidx.compose.material3.SheetValue
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.rememberBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.compositeOver
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.avinash.meadowfork.ecology.Traits
import com.avinash.meadowfork.scene.AnimalModels
import com.avinash.meadowfork.scene.ModelPreview

val CardShape = RoundedCornerShape(24.dp)
val PillShape = RoundedCornerShape(50)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun rememberFullSheetState(): SheetState =
    rememberBottomSheetState(SheetValue.Hidden, enabledValues = setOf(SheetValue.Hidden, SheetValue.Expanded))

@Composable
fun GlassPanel(
    modifier: Modifier = Modifier,
    shape: Shape = RoundedCornerShape(22.dp),
    color: Color = Tone.Glass,
    content: @Composable () -> Unit,
) {
    Surface(modifier = modifier, shape = shape, color = color, contentColor = Color.White, content = content)
}

@Composable
fun RoundButton(
    glyph: GlyphKind,
    description: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    background: Color = Tone.Glass,
    tint: Color = Color.White,
    size: Dp = 48.dp,
    enabled: Boolean = true,
) {
    Box(
        modifier
            .size(size)
            .clip(CircleShape)
            .background(if (enabled) background else background.copy(alpha = background.alpha * 0.5f))
            .clickable(enabled = enabled, role = Role.Button, onClick = onClick)
            .semantics { contentDescription = description },
        contentAlignment = Alignment.Center,
    ) {
        Glyph(glyph, if (enabled) tint else tint.copy(alpha = 0.4f), size = size * 0.42f)
    }
}

@Composable
fun DockButton(glyph: GlyphKind, label: String, onClick: () -> Unit, enabled: Boolean = true, active: Boolean = false) {
    val tint = when {
        !enabled -> Color.White.copy(alpha = 0.35f)
        active -> Tone.Sun
        else -> Color.White
    }
    Column(
        Modifier
            .clip(RoundedCornerShape(16.dp))
            .clickable(enabled = enabled, role = Role.Button, onClick = onClick)
            .padding(horizontal = 5.dp, vertical = 6.dp)
            .semantics { contentDescription = label },
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(3.dp),
    ) {
        Glyph(glyph, tint, size = 22.dp)
        Text(label, style = MaterialTheme.typography.labelMedium, color = tint, maxLines = 1)
    }
}

@Composable
fun Tag(text: String, color: Color, modifier: Modifier = Modifier, filled: Boolean = false) {
    val background = if (filled) color else color.copy(alpha = 0.14f)
    Text(
        text.uppercase(),
        style = MaterialTheme.typography.labelSmall,
        color = readableTagForeground(background.compositeOver(MaterialTheme.colorScheme.surface)),
        modifier = modifier
            .clip(PillShape)
            .background(background)
            .padding(horizontal = 8.dp, vertical = 4.dp),
    )
}

@Composable
fun SectionLabel(text: String, modifier: Modifier = Modifier) {
    Text(
        text.uppercase(),
        style = MaterialTheme.typography.labelSmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = modifier.semantics { heading() },
    )
}

@Composable
fun Stepper(label: String, count: Int, onChange: (Int) -> Unit, max: Int = 60, step: Int = 1) {
    Row(
        Modifier.clip(PillShape).background(MaterialTheme.colorScheme.surfaceContainerHigh),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        RoundButton(
            GlyphKind.Minus,
            "Fewer ${label.lowercase()}",
            onClick = { onChange((count - step).coerceAtLeast(0)) },
            modifier = Modifier.semantics { stateDescription = "$count selected" },
            background = Color.Transparent,
            tint = Tone.Ink,
            size = 40.dp,
            enabled = count > 0,
        )
        Text(
            "$count",
            style = MaterialTheme.typography.titleMedium,
            modifier = Modifier.widthIn(min = 30.dp),
            textAlign = androidx.compose.ui.text.style.TextAlign.Center,
        )
        RoundButton(
            GlyphKind.Plus,
            "More ${label.lowercase()}",
            onClick = { onChange((count + step).coerceAtMost(max)) },
            modifier = Modifier.semantics { stateDescription = "$count selected" },
            background = Color.Transparent,
            tint = Tone.Ink,
            size = 40.dp,
            enabled = count < max,
        )
    }
}

@Composable
fun SpeciesPortrait(traits: Traits, modifier: Modifier = Modifier, spin: Boolean = false) {
    val reducedMotion = prefersReducedMotion()
    Box(
        modifier
            .clip(RoundedCornerShape(18.dp))
            .background(
                Brush.verticalGradient(
                    listOf(Tone.of(traits.id).copy(alpha = 0.22f), MaterialTheme.colorScheme.surfaceContainerHigh),
                ),
            ),
    ) {
        ModelPreview(AnimalModels.forSpecies(traits.id), Modifier.matchParentSize(), spin = spin && !reducedMotion)
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun SpeciesRow(
    traits: Traits,
    native: Boolean,
    onInfo: () -> Unit,
    modifier: Modifier = Modifier,
    trailing: @Composable RowScope.() -> Unit,
) {
    Row(
        modifier
            .fillMaxWidth()
            .clip(CardShape)
            .background(MaterialTheme.colorScheme.surfaceContainerLow)
            .padding(12.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        SpeciesPortrait(
            traits,
            Modifier.size(84.dp).clip(RoundedCornerShape(18.dp))
                .clickable(role = Role.Button, onClick = onInfo)
                .semantics { contentDescription = "About ${traits.plural}" },
        )
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Row(verticalAlignment = Alignment.Top) {
                Column(Modifier.weight(1f)) {
                    Text(traits.name, style = MaterialTheme.typography.titleMedium)
                    Text(
                        traits.scientificName,
                        style = MaterialTheme.typography.bodySmall,
                        fontStyle = FontStyle.Italic,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                RoundButton(
                    GlyphKind.Book,
                    "About ${traits.plural}",
                    onClick = onInfo,
                    background = Color.Transparent,
                    tint = Tone.Leaf,
                    size = 44.dp,
                )
            }
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                Tag(traits.diet.label, Tone.of(traits.diet))
                Tag(traits.sociality.label, Tone.Muted)
                if (!native) Tag("Not native", Tone.Clay)
            }
            Row(
                Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.End,
                verticalAlignment = Alignment.CenterVertically,
                content = trailing,
            )
        }
    }
}

@Composable
fun Meter(label: String, percent: Int, color: Color, modifier: Modifier = Modifier, detail: String = "$percent%") {
    Column(modifier, verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Row {
            Text(label, style = MaterialTheme.typography.bodySmall, modifier = Modifier.weight(1f))
            Text(detail, style = MaterialTheme.typography.bodySmall, fontWeight = FontWeight.SemiBold)
        }
        Box(Modifier.fillMaxWidth().height(8.dp).clip(PillShape).background(color.copy(alpha = 0.18f))) {
            Box(Modifier.fillMaxWidth(percent.coerceIn(0, 100) / 100f).height(8.dp).clip(PillShape).background(color))
        }
    }
}

class Series(val name: String, val color: Color, val values: List<Int>, val dashed: Boolean = false)

@Composable
fun TrendChart(
    series: List<Series>,
    description: String,
    modifier: Modifier = Modifier,
    maxValue: Int? = null,
    markDay: Int? = null,
    height: Dp = 130.dp,
    showGrid: Boolean = true,
) {
    val grid = MaterialTheme.colorScheme.outlineVariant
    Canvas(modifier.fillMaxWidth().height(height).semantics { contentDescription = description }) {
        val longest = series.maxOfOrNull { it.values.size } ?: 0
        if (longest < 2) return@Canvas
        val top = (maxValue ?: series.maxOf { it.values.maxOrNull() ?: 0 }).coerceAtLeast(1) * 1.1f
        fun x(index: Int) = size.width * index / (longest - 1)
        fun y(value: Int) = size.height * (1f - value / top)
        if (showGrid) {
            for (step in 0..2) {
                val lineY = size.height * step / 2f
                drawLine(grid, Offset(0f, lineY), Offset(size.width, lineY), 1.dp.toPx())
            }
        }
        if (markDay != null && markDay in 1 until longest) {
            val markX = x(markDay)
            drawLine(
                Tone.Sun,
                Offset(markX, 0f),
                Offset(markX, size.height),
                1.5.dp.toPx(),
                pathEffect = PathEffect.dashPathEffect(floatArrayOf(4.dp.toPx(), 4.dp.toPx())),
            )
        }
        for (line in series) {
            if (line.values.size < 2) continue
            val offset = longest - line.values.size
            val path = Path().apply {
                moveTo(x(offset), y(line.values[0]))
                for (index in 1 until line.values.size) lineTo(x(offset + index), y(line.values[index]))
            }
            val effect = if (line.dashed) PathEffect.dashPathEffect(floatArrayOf(6.dp.toPx(), 5.dp.toPx())) else null
            drawPath(path, line.color, style = Stroke(2.5.dp.toPx(), pathEffect = effect))
        }
    }
}

@Composable
fun LegendDot(name: String, color: Color, detail: String = "") {
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        Box(
            Modifier.size(10.dp).clip(CircleShape).background(color)
                .border(1.dp, Color.White.copy(alpha = 0.5f), CircleShape),
        )
        Text(
            if (detail.isEmpty()) name else "$name $detail",
            style = MaterialTheme.typography.bodySmall,
            maxLines = 1,
        )
    }
}
