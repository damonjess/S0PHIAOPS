package com.sophia.ops.rules

import org.json.JSONArray
import org.json.JSONObject

/**
 * JSON persistence for watch rules. Decoding is deliberately tolerant: a rule
 * written by an older build with an unknown field or action is skipped, never
 * allowed to crash the app or to match something unintended.
 */
object WatchRuleCodec {

    fun encode(rules: List<WatchRule>): String {
        val array = JSONArray()
        rules.forEach { rule ->
            array.put(
                JSONObject().apply {
                    put("id", rule.id)
                    put("label", rule.label)
                    put("field", rule.field.name)
                    put("pattern", rule.pattern)
                    put("enabled", rule.enabled)
                    put("actions", JSONArray().apply {
                        rule.actions.sortedBy { it.name }.forEach { put(it.name) }
                    })
                },
            )
        }
        return array.toString()
    }

    fun decode(raw: String?): List<WatchRule> {
        if (raw.isNullOrBlank()) return emptyList()
        val array = runCatching { JSONArray(raw) }.getOrNull() ?: return emptyList()
        val rules = mutableListOf<WatchRule>()
        for (index in 0 until array.length()) {
            decodeRule(array.optJSONObject(index))?.let(rules::add)
        }
        return rules
    }

    private fun decodeRule(json: JSONObject?): WatchRule? {
        if (json == null) return null
        val id = json.optString("id").trim()
        val label = json.optString("label").trim()
        val pattern = json.optString("pattern").trim()
        val field = runCatching { WatchField.valueOf(json.optString("field")) }.getOrNull()
            ?: return null
        if (id.isEmpty() || label.isEmpty() || pattern.isEmpty()) return null

        val rawActions = json.optJSONArray("actions")
        val actions = buildSet {
            if (rawActions == null) {
                add(WatchAction.HIGHLIGHT)
            } else {
                for (i in 0 until rawActions.length()) {
                    runCatching { WatchAction.valueOf(rawActions.optString(i)) }
                        .getOrNull()
                        ?.let(::add)
                }
            }
        }
        // A rule with no recognised action can never do anything; drop it.
        if (actions.isEmpty()) return null

        return WatchRule(
            id = id,
            label = label,
            field = field,
            pattern = pattern,
            actions = actions,
            enabled = json.optBoolean("enabled", true),
        )
    }
}
