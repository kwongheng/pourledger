package com.pourledger.ui

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp

private val Light = lightColorScheme(
    primary = Color(0xFF7A4A2B), onPrimary = Color.White,
    primaryContainer = Color(0xFFFFDCC4), onPrimaryContainer = Color(0xFF2E1500),
    secondaryContainer = Color(0xFFF3E0D2), onSecondaryContainer = Color(0xFF2B1B10),
    background = Color(0xFFFBF6F1), onBackground = Color(0xFF211A15),
    surface = Color(0xFFFBF6F1), onSurface = Color(0xFF211A15), onSurfaceVariant = Color(0xFF52443B),
    surfaceContainer = Color(0xFFF3EAE2), surfaceContainerLow = Color.White,
    surfaceContainerHighest = Color(0xFFF5ECE4), outline = Color(0xFF85746A),
)

private val Dark = darkColorScheme(
    primary = Color(0xFFFFB787), onPrimary = Color(0xFF4A2409),
    primaryContainer = Color(0xFF61371B), onPrimaryContainer = Color(0xFFFFDCC4),
    secondaryContainer = Color(0xFF4A392E), onSecondaryContainer = Color(0xFFF3E0D2),
    background = Color(0xFF17120F), onBackground = Color(0xFFEDE0D8),
    surface = Color(0xFF17120F), onSurface = Color(0xFFEDE0D8), onSurfaceVariant = Color(0xFFD7C3B7),
    surfaceContainer = Color(0xFF241E1A), surfaceContainerLow = Color(0xFF201A17),
    surfaceContainerHighest = Color(0xFF3A322D), outline = Color(0xFF9F8D83),
)

@Composable
fun PourTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = if (isSystemInDarkTheme()) Dark else Light,
        shapes = Shapes(
            small = RoundedCornerShape(12.dp),
            medium = RoundedCornerShape(20.dp),
            large = RoundedCornerShape(28.dp),
        ),
        content = content,
    )
}

/** A titled card that groups related fields. */
@Composable
fun Section(title: String, content: @Composable ColumnScope.() -> Unit) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow),
        elevation = CardDefaults.cardElevation(defaultElevation = 1.dp),
    ) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(title, style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.primary)
            content()
        }
    }
}
