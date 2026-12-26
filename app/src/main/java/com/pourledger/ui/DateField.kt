package com.pourledger.ui

import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import java.time.LocalDate
import java.time.ZoneOffset
import java.time.format.DateTimeFormatter
import java.time.format.FormatStyle

/** A button showing a date; tapping it opens a calendar. Future dates cannot be picked. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DateField(label: String, date: LocalDate?, onPick: (LocalDate?) -> Unit, allowClear: Boolean = false) {
    var open by remember { mutableStateOf(false) }
    val shown = date?.format(DateTimeFormatter.ofLocalizedDate(FormatStyle.MEDIUM)) ?: "Choose date"

    Row {
        OutlinedButton(onClick = { open = true }, modifier = Modifier.weight(1f)) { Text("$label: $shown") }
        if (allowClear && date != null) TextButton(onClick = { onPick(null) }) { Text("Clear") }
    }

    if (open) {
        // The calendar works in UTC midnights, whatever the phone's time zone.
        fun millis(d: LocalDate) = d.atStartOfDay(ZoneOffset.UTC).toInstant().toEpochMilli()
        val latest = millis(LocalDate.now())
        val state = rememberDatePickerState(
            initialSelectedDateMillis = date?.let(::millis),
            selectableDates = object : SelectableDates {
                override fun isSelectableDate(utcTimeMillis: Long) = utcTimeMillis <= latest
            },
        )
        DatePickerDialog(
            onDismissRequest = { open = false },
            confirmButton = {
                TextButton(
                    enabled = state.selectedDateMillis != null,
                    onClick = {
                        state.selectedDateMillis?.let {
                            onPick(java.time.Instant.ofEpochMilli(it).atZone(ZoneOffset.UTC).toLocalDate())
                        }
                        open = false
                    },
                ) { Text("OK") }
            },
            dismissButton = { TextButton(onClick = { open = false }) { Text("Cancel") } },
        ) { DatePicker(state) }
    }
}

/** Reads a stored yyyy-MM-dd date; null if blank or unreadable. */
fun storedDate(text: String): LocalDate? = runCatching { LocalDate.parse(text) }.getOrNull()
