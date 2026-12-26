package com.pourledger.ui

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.pourledger.data.*
import java.time.Instant
import java.time.ZoneId
import java.util.Locale
import kotlinx.coroutines.launch

private val levels = listOf("None", "Low", "Medium", "High")

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun BrewScreen(dao: BrewDao, setup: SetupDao, id: String, copyFrom: String?, onBack: () -> Unit) {
    val scope = rememberCoroutineScope()
    val bags by remember { dao.bagChoices() }.collectAsState(emptyList())
    val grinders by remember { setup.grinders() }.collectAsState(emptyList())
    val drippers by remember { setup.drippers() }.collectAsState(emptyList())
    val papers by remember { setup.papers() }.collectAsState(emptyList())
    val structures by remember { setup.structures() }.collectAsState(emptyList())

    var loaded by remember { mutableStateOf(false) }
    var existing by remember { mutableStateOf<Brew?>(null) }
    var brewId by remember { mutableStateOf(id) }
    var confirmDelete by remember { mutableStateOf(false) }
    var brewedAt by remember { mutableStateOf(now()) }

    var bagId by remember { mutableStateOf<String?>(null) }
    var grinderId by remember { mutableStateOf<String?>(null) }
    var dripperId by remember { mutableStateOf<String?>(null) }
    var paperId by remember { mutableStateOf<String?>(null) }
    var structureId by remember { mutableStateOf<String?>(null) }
    var grind by remember { mutableStateOf("") }
    var temp by remember { mutableStateOf("") }
    var dose by remember { mutableStateOf("") }
    var waterIn by remember { mutableStateOf("") }
    var out by remember { mutableStateOf("") }
    var time by remember { mutableStateOf("") }
    var tds by remember { mutableStateOf("") }
    var acidity by remember { mutableStateOf<Int?>(null) }
    var sweetness by remember { mutableStateOf<Int?>(null) }
    var bitterness by remember { mutableStateOf("") }
    var aroma by remember { mutableStateOf("") }
    var notes by remember { mutableStateOf("") }
    var rating by remember { mutableStateOf<Int?>(null) }
    val pours = remember { mutableStateListOf<PourDraft>() }

    suspend fun applyRecipe(b: Brew) {
        grinderId = b.grinderId; dripperId = b.dripperId; paperId = b.paperId
        structureId = b.structureId; grind = b.grindSetting; temp = show(b.waterTempC)
        dose = show(b.doseG); waterIn = show(b.waterInG)
        val copy = dao.pours(b.id).map { it.step.toDraft() }
        pours.clear()
        pours.addAll(copy)
    }

    LaunchedEffect(id) {
        val b = dao.get(id)
        if (b != null) {
            existing = b
            brewedAt = b.brewedAt
            bagId = b.bagId; applyRecipe(b)
            out = show(b.beverageOutG); time = clock(b.totalSeconds); tds = show(b.tdsPercent)
            acidity = b.acidity; sweetness = b.sweetness; bitterness = b.bitterness
            aroma = b.aroma; notes = b.notes; rating = b.rating
        } else if (copyFrom != null) {
            dao.get(copyFrom)?.let { source -> bagId = source.bagId; applyRecipe(source) }
        }
        loaded = true
    }
    if (!loaded) return

    val hasSwitch = drippers.any { it.id == dripperId && it.hasSwitch } ||
        structures.any { it.id == structureId && it.hybrid } || pours.any { it.switchOpen != null }
    val steps = toSteps(pours, hasSwitch)
    val pourTotal = pours.sumOf { number(it.grams) ?: 0.0 }
    val doseG = number(dose)
    val tdsValue = number(tds)
    val outG = number(out)
    val yieldText = if (doseG != null && doseG > 0 && tdsValue != null && outG != null)
        String.format(Locale.US, "%.1f%%", tdsValue * outG / doseG) else "needs dose, water out and TDS"

    val problem = when {
        bagId == null -> "Choose a bag of beans."
        doseG == null || doseG <= 0 -> "Enter the bean dose."
        steps == null -> "Every pour needs grams and an end time."
        listOf(temp, waterIn, out, tds).any { it.isNotBlank() && number(it) == null } -> "Check the numbers marked in red."
        time.isNotBlank() && seconds(time) == null -> "Enter the total time as m:ss."
        else -> null
    }

    fun save() {
        val brew = (existing ?: Brew(id = brewId, bagId = bagId!!, doseG = doseG!!)).copy(
            brewedAt = brewedAt, bagId = bagId!!, grinderId = grinderId, grindSetting = grind, dripperId = dripperId,
            paperId = paperId, structureId = structureId, waterTempC = number(temp), doseG = doseG!!,
            waterInG = number(waterIn) ?: pourTotal.takeIf { it > 0 }, beverageOutG = outG,
            totalSeconds = seconds(time), tdsPercent = tdsValue, acidity = acidity, sweetness = sweetness,
            bitterness = bitterness, aroma = aroma, notes = notes, rating = rating, updatedAt = now(),
        )
        val toSave = steps!!
        scope.launch { dao.save(brew, toSave); onBack() }
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(if (existing == null) "New brew" else "Brew") },
                navigationIcon = { TextButton(onClick = onBack) { Text("Back") } },
            )
        },
    ) { padding ->
        Column(
            Modifier.padding(padding).imePadding().fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            if (existing == null) {
                FilledTonalButton(
                    onClick = {
                        scope.launch {
                            dao.latest()?.let { source ->
                                if (bagId == null) bagId = source.bagId
                                applyRecipe(source)
                            }
                        }
                    },
                    modifier = Modifier.fillMaxWidth(),
                ) { Text("Use my last recipe") }
            }
            Section("Beans and gear") {
            val brewed = Instant.ofEpochMilli(brewedAt).atZone(ZoneId.systemDefault())
            DateField("Brew date", brewed.toLocalDate(), { picked ->
                // Keeps the time of day, so brews on one day stay in order.
                if (picked != null) brewedAt = brewed.with(picked).toInstant().toEpochMilli()
            })
            Picker(
                "Beans", bagId,
                bags.filter { !it.gone || it.bagId == bagId }
                    .map { it.bagId to "${it.beanName}, ${it.roaster} (roasted ${it.roastDate})" },
                { bagId = it }, allowNone = false,
            )
            if (bags.none { !it.gone }) Text("Open a bean in the Beans tab and add a bag first.")
            Picker("Grinder", grinderId, grinders.filter { !it.deleted || it.id == grinderId }.map { it.id to it.name }, { grinderId = it })
            TextInput("Grinder setting", grind, { grind = it })
            Picker("Dripper", dripperId, drippers.filter { !it.deleted || it.id == dripperId }.map { it.id to it.name }, { dripperId = it })
            Picker("Paper", paperId, papers.filter { !it.deleted || it.id == paperId }.map { it.id to it.name }, { paperId = it })
            NumberInput("Bean dose (g)", dose, { dose = it })
            NumberInput("Water temperature (°C)", temp, { temp = it })

            }
            Section("Pour recipe") {
            Picker(
                "Pour structure", structureId,
                structures.filter { !it.deleted || it.id == structureId }.map { it.id to it.name },
                { picked ->
                    structureId = picked
                    if (picked != null) scope.launch {
                        val copy = setup.pours(picked).map { it.step.toDraft() }
                        pours.clear()
                        pours.addAll(copy)
                    }
                },
            )
            PourEditor(pours, hasSwitch)

            }
            Section("Results") {
            NumberInput("Total water in (g), blank = ${show(pourTotal)}", waterIn, { waterIn = it })
            NumberInput("Water out (g)", out, { out = it })
            TextInput("Total brew time (m:ss)", time, { time = it })
            NumberInput("TDS (%)", tds, { tds = it })
            Text("Extraction yield: $yieldText", style = MaterialTheme.typography.titleMedium)

            }
            Section("Taste") {
            Text("Acidity")
            Choices(levels, acidity) { acidity = it }
            Text("Sweetness")
            Choices(levels, sweetness) { sweetness = it }
            TextInput("Dryness / bitterness", bitterness, { bitterness = it })
            TextInput("Aroma", aroma, { aroma = it })
            TextInput("My tasting notes", notes, { notes = it }, lines = 4)
            Picker("Rating", rating?.toString(), (1..10).map { "$it" to "$it" }, { rating = it?.toInt() })
            }

            if (problem != null) Text(problem, color = MaterialTheme.colorScheme.error)
            Button(enabled = problem == null, onClick = ::save, modifier = Modifier.fillMaxWidth().height(56.dp)) { Text("Save brew") }

            if (existing != null) {
                // Starts a new brew with the same recipe and blank results.
                OutlinedButton(onClick = {
                    existing = null
                    brewId = newId()
                    brewedAt = now()
                    out = ""; time = ""; tds = ""; acidity = null; sweetness = null
                    bitterness = ""; aroma = ""; notes = ""; rating = null
                }) { Text("Brew this recipe again") }
                TextButton(onClick = { confirmDelete = true }) { Text("Delete brew") }
            }
        }
    }

    if (confirmDelete) {
        AlertDialog(
            onDismissRequest = { confirmDelete = false },
            title = { Text("Delete this brew?") },
            confirmButton = {
                TextButton(onClick = { confirmDelete = false; scope.launch { dao.delete(brewId); onBack() } }) { Text("Delete") }
            },
            dismissButton = { TextButton(onClick = { confirmDelete = false }) { Text("Cancel") } },
        )
    }
}
