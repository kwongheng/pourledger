package com.pourledger.ui

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.ListItem
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.unit.dp
import com.pourledger.data.BeanDao

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun BeanListScreen(dao: BeanDao, onOpen: (String) -> Unit, onAdd: () -> Unit) {
    var query by rememberSaveable { mutableStateOf("") }
    val beans by remember(query) { dao.search(query) }.collectAsState(emptyList())

    Scaffold(
        topBar = { TopAppBar(title = { Text("Beans library") }) },
        floatingActionButton = { ExtendedFloatingActionButton(onClick = onAdd) { Text("Add bean") } },
    ) { padding ->
        Column(Modifier.padding(padding).fillMaxSize()) {
            OutlinedTextField(
                value = query,
                onValueChange = { query = it },
                label = { Text("Search name, roaster or country") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp),
            )
            if (beans.isEmpty()) Text("No beans found.", Modifier.padding(16.dp))
            LazyColumn {
                items(beans, key = { it.id }) { bean ->
                    ListItem(
                        headlineContent = { Text(bean.name) },
                        supportingContent = {
                            Text(listOf(bean.roaster, bean.country, bean.process).filter { it.isNotBlank() }.joinToString(" · "))
                        },
                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 6.dp)
                            .clip(MaterialTheme.shapes.medium)
                            .clickable { onOpen(bean.id) },
                        colors = ListItemDefaults.colors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow),
                        tonalElevation = 1.dp,
                    )
                }
            }
        }
    }
}
