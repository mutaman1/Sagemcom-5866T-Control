package com.sagemcom.control

import org.json.JSONArray
import org.json.JSONObject

/**
 * Conservative interpretation helpers for values returned by this router.
 * These rules never infer CA from 5G status or a secondary-carrier field alone.
 */
internal object CellularDiagnosticRules {
    fun caState(rawCaActive: String?, scc1: String?, scc2: String?): String {
        return when (rawCaActive?.trim()?.lowercase()) {
            "1", "true", "yes", "on", "enabled", "active" -> "نشط (أكد الراوتر)"
            "0", "false", "no", "off", "disabled", "inactive" -> "غير نشط (أكد الراوتر)"
            else -> if (!scc1.isNullOrBlank() || !scc2.isNullOrBlank()) {
                "بيانات SCC موجودة، لكن حالة CA الصريحة غير متوفرة"
            } else {
                "غير معروف — Firmware لم يرجع حقول CA"
            }
        }
    }


    /**
     * Collects CA/SCC-related scalar fields from router JSON responses.
     * This diagnostic scan does not prove that carrier aggregation is active.
     */
    fun caEvidenceLines(root: Any?, sourceLabel: String, maxEntries: Int = 30): List<String> {
        val found = linkedSetOf<String>()
        val relevantKey = Regex("^(ca(active|mode|status|supported|info|capable|enabled|state)?|ltecamode|carrieraggregation|aggregation(state|active|mode)?|scc[0-9].*|.*secondarycarrier.*)$")
        fun walk(value: Any?, path: String, depth: Int) {
            if (depth > 8 || found.size >= maxEntries) return
            when (value) {
                is JSONObject -> {
                    val keys = value.keys()
                    while (keys.hasNext() && found.size < maxEntries) {
                        val key = keys.next()
                        val child = value.opt(key)
                        val normalized = key.lowercase().filter { it in 'a'..'z' || it in '0'..'9' }
                        val childPath = if (path.isEmpty()) key else "$path.$key"
                        val isContainer = child is JSONObject || child is JSONArray ||
                            child is Map<*, *> || child is List<*>
                        if (relevantKey.matches(normalized) && child != null &&
                            child != JSONObject.NULL && !isContainer) {
                            val raw = child.toString().trim().take(180)
                            if (raw.isNotEmpty()) found.add("$sourceLabel.$childPath = $raw")
                        }
                        walk(child, childPath, depth + 1)
                    }
                }
                is Map<*, *> -> {
                    for ((rawKey, child) in value) {
                        if (found.size >= maxEntries) break
                        val key = rawKey?.toString() ?: continue
                        val normalized = key.lowercase().filter { it in 'a'..'z' || it in '0'..'9' }
                        val childPath = if (path.isEmpty()) key else "$path.$key"
                        val isContainer = child is JSONObject || child is JSONArray ||
                            child is Map<*, *> || child is List<*>
                        if (relevantKey.matches(normalized) && child != null &&
                            child != JSONObject.NULL && !isContainer) {
                            val raw = child.toString().trim().take(180)
                            if (raw.isNotEmpty()) found.add("$sourceLabel.$childPath = $raw")
                        }
                        walk(child, childPath, depth + 1)
                    }
                }
                is JSONArray -> for (i in 0 until minOf(value.length(), 20)) {
                    if (found.size >= maxEntries) break
                    walk(value.opt(i), "$path[$i]", depth + 1)
                }
                is List<*> -> for (i in value.indices.take(20)) {
                    if (found.size >= maxEntries) break
                    walk(value[i], "$path[$i]", depth + 1)
                }
            }
        }
        walk(root, "", 0)
        return found.toList()
    }

    /** Device/firmware-specific mappings confirmed by this router's owner only. */
    fun localBandInfo(raw: String?): String? = when (raw?.trim()) {
        "300" -> "B1 — LTE 2100 MHz (تفسير خاص بهذا الجهاز، وفق تأكيد المستخدم)"
        "1750" -> "B3 (تفسير خاص بهذا الجهاز)"
        "40540" -> "B41 — LTE TDD (تفسير خاص بهذا الجهاز، وفق تأكيد المستخدم)"
        else -> null
    }
}
