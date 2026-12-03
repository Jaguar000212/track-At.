package com.jaguar.attendancetracker.ui.components

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material3.CenterAlignedTopAppBar
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.PlainTooltip
import androidx.compose.material3.Text
import androidx.compose.material3.TooltipBox
import androidx.compose.material3.TooltipDefaults
import androidx.compose.material3.rememberTooltipState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.navigation.NavController
import androidx.navigation.compose.currentBackStackEntryAsState
import com.jaguar.attendancetracker.R
import com.jaguar.attendancetracker.navigation.Destinations

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun Header(navController: NavController, title: @Composable () -> Unit) {
    val navBackStackEntry by navController.currentBackStackEntryAsState()
    val haptic = LocalHapticFeedback.current
    val currentRoute = navBackStackEntry?.destination?.route
    // Week already has its own Back action in its content.
    val showBack = currentRoute != null && currentRoute != Destinations.AGENDA.route &&
        Destinations.entries.none { it.showInDrawer && it.route == currentRoute } &&
        navController.previousBackStackEntry != null

    val importExportTooltipState = rememberTooltipState()
    LaunchedEffect(importExportTooltipState.isVisible) {
        if (importExportTooltipState.isVisible) haptic.performHapticFeedback(HapticFeedbackType.LongPress)
    }

    val helpTooltipState = rememberTooltipState()
    LaunchedEffect(helpTooltipState.isVisible) {
        if (helpTooltipState.isVisible) haptic.performHapticFeedback(HapticFeedbackType.LongPress)
    }

    CenterAlignedTopAppBar(
        title = title,
        navigationIcon = {
            if (showBack) {
                IconButton(onClick = { navController.popBackStack() }) {
                    Icon(Icons.AutoMirrored.Outlined.ArrowBack, stringResource(R.string.nav_back))
                }
            }
        },
        actions = {
            if (currentRoute == Destinations.DASHBOARD.route) TooltipBox(
                positionProvider = TooltipDefaults.rememberPlainTooltipPositionProvider(),
                tooltip = {
                    PlainTooltip { Text(stringResource(R.string.nav_import_export)) }
                },
                state = importExportTooltipState
            ) {
                IconButton({
                    navController.navigate(Destinations.IM_EXPORT.route) {
                        launchSingleTop = true
                    }
                    haptic.performHapticFeedback(HapticFeedbackType.Confirm)
                }) {
                    Icon(painterResource(R.drawable.import_export), stringResource(R.string.nav_import_export))
                }
            }
            if (currentRoute != Destinations.HELP.route) {
                TooltipBox(
                    positionProvider = TooltipDefaults.rememberPlainTooltipPositionProvider(),
                    tooltip = {
                        PlainTooltip { Text(stringResource(R.string.nav_help)) }
                    },
                    state = helpTooltipState
                ) {
                    IconButton({
                        navController.navigate(Destinations.HELP.route) {
                            launchSingleTop = true
                        }
                        haptic.performHapticFeedback(HapticFeedbackType.Confirm)
                    }) {
                        Icon(Icons.Outlined.Info, stringResource(R.string.nav_help))
                    }
                }
            }
        })
}
