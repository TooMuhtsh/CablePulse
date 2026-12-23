package io.github.toomuhtsh.cablepulse

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.ListItem
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp

/** Suivi en cours : l'essentiel en direct et la courbe. */
@Composable
internal fun FollowCard(session: ChargeSession, remainingMs: Long?, onStop: () -> Unit) {
    val last = session.points.lastOrNull()
    Card(
        modifier = Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.secondaryContainer),
    ) {
        Column(Modifier.padding(20.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Title("Suivi de la charge")
            last?.levelPercent?.let { Text("$it %", style = MaterialTheme.typography.headlineMedium) }
            PowerCurve(session.points, MaterialTheme.colorScheme.onSecondaryContainer)
            last?.powerMw?.takeIf { it > 0 }?.let { Fact("Puissance reçue", "≈ ${formatWatts(it / 1000.0)}") }
            Fact("Depuis", formatDuration(session.durationMs))
            remainingMs?.let { Fact("Temps restant estimé", formatDuration(it)) }
            Text(
                "Vous pouvez éteindre l'écran. Le suivi s'arrête batterie pleine, ou 30 s après le débranchement.",
                style = MaterialTheme.typography.bodySmall,
            )
            TextButton(onClick = onStop, contentPadding = PaddingValues(0.dp)) { Text("Arrêter le suivi") }
        }
    }
}

@Composable
internal fun ChargeRow(session: ChargeSession, onClick: () -> Unit) {
    val summary = remember(session) { summarize(session) }
    ListItem(
        modifier = Modifier.clickable(onClick = onClick),
        colors = ListItemDefaults.colors(containerColor = Color.Transparent),
        headlineContent = { Text(session.title) },
        supportingContent = {
            Text(
                listOfNotNull(
                    formatDate(session.startMs),
                    summary.fromPercent?.let { from -> summary.toPercent?.let { to -> "$from à $to %" } },
                    formatDuration(summary.durationMs),
                ).joinToString(" · "),
            )
        },
        trailingContent = { summary.peakWatts?.let { Text(formatWatts(it), style = MaterialTheme.typography.labelLarge) } },
    )
}

/** Fiche d'une charge suivie. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun ChargeSheet(session: ChargeSession, onDelete: () -> Unit, onDismiss: () -> Unit) {
    val context = LocalContext.current
    val summary = remember(session) { summarize(session) }
    val facts = remember(session) { summaryFacts(session, summary) }
    ModalBottomSheet(onDismissRequest = onDismiss, sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)) {
        Column(
            Modifier
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp)
                .padding(bottom = 32.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Text(session.title, style = MaterialTheme.typography.titleLarge)
            Text(formatDate(session.startMs), color = MaterialTheme.colorScheme.onSurfaceVariant)
            PowerCurve(session.points, MaterialTheme.colorScheme.primary)
            facts.forEach { (label, value) -> Fact(label, value) }
            announcedComparison(session.announcedWatts, summary.peakWatts)?.let {
                Text(it, style = MaterialTheme.typography.bodyMedium)
            }
            summary.slowdownPercent?.let {
                Text(
                    "Ralentir en fin de charge est normal, le téléphone protège sa batterie.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                FilledTonalButton(onClick = { shareResult(context, session.toShare()) }) { Text("Partager en image") }
                OutlinedButton(onClick = onDelete) { Text("Supprimer") }
            }
        }
    }
}

internal fun ChargeSession.toShare(): ShareContent {
    val summary = summarize(this)
    return ShareContent(
        title = title,
        subtitle = "Charge suivie · ${formatDate(startMs)}",
        headline = summary.peakWatts?.let { "Jusqu'à ≈ ${formatWatts(it)} reçus" } ?: "Charge suivie",
        facts = summaryFacts(this, summary),
        curve = points,
    )
}

/** Puissance reçue au fil du temps, avec son maximum et la durée pour repères. */
@Composable
private fun PowerCurve(points: List<ChargePoint>, color: Color) {
    val known = points.filter { it.powerMw != null }
    val duration = points.lastOrNull()?.elapsedMs ?: 0
    if (known.size < 2 || duration <= 0) return
    val peak = known.maxOf { it.powerMw!! }.coerceAtLeast(1)
    val top = "${formatWatts(peak / 1000.0)} au plus haut"
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Text(top, style = MaterialTheme.typography.labelMedium)
        Canvas(
            Modifier
                .fillMaxWidth()
                .height(120.dp)
                .semantics { contentDescription = "Courbe de la puissance reçue sur ${formatDuration(duration)}, $top" },
        ) {
            drawLine(color.copy(alpha = 0.3f), Offset(0f, size.height), Offset(size.width, size.height), 1.dp.toPx())
            val path = Path()
            known.forEachIndexed { i, p ->
                val x = size.width * p.elapsedMs / duration
                val y = size.height * (1 - p.powerMw!!.coerceAtLeast(0).toFloat() / peak)
                if (i == 0) path.moveTo(x, y) else path.lineTo(x, y)
            }
            drawPath(path, color, style = Stroke(width = 2.5.dp.toPx(), join = StrokeJoin.Round))
        }
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Text("0 min", style = MaterialTheme.typography.labelSmall)
            Text(formatDuration(duration), style = MaterialTheme.typography.labelSmall)
        }
    }
}
