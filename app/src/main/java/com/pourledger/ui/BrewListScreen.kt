package com.pourledger.ui

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.unit.dp
import com.pourledger.data.BrewDao
import java.text.DateFormat
import java.util.Date
import java.util.Locale

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun BrewListScreen(dao: BrewDao, onOpen: (String) -> Unit, onAdd: () -> Unit) {
    val rows by remember { dao.list() }.collectAsState(emptyList())
    Scaffold(
        topBar = { TopAppBar(title = { Text("Brews") }) },
        floatingActionButton = { ExtendedFloatingActionButton(onClick = onAdd) { Text("Log brew") } },
    ) { padding ->
        Column(Modifier.padding(padding).fillMaxSize()) {
            if (rows.isEmpty()) Text("No brews yet. Add a bag to a bean, then log a brew.", Modifier.padding(16.dp))
            LazyColumn {
                items(rows, key = { it.brew.id }) { row ->
                    val brew = row.brew
                    val details = listOfNotNull(
                        DateFormat.getDateTimeInstance(DateFormat.MEDIUM, DateFormat.SHORT).format(Date(brew.brewedAt)),
                        brew.rating?.let { "$it/10" },
                        brew.extractionYield?.let { "EY ${String.format(Locale.US, "%.1f", it)}%" },
                    )
                    ListItem(
                        headlineContent = { Text(row.beanName) },
                        supportingContent = { Text(details.joinToString(" · ")) },
                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 6.dp)
                            .clip(MaterialTheme.shapes.medium)
                            .clickable { onOpen(brew.id) },
                        colors = ListItemDefaults.colors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow),
                        tonalElevation = 1.dp,
                    )
                }
            }
        }
    }
}
