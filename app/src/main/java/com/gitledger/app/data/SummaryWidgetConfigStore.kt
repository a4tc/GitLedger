package com.gitledger.app.data

import android.content.Context
import com.gitledger.app.domain.LedgerResult
import com.gitledger.app.domain.SummaryWidgetConfig
import com.gitledger.app.domain.SummaryWidgetConfigCodec

class SummaryWidgetConfigStore(context: Context) {

    private val preferences = context.applicationContext.getSharedPreferences(
        PREFS_NAME,
        Context.MODE_PRIVATE
    )

    fun load(): SummaryWidgetConfig {
        val raw = preferences.getString(KEY_CONFIG, null) ?: return SummaryWidgetConfig.default()
        return when (val decoded = SummaryWidgetConfigCodec.decode(raw)) {
            is LedgerResult.Ok -> decoded.value
            is LedgerResult.Err -> SummaryWidgetConfig.default()
        }
    }

    fun save(config: SummaryWidgetConfig) {
        val encoded = SummaryWidgetConfigCodec.encode(config.sanitized())
        preferences.edit().putString(KEY_CONFIG, encoded).apply()
    }

    fun reset(): SummaryWidgetConfig {
        val defaults = SummaryWidgetConfig.resetToDefault()
        save(defaults)
        return defaults
    }

    companion object {
        private const val PREFS_NAME = "gitledger_widget_prefs"
        private const val KEY_CONFIG = "summaryWidgetConfig"
    }
}
