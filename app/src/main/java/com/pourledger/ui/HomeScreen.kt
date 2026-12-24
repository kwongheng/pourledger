package com.pourledger.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.pourledger.data.BeanDao
import com.pourledger.data.BrewDao
import java.text.DateFormat
import java.time.LocalTime
import java.util.Date
import java.util.Locale

@Composable
fun HomeScreen(
    beans: BeanDao,
    brews: BrewDao,
    onNewBrew: () -> Unit,
    onRepeat: (String) -> Unit,
    onNewBean: () -> Unit,
    onOpenBrew: (String) -> Unit,
) {
    val rows by remember { brews.list() }.collectAsState(emptyList())
    val beanList by remember { beans.search("") }.collectAsState(emptyList())
    val greeting = when (LocalTime.now().hour) {
        in 5..11 -> "Good morning"
        in 12..17 -> "Good afternoon"
        else -> "Good evening"
    }
    val last = rows.firstOrNull()

    Column(
        Modifier.fillMaxSize().statusBarsPadding().verticalScroll(rememberScrollState()).padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        Column(
            Modifier.fillMaxWidth().clip(MaterialTheme.shapes.large)
                .background(Brush.linearGradient(listOf(Color(0xFF4E2C17), Color(0xFF9A6039))))
                .padding(24.dp),
        ) {
            Text(greeting, color = Color(0xFFFFDCC4), style = MaterialTheme.typography.titleMedium)
            Text("PourLedger", color = Color.White, style = MaterialTheme.typography.displaySmall, fontWeight = FontWeight.Bold)
            Text("${beanList.size} beans · ${rows.size} brews", color = Color(0xFFFFDCC4))
        }

        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            Button(onClick = onNewBrew, modifier = Modifier.weight(1f).height(64.dp), shape = MaterialTheme.shapes.medium) {
                Text("New brew")
            }
            FilledTonalButton(onClick = onNewBean, modifier = Modifier.weight(1f).height(64.dp), shape = MaterialTheme.shapes.medium) {
                Text("Add bean")
            }
        }

        Section("Last pour") {
            if (last == null) {
                Text("Nothing yet. Add a bean and a bag, then log your first brew.")
            } else {
                val brew = last.brew
                Column(Modifier.fillMaxWidth().clickable { onOpenBrew(brew.id) }) {
                    Text(last.beanName, style = MaterialTheme.typography.headlineSmall)
                    Text(
                        "${last.roaster} · " +
                            DateFormat.getDateTimeInstance(DateFormat.MEDIUM, DateFormat.SHORT).format(Date(brew.brewedAt)),
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    Stat("Dose", "${show(brew.doseG)} g")
                    Stat("Water", brew.waterInG?.let { "${show(it)} g" } ?: "-")
                    Stat("EY", brew.extractionYield?.let { String.format(Locale.US, "%.1f%%", it) } ?: "-")
                    Stat("Rating", brew.rating?.let { "$it/10" } ?: "-")
                }
                if (brew.notes.isNotBlank()) Text(brew.notes, maxLines = 2)
                OutlinedButton(onClick = { onRepeat(brew.id) }, modifier = Modifier.fillMaxWidth()) {
                    Text("Brew this recipe again")
                }
            }
        }

        SyncSection()
    }
}

@Composable
private fun Stat(label: String, value: String) {
    Column {
        Text(value, style = MaterialTheme.typography.titleLarge)
        Text(label, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}
