package com.jaguar.attendancetracker.ui.components

import androidx.compose.material3.Icon
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.navigation.NavHostController
import androidx.navigation.compose.currentBackStackEntryAsState
import com.jaguar.attendancetracker.navigation.Destinations

@Composable
internal fun PlannerNavigation(navController: NavHostController, rail: Boolean) {
    val entry by navController.currentBackStackEntryAsState()
    val currentRoute = entry?.destination?.route
    val haptic = LocalHapticFeedback.current
    val navigate: (Destinations) -> Unit = { destination ->
        if (currentRoute != destination.route) {
            navController.navigate(destination.route) {
                popUpTo(Destinations.TODAY.route) { saveState = true }
                launchSingleTop = true
                restoreState = true
            }
            haptic.performHapticFeedback(HapticFeedbackType.ToggleOn)
        }
    }
    if (rail) {
        NavigationRail {
            Destinations.entries.filter { it.showInDrawer }.forEach { destination ->
                NavigationRailItem(
                    selected = currentRoute == destination.route,
                    onClick = { navigate(destination) },
                    icon = { DestinationIcon(destination) },
                    label = { Text(stringResource(destination.label), textAlign = TextAlign.Center) },
                )
            }
        }
    } else {
        NavigationBar {
            Destinations.entries.filter { it.showInDrawer }.forEach { destination ->
                NavigationBarItem(
                    selected = currentRoute == destination.route,
                    onClick = { navigate(destination) },
                    icon = { DestinationIcon(destination) },
                    label = { Text(stringResource(destination.label), textAlign = TextAlign.Center) },
                )
            }
        }
    }
}

@Composable
private fun DestinationIcon(destination: Destinations) {
    when (val icon = destination.icon) {
        is Int -> Icon(painterResource(icon), contentDescription = null)
        is ImageVector -> Icon(icon, contentDescription = null)
        else -> Unit
    }
}
