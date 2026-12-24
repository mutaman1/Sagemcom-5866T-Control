package com.sagemcom.control

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class CellularDiagnosticRulesTest {
    @Test
    fun caRequiresExplicitPositiveState() {
        assertEquals("نشط (أكد الراوتر)", CellularDiagnosticRules.caState("true", null, null))
        assertEquals("نشط (أكد الراوتر)", CellularDiagnosticRules.caState("1", null, null))
    }

    @Test
    fun explicitNegativeStateWinsEvenWhenSccIsPresent() {
        assertEquals(
            "غير نشط (أكد الراوتر)",
            CellularDiagnosticRules.caState("false", "B3", null)
        )
    }

    @Test
    fun sccWithoutExplicitCaDoesNotClaimAggregationIsActive() {
        assertEquals(
            "بيانات SCC موجودة، لكن حالة CA الصريحة غير متوفرة",
            CellularDiagnosticRules.caState(null, "B3", null)
        )
    }

    @Test
    fun missingCaAndSccRemainsUnknown() {
        assertEquals(
            "غير معروف — Firmware لم يرجع حقول CA",
            CellularDiagnosticRules.caState(null, null, null)
        )
    }

    @Test
    fun onlyOwnerConfirmedRouterSpecificBandInfoValuesAreMapped() {
        assertEquals("B3 (تفسير خاص بهذا الجهاز)", CellularDiagnosticRules.localBandInfo("1750"))
        assertEquals(
            "B41 — LTE TDD (تفسير خاص بهذا الجهاز، وفق تأكيد المستخدم)",
            CellularDiagnosticRules.localBandInfo("40540")
        )
        assertNull(CellularDiagnosticRules.localBandInfo("17500"))
        assertNull(CellularDiagnosticRules.localBandInfo(null))
    }

    @Test
    fun caEvidenceScannerFindsNestedCaAndSccFieldsWithoutClaimingState() {
        val payload = org.json.JSONObject(
            """{"cellular":{"interfaces":[{"CAInfo":{"CaActive":true,"SCC1BandInfo":"B3","SCC1BandWidth":"20MHz"}}]}}"""
        )
        val lines = CellularDiagnosticRules.caEvidenceLines(payload, "/api/v1/cellular/interface")
        assertEquals(3, lines.size)
        assertEquals(true, lines.any { it.contains("CaActive = true") })
        assertEquals(true, lines.any { it.contains("SCC1BandInfo = B3") })
        assertEquals(true, lines.any { it.contains("SCC1BandWidth = 20MHz") })
    }

    @Test
    fun caEvidenceScannerIgnoresUnrelatedAndSensitiveFields() {
        val payload = org.json.JSONObject(
            """{"cellular":{"provider":"Vodafone","imei":"123456789012345","rsrp":-74,"bandinfo":"1750"}}"""
        )
        val lines = CellularDiagnosticRules.caEvidenceLines(payload, "cellular")
        assertEquals(0, lines.size)
    }
}
