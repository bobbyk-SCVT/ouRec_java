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

    override fun loadUserProfile(): LocalUserProfile {
        val id = getOrCreateInstallId()
        val legacyHandle = prefs.getString(KEY_HANDLE, "").orEmpty()
        val savedHousehold = prefs.getString(KEY_HOUSEHOLD, "").orEmpty().ifBlank { legacyHandle.removePrefix("@") }
        return LocalUserProfile(
            installId = id,
            displayName = prefs.getString(KEY_DISPLAY_NAME, "").orEmpty(),
            handle = legacyHandle,
            household = savedHousehold,
            avatarColorHex = prefs.getString(KEY_AVATAR_COLOR, null)?.takeIf { it.isNotBlank() },
            houseSigilId = prefs.getString(KEY_HOUSE_SIGIL, "home")?.takeIf { it.isNotBlank() } ?: "home",
            userSigilId = prefs.getString(KEY_USER_SIGIL, null)?.takeIf { it.isNotBlank() },
            preferredRole = prefs.getString(KEY_PREFERRED_ROLE, "").orEmpty()
        )
    }

    override fun saveUserProfile(profile: LocalUserProfile) {
        val cleanHousehold = profile.effectiveHousehold
        prefs.edit()
            .putString(KEY_DISPLAY_NAME, profile.displayName.trim())
            .putString(KEY_HOUSEHOLD, cleanHousehold)
            .putString(KEY_HANDLE, profile.handle.trim())
            .putString(KEY_AVATAR_COLOR, profile.avatarColorHex?.trim()?.takeIf { it.isNotBlank() })
            .putString(KEY_HOUSE_SIGIL, profile.houseSigilId.trim().ifBlank { "home" })
            .putString(KEY_USER_SIGIL, profile.userSigilId?.trim()?.takeIf { it.isNotBlank() })
            .putString(KEY_PREFERRED_ROLE, profile.preferredRole.trim())
            .apply()
    }

    companion object {
        private const val KEY_INSTALL_ID = "install_id"
        private const val KEY_PREVIOUS_INSTALL_ID = "previous_install_id"
        private const val KEY_DISPLAY_NAME = "profile_display_name"
        private const val KEY_HANDLE = "profile_handle"
        private const val KEY_HOUSEHOLD = "profile_household"
        private const val KEY_AVATAR_COLOR = "profile_avatar_color"
        private const val KEY_HOUSE_SIGIL = "profile_house_sigil"
        private const val KEY_USER_SIGIL = "profile_user_sigil"
        private const val KEY_PREFERRED_ROLE = "profile_preferred_role"
    }
}
