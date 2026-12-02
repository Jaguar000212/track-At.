package com.jaguar.attendancetracker.ui.launcher

import android.content.Context
import android.content.Intent
import android.content.pm.ShortcutInfo
import android.content.pm.ShortcutManager
import android.graphics.drawable.Icon
import com.jaguar.attendancetracker.MainActivity
import com.jaguar.attendancetracker.R
import com.jaguar.attendancetracker.quickPinIntent
import com.jaguar.attendancetracker.ui.widget.OPEN_CAMPUS_BRIEF_TODAY

private val shortcutLock = Any()
private var publishedLabels: List<String>? = null

/** Worker-thread call. Publishes generic entries, never pins them or reads student data. */
internal fun refreshPlannerShortcuts(context: Context) = synchronized(shortcutLock) {
    val labels = listOf(context.getString(R.string.launcher_quick_task), context.getString(R.string.nav_today))
    if (publishedLabels == labels) return@synchronized
    val manager = context.getSystemService(ShortcutManager::class.java) ?: return@synchronized
    try {
        if (manager.isRateLimitingActive) return@synchronized
        val installed = manager.dynamicShortcuts.associateBy { it.id }
        val options = listOf(
            ShortcutSpec("planner-quick-task", R.string.launcher_quick_task, R.mipmap.ic_launcher,
                quickPinIntent(context)),
            ShortcutSpec("planner-today", R.string.nav_today, R.mipmap.ic_launcher,
                Intent(context, MainActivity::class.java).setAction(OPEN_CAMPUS_BRIEF_TODAY)
                    .addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP)),
        ).take(manager.maxShortcutCountPerActivity.coerceAtLeast(0))
        val changed = options.mapNotNull { spec ->
            val label = context.getString(spec.label)
            if (installed[spec.id]?.shortLabel?.toString() == label) return@mapNotNull null
            ShortcutInfo.Builder(context, spec.id).setShortLabel(label)
                .setIcon(Icon.createWithResource(context, spec.icon))
                .setIntent(spec.intent).build()
        }
        if (changed.isEmpty() || manager.addDynamicShortcuts(changed)) publishedLabels = labels
    } catch (_: IllegalStateException) {
        // Device can lock or lose foreground between resume and the worker call.
    } catch (_: IllegalArgumentException) {
        // The launcher may reject an entry due to OEM limits or disabled pinned state.
    } catch (_: SecurityException) {
        // Managed device policy may disable launcher shortcuts.
    }
}

private data class ShortcutSpec(val id: String, val label: Int, val icon: Int, val intent: Intent)
