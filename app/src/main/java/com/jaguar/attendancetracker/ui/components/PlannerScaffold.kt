package com.jaguar.attendancetracker.ui.components

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Scaffold
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.navigation.NavHostController

/** Keep the same navigation host and destinations when the window changes size. */
@Composable
internal fun PlannerScaffold(
    navController: NavHostController,
    topBar: @Composable () -> Unit,
    content: @Composable (Modifier) -> Unit,
) {
    BoxWithConstraints(Modifier.fillMaxSize()) {
        val rail = usePlannerRail(maxWidth.value, maxHeight.value, LocalDensity.current.fontScale)
        Scaffold(
            modifier = Modifier.fillMaxSize(),
            topBar = topBar,
            bottomBar = { if (!rail) PlannerNavigation(navController, rail = false) },
        ) { padding ->
            Row(Modifier.fillMaxSize().padding(padding).consumeWindowInsets(padding)) {
                if (rail) PlannerNavigation(navController, rail = true)
                Box(Modifier.weight(1f).fillMaxSize()) {
                    content(Modifier.fillMaxSize())
                }
            }
        }
    }
}

internal fun usePlannerRail(widthDp: Float, heightDp: Float, fontScale: Float): Boolean =
    widthDp >= 720f && heightDp >= if (fontScale >= 1.5f) 600f else 480f
