package com.example.feature.settings

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.ArrowDownward
import androidx.compose.material.icons.filled.ArrowUpward
import androidx.compose.material.icons.filled.CleaningServices
import androidx.compose.material.icons.filled.CollectionsBookmark
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Restore
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Star
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.example.core.designsystem.LocalAetherTokens
import com.example.core.ui.AetherGlassCard
import com.example.data.preferences.AppSettings
import com.example.domain.NavDestinationId
import com.example.domain.NavigationLabelMode
import com.example.domain.NavigationStyle

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun NavigationCustomizationScreen(
  settings: AppSettings,
  onBack: () -> Unit,
  onUpdateSettings: ((AppSettings) -> AppSettings) -> Unit,
) {
  val tokens = LocalAetherTokens.current
  val order = settings.navigationOrder.ifEmpty { NavDestinationId.DEFAULT_ORDER }

  Scaffold(
    containerColor = tokens.background,
    topBar = {
      TopAppBar(
        title = { Text("Navigation Customization", style = MaterialTheme.typography.titleMedium) },
        navigationIcon = {
          IconButton(onClick = onBack, modifier = Modifier.testTag("nav_custom_back_button")) {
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
        .testTag("navigation_customization_screen"),
      contentPadding = PaddingValues(16.dp),
      verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
      item {
        AetherGlassCard(modifier = Modifier.fillMaxWidth()) {
          Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
          ) {
            Text("Navigation Layout Style", style = MaterialTheme.typography.titleMedium, color = tokens.primaryAccent)
            FlowRow(
              horizontalArrangement = Arrangement.spacedBy(8.dp),
              verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
              NavigationStyle.entries.forEach { style ->
                FilterChip(
                  selected = settings.navigationStyle == style,
                  onClick = { onUpdateSettings { it.copy(navigationStyle = style) } },
                  label = { Text(style.label) },
                  modifier = Modifier.testTag("nav_style_${style.name.lowercase()}"),
                )
              }
            }

            Text("Label Visibility", style = MaterialTheme.typography.titleSmall, color = tokens.textPrimary)
            FlowRow(
              horizontalArrangement = Arrangement.spacedBy(8.dp),
              verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
              NavigationLabelMode.entries.forEach { mode ->
                FilterChip(
                  selected = settings.navigationLabelMode == mode,
                  onClick = { onUpdateSettings { it.copy(navigationLabelMode = mode) } },
                  label = { Text(mode.label) },
                  modifier = Modifier.testTag("nav_label_${mode.name.lowercase()}"),
                )
              }
            }

            NavToggleRow(
              title = "Show Bottom Navigation Bar",
              subtitle = "Keep navigation drawer accessible even when hidden",
              checked = settings.showBottomNavigation,
              testTag = "toggle_show_bottom_nav",
              onCheckedChange = { v -> onUpdateSettings { it.copy(showBottomNavigation = v) } },
            )
            NavToggleRow(
              title = "Compact Navigation Bar",
              subtitle = "Use slimmer vertical bar height",
              checked = settings.compactNavigationBar,
              testTag = "toggle_compact_nav",
              onCheckedChange = { v -> onUpdateSettings { it.copy(compactNavigationBar = v) } },
            )
            NavToggleRow(
              title = "Edge-Swipe Drawer Gesture",
              subtitle = "Open the navigation drawer by swiping from the left edge",
              checked = settings.edgeSwipeDrawerEnabled,
              testTag = "toggle_edge_drawer",
              onCheckedChange = { v -> onUpdateSettings { it.copy(edgeSwipeDrawerEnabled = v) } },
            )
            NavToggleRow(
              title = "Horizontal Tab Swipe",
              subtitle = "Swipe horizontally between top-level tabs (disabled inside file lists)",
              checked = settings.horizontalTabSwipeEnabled,
              testTag = "toggle_tab_swipe",
              onCheckedChange = { v -> onUpdateSettings { it.copy(horizontalTabSwipeEnabled = v) } },
            )
          }
        }
      }

      item {
        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
          Text(
            text = "Destinations Order & Visibility",
            style = MaterialTheme.typography.titleMedium,
            color = tokens.textPrimary,
          )
          Text(
            text = "Reorder tabs or toggle visibility. Up to 5 fit directly on phones; extra tabs appear in a More menu and every screen remains in the drawer.",
            style = MaterialTheme.typography.bodySmall,
            color = tokens.textSecondary,
          )
        }
      }

      itemsIndexed(order, key = { _, dest -> dest.name }) { index, dest ->
        val isVisible = dest in settings.visibleNavDestinations
        AetherGlassCard(
          modifier = Modifier
            .fillMaxWidth()
            .testTag("nav_dest_item_${dest.name.lowercase()}"),
        ) {
          Row(
            modifier = Modifier
              .fillMaxWidth()
              .padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
          ) {
            Icon(
              imageVector = dest.icon(),
              contentDescription = dest.label,
              tint = if (isVisible) tokens.primaryAccent else tokens.textSecondary,
            )
            Spacer(modifier = Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
              Text(
                text = dest.label,
                style = MaterialTheme.typography.titleSmall,
                color = tokens.textPrimary,
              )
              Text(
                text = if (isVisible) "Visible in primary navigation" else "Drawer only",
                style = MaterialTheme.typography.bodySmall,
                color = tokens.textSecondary,
              )
            }
            IconButton(
              onClick = {
                if (index > 0) {
                  val mutable = order.toMutableList()
                  val item = mutable.removeAt(index)
                  mutable.add(index - 1, item)
                  onUpdateSettings { it.copy(navigationOrder = mutable) }
                }
              },
              enabled = index > 0,
              modifier = Modifier.testTag("nav_move_up_${dest.name.lowercase()}"),
            ) {
              Icon(Icons.Default.ArrowUpward, contentDescription = "Move ${dest.label} up")
            }
            IconButton(
              onClick = {
                if (index < order.lastIndex) {
                  val mutable = order.toMutableList()
                  val item = mutable.removeAt(index)
                  mutable.add(index + 1, item)
                  onUpdateSettings { it.copy(navigationOrder = mutable) }
                }
              },
              enabled = index < order.lastIndex,
              modifier = Modifier.testTag("nav_move_down_${dest.name.lowercase()}"),
            ) {
              Icon(Icons.Default.ArrowDownward, contentDescription = "Move ${dest.label} down")
            }
            Switch(
              checked = isVisible,
              onCheckedChange = { checked ->
                onUpdateSettings { current ->
                  val next = if (checked) {
                    current.visibleNavDestinations + dest
                  } else {
                    current.visibleNavDestinations - dest
                  }
                  current.copy(visibleNavDestinations = next)
                }
              },
              modifier = Modifier.testTag("nav_toggle_${dest.name.lowercase()}"),
            )
          }
        }
      }

      item {
        Spacer(modifier = Modifier.height(4.dp))
        OutlinedButton(
          onClick = {
            onUpdateSettings {
              it.copy(
                navigationStyle = NavigationStyle.BOTTOM_BAR,
                navigationOrder = NavDestinationId.DEFAULT_ORDER,
                visibleNavDestinations = NavDestinationId.DEFAULT_VISIBLE,
                navigationLabelMode = NavigationLabelMode.ALWAYS,
                compactNavigationBar = false,
                showBottomNavigation = true,
                edgeSwipeDrawerEnabled = true,
                horizontalTabSwipeEnabled = false,
              )
            }
          },
          modifier = Modifier
            .fillMaxWidth()
            .testTag("restore_default_navigation_button"),
        ) {
          Icon(Icons.Default.Restore, contentDescription = null)
          Spacer(modifier = Modifier.width(8.dp))
          Text("Restore Default Navigation")
        }
      }
    }
  }
}

@Composable
private fun NavToggleRow(
  title: String,
  subtitle: String,
  checked: Boolean,
  testTag: String,
  onCheckedChange: (Boolean) -> Unit,
) {
  val tokens = LocalAetherTokens.current
  Row(
    modifier = Modifier.fillMaxWidth(),
    verticalAlignment = Alignment.CenterVertically,
  ) {
    Column(
      modifier = Modifier
        .weight(1f)
        .padding(end = 12.dp),
    ) {
      Text(title, style = MaterialTheme.typography.bodyLarge, color = tokens.textPrimary)
      Text(subtitle, style = MaterialTheme.typography.bodySmall, color = tokens.textSecondary)
    }
    Switch(
      checked = checked,
      onCheckedChange = onCheckedChange,
      modifier = Modifier.testTag(testTag),
    )
  }
}

private fun NavDestinationId.icon(): ImageVector = when (this) {
  NavDestinationId.CLEAN -> Icons.Default.CleaningServices
  NavDestinationId.BROWSE -> Icons.Default.Home
  NavDestinationId.SAFE_FOLDER -> Icons.Default.Lock
  NavDestinationId.COLLECTIONS -> Icons.Default.CollectionsBookmark
  NavDestinationId.STARRED -> Icons.Default.Star
  NavDestinationId.TRASH -> Icons.Default.DeleteOutline
  NavDestinationId.SETTINGS -> Icons.Default.Settings
}
