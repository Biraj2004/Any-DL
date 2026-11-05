package com.anydl.app.ui.navigation

import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.Folder
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.Icon
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import com.anydl.app.ui.components.AppTopBar
import com.anydl.app.ui.downloads.DownloadsScreen
import com.anydl.app.ui.home.HomeScreen
import com.anydl.app.ui.settings.SettingsScreen

enum class AppDestination(val title: String, val icon: ImageVector) {
    HOME("Downloader", Icons.Default.Download),
    LIBRARY("Library", Icons.Default.Folder),
    SETTINGS("Settings", Icons.Default.Settings)
}

@Composable
fun AppNavigation(
    initialSharedUrl: String? = null
) {
    var currentDestination by remember { mutableStateOf(AppDestination.HOME) }
    val snackbarHostState = remember { SnackbarHostState() }

    androidx.compose.runtime.LaunchedEffect(initialSharedUrl) {
        if (!initialSharedUrl.isNullOrBlank()) {
            currentDestination = AppDestination.HOME
        }
    }

    Scaffold(
        topBar = { AppTopBar() },
        snackbarHost = { SnackbarHost(snackbarHostState) },
        bottomBar = {
            NavigationBar {
                AppDestination.values().forEach { destination ->
                    NavigationBarItem(
                        selected = currentDestination == destination,
                        onClick = { currentDestination = destination },
                        icon = { Icon(destination.icon, contentDescription = destination.title) },
                        label = { Text(destination.title) }
                    )
                }
            }
        }
    ) { innerPadding ->
        when (currentDestination) {
            AppDestination.HOME -> HomeScreen(
                initialUrl = initialSharedUrl,
                snackbarHostState = snackbarHostState,
                modifier = Modifier.padding(innerPadding)
            )
            AppDestination.LIBRARY -> DownloadsScreen(
                modifier = Modifier.padding(innerPadding)
            )
            AppDestination.SETTINGS -> SettingsScreen(
                onNavigateToAbout = {},
                modifier = Modifier.padding(innerPadding)
            )
        }
    }
}
