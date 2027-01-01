/*
 * ARCH CONTRACT — CastOptionsProvider
 * Role: Stateless Google Cast OptionsProvider configuration wired from AndroidManifest.
 * Owns: Default Media Receiver CastOptions builder.
 * Does NOT own: Cast session lifecycle, speaker discovery, or timer state.
 * Depends on: com.google.android.gms.cast.framework.CastOptions
 * Invariant: Keep stateless and lightweight for Cast SDK manifest initialization.
 */
package com.local.recipebook.domain.devices

import android.content.Context
import com.google.android.gms.cast.CastMediaControlIntent
import com.google.android.gms.cast.framework.CastOptions
import com.google.android.gms.cast.framework.OptionsProvider
import com.google.android.gms.cast.framework.SessionProvider

class CastOptionsProvider : OptionsProvider {
    override fun getCastOptions(context: Context): CastOptions {
        return CastOptions.Builder()
            .setReceiverApplicationId(CastMediaControlIntent.DEFAULT_MEDIA_RECEIVER_APPLICATION_ID)
            .build()
    }

    override fun getAdditionalSessionProviders(context: Context): List<SessionProvider>? = null
}
