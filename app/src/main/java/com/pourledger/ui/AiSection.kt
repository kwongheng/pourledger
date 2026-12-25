package com.pourledger.ui

import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.input.PasswordVisualTransformation
import com.pourledger.scan.Gemini

@Composable
fun AiSection() {
    val context = LocalContext.current
    var saved by remember { mutableStateOf(Gemini.key(context).isNotEmpty()) }
    var key by remember { mutableStateOf("") }
    var model by remember { mutableStateOf(Gemini.model(context)) }

    Section("AI photo reading (optional)") {
        Text(
            "With a Gemini API key from aistudio.google.com, bag photos are sent to Google to be read. " +
                "On the free tier Google may use them to improve its products. Without a key, reading stays on this phone."
        )
        if (saved) Text("A key is saved on this phone.")
        OutlinedTextField(
            value = key, onValueChange = { key = it }, label = { Text("API key") }, singleLine = true,
            visualTransformation = PasswordVisualTransformation(), modifier = Modifier.fillMaxWidth(),
        )
        TextInput("Model", model, { model = it })
        Row {
            Button(
                enabled = key.isNotBlank() || saved,
                onClick = {
                    Gemini.save(context, key.ifBlank { Gemini.key(context) }, model)
                    key = ""
                    saved = true
                },
            ) { Text("Save") }
            if (saved) TextButton(onClick = { Gemini.save(context, "", model); saved = false }) { Text("Remove key") }
        }
    }
}
