/*
 * ARCH CONTRACT — TourAnchorRegistry
 * Role: In-memory registry tracking live window-coordinate Rect bounds and BringIntoViewRequesters keyed by TourTargetId.
 * Owns: anchors snapshot state map, requesters map, and Modifier.tourTarget(id) extension.
 * Does NOT own: Tour overlay rendering (GuidedTourOverlay) or persistent storage.
 * Depends on: com.local.recipebook.core.modal.TourTargetId
 * Invariant: Zero persistent storage; always unregister and clear anchor bounds on DisposableEffect dispose.
 */
/*
 * FILE MAP
 * - TourAnchorRegistry: live window-coordinate Rect map + BringIntoViewRequester map keyed by TourTargetId
 * - LocalTourAnchors: CompositionLocal provided at AppNavigation root
 * - Modifier.tourTarget(id): reports layout bounds dynamically and allows auto-scrolling into view
 */
package com.local.recipebook.ui.tour

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.relocation.BringIntoViewRequester
import androidx.compose.foundation.relocation.bringIntoViewRequester
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.layout.boundsInWindow
import androidx.compose.ui.layout.onGloballyPositioned
import com.local.recipebook.core.modal.TourTargetId

@OptIn(ExperimentalFoundationApi::class)
class TourAnchorRegistry {
    private val anchors = mutableStateMapOf<TourTargetId, Rect>()
    private val requesters = mutableMapOf<TourTargetId, BringIntoViewRequester>()

    fun update(id: TourTargetId, rect: Rect) {
        if (!rect.isEmpty) {
            anchors[id] = rect
        }
    }

    fun registerRequester(id: TourTargetId, requester: BringIntoViewRequester) {
        requesters[id] = requester
    }

    fun unregisterRequester(id: TourTargetId) {
        requesters.remove(id)
    }

    suspend fun bringIntoView(id: TourTargetId?) {
        if (id == null) return
        requesters[id]?.bringIntoView()
    }

    fun clear(id: TourTargetId) {
        anchors.remove(id)
    }

    fun boundsFor(id: TourTargetId?): Rect? = if (id == null) null else anchors[id]
}

val LocalTourAnchors = compositionLocalOf<TourAnchorRegistry?> { null }

@Composable
fun rememberTourAnchorRegistry(): TourAnchorRegistry = remember { TourAnchorRegistry() }

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun Modifier.tourTarget(id: TourTargetId): Modifier {
    val registry = LocalTourAnchors.current ?: return this
    val requester = remember(id) { BringIntoViewRequester() }
    DisposableEffect(registry, id, requester) {
        registry.registerRequester(id, requester)
        onDispose {
            registry.unregisterRequester(id)
            registry.clear(id)
        }
    }
    return this
        .bringIntoViewRequester(requester)
        .onGloballyPositioned { coords ->
            registry.update(id, coords.boundsInWindow())
        }
}
