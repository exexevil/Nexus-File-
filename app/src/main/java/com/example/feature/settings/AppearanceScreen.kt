package com.example.feature.settings

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Slider
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.example.core.designsystem.LocalAetherTokens
import com.example.core.ui.AetherGlassCard
import com.example.data.preferences.AppSettings
import com.example.domain.AccentPalette
import com.example.domain.CardAppearance
import com.example.domain.GlobalThemeStyle

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AppearanceScreen(
  settings: AppSettings,
  onBack: () -> Unit,
  onUpdateSettings: ((AppSettings) -> AppSettings) -> Unit,
) {
  val tokens = LocalAetherTokens.current

  Scaffold(
    containerColor = tokens.background,
    topBar = {
      TopAppBar(
        title = { Text("Appearance", style = MaterialTheme.typography.titleMedium) },
        navigationIcon = {
          IconButton(onClick = onBack) {
            Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
          }
        },
        colors = TopAppBarDefaults.topAppBarColors(containerColor = tokens.background),
      )
    },
  ) { padding ->
    LazyColumn(
      modifier = Modifier
        .fillMaxSize()
        .padding(padding)
        .testTag("appearance_screen"),
      contentPadding = PaddingValues(16.dp),
      verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
      item {
        AetherGlassCard(modifier = Modifier.fillMaxWidth()) {
          Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text("Global Theme Style", style = MaterialTheme.typography.titleMedium, color = tokens.textPrimary)
            Text(
              "Changes global file manager surfaces without overwriting your independent Audio Player theme.",
              style = MaterialTheme.typography.bodySmall,
              color = tokens.textSecondary,
            )
            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
              items(GlobalThemeStyle.entries) { style ->
                FilterChip(
                  selected = settings.globalThemeStyle == style,
                  onClick = { onUpdateSettings { it.copy(globalThemeStyle = style) } },
                  label = { Text(style.label) },
                  modifier = Modifier.testTag("global_theme_${style.name.lowercase()}"),
                )
              }
            }
          }
        }
      }

      item {
        AetherGlassCard(modifier = Modifier.fillMaxWidth()) {
          Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text("Accent Color", style = MaterialTheme.typography.titleMedium, color = tokens.textPrimary)
            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
              items(AccentPalette.entries) { accent ->
                FilterChip(
                  selected = settings.accentPalette == accent,
                  onClick = { onUpdateSettings { it.copy(accentPalette = accent) } },
                  label = { Text(accent.label) },
                )
              }
            }
          }
        }
      }

      item {
        AetherGlassCard(modifier = Modifier.fillMaxWidth()) {
          Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Text("Cards & Glassmorphism", style = MaterialTheme.typography.titleMedium, color = tokens.textPrimary)
            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
              items(CardAppearance.entries) { cardStyle ->
                FilterChip(
                  selected = settings.cardAppearance == cardStyle,
                  onClick = { onUpdateSettings { it.copy(cardAppearance = cardStyle) } },
                  label = { Text(cardStyle.label) },
                )
              }
            }
            Text("Glass Transparency: ${(settings.glassIntensity * 100).toInt()}%", style = MaterialTheme.typography.bodySmall)
            Slider(
              value = settings.glassIntensity,
              onValueChange = { g -> onUpdateSettings { it.copy(glassIntensity = g) } },
              valueRange = 0.35f..0.95f,
            )
            Text("Corner Radius: ${settings.cornerRadiusDp} dp", style = MaterialTheme.typography.bodySmall)
            Slider(
              value = settings.cornerRadiusDp.toFloat(),
              onValueChange = { r -> onUpdateSettings { it.copy(cornerRadiusDp = r.toInt()) } },
              valueRange = 10f..28f,
            )
            Text("Animation Speed Scale: ${"%.2f".format(settings.animationIntensity)}x", style = MaterialTheme.typography.bodySmall)
            Slider(
              value = settings.animationIntensity,
              onValueChange = { a -> onUpdateSettings { it.copy(animationIntensity = a) } },
              valueRange = 0.3f..1.4f,
            )
          }
        }
      }
    }
  }
}
