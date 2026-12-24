package com.sagemcom.control

/**
 * Normalizes and validates a unicast MAC address before it is used in an ACL
 * request. Locally administered unicast addresses are intentionally allowed.
 */
internal object MacAddress {
    private val pattern = Regex("^[0-9A-F]{2}(:[0-9A-F]{2}){5}$")

    fun normalizeUnicast(value: String): String? {
        val normalized = value.trim().uppercase()
        if (!pattern.matches(normalized)) return null

        val firstOctet = normalized.substring(0, 2).toIntOrNull(16) ?: return null
        // The least-significant bit of the first octet marks multicast/group
        // addresses. Router client ACL entries must identify one device.
        if ((firstOctet and 0x01) != 0) return null
        if (normalized == "00:00:00:00:00:00") return null
        return normalized
    }
}
