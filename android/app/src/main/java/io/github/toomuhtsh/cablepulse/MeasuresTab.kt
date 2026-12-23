package io.github.toomuhtsh.cablepulse

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.ListItem
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/** Onglet Mesures : classement des câbles par chargeur, puis toutes les mesures. */
@Composable
fun MeasuresTab(history: List<Measurement>, charges: List<ChargeSession>, model: ProbeViewModel) {
    var selectedCharge by rememberSaveable { mutableStateOf<Long?>(null) }
    var selected by rememberSaveable { mutableStateOf<Long?>(null) }
    var confirmClear by rememberSaveable { mutableStateOf(false) }

    if (history.isEmpty() && charges.isEmpty()) {
        Card(Modifier.fillMaxWidth()) {
            Column(Modifier.padding(20.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Title("Aucune mesure pour l'instant")
                Text(
                    "Chaque test est gardé ici, avec son détail. Nommez le chargeur et le câble dans l'onglet " +
                        "Tester : les câbles et les chargeurs sont alors classés.",
                )
            }
        }
        return
    }

    cableRanking(history).forEach { (charger, cables) ->
        RankingCard("Câbles sur « $charger »", cables, "Meilleure charge de chaque câble sur ce chargeur.")
    }
    chargerRanking(history).forEach { (cable, chargers) ->
        RankingCard("Chargeurs avec « $cable »", chargers, "Meilleure charge de chaque chargeur avec ce câble.")
    }

    if (charges.isNotEmpty()) {
        Card(Modifier.fillMaxWidth()) {
            Column(Modifier.padding(vertical = 8.dp)) {
                Text(
                    "Charges suivies",
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Medium,
                )
                charges.asReversed().forEachIndexed { i, session ->
                    if (i > 0) HorizontalDivider(Modifier.padding(horizontal = 16.dp))
                    ChargeRow(session, onClick = { selectedCharge = session.startMs })
                }
            }
        }
    }
    charges.firstOrNull { it.startMs == selectedCharge }?.let { session ->
        ChargeSheet(
            session,
            onDelete = {
                model.deleteCharge(session.startMs)
                selectedCharge = null
            },
            onDismiss = { selectedCharge = null },
        )
    }
    if (history.isEmpty()) return

    Card(Modifier.fillMaxWidth()) {
        Column(Modifier.padding(vertical = 8.dp)) {
            Text(
                "Toutes les mesures",
                modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Medium,
            )
            history.asReversed().forEachIndexed { i, m ->
                if (i > 0) HorizontalDivider(Modifier.padding(horizontal = 16.dp))
                MeasurementRow(m, onClick = { selected = m.timeMs })
            }
            TextButton(onClick = { confirmClear = true }, modifier = Modifier.padding(horizontal = 8.dp)) {
                Text("Tout effacer")
            }
        }
    }

    history.firstOrNull { it.timeMs == selected }?.let { m ->
        MeasurementSheet(
            m,
            chargers = usedNames(history.map { it.charger }),
            cables = usedNames(history.map { it.cable }),
            onRename = { charger, cable -> model.rename(m.timeMs, charger, cable) },
            onDelete = {
                model.delete(m.timeMs)
                selected = null
            },
            onDismiss = { selected = null },
        )
    }

    if (confirmClear) {
        AlertDialog(
            onDismissRequest = { confirmClear = false },
            title = { Text("Effacer toutes les mesures ?") },
            text = { Text("Les ${history.size} mesures et leur détail seront supprimés de ce téléphone.") },
            confirmButton = {
                Button(onClick = {
                    model.clearHistory()
                    confirmClear = false
                }) { Text("Effacer") }
            },
            dismissButton = { TextButton(onClick = { confirmClear = false }) { Text("Annuler") } },
        )
    }
}

/** Un classement, de la charge la plus rapide à la plus lente. */
@Composable
private fun RankingCard(title: String, ranked: List<Pair<String, Long>>, note: String) {
    val best = ranked.first().second
    Card(Modifier.fillMaxWidth()) {
        Column(Modifier.padding(20.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Title(title)
            ranked.forEach { (name, ua) ->
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Text(name)
                        Text(formatAmps(ua), fontWeight = FontWeight.Medium)
                    }
                    Box(
                        Modifier
                            .fillMaxWidth()
                            .height(8.dp)
                            .clip(RoundedCornerShape(4.dp))
                            .background(MaterialTheme.colorScheme.surfaceContainerHighest),
                    ) {
                        Box(
                            Modifier
                                .fillMaxWidth(ua.toFloat() / best)
                                .fillMaxHeight()
                                .clip(RoundedCornerShape(4.dp))
                                .background(MaterialTheme.colorScheme.primary),
                        )
                    }
                }
            }
            Text(
                "$note Comparez à niveau de batterie proche (sous 80 %).",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

@Composable
private fun MeasurementRow(m: Measurement, onClick: () -> Unit) {
    ListItem(
        modifier = Modifier.clickable(onClick = onClick),
        colors = ListItemDefaults.colors(containerColor = Color.Transparent),
        headlineContent = { Text(m.title) },
        supportingContent = {
            Text(
                listOfNotNull(
                    m.kind.label.takeIf { m.title != m.kind.label },
                    formatDate(m.timeMs),
                    m.levelPercent?.let { "batterie $it %" },
                ).joinToString(" · "),
            )
        },
        trailingContent = {
            Column(horizontalAlignment = Alignment.End, verticalArrangement = Arrangement.spacedBy(4.dp)) {
                m.mainScore?.let { Pill(it) }
                m.medianUa?.let { Text(formatAmps(it), style = MaterialTheme.typography.labelMedium) }
            }
        },
    )
}

@Composable
private fun Pill(score: VerdictScore) {
    val colors = toneColors(score.tone)
    Surface(shape = RoundedCornerShape(50), color = colors.container, contentColor = colors.onContainer) {
        Text(
            score.rating,
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 3.dp),
            style = MaterialTheme.typography.labelLarge,
        )
    }
}

/** Fiche d'une mesure : son verdict complet, ses noms modifiables. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun MeasurementSheet(
    m: Measurement,
    chargers: List<String>,
    cables: List<String>,
    onRename: (String, String) -> Unit,
    onDelete: () -> Unit,
    onDismiss: () -> Unit,
) {
    var charger by rememberSaveable(m.timeMs) { mutableStateOf(m.charger.orEmpty()) }
    var cable by rememberSaveable(m.timeMs) { mutableStateOf(m.cable.orEmpty()) }
    val context = LocalContext.current
    val changed = charger.trim() != m.charger.orEmpty() || cable.trim() != m.cable.orEmpty()
    ModalBottomSheet(onDismissRequest = onDismiss, sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)) {
        Column(
            Modifier
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp)
                .padding(bottom = 32.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Text(m.title, style = MaterialTheme.typography.titleLarge)
            Text(
                listOfNotNull(m.kind.label, formatDate(m.timeMs), m.computer?.let { "avec « $it »" }).joinToString(" · "),
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            VerdictCard(m.verdict, expanded = true)
            if (m.kind != MeasurementKind.Computer) {
                NameField("Chargeur ou source", "chargeur chambre, batterie portable…", charger, chargers) { charger = it }
            }
            NameField("Câble", "noir 2 m, câble du bureau…", cable, cables) { cable = it }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                FilledTonalButton(onClick = { onRename(charger, cable) }, enabled = changed) { Text("Enregistrer les noms") }
                OutlinedButton(onClick = onDelete) { Text("Supprimer") }
            }
            OutlinedButton(onClick = { shareResult(context, m.toShare()) }) { Text("Partager en image") }
        }
    }
}

/** L'image partagée d'une mesure reprend ce que montre sa fiche. */
internal fun Measurement.toShare() = ShareContent(
    title = title,
    subtitle = listOf(kind.label, formatDate(timeMs)).filterNot { it == title }.joinToString(" · "),
    headline = verdict.title,
    facts = verdict.facts,
)

internal fun formatDate(ms: Long): String = SimpleDateFormat("d MMM yyyy, HH:mm", Locale.FRANCE).format(Date(ms))
