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
        fun addEvidence(path: String, value: Any?) {
            if (value == null || value == JSONObject.NULL ||
                value is JSONObject || value is JSONArray ||
                value is Map<*, *> || value is List<*>) return
            val raw = value.toString().trim().take(180)
            if (raw.isNotEmpty() && found.size < maxEntries) {
                found.add("$sourceLabel.$path = $raw")
            }
        }
        fun walk(value: Any?, path: String, depth: Int, insideCaInfo: Boolean, scUid: String?) {
            if (depth > 8 || found.size >= maxEntries) return
            when (value) {
                is JSONObject -> {
                    val currentScUid = value.opt("uid")?.toString()
                        ?.takeIf { insideCaInfo && (it == "1" || it == "2") } ?: scUid
                    val keys = value.keys()
                    while (keys.hasNext() && found.size < maxEntries) {
                        val key = keys.next()
                        val child = value.opt(key)
                        val normalized = key.lowercase().filter { it in 'a'..'z' || it in '0'..'9' }
                        val childPath = if (path.isEmpty()) key else "$path.$key"
                        val childInsideCaInfo = insideCaInfo || normalized == "cainfo"
                        val isContainer = child is JSONObject || child is JSONArray ||
                            child is Map<*, *> || child is List<*>
                        if (relevantKey.matches(normalized)) addEvidence(childPath, child)
                        // Legacy GUI data stores SCC carriers as CAInfo.SC[uid].BandInfo/BandWidth.
                        // Collect those fields only inside CAInfo and only for a numbered SC,
                        // so the primary LTE BandInfo is not mislabelled as a secondary carrier.
                        if (insideCaInfo && currentScUid != null &&
                            normalized in setOf("bandinfo", "bandwidth")) {
                            addEvidence("$path[SC uid=$currentScUid].$key", child)
                        }
                        if (isContainer) {
                            walk(child, childPath, depth + 1, childInsideCaInfo, currentScUid)
                        }
                    }
                }
                is Map<*, *> -> {
                    val currentScUid = value["uid"]?.toString()
                        ?.takeIf { insideCaInfo && (it == "1" || it == "2") } ?: scUid
                    for ((rawKey, child) in value) {
                        if (found.size >= maxEntries) break
                        val key = rawKey?.toString() ?: continue
                        val normalized = key.lowercase().filter { it in 'a'..'z' || it in '0'..'9' }
                        val childPath = if (path.isEmpty()) key else "$path.$key"
                        val childInsideCaInfo = insideCaInfo || normalized == "cainfo"
                        val isContainer = child is JSONObject || child is JSONArray ||
                            child is Map<*, *> || child is List<*>
                        if (relevantKey.matches(normalized)) addEvidence(childPath, child)
                        if (insideCaInfo && currentScUid != null &&
                            normalized in setOf("bandinfo", "bandwidth")) {
                            addEvidence("$path[SC uid=$currentScUid].$key", child)
                        }
                        if (isContainer) {
                            walk(child, childPath, depth + 1, childInsideCaInfo, currentScUid)
                        }
                    }
                }
                is JSONArray -> for (i in 0 until minOf(value.length(), 20)) {
                    if (found.size >= maxEntries) break
                    walk(value.opt(i), "$path[$i]", depth + 1, insideCaInfo, scUid)
                }
                is List<*> -> for (i in value.indices.take(20)) {
                    if (found.size >= maxEntries) break
                    walk(value[i], "$path[$i]", depth + 1, insideCaInfo, scUid)
                }
            }
        }
        walk(root, "", 0, false, null)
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
