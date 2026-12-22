package com.pishi.iweather.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.material3.FilterChip
import com.pishi.iweather.ui.theme.Luna
import com.pishi.iweather.util.AppSettings
import com.pishi.iweather.util.Fmt
import com.pishi.iweather.util.HomeCard
import com.pishi.iweather.util.xs

private fun moved(order: List<HomeCard>, index: Int, step: Int): List<HomeCard> {
    val target = index + step
    if (target !in order.indices) return order
    return order.toMutableList().also {
        it[index] = order[target]
        it[target] = order[index]
    }
}

/** Card layout, evening brief, motion, widget refresh and backup settings. */
@Composable
internal fun ExtraSettings(
    st: AppSettings,
    onUpdateSettings: ((AppSettings) -> AppSettings) -> Unit,
    actions: HomeActions,
) {
    val x = xs(st)

    SettingsCard {
        SectionTitle2(x.sCards)
        st.cardOrder.forEachIndexed { index, card ->
            val name = x.cardName(card)
            val up = "${x.moveUp}: $name"
            val down = "${x.moveDown}: $name"
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(name, color = Luna.Content, fontSize = 13.5.sp, modifier = Modifier.weight(1f))
                TextButton(
                    onClick = { onUpdateSettings { it.copy(cardOrder = moved(it.cardOrder, index, -1)) } },
                    enabled = index > 0,
                    modifier = Modifier.semantics { contentDescription = up },
                ) { Text("↑") }
                TextButton(
                    onClick = { onUpdateSettings { it.copy(cardOrder = moved(it.cardOrder, index, 1)) } },
                    enabled = index < st.cardOrder.lastIndex,
                    modifier = Modifier.semantics { contentDescription = down },
                ) { Text("↓") }
                Switch(
                    checked = card !in st.hiddenCards,
                    onCheckedChange = { shown ->
                        onUpdateSettings {
                            it.copy(hiddenCards = if (shown) it.hiddenCards - card else it.hiddenCards + card)
                        }
                    },
                    modifier = Modifier.semantics { contentDescription = name },
                )
            }
        }
        OutlinedButton(onClick = {
            onUpdateSettings { it.copy(cardOrder = HomeCard.entries, hiddenCards = emptySet()) }
        }) { Text(x.sCardsReset) }
    }

    SettingsCard {
        SectionTitle2(x.sMore)
        SwitchRow(x.sReduced, x.sReducedDesc, st.reducedMotion) { v -> onUpdateSettings { it.copy(reducedMotion = v) } }
        SwitchRow(x.sEvening, x.sEveningDesc, st.eveningEnabled) { v -> actions.onEveningToggle(v) }
        if (st.eveningEnabled) {
            StepperRow(x.sEveningHour, st.eveningHour, 0..23, st) { v -> onUpdateSettings { it.copy(eveningHour = v) } }
        }
        UnitRow(x.sRefreshEvery) {
            for (hours in listOf(1, 3, 6, 12)) {
                FilterChip(
                    selected = st.refreshHours == hours,
                    onClick = { onUpdateSettings { it.copy(refreshHours = hours) } },
                    label = { Text("${Fmt.num(hours, st)} h") },
                )
            }
        }
        SwitchRow(x.sWifiOnly, x.sWifiOnlyDesc, st.wifiOnly) { v -> onUpdateSettings { it.copy(wifiOnly = v) } }
    }

    SettingsCard {
        SectionTitle2("💾 ${x.sBackup}")
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            OutlinedButton(onClick = actions.onExport) { Text(x.sExport) }
            OutlinedButton(onClick = actions.onImport) { Text(x.sImport) }
        }
    }
}
