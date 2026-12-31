/*
 * FILE MAP
 * - MainActivity: entry activity hosting AppTheme + LocalOverlayChrome + AppNavigation
 * - Unified incoming payload router with RecipeIntakePipeline BOM-stripping & sniffing for SharedText
 */
package com.local.recipebook

import android.content.Intent
import android.os.Build
import android.os.Bundle
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import com.local.recipebook.core.theme.AppTheme
import com.local.recipebook.core.theme.BuiltInThemes
import com.local.recipebook.data.storage.OngoingGroceryItem
import com.local.recipebook.domain.ingest.IntakeKind
import com.local.recipebook.domain.ingest.RecipeIntakePipeline
import com.local.recipebook.ui.AppNavigation
import com.local.recipebook.ui.shared.LocalOverlayChrome
import com.local.recipebook.ui.shared.parseCustomAccentColor

class MainActivity : ComponentActivity() {
    private var incomingPayload by mutableStateOf<IncomingAppPayload?>(null)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        incomingPayload = AppIntentRouter.parse(intent)
        runCatching {
            com.google.android.gms.cast.framework.CastContext.getSharedInstance(this)
            if (Build.VERSION.SDK_INT >= 37) {
                val perm = android.Manifest.permission.ACCESS_LOCAL_NETWORK
                if (checkSelfPermission(perm) != android.content.pm.PackageManager.PERMISSION_GRANTED) {
                    requestPermissions(arrayOf(perm), 1001)
                }
            }
        }

        setContent {
            val appState = rememberRecipeBookAppState(applicationContext)

            val payload = incomingPayload
            LaunchedEffect(payload) {
                when (payload) {
                    is IncomingAppPayload.SharedText -> {
                        val cleaned = RecipeIntakePipeline.stripBom(payload.text).trim()
                        if (cleaned.isNotEmpty()) {
                            appState.pendingSharedIntake = com.local.recipebook.core.intake.SharedIntakePayload.Text(cleaned)
                        }
                    }
                    is IncomingAppPayload.SharedImage -> {
                        appState.pendingSharedIntake = com.local.recipebook.core.intake.SharedIntakePayload.Images(listOf(payload.uri))
                    }
                    is IncomingAppPayload.SharedImages -> {
                        appState.pendingSharedIntake = com.local.recipebook.core.intake.SharedIntakePayload.Images(payload.uris)
                    }
                    is IncomingAppPayload.RecipeBundle -> appState.handleIncomingBundle(applicationContext, payload.uri)
                    is IncomingAppPayload.GroceryItems -> {
                        val existingNames = appState.ongoingGroceryItems.map { it.name.lowercase() }.toSet()
                        val newItems = payload.items
                            .map { it.trim() }
                            .filter { it.isNotEmpty() && it.lowercase() !in existingNames }
                            .distinctBy { it.lowercase() }
                            .map { raw ->
                                OngoingGroceryItem(
                                    id = java.util.UUID.randomUUID().toString(),
                                    name = raw,
                                    category = "Other"
                                )
                            }
                        if (newItems.isNotEmpty()) {
                            appState.updateOngoingGroceryItems(appState.ongoingGroceryItems + newItems)
                        }
                        Toast.makeText(
                            applicationContext,
                            "Added ${newItems.size} item(s) to grocery list",
                            Toast.LENGTH_SHORT
                        ).show()
                    }
                    null -> Unit
                }
                if (payload != null) incomingPayload = null
            }

            val baseTheme = BuiltInThemes.all[appState.themeIndex.coerceIn(0, BuiltInThemes.all.lastIndex)]
            val activeTheme = remember(
                baseTheme,
                appState.brand.customAccentHex,
                appState.brand.customBackgroundHex,
                appState.brand.customSurfaceHex
            ) {
                val customAccent = parseCustomAccentColor(appState.brand.customAccentHex)
                val customBg = parseCustomAccentColor(appState.brand.customBackgroundHex)
                val customSurface = parseCustomAccentColor(appState.brand.customSurfaceHex)
                baseTheme.copy(
                    accent = customAccent ?: baseTheme.accent,
                    background = customBg ?: baseTheme.background,
                    surface = customSurface ?: baseTheme.surface
                )
            }

            AppTheme(tokens = activeTheme) {
                CompositionLocalProvider(LocalOverlayChrome provides appState.brand.overlayChrome) {
                    AppNavigation(appState = appState)
                }
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        incomingPayload = AppIntentRouter.parse(intent)
    }
}