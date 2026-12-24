package com.pourledger.ui

import android.content.Context
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.core.content.FileProvider
import coil.compose.AsyncImage
import com.pourledger.data.Photo
import com.pourledger.data.newId
import java.io.File
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

fun photoFile(context: Context, name: String) =
    File(context.filesDir, "photos").apply { mkdirs() }.resolve(name)

/** Copies a picked image into the app, so it survives if the original is removed. */
private suspend fun importPhoto(context: Context, uri: Uri): String? = withContext(Dispatchers.IO) {
    val name = "${newId()}.jpg"
    val target = photoFile(context, name)
    runCatching {
        context.contentResolver.openInputStream(uri)!!.use { input -> target.outputStream().use { input.copyTo(it) } }
        name
    }.getOrElse { target.delete(); null }
}

@Composable
fun PhotoStrip(photos: List<Photo>, onAdd: (List<String>) -> Unit, onDelete: (Photo) -> Unit) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var cameraName by rememberSaveable { mutableStateOf<String?>(null) }
    var viewing by remember { mutableStateOf<Photo?>(null) }

    val gallery = rememberLauncherForActivityResult(ActivityResultContracts.PickMultipleVisualMedia()) { uris ->
        if (uris.isNotEmpty()) scope.launch { onAdd(uris.mapNotNull { importPhoto(context, it) }) }
    }
    val camera = rememberLauncherForActivityResult(ActivityResultContracts.TakePicture()) { taken ->
        val name = cameraName
        if (taken && name != null) onAdd(listOf(name))
    }

    LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        items(photos, key = { it.id }) { photo ->
            AsyncImage(
                model = photoFile(context, photo.fileName),
                contentDescription = "Photo",
                contentScale = ContentScale.Crop,
                modifier = Modifier.size(96.dp).clickable { viewing = photo },
            )
        }
    }
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        OutlinedButton(onClick = {
            val name = "${newId()}.jpg"
            cameraName = name
            camera.launch(FileProvider.getUriForFile(context, "com.pourledger.files", photoFile(context, name)))
        }) { Text("Take photo") }
        OutlinedButton(onClick = {
            gallery.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
        }) { Text("From gallery") }
    }

    viewing?.let { photo ->
        AlertDialog(
            onDismissRequest = { viewing = null },
            text = { AsyncImage(model = photoFile(context, photo.fileName), contentDescription = "Photo") },
            confirmButton = { TextButton(onClick = { viewing = null }) { Text("Close") } },
            dismissButton = { TextButton(onClick = { onDelete(photo); viewing = null }) { Text("Delete photo") } },
        )
    }
}
