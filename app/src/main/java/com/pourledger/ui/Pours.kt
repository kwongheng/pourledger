package com.pourledger.ui

import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.runtime.snapshots.SnapshotStateList
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.pourledger.data.PourStep

/** A pour while it is being typed. */
data class PourDraft(
    val grams: String = "",
    val end: String = "",
    val temp: String = "",
    val height: String? = null,
    val speed: String? = null,
    val pattern: String? = null,
    val switchOpen: Boolean? = null,
)

fun PourStep.toDraft() = PourDraft(show(grams), clock(endSeconds), show(tempC), height, speed, pattern, switchOpen)

/** Returns null if any pour is missing grams or end time, or has a value that cannot be read. */
fun toSteps(drafts: List<PourDraft>, hasSwitch: Boolean): List<PourStep>? {
    return drafts.mapIndexed { i, d ->
    val grams = number(d.grams) ?: return null
    val end = seconds(d.end) ?: return null
    if (d.temp.isNotBlank() && number(d.temp) == null) return null
    PourStep(i, grams, d.height, d.speed, d.pattern, if (hasSwitch) d.switchOpen else null, end, number(d.temp))
    }
}

private fun pourName(i: Int) = if (i == 0) "Bloom" else "Pour $i"

@Composable
private fun TwoWay(first: String, second: String, value: String?, onPick: (String?) -> Unit) {
    val codes = listOf(first.uppercase(), second.uppercase())
    Choices(listOf(first, second), codes.indexOf(value).takeIf { it >= 0 }) { onPick(it?.let { i -> codes[i] }) }
}

@Composable
fun PourEditor(pours: SnapshotStateList<PourDraft>, hasSwitch: Boolean) {
    pours.forEachIndexed { i, pour ->
        val total = pours.take(i + 1).sumOf { number(it.grams) ?: 0.0 }
        Card(Modifier.fillMaxWidth()) {
            Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Row {
                    Text("${pourName(i)} (total ${show(total)} g)", Modifier.weight(1f), style = MaterialTheme.typography.titleSmall)
                    TextButton(onClick = { pours.removeAt(i) }) { Text("Remove") }
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    NumberInput("Grams", pour.grams, { pours[i] = pour.copy(grams = it) }, Modifier.weight(1f))
                    TextInput("End (m:ss)", pour.end, { pours[i] = pour.copy(end = it) }, Modifier.weight(1f))
                    NumberInput("Temp °C", pour.temp, { pours[i] = pour.copy(temp = it) }, Modifier.weight(1f))
                }
                TwoWay("Low", "High", pour.height) { pours[i] = pour.copy(height = it) }
                TwoWay("Slow", "Fast", pour.speed) { pours[i] = pour.copy(speed = it) }
                TwoWay("Center", "Circular", pour.pattern) { pours[i] = pour.copy(pattern = it) }
                if (hasSwitch) {
                    Choices(listOf("Switch open", "Switch closed"), pour.switchOpen?.let { if (it) 0 else 1 }) {
                        pours[i] = pour.copy(switchOpen = it?.let { n -> n == 0 })
                    }
                }
            }
        }
    }
    OutlinedButton(onClick = { pours.add(PourDraft()) }) { Text("Add ${pourName(pours.size).lowercase()}") }
}
