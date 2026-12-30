/*
 * FILE MAP
 * - PrefsInstallIdentityStore: durable SharedPreferences installId + manual reclaim
 * - Guardrails: validates non-blank safe token; never uses hardware/ad IDs
 */
package com.local.recipebook.core.identity

import android.content.Context
import java.util.UUID

class PrefsInstallIdentityStore(context: Context) : InstallIdentityStore {
    private val prefs = context.applicationContext.getSharedPreferences(
        "recipe_book_identity",
        Context.MODE_PRIVATE
    )

    override fun currentInstallId(): String? =
        prefs.getString(KEY_INSTALL_ID, null)?.takeIf { it.isNotBlank() }

    override fun getOrCreateInstallId(): String {
        currentInstallId()?.let { return it }
        val minted = "inst_${UUID.randomUUID().toString().replace("-", "").take(12)}"
        prefs.edit().putString(KEY_INSTALL_ID, minted).apply()
        return minted
    }

    override fun restoreInstallId(previousId: String): Result<String> = runCatching {
        val cleaned = previousId.trim()
        require(cleaned.length in 4..64) { "Install ID must be between 4 and 64 characters." }
        require(cleaned.matches(Regex("[A-Za-z0-9._:-]+"))) { "Install ID contains unsupported characters." }
        val previous = currentInstallId()
        if (!previous.isNullOrBlank() && previous != cleaned) {
            prefs.edit().putString(KEY_PREVIOUS_INSTALL_ID, previous).apply()
        }
        prefs.edit().putString(KEY_INSTALL_ID, cleaned).apply()
        cleaned
    }

    companion object {
        private const val KEY_INSTALL_ID = "install_id"
        private const val KEY_PREVIOUS_INSTALL_ID = "previous_install_id"
    }
}