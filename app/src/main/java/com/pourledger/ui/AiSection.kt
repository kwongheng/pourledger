package com.pourledger.ui

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import com.pourledger.scan.AiProfile
import com.pourledger.scan.AiStore
import com.pourledger.scan.Provider

private fun masked(key: String) = if (key.length > 8) "••••" + key.takeLast(4) else "••••"

@Composable
fun AiSection() {
    val context = LocalContext.current
    var profiles by remember { mutableStateOf(AiStore.profiles(context)) }
    var activeId by remember { mutableStateOf(AiStore.active(context)?.id) }
    var editing by remember { mutableStateOf<AiProfile?>(null) }
    var removing by remember { mutableStateOf<AiProfile?>(null) }

    fun refresh() {
        profiles = AiStore.profiles(context)
        activeId = AiStore.active(context)?.id
    }

    fun choose(id: String?) {
        AiStore.choose(context, id)
        refresh()
    }

    Section("AI photo reading") {
        Text("Choose what reads your bag photos. With a key, photos are sent to that company, under its terms and prices.")
        val current = profiles.firstOrNull { it.id == activeId }
        Text(
            if (current == null) "In use: on this phone, no key needed."
            else "In use: ${current.name} (${current.model}), " +
                if (current.key.isEmpty()) "no key saved." else "key saved ${masked(current.key)}",
            style = MaterialTheme.typography.titleSmall,
        )
        Row(verticalAlignment = Alignment.CenterVertically) {
            RadioButton(selected = activeId == null, onClick = { choose(null) })
            Text("On this phone (no key)")
        }
        profiles.forEach { p ->
            Row(verticalAlignment = Alignment.CenterVertically) {
                RadioButton(selected = activeId == p.id, onClick = { choose(p.id) })
                Column(Modifier.weight(1f)) {
                    Text(p.name)
                    Text("${p.provider.label}, ${p.model}", style = MaterialTheme.typography.bodySmall)
                    Text(
                        if (p.key.isEmpty()) "No key saved" else "✓ Key saved ${masked(p.key)}",
                        style = MaterialTheme.typography.labelMedium,
                        color = if (p.key.isEmpty()) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.primary,
                    )
                    Row {
                        TextButton(onClick = { editing = p }) { Text("Edit / replace key") }
                        TextButton(onClick = { removing = p }) { Text("Remove") }
                    }
                }
            }
        }
        Button(onClick = { editing = AiProfile() }) { Text("Add key") }
    }

    editing?.let { start ->
        KeyDialog(start, onDismiss = { editing = null }) {
            AiStore.save(context, it)
            editing = null
            refresh()
        }
    }

    removing?.let { p ->
        AlertDialog(
            onDismissRequest = { removing = null },
            title = { Text("Remove ${p.name}?") },
            text = { Text("The key is deleted from this phone.") },
            confirmButton = {
                TextButton(onClick = { AiStore.remove(context, p.id); removing = null; refresh() }) { Text("Remove") }
            },
            dismissButton = { TextButton(onClick = { removing = null }) { Text("Cancel") } },
        )
    }
}

@Composable
private fun KeyDialog(start: AiProfile, onDismiss: () -> Unit, onSave: (AiProfile) -> Unit) {
    val context = LocalContext.current
    var name by remember { mutableStateOf(start.name) }
    var provider by remember { mutableStateOf(start.provider) }
    var model by remember { mutableStateOf(start.model) }
    var key by remember { mutableStateOf("") }
    var baseUrl by remember { mutableStateOf(start.baseUrl) }
    var newModel by remember { mutableStateOf("") }
    var added by remember(provider) { mutableStateOf(AiStore.customModels(context, provider)) }

    val models = (provider.models + added + model).filter { it.isNotBlank() }.distinct()
    // A saved key is only reused for the same service, so it is never sent somewhere else.
    val sameService = provider == start.provider && baseUrl.trim() == start.baseUrl
    val finalKey = key.trim().ifEmpty { if (sameService) start.key else "" }
    val addressOk = provider != Provider.CUSTOM || baseUrl.trim().startsWith("https://")

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (start.key.isEmpty()) "Add key" else "Edit key") },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                TextInput("Name (your label)", name, { name = it })
                Picker("Service", provider.name, Provider.entries.map { it.name to it.label }, { picked ->
                    if (picked != null && picked != provider.name) {
                        provider = Provider.valueOf(picked)
                        model = provider.models.firstOrNull().orEmpty()
                    }
                }, allowNone = false)
                if (provider == Provider.CUSTOM) TextInput("Address (https://.../v1)", baseUrl, { baseUrl = it })
                Picker("Model", model, models.map { it to it }, { model = it.orEmpty() }, allowNone = false)
                TextInput("New model ID", newModel, { newModel = it })
                Row {
                    TextButton(
                        enabled = newModel.isNotBlank(),
                        onClick = {
                            val id = newModel.trim()
                            added = (added + id).distinct()
                            AiStore.setCustomModels(context, provider, added)
                            model = id
                            newModel = ""
                        },
                    ) { Text("Add model") }
                    if (model in added) {
                        TextButton(onClick = {
                            added = added - model
                            AiStore.setCustomModels(context, provider, added)
                            model = provider.models.firstOrNull().orEmpty()
                        }) { Text("Remove model") }
                    }
                }
                if (sameService && start.key.isNotEmpty()) {
                    Text("✓ A key is already saved (${masked(start.key)}). Type below only to replace it.")
                } else {
                    val others = AiStore.profiles(context).filter { it.id != start.id && it.provider == provider }
                    if (others.isNotEmpty()) {
                        Text("You already have a saved key for this service: ${others.joinToString { it.name }}.")
                    }
                }
                OutlinedTextField(
                    value = key, onValueChange = { key = it }, singleLine = true,
                    label = { Text(if (sameService && start.key.isNotEmpty()) "Replacement key (optional)" else "API key") },
                    visualTransformation = PasswordVisualTransformation(), modifier = Modifier.fillMaxWidth(),
                )
            }
        },
        confirmButton = {
            TextButton(
                enabled = finalKey.isNotEmpty() && model.isNotBlank() && addressOk,
                onClick = {
                    onSave(
                        start.copy(
                            name = name.trim().ifEmpty { provider.label }, provider = provider, model = model,
                            key = finalKey, baseUrl = if (provider == Provider.CUSTOM) baseUrl.trim() else "",
                        )
                    )
                },
            ) { Text("Save") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } },
    )
}
