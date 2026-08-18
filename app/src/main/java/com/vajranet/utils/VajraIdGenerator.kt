package com.vajranet.utils

object VajraIdGenerator {
    private const val LETTERS = "ABCDEFGHJKLMNPQRSTUVWXYZ"
    private const val DIGITS = "0123456789"

    /**
     * Generates a canonical VajraNet User/Device ID in the standard format:
     * VAJRA-USR-<3-LETTERS>-<5-DIGITS> (e.g. VAJRA-USR-DEL-89241)
     */
    fun generateVajraId(): String {
        val letterPart = (1..3).map { LETTERS.random() }.joinToString("")
        val numberPart = (1..5).map { DIGITS.random() }.joinToString("")
        return "VAJRA-USR-$letterPart-$numberPart"
    }

    fun isValidVajraId(id: String?): Boolean {
        if (id.isNullOrBlank()) return false
        val clean = id.trim().uppercase()
        return Regex("^VAJRA-USR(-?[A-Z]{2,4})?-?\\d{4,6}$", RegexOption.IGNORE_CASE).matches(clean)
    }

    fun normalizeVajraId(id: String?): String {
        return id?.trim()?.uppercase() ?: ""
    }
}
