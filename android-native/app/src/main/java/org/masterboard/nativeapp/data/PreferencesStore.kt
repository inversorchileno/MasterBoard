package org.masterboard.nativeapp.data

import org.masterboard.nativeapp.model.AppThemeMode
import android.content.Context
import org.masterboard.nativeapp.model.BarEdge
import org.masterboard.nativeapp.model.BarHideEffect
import org.masterboard.nativeapp.model.BarStyleConfig
import org.masterboard.nativeapp.model.DEFAULT_TOOL_ORDER
import org.masterboard.nativeapp.model.PageFlow
import org.masterboard.nativeapp.model.ToolKind

/**
 * Persists all Master Board customization & preferences (bar style, hidden tools,
 * tool order, dark mode, pen-only mode, autosave interval, rulers, scroll flow).
 */
class PreferencesStore(context: Context) {
    private val prefs = context.getSharedPreferences("masterboard_native_prefs", Context.MODE_PRIVATE)

    fun loadBarStyle(): BarStyleConfig = BarStyleConfig(
        innerColor = prefs.getInt("bar_inner", 0xFF323232.toInt()),
        outerColor = prefs.getInt("bar_outer", 0xFFAAAAAA.toInt()),
        opacityPercent = prefs.getInt("bar_opacity", 100),
        roundnessPercent = prefs.getInt("bar_roundness", 40),
        edge = runCatching { BarEdge.valueOf(prefs.getString("bar_edge", BarEdge.RIGHT.name)!!) }.getOrDefault(BarEdge.RIGHT),
        autoHide = prefs.getBoolean("bar_autohide", false),
        hideEffect = runCatching { BarHideEffect.valueOf(prefs.getString("bar_effect", BarHideEffect.SLIDE.name)!!) }.getOrDefault(BarHideEffect.SLIDE),
        anchorX=prefs.getFloat("bar_x",-1f),anchorY=prefs.getFloat("bar_y",-1f),
        hideDelayMs = prefs.getInt("bar_delay", 1000)
    )

    fun saveBarStyle(cfg: BarStyleConfig) {
        prefs.edit()
            .putInt("bar_inner", cfg.innerColor)
            .putInt("bar_outer", cfg.outerColor)
            .putInt("bar_opacity", cfg.opacityPercent)
            .putInt("bar_roundness", cfg.roundnessPercent)
            .putString("bar_edge", cfg.edge.name)
            .putBoolean("bar_autohide", cfg.autoHide)
            .putString("bar_effect", cfg.hideEffect.name)
            .putFloat("bar_x",cfg.anchorX).putFloat("bar_y",cfg.anchorY)
            .putInt("bar_delay", cfg.hideDelayMs)
            .apply()
    }

    fun loadHiddenTools(): Set<ToolKind> {
        val raw = prefs.getStringSet("hidden_tools", emptySet()) ?: emptySet()
        return raw.mapNotNull { runCatching { ToolKind.valueOf(it) }.getOrNull() }.toSet()
    }

    fun saveHiddenTools(hidden: Set<ToolKind>) {
        prefs.edit().putStringSet("hidden_tools", hidden.map { it.name }.toSet()).apply()
    }

    fun loadToolOrder(): List<ToolKind> {
        val raw = prefs.getString("tool_order", null) ?: return DEFAULT_TOOL_ORDER
        val parsed = raw.split(",").mapNotNull { runCatching { ToolKind.valueOf(it) }.getOrNull() }
        val missing = DEFAULT_TOOL_ORDER.filterNot { it in parsed }
        return parsed + missing
    }

    fun saveToolOrder(order: List<ToolKind>) {
        prefs.edit().putString("tool_order", order.joinToString(",") { it.name }).apply()
    }

    var themeMode: AppThemeMode
        get() {
            // Earlier releases used dark_mode only for the workspace controls.
            val saved = prefs.getString("theme_mode", null)
            return AppThemeMode.entries.firstOrNull { it.name == saved }
                ?: if (prefs.getBoolean("dark_mode", true)) AppThemeMode.DARK else AppThemeMode.LIGHT
        }
        set(value) = prefs.edit().putString("theme_mode", value.name).apply()

    var darkCanvas: Boolean
        get() = prefs.getBoolean("dark_canvas", false)
        set(value) = prefs.edit().putBoolean("dark_canvas", value).apply()

    var pressure: Boolean
        get() = prefs.getBoolean("pressure", true)
        set(value) = prefs.edit().putBoolean("pressure", value).apply()

    var bottomOptions: Boolean
        get() = prefs.getBoolean("bottom_options", false)
        set(value) = prefs.edit().putBoolean("bottom_options", value).apply()

    var penOnly: Boolean
        get() = prefs.getBoolean("pen_only", false)
        set(value) = prefs.edit().putBoolean("pen_only", value).apply()

    var showRulers: Boolean
        get() = prefs.getBoolean("show_rulers", false)
        set(value) = prefs.edit().putBoolean("show_rulers", value).apply()

    var autoSaveMinutes: Int
        get() = prefs.getInt("autosave_min", 2)
        set(value) = prefs.edit().putInt("autosave_min", value.coerceIn(1, 30)).apply()

    var pageFlow: PageFlow
        get() = runCatching { PageFlow.valueOf(prefs.getString("page_flow", PageFlow.VERTICAL.name)!!) }.getOrDefault(PageFlow.VERTICAL)
        set(value) = prefs.edit().putString("page_flow", value.name).apply()

    var weekStartsOnSunday: Boolean
        get() = prefs.getBoolean("week_sunday", false)
        set(value) = prefs.edit().putBoolean("week_sunday", value).apply()
}
