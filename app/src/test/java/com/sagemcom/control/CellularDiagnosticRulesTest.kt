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
    fun caEvidenceScannerFindsNestedCaAndSccFieldsWithoutInferringState() {
        val payload = mapOf(
            "cellular" to mapOf(
                "network_type" to "4G",
                "interfaces" to listOf(
                    mapOf("BandInfo" to "1750", "SCC1BandInfo" to "40540"),
                    mapOf("CAInfo" to "LTE_CA")
                )
            )
        )

        val lines = CellularDiagnosticRules.caEvidenceLines(payload, "/api/v1/cellular/interface")

        assertEquals(2, lines.size)
        assertEquals(
            true,
            lines.any { it.contains("SCC1BandInfo = 40540") }
        )
        assertEquals(
            true,
            lines.any { it.contains("CAInfo = LTE_CA") }
        )
        assertEquals(false, lines.any { it.contains("network_type") })
    }

    @Test
    fun caEvidenceScannerFindsBandInfoAndBandwidthInsideNumberedCaInfoSecondaryCells() {
        val payload = mapOf(
            "cellular" to mapOf(
                "interface" to mapOf(
                    "BandInfo" to "1750",
                    "CAInfo" to mapOf(
                        "SC" to listOf(
                            mapOf("uid" to "1", "BandInfo" to "40540", "BandWidth" to "20"),
                            mapOf("uid" to "2", "BandInfo" to "300", "BandWidth" to "15")
                        )
                    )
                )
            )
        )

        val lines = CellularDiagnosticRules.caEvidenceLines(payload, "fixture")

        assertEquals(true, lines.any { it.contains("SC uid=1].BandInfo = 40540") })
        assertEquals(true, lines.any { it.contains("SC uid=1].BandWidth = 20") })
        assertEquals(true, lines.any { it.contains("SC uid=2].BandInfo = 300") })
        assertEquals(true, lines.any { it.contains("SC uid=2].BandWidth = 15") })
        assertEquals(false, lines.any { it.contains("interface.BandInfo = 1750") })
    }

    @Test
    fun caEvidenceScannerHonorsEntryLimitAndDoesNotTreatContainersAsValues() {
        val payload = mapOf(
            "CAInfo" to mapOf("nested" to "not-a-scalar"),
            "CaActive" to true,
            "SCC1BandInfo" to "40540",
            "SCC2BandInfo" to "1750"
        )

        val lines = CellularDiagnosticRules.caEvidenceLines(payload, "fixture", maxEntries = 2)

        assertEquals(2, lines.size)
        assertEquals(false, lines.any { it.contains("not-a-scalar") })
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
}
