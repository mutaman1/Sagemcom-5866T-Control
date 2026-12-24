package com.sagemcom.control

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

    /** Device/firmware-specific mappings confirmed by this router's owner only. */
    fun localBandInfo(raw: String?): String? = when (raw?.trim()) {
        "1750" -> "B3 (تفسير خاص بهذا الجهاز)"
        "40540" -> "B41 — LTE TDD (تفسير خاص بهذا الجهاز، وفق تأكيد المستخدم)"
        else -> null
    }
}
