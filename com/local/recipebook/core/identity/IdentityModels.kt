/*
 * FILE MAP
 * - LineageRole: AUTHORED | IMPORTED | FORKED (custody vs. authorship boundary)
 * - ProvenanceStamp: immutable origin + mutable last-edit metadata + fork link
 * - RecipeStampCodec: builds [baseID][userid][versionCount++][lastVersionedDate] & filenames
 * - IdentityStore: durable installId + reclaim/restore contract
 */
package com.local.recipebook.core.identity

import kotlinx.serialization.Serializable
import java.time.Instant
import java.time.ZoneOffset
import java.time.format.DateTimeFormatter
import java.util.UUID

@Serializable
enum class LineageRole {
    AUTHORED,
    IMPORTED,
    FORKED
}

@Serializable
data class ProvenanceStamp(
    val baseId: String,
    val authorId: String,
    val custodianId: String,
    val lastEditorId: String,
    val versionCount: Int = 1,
    val createdMonth: String,
    val lastVersionedDate: String,
    val role: LineageRole = LineageRole.AUTHORED,
    val forkedFromBaseId: String? = null,
    val forkedFromStamp: String? = null,
    val sourceHint: String? = null
)

object RecipeStampCodec {
    private val monthFmt = DateTimeFormatter.ofPattern("yyyyMM").withZone(ZoneOffset.UTC)
    private val dayFmt = DateTimeFormatter.ofPattern("yyyyMMdd").withZone(ZoneOffset.UTC)

    fun currentMonth(epochMs: Long = System.currentTimeMillis()): String =
        monthFmt.format(Instant.ofEpochMilli(epochMs))

    fun currentDay(epochMs: Long = System.currentTimeMillis()): String =
        dayFmt.format(Instant.ofEpochMilli(epochMs))

    fun mintBaseId(authorId: String, epochMs: Long = System.currentTimeMillis()): String =
        "base_${currentMonth(epochMs)}_${sanitizeToken(authorId)}_${UUID.randomUUID().toString().take(8)}"

    fun mintInitialStamp(
        installId: String,
        role: LineageRole = LineageRole.AUTHORED,
        existingBaseId: String? = null,
        forkedFromBaseId: String? = null,
        forkedFromStamp: String? = null,
        sourceHint: String? = null,
        epochMs: Long = System.currentTimeMillis()
    ): ProvenanceStamp {
        val month = currentMonth(epochMs)
        val day = currentDay(epochMs)
        val resolvedBase = existingBaseId?.takeIf { it.isNotBlank() } ?: mintBaseId(installId, epochMs)
        return ProvenanceStamp(
            baseId = resolvedBase,
            authorId = if (role == LineageRole.IMPORTED && existingBaseId != null) existingBaseId else installId,
            custodianId = installId,
            lastEditorId = installId,
            versionCount = 1,
            createdMonth = month,
            lastVersionedDate = day,
            role = role,
            forkedFromBaseId = forkedFromBaseId,
            forkedFromStamp = forkedFromStamp,
            sourceHint = sourceHint
        )
    }

    /** Custody-only actions (shelving, tagging, parser cleanup, QR preview) never rewrite authorship. */
    fun touchCustody(stamp: ProvenanceStamp, installId: String): ProvenanceStamp =
        stamp.copy(custodianId = installId)

    /** Substantive edit on same lineage: bumps versionCount++ and updates editor + date. */
    fun bumpEditStamp(
        stamp: ProvenanceStamp,
        editorInstallId: String,
        epochMs: Long = System.currentTimeMillis()
    ): ProvenanceStamp = stamp.copy(
        custodianId = editorInstallId,
        lastEditorId = editorInstallId,
        versionCount = (stamp.versionCount + 1).coerceAtLeast(2),
        lastVersionedDate = currentDay(epochMs)
    )

    /** Explicit fork: mints a new baseId under the user's installId while keeping lineage roots. */
    fun forkStamp(
        source: ProvenanceStamp,
        newOwnerInstallId: String,
        epochMs: Long = System.currentTimeMillis()
    ): ProvenanceStamp = ProvenanceStamp(
        baseId = mintBaseId(newOwnerInstallId, epochMs),
        authorId = newOwnerInstallId,
        custodianId = newOwnerInstallId,
        lastEditorId = newOwnerInstallId,
        versionCount = 1,
        createdMonth = currentMonth(epochMs),
        lastVersionedDate = currentDay(epochMs),
        role = LineageRole.FORKED,
        forkedFromBaseId = source.baseId,
        forkedFromStamp = formatStamp(source),
        sourceHint = source.sourceHint
    )

    fun formatStamp(stamp: ProvenanceStamp): String =
        "[${stamp.baseId}][${stamp.lastEditorId}][v${stamp.versionCount}][${stamp.lastVersionedDate}]"

    fun sanitizeToken(raw: String): String =
        raw.lowercase().replace(Regex("[^a-z0-9_-]+"), "_").trim('_').ifBlank { "anon" }
}

@Serializable
data class LocalUserProfile(
    val installId: String,
    val displayName: String = "",
    val handle: String = "",
    val household: String = "",
    val avatarColorHex: String? = null,
    val houseSigilId: String = "home",
    val userSigilId: String? = null,
    val preferredRole: String = ""
) {
    val effectiveHousehold: String
        get() = household.trim().ifBlank { handle.trim().removePrefix("@") }

    val labelOrFallback: String
        get() = displayName.trim().ifBlank { effectiveHousehold }.ifBlank { "Kitchen" }
}

interface InstallIdentityStore {
    fun getOrCreateInstallId(): String
    fun currentInstallId(): String?
    fun restoreInstallId(previousId: String): Result<String>
    fun loadUserProfile(): LocalUserProfile = LocalUserProfile(installId = getOrCreateInstallId())
    fun saveUserProfile(profile: LocalUserProfile) {}
}
