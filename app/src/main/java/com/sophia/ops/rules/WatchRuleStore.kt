package com.sophia.ops.rules

import android.content.Context
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * Local storage for operator-defined rules. Rules contain only match strings,
 * never observations, and stay in app-private preferences like the rest of the
 * investigation state.
 */
class WatchRuleStore(context: Context) {

    private val preferences = context.applicationContext.getSharedPreferences(
        PREFERENCES_NAME,
        Context.MODE_PRIVATE,
    )

    private val _rules = MutableStateFlow(load())
    val rules: StateFlow<List<WatchRule>> = _rules.asStateFlow()

    fun load(): List<WatchRule> = WatchRuleCodec.decode(preferences.getString(RULES_KEY, null))

    /** Returns false when the rule cap has been reached. */
    fun add(rule: WatchRule): Boolean {
        val current = load()
        if (current.size >= MAX_RULES) return false
        persist(current + rule)
        return true
    }

    fun update(rule: WatchRule) {
        persist(load().map { if (it.id == rule.id) rule else it })
    }

    fun delete(id: String) {
        persist(load().filterNot { it.id == id })
    }

    fun setEnabled(id: String, enabled: Boolean) {
        persist(load().map { if (it.id == id) it.copy(enabled = enabled) else it })
    }

    private fun persist(rules: List<WatchRule>) {
        preferences.edit().putString(RULES_KEY, WatchRuleCodec.encode(rules)).apply()
        _rules.value = rules
    }

    companion object {
        const val MAX_RULES = 50
        private const val PREFERENCES_NAME = "sophia_watch_rules"
        private const val RULES_KEY = "rules_v1"
    }
}
