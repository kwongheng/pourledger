package com.pourledger.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.ExperimentalMaterial3Api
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
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import com.pourledger.data.Bag
import com.pourledger.data.Bean
import com.pourledger.data.BeanDao
import com.pourledger.data.Photo
import com.pourledger.data.now
import com.pourledger.scan.BagInfo
import com.pourledger.scan.BagText
import com.pourledger.scan.Gemini
import com.pourledger.scan.readText
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneOffset
import kotlin.coroutines.cancellation.CancellationException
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

    val context = LocalContext.current
    // Photos taken before a new bean is saved. They are linked to it on save.
    var pending by rememberSaveable { mutableStateOf(arrayListOf<String>()) }
    var roastDate by rememberSaveable { mutableStateOf("") }
    var scanning by remember { mutableStateOf(false) }
    var scanMessage by remember { mutableStateOf<String?>(null) }
    var scannedText by remember { mutableStateOf("") }

    LaunchedEffect(id) {
        val existing = dao.get(id)
        saved = existing != null
        bean = existing ?: Bean(id = id)
    }
    val current = bean ?: return

    fun addPhotos(bagId: String?, names: List<String>) {
        scope.launch { names.forEach { dao.save(Photo(beanId = id, bagId = bagId, fileName = it)) } }
    }

    /** Fills only the fields that are still blank, so nothing typed is overwritten. */
    fun scan(names: List<String>) {
        if (names.isEmpty()) return
        scanning = true
        scanMessage = "Reading the photos..."
        scope.launch {
            var failure: String? = null
            var fromAi: BagInfo? = null
            if (Gemini.key(context).isNotEmpty()) {
                try {
                    fromAi = Gemini.read(context, names)
                } catch (e: CancellationException) {
                    throw e
                } catch (e: Exception) {
                    failure = e.message
                }
            }
            // The on-device reader is used when there is no key, or the AI request failed.
            val text = if (fromAi == null) readText(context, names) else ""
            val found = fromAi ?: BagText.parse(text, dao.roasters(), LocalDate.now())
            val filled = mutableListOf<String>()
            fun pick(label: String, old: String, new: String): String {
                if (old.isNotBlank() || new.isBlank()) return old
                filled.add(label)
                return new
            }
            bean?.let { b ->
                bean = b.copy(
                    roaster = pick("roaster", b.roaster, found.roaster),
                    name = pick("name", b.name, found.name),
                    country = pick("country", b.country, found.country),
                    region = pick("region", b.region, found.region),
                    farm = pick("farm", b.farm, found.farm),
                    varietal = pick("varietal", b.varietal, found.varietal),
                    process = pick("process", b.process, found.process),
                    roasterNotes = pick("tasting notes", b.roasterNotes, found.notes),
                )
            }
            if (!saved) roastDate = pick("roast date", roastDate, found.roastDate)
            scannedText = text.trim()
            scanMessage = when {
                fromAi == null && scannedText.isEmpty() -> "No text could be read. Try a closer, sharper photo."
                filled.isEmpty() -> "The photos were read, but no blank field could be filled."
                else -> "Filled in: ${filled.joinToString(", ")}. Please check before saving."
            }
            failure?.let { scanMessage = "AI reading failed (${it}), so the on-phone reader was used. $scanMessage" }
            scanning = false
        }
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
            verticalArrangement = Arrangement.spacedBy(12.dp),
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
            Section("Bag photos") {
                if (!saved) {
                    Text("Start with photos of the front and back of the bag, and the details are filled in for you.")
                    PhotoStrip(
                        pending.map { Photo(id = it, beanId = id, fileName = it) },
                        onAdd = { names ->
                            pending = ArrayList(pending + names)
                            if (Gemini.key(context).isEmpty()) scan(pending)
                        },
                        onDelete = { photo -> pending = ArrayList(pending - photo.fileName) },
                    )
                } else {
                    PhotoStrip(photos.filter { it.bagId == null }, onAdd = { addPhotos(null, it); if (Gemini.key(context).isEmpty()) scan(it) }, onDelete = ::removePhoto)
                }
                val available = if (saved) photos.map { it.fileName } else pending
                if (available.isNotEmpty()) {
                    OutlinedButton(enabled = !scanning, onClick = { scan(available) }) { Text("Read details from photos") }
                }
                scanMessage?.let { Text(it) }
                if (scannedText.isNotEmpty()) {
                    var show by remember { mutableStateOf(false) }
                    TextButton(onClick = { show = !show }) { Text(if (show) "Hide text found" else "Show text found") }
                    if (show) SelectionContainer { Text(scannedText) }
                }
            }
            Section("Details") {
            field("Roaster", current.roaster, { bean = current.copy(roaster = it) })
            field("Bean name", current.name, { bean = current.copy(name = it) })
            field("Country", current.country, { bean = current.copy(country = it) })
            field("Region", current.region, { bean = current.copy(region = it) })
            field("Farm", current.farm, { bean = current.copy(farm = it) })
            field("Varietal", current.varietal, { bean = current.copy(varietal = it) })
            field("Process", current.process, { bean = current.copy(process = it) })
            field("Roaster's tasting notes", current.roasterNotes, { bean = current.copy(roasterNotes = it) }, lines = 3)
            val dateOk = roastDate.isBlank() || runCatching { LocalDate.parse(roastDate.trim()) }.isSuccess
            if (!saved) {
                field("Roast date (yyyy-mm-dd, optional)", roastDate, { roastDate = it })
                if (!dateOk) Text("Write the date like 2026-12-24.")
            }
            Button(
                enabled = current.name.isNotBlank() && !scanning && (saved || dateOk),
                onClick = {
                    scope.launch {
                        dao.save(current.copy(updatedAt = now()))
                        if (!saved) {
                            pending.forEach { dao.save(Photo(beanId = id, fileName = it)) }
                            pending = arrayListOf()
                            if (roastDate.isNotBlank()) dao.save(Bag(beanId = id, roastDate = roastDate.trim()))
                            roastDate = ""
                        }
                        saved = true
                    }
                },
            ) { Text("Save bean") }
            }

            // Bags and photos point at the bean, so it has to exist first.
            if (!saved) {
                Text("Save the bean to add more bags.")
                return@Column
            }

            Section("Bags") {
            bags.forEach { bag ->
                key(bag.id) {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text("Roasted ${bag.roastDate}", Modifier.weight(1f))
                        TextButton(onClick = { confirmDelete = { dao.deleteBag(bag.id) } }) { Text("Delete bag") }
                    }
                    PhotoStrip(photos.filter { it.bagId == bag.id }, onAdd = { addPhotos(bag.id, it) }, onDelete = ::removePhoto)
                }
            }
            OutlinedButton(onClick = { pickingDate = true }) { Text("Add bag (pick roast date)") }
            }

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
