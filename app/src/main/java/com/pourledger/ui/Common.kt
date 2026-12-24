package com.pourledger.ui

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp

@Composable
fun TextInput(label: String, value: String, onChange: (String) -> Unit, modifier: Modifier = Modifier.fillMaxWidth(), lines: Int = 1) {
    OutlinedTextField(
        value = value, onValueChange = onChange, label = { Text(label) },
        singleLine = lines == 1, minLines = lines, modifier = modifier,
    )
}

@Composable
fun NumberInput(label: String, value: String, onChange: (String) -> Unit, modifier: Modifier = Modifier.fillMaxWidth()) {
    OutlinedTextField(
        value = value, onValueChange = onChange, label = { Text(label) }, singleLine = true,
        isError = value.isNotBlank() && number(value) == null,
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
        modifier = modifier,
    )
}

/** A button that opens a list. options are id to label; a null id means nothing chosen. */
@Composable
fun Picker(label: String, selected: String?, options: List<Pair<String, String>>, onPick: (String?) -> Unit, allowNone: Boolean = true) {
    var open by remember { mutableStateOf(false) }
    val current = options.firstOrNull { it.first == selected }?.second ?: "Choose"
    Box {
        OutlinedButton(onClick = { open = true }, modifier = Modifier.fillMaxWidth()) { Text("$label: $current") }
        DropdownMenu(expanded = open, onDismissRequest = { open = false }) {
            if (allowNone) DropdownMenuItem(text = { Text("None") }, onClick = { onPick(null); open = false })
            options.forEach { (id, name) ->
                DropdownMenuItem(text = { Text(name) }, onClick = { onPick(id); open = false })
            }
        }
    }
}

/** A row of choices; tapping the chosen one again clears it. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun Choices(labels: List<String>, selected: Int?, onPick: (Int?) -> Unit) {
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        labels.forEachIndexed { i, label ->
            FilterChip(selected = selected == i, onClick = { onPick(if (selected == i) null else i) }, label = { Text(label) })
        }
    }
}

fun number(text: String): Double? = text.trim().replace(',', '.').toDoubleOrNull()?.takeIf { it >= 0 && it.isFinite() }

fun show(value: Double?): String = when {
    value == null -> ""
    value % 1.0 == 0.0 -> value.toLong().toString()
    else -> value.toString()
}

/** Accepts "90" or "1:30". */
fun seconds(text: String): Int? {
    val parts = text.trim().split(":").map { it.toIntOrNull() ?: return null }
    if (parts.any { it < 0 }) return null
    return when (parts.size) {
        1 -> parts[0]
        2 -> parts[0] * 60 + parts[1]
        else -> null
    }
}

fun clock(total: Int?): String = if (total == null) "" else "${total / 60}:${(total % 60).toString().padStart(2, '0')}"
