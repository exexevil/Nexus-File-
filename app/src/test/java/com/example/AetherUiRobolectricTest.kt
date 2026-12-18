package com.example

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextInput
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.example.core.designsystem.AetherFilesTheme
import com.example.core.permissions.PermissionState
import com.example.core.permissions.StorageAccessLevel
import com.example.data.preferences.AppSettings
import com.example.database.AetherDatabase
import com.example.domain.CategorySummary
import com.example.domain.FileCategory
import com.example.domain.GlobalThemeStyle
import com.example.feature.collections.SafeFolderScreen
import com.example.feature.home.HomeScreen
import com.example.feature.home.HomeUiState
import com.example.feature.settings.AppearanceScreen
import com.example.feature.settings.SettingsScreen
import com.example.security.PinHasher
import com.example.security.SafeFolderCryptoManager
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class AetherUiRobolectricTest {

  @get:Rule
  val composeRule = createComposeRule()

  @Test
  fun homeScreen_showsPermissionPromptWhenDeniedAndTriggersCategoryNavigation() {
    var clickedCategory: FileCategory? = null
    val state = HomeUiState(
      permissionState = PermissionState(StorageAccessLevel.DENIED, false, false, false, true, 0),
      categorySummaries = listOf(
        CategorySummary(FileCategory.IMAGES, 4, 1024L),
        CategorySummary(FileCategory.AUDIO, 2, 2048L),
      ),
    )

    composeRule.setContent {
      AetherFilesTheme {
        HomeScreen(
          state = state,
          onOpenDrawer = {},
          onSearchActiveChange = {},
          onSearchQueryChange = {},
          onSearchSubmit = {},
          onSearchCategoryFilter = {},
          onRemoveSearchHistory = {},
          onClearSearchHistory = {},
          onRequestPermissions = {},
          onOpenSystemSettings = {},
          onAuthorizeSafFolder = {},
          onRefreshScan = {},
          onOpenCategory = { clickedCategory = it },
          onOpenVolume = {},
          onOpenStarred = {},
          onOpenSafeFolder = {},
          onOpenCollections = {},
          onOpenTrash = {},
          onOpenFile = {},
          onShareFile = {},
          onRenameFile = {},
          onMoveOrCopyFile = {},
          onToggleStarFile = {},
          onMoveToSafeFolder = {},
          onTrashOrDeleteFile = {},
          onShowFileInfo = {},
          onRemoveRecent = {},
        )
      }
    }

    composeRule.onNodeWithTag("home_screen").assertIsDisplayed()
    composeRule.onNodeWithTag("grant_storage_permission_button").assertIsDisplayed()
    composeRule.onNodeWithTag("category_card_images").performClick()
    assertEquals(FileCategory.IMAGES, clickedCategory)
  }

  @Test
  fun settingsScreen_togglesPerformanceMode() {
    var settings by mutableStateOf(AppSettings())

    composeRule.setContent {
      AetherFilesTheme(
        themeStyle = settings.globalThemeStyle,
        performanceMode = settings.performanceMode,
      ) {
        SettingsScreen(
          settings = settings,
          onBack = {},
          onUpdateSettings = { block -> settings = block(settings) },
          onClearSearchHistory = {},
          onOpenAppearance = {},
          onOpenAudioSettings = {},
          onOpenDiagnostics = {},
        )
      }
    }

    composeRule.onNodeWithTag("toggle_performance_mode").performScrollTo().performClick()
    composeRule.waitForIdle()
    assertTrue(settings.performanceMode)
  }

  @Test
  fun appearanceScreen_switchesGlobalThemeWithoutChangingAudioTheme() {
    var settings by mutableStateOf(AppSettings())
    val audioThemeBefore = settings.audioPlayerTheme

    composeRule.setContent {
      AetherFilesTheme(themeStyle = settings.globalThemeStyle) {
        AppearanceScreen(
          settings = settings,
          onBack = {},
          onUpdateSettings = { block -> settings = block(settings) },
        )
      }
    }

    composeRule.onNodeWithTag("global_theme_amoled").performScrollTo().performClick()
    composeRule.waitForIdle()
    assertEquals(GlobalThemeStyle.AMOLED, settings.globalThemeStyle)
    assertEquals("Audio Player theme must stay independent", audioThemeBefore, settings.audioPlayerTheme)
  }

  @Test
  fun safeFolderScreen_enforcesPinSetupAndUnlocksWithValidPin() {
    val context = ApplicationProvider.getApplicationContext<android.content.Context>()
    val db = Room.inMemoryDatabaseBuilder(context, AetherDatabase::class.java).allowMainThreadQueries().build()
    val cryptoManager = SafeFolderCryptoManager(context, db.safeFolderDao())

    var configuredSalt: String? = null
    var configuredHash: String? = null
    var hasPin by mutableStateOf(false)

    composeRule.setContent {
      AetherFilesTheme {
        SafeFolderScreen(
          hasPinConfigured = hasPin,
          biometricAvailable = false,
          biometricEnabled = false,
          entries = emptyList(),
          cryptoManager = cryptoManager,
          onBack = {},
          onSetupPin = { pin ->
            val salt = PinHasher.generateSalt()
            configuredSalt = android.util.Base64.encodeToString(salt, android.util.Base64.NO_WRAP)
            configuredHash = PinHasher.hashPin(pin, salt)
            hasPin = true
          },
          onVerifyPin = { pin ->
            PinHasher.verifyPin(pin, configuredSalt.orEmpty(), configuredHash.orEmpty())
          },
          onRequestBiometric = {},
          onToggleBiometric = {},
          onImportFilesPicker = {},
          onRestoreEntry = {},
          onDeleteEntry = {},
        )
      }
    }

    composeRule.onNodeWithTag("safe_folder_lock_screen").assertIsDisplayed()
    composeRule.onNodeWithTag("safe_pin_input").performScrollTo().performTextInput("2468")
    composeRule.onNodeWithTag("safe_pin_confirm_input").performScrollTo().performTextInput("2468")
    composeRule.onNodeWithTag("safe_unlock_button").performScrollTo().performClick()
    composeRule.waitForIdle()

    composeRule.onNodeWithTag("safe_folder_unlocked").assertIsDisplayed()
    composeRule.onNodeWithText("Safe Folder is empty").assertIsDisplayed()
    db.close()
  }

  @Test
  fun safeFolderScreen_rejectsWrongPinWhenConfigured() {
    val context = ApplicationProvider.getApplicationContext<android.content.Context>()
    val db = Room.inMemoryDatabaseBuilder(context, AetherDatabase::class.java).allowMainThreadQueries().build()
    val cryptoManager = SafeFolderCryptoManager(context, db.safeFolderDao())

    val salt = PinHasher.generateSalt()
    val saltB64 = android.util.Base64.encodeToString(salt, android.util.Base64.NO_WRAP)
    val hash = PinHasher.hashPin("2468", salt)

    composeRule.setContent {
      AetherFilesTheme {
        SafeFolderScreen(
          hasPinConfigured = true,
          biometricAvailable = false,
          biometricEnabled = false,
          entries = emptyList(),
          cryptoManager = cryptoManager,
          onBack = {},
          onSetupPin = {},
          onVerifyPin = { pin -> PinHasher.verifyPin(pin, saltB64, hash) },
          onRequestBiometric = {},
          onToggleBiometric = {},
          onImportFilesPicker = {},
          onRestoreEntry = {},
          onDeleteEntry = {},
        )
      }
    }

    composeRule.onNodeWithTag("safe_pin_input").performScrollTo().performTextInput("9999")
    composeRule.onNodeWithTag("safe_unlock_button").performScrollTo().performClick()
    composeRule.waitForIdle()

    composeRule.onNodeWithText("Incorrect PIN.").performScrollTo().assertIsDisplayed()
    composeRule.onNodeWithTag("safe_folder_lock_screen").assertIsDisplayed()
    db.close()
  }
}
