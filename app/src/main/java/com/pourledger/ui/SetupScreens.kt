package com.pourledger.ui

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.pourledger.data.*
import kotlinx.coroutines.launch

@Composable
private fun NameList(title: String, items: List<Pair<String, String>>, onAdd: (String) -> Unit, onDelete: (String) -> Unit, extra: @Composable () -> Unit = {}) {
    var name by remember { mutableStateOf("") }
    Text(title, style = MaterialTheme.typography.titleMedium)
    items.forEach { (id, label) ->
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(label, Modifier.weight(1f))
            TextButton(onClick = { onDelete(id) }) { Text("Remove") }
        }
    }
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        TextInput("Name", name, { name = it }, Modifier.weight(1f))
        Button(enabled = name.isNotBlank(), onClick = { onAdd(name.trim()); name = "" }) { Text("Add") }
    }
    extra()
    HorizontalDivider()
}

/** Read from the installed app, so it always matches the build on the phone. */
@Composable
private fun AppVersion() {
    val context = LocalContext.current
    val info = remember { context.packageManager.getPackageInfo(context.packageName, 0) }
    Text(
        "PourLedger version ${info.versionName}",
        style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        textAlign = TextAlign.Center,
        modifier = Modifier.fillMaxWidth().padding(8.dp),
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SetupScreen() {
    Scaffold(topBar = { TopAppBar(title = { Text("Setup") }) }) { padding ->
        Column(
            Modifier.padding(padding).imePadding().fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            SyncSection()
            AiSection()
            AppVersion()
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun GearScreen(dao: SetupDao, onStructure: (String) -> Unit) {
    val scope = rememberCoroutineScope()
    val grinders by remember { dao.grinders() }.collectAsState(emptyList())
    val drippers by remember { dao.drippers() }.collectAsState(emptyList())
    val papers by remember { dao.papers() }.collectAsState(emptyList())
    val structures by remember { dao.structures() }.collectAsState(emptyList())
    var newHasSwitch by remember { mutableStateOf(false) }

    Scaffold(topBar = { TopAppBar(title = { Text("Gear and recipes") }) }) { padding ->
        Column(
            Modifier.padding(padding).imePadding().fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Text("Pour structures", style = MaterialTheme.typography.titleMedium)
            structures.filter { !it.deleted }.forEach { s ->
                ListItem(
                    headlineContent = { Text(s.name) },
                    supportingContent = { if (s.hybrid) Text("Hybrid") },
                    modifier = Modifier.clickable { onStructure(s.id) },
                )
            }
            Button(onClick = { onStructure(newId()) }) { Text("New pour structure") }
            HorizontalDivider()

            NameList(
                "Grinders", grinders.filter { !it.deleted }.map { it.id to it.name },
                onAdd = { scope.launch { dao.save(Grinder(name = it)) } },
                onDelete = { id -> scope.launch { dao.save(grinders.first { it.id == id }.copy(deleted = true, updatedAt = now())) } },
            )
            NameList(
                "Drippers", drippers.filter { !it.deleted }.map { it.id to if (it.hasSwitch) "${it.name} (switch)" else it.name },
                onAdd = { scope.launch { dao.save(Dripper(name = it, hasSwitch = newHasSwitch)); newHasSwitch = false } },
                onDelete = { id -> scope.launch { dao.save(drippers.first { it.id == id }.copy(deleted = true, updatedAt = now())) } },
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Checkbox(checked = newHasSwitch, onCheckedChange = { newHasSwitch = it })
                    Text("The dripper I am adding has a switch")
                }
            }
            NameList(
                "Paper types", papers.filter { !it.deleted }.map { it.id to it.name },
                onAdd = { scope.launch { dao.save(Paper(name = it)) } },
                onDelete = { id -> scope.launch { dao.save(papers.first { it.id == id }.copy(deleted = true, updatedAt = now())) } },
            )
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun StructureScreen(dao: SetupDao, id: String, onBack: () -> Unit) {
    val scope = rememberCoroutineScope()
    var structure by remember { mutableStateOf<PourStructure?>(null) }
    var existing by remember { mutableStateOf(false) }
    val pours = remember { mutableStateListOf<PourDraft>() }

    LaunchedEffect(id) {
        val found = dao.structure(id)
        existing = found != null
        pours.clear()
        pours.addAll(if (found != null) dao.pours(id).map { it.step.toDraft() } else listOf(PourDraft()))
        structure = found ?: PourStructure(id = id, name = "")
    }
    val current = structure ?: return
    val steps = toSteps(pours, current.hybrid)

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Pour structure") },
                navigationIcon = { TextButton(onClick = onBack) { Text("Back") } },
            )
        },
    ) { padding ->
        Column(
            Modifier.padding(padding).imePadding().fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            TextInput("Name", current.name, { structure = current.copy(name = it) })
            Row(verticalAlignment = Alignment.CenterVertically) {
                Checkbox(checked = current.hybrid, onCheckedChange = { structure = current.copy(hybrid = it) })
                Text("Hybrid (uses a switch)")
            }
            PourEditor(pours, current.hybrid)
            if (steps == null) Text("Every pour needs grams and an end time.", color = MaterialTheme.colorScheme.error)
            Button(
                enabled = current.name.isNotBlank() && steps != null,
                onClick = {
                    scope.launch {
                        dao.saveStructure(current.copy(updatedAt = now()), steps!!)
                        onBack()
                    }
                },
            ) { Text("Save") }
            if (existing) {
                TextButton(onClick = {
                    scope.launch {
                        dao.save(current.copy(deleted = true, updatedAt = now()))
                        onBack()
                    }
                }) { Text("Delete structure") }
            }
        }
    }
}
