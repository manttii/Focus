package com.example.focus

import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.navigation3.runtime.entryProvider
import androidx.navigation3.runtime.rememberNavBackStack
import androidx.navigation3.ui.NavDisplay
import com.example.focus.data.FocusDataStore
import com.example.focus.data.NotificationDatabase
import com.example.focus.ui.main.MainScreen
import com.example.focus.ui.drawer.AppDrawerScreen
import com.example.focus.ui.settings.*

@Composable
fun MainNavigation(dataStore: FocusDataStore, database: NotificationDatabase) {
    val backStack = rememberNavBackStack(Main)

    NavDisplay(
        backStack = backStack,
        onBack = { backStack.removeLastOrNull() },
        entryProvider = entryProvider {
            entry<Main> {
                MainScreen(
                    onItemClick = { navKey -> backStack.add(navKey) },
                    dataStore = dataStore,
                    database = database
                )
            }
            entry<AppDrawer> {
                AppDrawerScreen(
                    onItemClick = { navKey -> backStack.add(navKey) },
                    onBack = { backStack.removeLastOrNull() },
                    dataStore = dataStore
                )
            }
            entry<Settings> {
                SettingsScreen(
                    onItemClick = { navKey -> backStack.add(navKey) },
                    onBack = { backStack.removeLastOrNull() },
                    dataStore = dataStore
                )
            }
            entry<AppBlockerSettings> {
                AppBlockerSettingsScreen(
                    onBack = { backStack.removeLastOrNull() },
                    dataStore = dataStore
                )
            }
            entry<FocusScheduleSettings> {
                FocusScheduleSettingsScreen(
                    onBack = { backStack.removeLastOrNull() },
                    dataStore = dataStore
                )
            }
            entry<TimeLimitSettings> {
                TimeLimitSettingsScreen(
                    onBack = { backStack.removeLastOrNull() },
                    dataStore = dataStore
                )
            }
            entry<GrayscaleSettings> {
                GrayscaleSettingsScreen(
                    onBack = { backStack.removeLastOrNull() },
                    dataStore = dataStore
                )
            }
            entry<BatchedNotificationSettings> {
                BatchedNotificationSettingsScreen(
                    onBack = { backStack.removeLastOrNull() },
                    database = database
                )
            }
            entry<AppearanceSettings> {
                AppearanceSettingsScreen(
                    onBack = { backStack.removeLastOrNull() },
                    dataStore = dataStore
                )
            }
            entry<HelpSettings> {
                HelpSettingsScreen(
                    onBack = { backStack.removeLastOrNull() }
                )
            }
        }
    )
}
