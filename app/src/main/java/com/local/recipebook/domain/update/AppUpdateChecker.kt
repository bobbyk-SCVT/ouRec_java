package com.local.recipebook.domain.update

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.widget.Toast
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

data class AppUpdateInfo(
    val versionCode: Int,
    val versionName: String,
    val apkUrl: String,
    val notes: String,
    val orgName: String = "",
    val orgUrl: String = ""
)

sealed interface UpdateCheckResult {
    data class UpdateAvailable(val info: AppUpdateInfo, val checkedAt: String) : UpdateCheckResult
    data class UpToDate(val currentVersionName: String, val checkedAt: String) : UpdateCheckResult
    data class NotConfigured(val checkedAt: String) : UpdateCheckResult
    data class Error(val message: String, val checkedAt: String) : UpdateCheckResult
}

object AppUpdateChecker {
    const val VERSION_JSON_URL = "https://drive.google.com/uc?export=download&id=1xLiy01qC3ghquN0WoQfmXya4U6We0II7"

    private const val PREFS_NAME = "app_update_prefs"
    private const val KEY_LAST_AUTO_CHECK_MS = "last_auto_check_ms"
    private const val AUTO_CHECK_INTERVAL_MS = 12L * 60L * 60L * 1000L // 12 hours

    fun shouldRunAutoCheck(context: Context): Boolean {
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val lastCheck = prefs.getLong(KEY_LAST_AUTO_CHECK_MS, 0L)
        return (System.currentTimeMillis() - lastCheck) >= AUTO_CHECK_INTERVAL_MS
    }

    fun recordAutoCheck(context: Context) {
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit()
            .putLong(KEY_LAST_AUTO_CHECK_MS, System.currentTimeMillis())
            .apply()
    }

    private fun nowTimestamp(): String {
        val fmt = SimpleDateFormat("MMM d, yyyy • h:mm a", Locale.getDefault())
        return fmt.format(Date())
    }

    private fun toDirectDriveUrl(url: String): String {
        val trimmed = url.trim()
        val match = Regex("/file/d/([a-zA-Z0-9_-]+)").find(trimmed)
        return if (match != null) {
            "https://drive.google.com/uc?export=download&id=${match.groupValues[1]}"
        } else {
            trimmed
        }
    }

    private tailrec fun Context.findActivity(): Activity? = when (this) {
        is Activity -> this
        is ContextWrapper -> baseContext.findActivity()
        else -> null
    }

    fun getCurrentVersionCode(context: Context): Int {
        val pkgInfo = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            context.packageManager.getPackageInfo(
                context.packageName,
                PackageManager.PackageInfoFlags.of(0)
            )
        } else {
            @Suppress("DEPRECATION")
            context.packageManager.getPackageInfo(context.packageName, 0)
        }
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            pkgInfo.longVersionCode.toInt()
        } else {
            @Suppress("DEPRECATION")
            pkgInfo.versionCode
        }
    }

    fun getCurrentVersionName(context: Context): String {
        val pkgInfo = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            context.packageManager.getPackageInfo(
                context.packageName,
                PackageManager.PackageInfoFlags.of(0)
            )
        } else {
            @Suppress("DEPRECATION")
            context.packageManager.getPackageInfo(context.packageName, 0)
        }
        return pkgInfo.versionName ?: getCurrentVersionCode(context).toString()
    }

    suspend fun checkForUpdateDetailed(
        context: Context,
        jsonUrl: String = VERSION_JSON_URL
    ): UpdateCheckResult = withContext(Dispatchers.IO) {
        val checkedAt = nowTimestamp()
        if (jsonUrl.contains("YOUR_VERSION_JSON_FILE_ID") || jsonUrl.isBlank()) {
            return@withContext UpdateCheckResult.NotConfigured(checkedAt)
        }

        val connection = (URL(jsonUrl).openConnection() as HttpURLConnection).apply {
            connectTimeout = 5000
            readTimeout = 5000
            instanceFollowRedirects = true
            requestMethod = "GET"
        }

        try {
            val code = connection.responseCode
            if (code !in 200..299) {
                return@withContext UpdateCheckResult.Error(
                    message = "Can't reach update file (HTTP $code)",
                    checkedAt = checkedAt
                )
            }
            val body = connection.inputStream.bufferedReader().use { it.readText() }
            val json = JSONObject(body)

            val remoteCode = json.optInt("versionCode", -1)
            val currentCode = getCurrentVersionCode(context)
            val currentName = getCurrentVersionName(context)

            if (remoteCode > currentCode) {
                val apkUrl = json.optString("apkUrl", "")
                if (apkUrl.isBlank()) {
                    UpdateCheckResult.Error("Update found, but download link is missing.", checkedAt)
                } else {
                    UpdateCheckResult.UpdateAvailable(
                        info = AppUpdateInfo(
                            versionCode = remoteCode,
                            versionName = json.optString("versionName", "$remoteCode"),
                            apkUrl = apkUrl,
                            notes = json.optString("notes", ""),
                            orgName = json.optString("orgName", ""),
                            orgUrl = json.optString("orgUrl", "")
                        ),
                        checkedAt = checkedAt
                    )
                }
            } else {
                UpdateCheckResult.UpToDate(currentName, checkedAt)
            }
        } catch (e: Exception) {
            UpdateCheckResult.Error(
                message = "Can't find update target (${e.javaClass.simpleName})",
                checkedAt = checkedAt
            )
        } finally {
            connection.disconnect()
        }
    }

    suspend fun checkForUpdate(
        context: Context,
        jsonUrl: String = VERSION_JSON_URL
    ): AppUpdateInfo? {
        return when (val result = checkForUpdateDetailed(context, jsonUrl)) {
            is UpdateCheckResult.UpdateAvailable -> result.info
            else -> null
        }
    }

    fun openDownloadLink(context: Context, apkUrl: String) {
        val directUrl = toDirectDriveUrl(apkUrl)
        if (directUrl.isBlank()) {
            Toast.makeText(context, "Download link is empty.", Toast.LENGTH_SHORT).show()
            return
        }
        val activity = context.findActivity()
        val intent = Intent(Intent.ACTION_VIEW, Uri.parse(directUrl)).apply {
            if (activity == null) {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
        }
        runCatching {
            Toast.makeText(context, "Opening download...", Toast.LENGTH_SHORT).show()
            (activity ?: context).startActivity(intent)
        }.onFailure {
            Toast.makeText(context, "Could not open link.", Toast.LENGTH_SHORT).show()
        }
    }
}