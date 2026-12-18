package com.example.navigation

import kotlinx.serialization.Serializable

@Serializable
object HomeRoute

@Serializable
object CleanRoute

@Serializable
object TrashRoute

@Serializable
object CollectionsRoute

@Serializable
object StarredRoute

@Serializable
object SafeFolderRoute

@Serializable
data class BrowserRoute(
  val title: String,
  val rootUri: String,
)

@Serializable
data class CategoryRoute(
  val categoryName: String,
)

@Serializable
object AppsRoute

@Serializable
object AudioPlayerRoute

@Serializable
object AudioSettingsRoute

@Serializable
object VideoPlayerRoute

@Serializable
object SettingsRoute

@Serializable
object AppearanceRoute

@Serializable
object NavigationCustomizationRoute

@Serializable
object DiagnosticsRoute
