package ru.dsh.vidno.data

import android.content.Context
import android.content.SharedPreferences
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import ru.dsh.vidno.domain.DateRules

/**
 * One shared settings record for the app and all placed widgets.
 * Per-instance widget preferences are a possible later extension; v1 keeps a
 * single predictable source of truth so the in-app screen and widget agree.
 */
class SettingsStore(context: Context) {
    private val appContext = context.applicationContext
    private val prefs = prefs(appContext)
    private val _settings = MutableStateFlow(read(appContext))
    val settings: StateFlow<WidgetSettings> = _settings.asStateFlow()

    private val listener = SharedPreferences.OnSharedPreferenceChangeListener { _, _ ->
        _settings.value = read(appContext)
    }

    init {
        prefs.registerOnSharedPreferenceChangeListener(listener)
    }

    fun update(transform: (WidgetSettings) -> WidgetSettings) {
        edit(appContext, transform)
        _settings.value = read(appContext)
    }

    fun reset() {
        prefs.edit()
            .putString(KEY_FORM, WidgetForm.CALENDAR.name)
            .putInt(KEY_WEEKS, DateRules.DEFAULT_WEEKS)
            .putBoolean(KEY_HIDE_WEEKENDS, false)
            .putInt(KEY_UPCOMING_WEEKS, DateRules.UPCOMING_DEFAULT_WEEKS)
            .remove(KEY_ANCHOR)
            .apply()
        _settings.value = read(appContext)
    }

    fun close() {
        prefs.unregisterOnSharedPreferenceChangeListener(listener)
    }

    companion object {
        const val PREFS_NAME = "vidno_shared_settings"
        private const val KEY_FORM = "form"
        private const val KEY_WEEKS = "weeks"
        private const val KEY_HIDE_WEEKENDS = "hide_weekends"
        private const val KEY_UPCOMING_WEEKS = "upcoming_weeks"
        private const val KEY_ANCHOR = "anchor_monday_epoch_day"

        fun prefs(context: Context): SharedPreferences =
            context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

        fun read(context: Context): WidgetSettings = read(prefs(context))

        private fun read(prefs: SharedPreferences): WidgetSettings {
            val form = runCatching {
                WidgetForm.valueOf(prefs.getString(KEY_FORM, null) ?: WidgetForm.CALENDAR.name)
            }.getOrDefault(WidgetForm.CALENDAR)
            val weeks = DateRules.normalizeWeeks(prefs.getInt(KEY_WEEKS, DateRules.DEFAULT_WEEKS))
            val hide = prefs.getBoolean(KEY_HIDE_WEEKENDS, false)
            val upcomingWeeks = DateRules.normalizeUpcomingWeeks(
                prefs.getInt(KEY_UPCOMING_WEEKS, DateRules.UPCOMING_DEFAULT_WEEKS),
            )
            val anchor = if (prefs.contains(KEY_ANCHOR)) prefs.getLong(KEY_ANCHOR, 0L) else null
            return WidgetSettings(
                form = form,
                weeks = weeks,
                hideWeekends = hide,
                upcomingWeeks = upcomingWeeks,
                anchorMondayEpochDay = anchor,
            )
        }

        fun edit(context: Context, transform: (WidgetSettings) -> WidgetSettings) {
            val p = prefs(context)
            val next = transform(read(p))
            val editor = p.edit()
                .putString(KEY_FORM, next.form.name)
                .putInt(KEY_WEEKS, DateRules.normalizeWeeks(next.weeks))
                .putBoolean(KEY_HIDE_WEEKENDS, next.hideWeekends)
                .putInt(KEY_UPCOMING_WEEKS, DateRules.normalizeUpcomingWeeks(next.upcomingWeeks))
            if (next.anchorMondayEpochDay == null) editor.remove(KEY_ANCHOR)
            else editor.putLong(KEY_ANCHOR, next.anchorMondayEpochDay)
            editor.apply()
        }
    }
}
