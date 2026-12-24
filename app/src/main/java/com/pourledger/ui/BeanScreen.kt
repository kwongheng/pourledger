package com.pourledger.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.pourledger.data.Bag
import com.pourledger.data.Bean
import com.pourledger.data.BeanDao
import com.pourledger.data.Photo
import com.pourledger.data.now
import java.time.Instant
import java.time.ZoneOffset
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun BeanScreen(dao: BeanDao, id: String, onBack: () -> Unit) {
    val scope = rememberCoroutineScope()
    var bean by remember { mutableStateOf<Bean?>(null) }
    var saved by remember { mutableStateOf(false) }
    var pickingDate by remember { mutableStateOf(false) }
    var confirmDelete by remember { mutableStateOf<(suspend () -> Unit)?>(null) }
    val bags by remember(id) { dao.bags(id) }.collectAsState(emptyList())
    val photos by remember(id) { dao.photos(id) }.collectAsState(emptyList())

    LaunchedEffect(id) {
        val existing = dao.get(id)
        saved = existing != null
        bean = existing ?: Bean(id = id)
    }
    val current = bean ?: return

    fun addPhoto(bagId: String?, name: String) {
        scope.launch { dao.save(Photo(beanId = id, bagId = bagId, fileName = name)) }
    }
    fun removePhoto(photo: Photo) {
        scope.launch { dao.deletePhoto(photo.id) }
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(if (saved) "Bean" else "New bean") },
                navigationIcon = { TextButton(onClick = onBack) { Text("Back") } },
            )
        },
    ) { padding ->
        Column(
            Modifier.padding(padding).imePadding().fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            @Composable
            fun field(label: String, value: String, change: (String) -> Unit, lines: Int = 1) {
                OutlinedTextField(
                    value = value,
                    onValueChange = change,
                    label = { Text(label) },
                    singleLine = lines == 1,
                    minLines = lines,
                    modifier = Modifier.fillMaxWidth(),
                )
            }
            field("Roaster", current.roaster, { bean = current.copy(roaster = it) })
            field("Bean name", current.name, { bean = current.copy(name = it) })
            field("Country", current.country, { bean = current.copy(country = it) })
            field("Region", current.region, { bean = current.copy(region = it) })
            field("Farm", current.farm, { bean = current.copy(farm = it) })
            field("Varietal", current.varietal, { bean = current.copy(varietal = it) })
            field("Process", current.process, { bean = current.copy(process = it) })
            field("Roaster's tasting notes", current.roasterNotes, { bean = current.copy(roasterNotes = it) }, lines = 3)
            Button(
                enabled = current.name.isNotBlank(),
                onClick = {
                    scope.launch {
                        dao.save(current.copy(updatedAt = now()))
                        saved = true
                    }
                },
            ) { Text("Save bean") }

            // Bags and photos point at the bean, so it has to exist first.
            if (!saved) {
                Text("Save the bean to add photos and bags.")
                return@Column
            }

            HorizontalDivider()
            Text("Bean photos", style = MaterialTheme.typography.titleMedium)
            PhotoStrip(photos.filter { it.bagId == null }, onAdd = { addPhoto(null, it) }, onDelete = ::removePhoto)

            HorizontalDivider()
            Text("Bags", style = MaterialTheme.typography.titleMedium)
            bags.forEach { bag ->
                key(bag.id) {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text("Roasted ${bag.roastDate}", Modifier.weight(1f))
                        TextButton(onClick = { confirmDelete = { dao.deleteBag(bag.id) } }) { Text("Delete bag") }
                    }
                    PhotoStrip(photos.filter { it.bagId == bag.id }, onAdd = { addPhoto(bag.id, it) }, onDelete = ::removePhoto)
                }
            }
            OutlinedButton(onClick = { pickingDate = true }) { Text("Add bag (pick roast date)") }

            HorizontalDivider()
            TextButton(onClick = { confirmDelete = { dao.deleteBean(id); onBack() } }) { Text("Delete bean") }
        }
    }

    if (pickingDate) {
        val state = rememberDatePickerState()
        DatePickerDialog(
            onDismissRequest = { pickingDate = false },
            confirmButton = {
                TextButton(
                    enabled = state.selectedDateMillis != null,
                    onClick = {
                        val date = Instant.ofEpochMilli(state.selectedDateMillis!!).atZone(ZoneOffset.UTC).toLocalDate()
                        scope.launch { dao.save(Bag(beanId = id, roastDate = date.toString())) }
                        pickingDate = false
                    },
                ) { Text("Add") }
            },
            dismissButton = { TextButton(onClick = { pickingDate = false }) { Text("Cancel") } },
        ) { DatePicker(state) }
    }

    confirmDelete?.let { action ->
        AlertDialog(
            onDismissRequest = { confirmDelete = null },
            title = { Text("Delete?") },
            text = { Text("Its photos are removed from the library too.") },
            confirmButton = { TextButton(onClick = { confirmDelete = null; scope.launch { action() } }) { Text("Delete") } },
            dismissButton = { TextButton(onClick = { confirmDelete = null }) { Text("Cancel") } },
        )
    }
}
