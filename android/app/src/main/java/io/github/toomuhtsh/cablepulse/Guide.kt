package io.github.toomuhtsh.cablepulse

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp

private val sections = listOf(
    "La même fiche, des câbles différents" to
        "La forme USB-C ne dit rien du câble. Certains ne transportent que les données lentes de l'USB 2.0, d'autres " +
        "vont jusqu'à 80\u00A0Gb/s. Beaucoup de câbles vendus pour la charge sont dans le premier cas, et c'est suffisant " +
        "pour charger.",
    "Combien de watts passent" to
        "Un câble USB-C vers USB-C accepte au moins 60\u00A0W (3\u00A0A). Au-delà, il lui faut une puce d'identification et une " +
        "tenue à 5\u00A0A. Les câbles actuels de ce type sont marqués 240\u00A0W, les plus anciens 100\u00A0W.",
    "Qui décide de la puissance" to
        "Le chargeur propose, le téléphone choisit. Un chargeur de 65\u00A0W ne force pas un téléphone limité à 25\u00A0W. " +
        "Certaines charges rapides de marque ne marchent qu'avec le chargeur et le câble de cette marque.",
    "Pourquoi la charge ralentit" to
        "Au-delà de 80\u00A0% environ, ou quand il chauffe, le téléphone réduit la puissance pour ménager sa batterie. " +
        "Pour comparer deux câbles, mesurez sous 50\u00A0%, avec le même chargeur.",
    "Pourquoi l'appli affiche moins que le chargeur" to
        "L'appli lit ce qui entre dans la batterie. L'écran, le processeur et la chaleur consomment le reste.",
    "Quand changer un câble" to
        "Il coupe quand on le plie, la fiche a du jeu ou chauffe, ou il charge nettement moins vite que les autres sur " +
        "le même chargeur. Avant de le jeter, nettoyez la prise du téléphone, souvent pleine de poussière.",
)

/** Guide court, lisible hors ligne. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun GuideSheet(onDismiss: () -> Unit) {
    ModalBottomSheet(onDismissRequest = onDismiss, sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)) {
        Column(
            Modifier
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp)
                .padding(bottom = 32.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Text("Comprendre les câbles USB-C", style = MaterialTheme.typography.titleLarge)
            sections.forEach { (title, text) ->
                Column(Modifier.padding(top = 8.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Title(title)
                    Text(text)
                }
            }
        }
    }
}
