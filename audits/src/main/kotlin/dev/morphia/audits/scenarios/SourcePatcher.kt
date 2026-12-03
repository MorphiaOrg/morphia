package dev.morphia.audits.scenarios

/**
 * Reviewed corrections to a page's code, applied before the shell grammar reads it: given the
 * block's page, the SHA-256 of its text on the page and that text, the text to read instead, or
 * null to leave the block out.
 */
fun interface SourcePatcher {
    fun patch(page: String, sha256: String, source: String): String?

    companion object {
        /** Reads every block as the page writes it. */
        val NONE = SourcePatcher { _, _, source -> source }
    }
}
