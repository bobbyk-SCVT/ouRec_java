package com.local.recipebook.ui.shared

import androidx.compose.animation.animateContentSize
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ExpandLess
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.local.recipebook.BuildConfig
import com.local.recipebook.core.theme.LocalThemeTokens
import com.local.recipebook.domain.update.AppUpdateChecker
import com.local.recipebook.domain.update.UpdateCheckResult
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

private const val APP_LAST_UPDATED = "Dec 30, 2026"
private const val CURRENT_RELEASE_ORG_NAME = "Shelburne Food Shelf"
private const val CURRENT_RELEASE_ORG_URL = "https://www.shelburnefoodshelf.org"
private const val BETA_APK_URL = "https://ourecipes.bluemoondesignvt.com/app-beta.apk"
private const val PREVIEW_CHAR_LIMIT = 160

private val LEGACY_RECENT_CHANGES = listOf(
    "Grouped Theme & Appearance color scheme, 3-color customization, and surface/overlay style into a collapsible section and made App Info collapsible by default",
    "Renamed Fallback Cover Art to Branded Cover Art, normalized all Theme & Appearance card surfaces/borders, and put Recent Changes in a scrollable box (newest on top)",
    "Added a Guided Tours horizontal poster carousel in Theme & Appearance matching the main shelf cover-flow deck, complete with NEW pip badge, search bar with multi-word metadata filtering, Mark all complete, and Reset",
    "Launching a tour from the Guided Tours carousel now returns to the carousel on finish or exit, and moving on or exiting stops spoken TTS immediately",
    "Added a Close (X) button to the Theme & Appearance dialog header for quick dismissal",
    "Reordered PulloutActionTab bottom-to-top to + Import, Cart, Calendar, Export, Utility, Sound, and Layers, and scaled up +, Cart, and Calendar for clearer thumb-zone hierarchy",
    "Updated ShelfConfigDialog to embrace mixed-stream shelves with an inline \"On This Shelf\" pinned chip strip and tabbed Pin picker (Collections, Meals, Recipes) while removing the legacy Items ↔ Collections toggle",
    "Added a unified OrganizeModalSheet with a single scrolling Applied strip, omni-input, prefix toggles (+, &, @, #), and live unified hint row replacing separate bulk shelf/meal/collection/tag dialogs",
    "Wired OrganizeModalSheet into CollectionHeader overflow menus so collections can be pinned to shelves and batch-tagged in one place",
    "Renamed \"Category\" to \"Collection\" across all user-facing labels, filter sigils (&collection), bulk edit dialogs, cookbook import, and recipe organization sheets to align with the bookshelf model",
    "Upgraded Smart Shelves to a literal bookshelf model supporting pinned Collections (books), Meals, and loose Recipes side-by-side with rule-matched items",
    "Added a Pin to Shelf action in the multi-select bulk bar (with a new BulkShelfDialog to toggle existing shelves or create a new shelf on the spot)",
    "Consolidated header search into a compact spyglass and view toggle next to the wordmark that expands in-place over the header when active",
    "Moved optional header tools (Devices/Timers, Utility Drawer, and Meal Planner) into the upward-expanding right-edge PulloutActionTab for a cleaner top bar",
    "Added a default \"Everything\" Smart Shelf when no shelves are configured yet so your library is always visible on launch",
    "Added a confirmation dialog before deleting a Smart Shelf from your home screen to prevent accidental removals",
    "Improved search bar focus handling so tapping outside, pressing Search/Done, or clearing the query cleanly dismisses focus and hides the keyboard",
    "Added an Override recipe photos toggle to Fallback Cover Art so your generated editorial poster style can replace photos across the entire shelf",
    "Collapsed the Color Scheme picker in Theme & Appearance into a compact dropdown displaying the active theme's swatches and name",
    "Added scroll-aware text boosting across Recipe, Meal, and Collection posters so cover art whispers quietly at rest and wakes up smoothly while dragging or scrolling",
    "Softened shelf stream headers from shouting ALL CAPS to calm Title Case with muted counts, and toned down the Add custom shelf editorial hairline footer",
    "Unified Collections into custom Smart Shelves with a new Items ↔ Collections display mode toggle in ShelfConfigDialog so every shelf can be moved, configured, or removed freely",
    "Replaced the full-width Add Custom Shelf button with a subtle editorial hairline CTA that blends cleanly into the dark background",
    "Added whispered recipe title previews and muted tag lines to Collection posters (fading in smoothly on the focused card) while softening course and recipe count badges across Meal and Collection posters",
    "Unified focus-aware translucency across Recipe, Meal, and Collection posters so overlay text never hits 100% alpha over cover art, and added subtle dark depth scrims to out-of-focus cards",
    "Upgraded Recipe poster cards with prep/cook time splits, 2-line descriptions, and a compact kcal/macro bar matching Meal cards, revealing extra details smoothly on the focused card",
    "Added vertical gradient fades to shelf stream containers, removed redundant shelf labels from individual cards, and muted unfocused stream header icons to keep the spotlight on the posters",
    "Added velocity-scaled fling momentum (boosted fast swipes while keeping slow drags 1:1) across all horizontal Shelf View carousels",
    "Moved Cart, Share/Export, Add, and Layers into a sleek right-edge PulloutActionTab on the home screen and removed the duplicate Layers icon from BrandHeader",
    "Added inline expandable preview cards right underneath each shelf in Shelf View (showing meal courses, recipe metadata, nutrition bars, and quick actions) along with a per-shelf Configure dialog (⚙) and + Add Custom Shelf button",
    "Added a horizontal poster Shelf View with swipeable cover carousels, a persisted Shelf ↔ List toggle, category cover art backdrops, stacked Meal deck silhouettes, and flat deduplicated search results",
    "Added Pinned Smart Shelves so any filtered search can be saved as an auto-updating carousel on the home screen",
    "Added a 5-sigil Include / Exclude filter grammar (@meal, &category, #tag, \$ingredient, %equipment) with a collapsible persisted Exclude bar, active chip strip, and a Refine Recipes bottom sheet with quick allergen exclusions",
    "Added BrandedPosterCard with a 3-layer fallback cover generator (Backdrop, Emblem, Typography) for recipes without photos, plus a compact 3-tab layered Cover Art Editor with live preview, Shuffle, and Reset",
    "Added edge-midpoint dragging to KeystoneCropDialog so you can grab any edge segment to move both connected corners together, clamped smoothly inside the image bounds",
    "Fixed scan queue items getting stuck in PROCESSING after backgrounding the app by auto-recovering them to PENDING on resume, and added manual Reset & Retry and Clear All (with confirmation) to the Scan Review Inbox",
    "Added Select All / Deselect All support to category collection headers (both as an inline toggle in bulk selection mode and in each collection's overflow menu)",
    "Added whole-box dragging to KeystoneCropDialog (drag inside the quad to reposition all 4 corners together) and disabled accidental outside taps/back presses on ImportCookbookDialog with a Discard confirmation guard in BooksScreen",
    "Added a lifecycle-aware \"Opening installer...\" spinner and progress bar to the update Download button so it stays active until the browser or package installer takes focus",
    "Added automatic EXIF orientation handling to KeystoneCropDialog so camera and gallery photos open upright, and streamlined Import Cookbook by removing Table of Contents (TOC) parsing in favor of batch @ / & / # tagging",
    "Completed migration of all gallery and dish photo pickers to the unified 4-corner KeystoneCropDialog and removed the deprecated external android-image-cropper library and ImageCropHelper",
    "Added persistent Table of Contents (TOC) parsing to ScanQueueStore and BookScanQueueRunner so TOC pages run first, save chapter-to-title maps on disk across restarts, and auto-tag recipe pages alongside batch @ / & / # selections",
    "Routed all camera captures (cookbook pages, TOCs, cover art, single recipe scans, collection covers, and QR codes) through the unified 4-corner KeystoneCropDialog with bottom thumb-zone controls",
    "Streamlined Import Cookbook into a top-to-bottom workflow: Title, collapsed optional Cover Art, Table of Contents, and Apply to all (@meal, &category, #tag) rows, with Add Recipes positioned right above the Queue summary",
    "Added an \"Opening installer...\" progress state on the update Download button to bridge the pause before Android's package installer appears",
    "Added a custom 4-corner KeystoneCropDialog with perspective straightening, Inset/Full/Rotate quick tools, and bottom thumb-zone Cancel and Use Page controls for cookbook page captures",
    "Collapsed the optional Table of Contents section by default in Import Cookbook and switched Cover Art and TOC controls to clean icon-only camera and gallery buttons",
    "Added multi-page Table of Contents (TOC) capture and a collapsed-by-default \"Apply to all (@meal, &category, #tag)\" batch input with auto-hiding suggestion and active chip clouds to the Import Cookbook dialog",
    "Upgraded Import Whole Book into a unified Import Cookbook dialog with a collection title, cropped cover art (camera or gallery), mix-and-match camera and gallery pages, and Word (.docx) / .txt document import",
    "Added Import Whole Book (Queue) with a non-blocking background scan queue, a persistent progress pill, and a Scan Review Inbox featuring approve, edit, merge-with-previous-page, and 4-try retry waves (Try 4 More)",
    "Added Cookbook Cover Art support so any collection can display a custom cropped cover thumbnail via its overflow menu",
    "Integrated global freeform image cropping across camera captures, gallery recipe scans, QR scans, dish cover photos, and collection covers",
    "Upgraded the Swaps tab with unified ingredient grouping, an inline + button on every base ingredient card to add variants, autocomplete hint chips when typing an ingredient, and new user-submitted swaps (including white wine vinegar, buttermilk, sour cream, and tomato sauce)",
    "Unified the Swaps tab in the Kitchen Utility Drawer with the in-recipe SubstitutionEngine so every swap is one clean, individually editable row with its real ratio and culinary note",
    "Upgraded swaps with real quantity ratios (×), optional unit overrides, and an Edit button on built-in swaps so any substitution can be customized and scaled live in recipes",
    "Fixed update download links needing a second tap by launching from the underlying Activity context",
    "Wired the Kitchen Utility Drawer on the main library screen to saved storage so Add Swap, Edit/Delete swaps, and Edit Density controls work everywhere",
    "Fixed wrapping and spacing on the QR, Plan, and Edit buttons inside recipes so long category names and multi-day schedules stay cleanly aligned",
    "Streamlined the Kitchen Utility Drawer converter with compact ingredient and Volume/Weight dropdowns, side-by-side live output, and a clean equivalent summary bar",
    "Collapsed all converter cards by default in the Kitchen Utility Drawer and clarified Density, Edit Density, and UK Gas Mark labels",
    "Upgraded the Kitchen Utility Drawer into a unified Kitchen Brain: two-way volume ↔ weight conversion, Convection/Air Fryer temp modes, pan-size scaling, and a ratio scaler",
    "Added persistent ingredient density calibration (g/cup overrides) and custom substitutions (add, edit, delete with confirmation) that save live and power in-recipe scaling and swap popups",
    "Added a confirmation dialog before Reset Brand wipes your custom logo, wordmark, and theme colors",
    "Theme & Appearance now auto-saves changes live with no Save button and tucks the 3-color customization into a collapsible card",
    "Completed rebrand to ouRecipes across UI, deep links (ourecipe://), exports (.ouRecipe, .ouRBook), and notifications, keeping legacy compatibility for older links and files",
    "Added compact 3-color theme customization (Accent, Background, and Surface) with live color scheme previews and hex input",
    "Expanded Theme & Appearance with live accent previews, preset swatches, and full Material 3 color token syncing",
    "Fixed update download link requiring two taps on some devices",
    "Bulk edit dialogs now stay open, keep items selected, support comma-separated entry, and let you remove tags, categories, or meals",
    "Added expandable Recent Changes preview in App Info",
    "Fixed cramped parentheses wrapping around 2-digit category counts on the main screen",
    "Added bulk delete (with confirmation) to the long-press selection bar",
    "Replaced recipe card QR icon with Share button that opens the export sheet pre-selected for that recipe",
    "Added collapsible accordion days and meals in the 7-day meal planner",
    "Added recipebook://grocery/add deep link and voice-share routing for the Running List",
    "Added hunger-relief release naming & partner links",
    "Added remote auto-update checker via Google Drive - yes, you still get cookies.."
)

private val RECENT_CHANGES: List<String> by lazy {
    val gitNotes = BuildConfig.RELEASE_NOTES
        .lines()
        .map { it.trim().removePrefix("- ").removePrefix("• ").trim() }
        .filter { it.isNotBlank() }
    (gitNotes + LEGACY_RECENT_CHANGES).distinct()
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun AppInfoCard(
    modifier: Modifier = Modifier
) {
    val tokens = LocalThemeTokens.current
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val scope = rememberCoroutineScope()

    val installedVersionName = remember { AppUpdateChecker.getCurrentVersionName(context) }
    val installedVersionCode = remember { AppUpdateChecker.getCurrentVersionCode(context) }

    var isChecking by remember { mutableStateOf(false) }
    var isLaunchingUpdate by remember { mutableStateOf(false) }
    var checkResult by remember { mutableStateOf<UpdateCheckResult?>(null) }
    var cardExpanded by remember { mutableStateOf(false) }
    var changesExpanded by remember { mutableStateOf(false) }

    // Automatically reset the "Opening installer..." spinner once the browser/installer takes focus
    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_PAUSE && isLaunchingUpdate) {
                isLaunchingUpdate = false
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    val fullChangesText = remember {
        RECENT_CHANGES.joinToString("\n") { "• $it" }
    }
    val hasOverflow = fullChangesText.length > PREVIEW_CHAR_LIMIT
    val displayedChangesText = remember(changesExpanded, fullChangesText) {
        if (changesExpanded || !hasOverflow) {
            fullChangesText
        } else {
            val cut = fullChangesText.take(PREVIEW_CHAR_LIMIT)
            val lastSpace = cut.lastIndexOfAny(charArrayOf(' ', '\n'))
            val cleanCut = if (lastSpace > PREVIEW_CHAR_LIMIT / 2) cut.substring(0, lastSpace) else cut
            "${cleanCut.trimEnd()}..."
        }
    }

    fun runCheck() {
        if (isChecking) return
        isChecking = true
        scope.launch {
            checkResult = AppUpdateChecker.checkForUpdateDetailed(context)
            isChecking = false
        }
    }

    Surface(
        modifier = modifier.fillMaxWidth(),
        color = tokens.surfaceElevated,
        shape = RoundedCornerShape(12.dp),
        border = if (LocalOverlayChrome.current.hairlineBorderAlpha > 0f) BorderStroke(OverlayChrome.InnerBorderWidth, tokens.accent.copy(alpha = (LocalOverlayChrome.current.hairlineBorderAlpha * 0.68f).coerceIn(0f, 1f))) else null
    ) {
        Column(
            modifier = Modifier
                .padding(14.dp)
                .animateContentSize(),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable { cardExpanded = !cardExpanded },
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "APP INFO",
                    color = tokens.accent,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Bold
                )
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Text(
                        text = "v$installedVersionName (build $installedVersionCode)",
                        color = tokens.textPrimary,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.combinedClickable(
                            onClick = { cardExpanded = !cardExpanded },
                            onLongClick = {
                                AppUpdateChecker.openDownloadLink(context, BETA_APK_URL)
                            }
                        )
                    )
                    Icon(
                        imageVector = if (cardExpanded) Icons.Rounded.ExpandLess else Icons.Rounded.ExpandMore,
                        contentDescription = if (cardExpanded) "Collapse app info" else "Expand app info",
                        tint = tokens.textSecondary,
                        modifier = Modifier.size(18.dp)
                    )
                }
            }

            if (cardExpanded) {
                Text(
                    text = "Last updated: $APP_LAST_UPDATED",
                    color = tokens.textSecondary,
                    fontSize = 12.sp
                )

                Text(
                    text = "Release dedicated to $CURRENT_RELEASE_ORG_NAME ↗",
                    color = tokens.accent,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Medium,
                    modifier = Modifier.clickable {
                        AppUpdateChecker.openDownloadLink(context, CURRENT_RELEASE_ORG_URL)
                    }
                )

                // Update check status + progress bar
                if (isChecking) {
                    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text(
                            text = "Checking for updates...",
                            color = tokens.accent,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.SemiBold
                        )
                        LinearProgressIndicator(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(4.dp),
                            color = tokens.accent,
                            trackColor = tokens.border
                        )
                    }
                } else {
                    when (val res = checkResult) {
                        is UpdateCheckResult.UpdateAvailable -> {
                            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                Text(
                                    text = "Update available: v${res.info.versionName} (build ${res.info.versionCode})",
                                    color = tokens.accent,
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.Bold
                                )
                                if (res.info.orgUrl.isNotBlank()) {
                                    Text(
                                        text = "Learn about ${res.info.orgName.ifBlank { "this release's partner" }} ↗",
                                        color = tokens.accent,
                                        fontSize = 11.sp,
                                        fontWeight = FontWeight.Medium,
                                        modifier = Modifier.clickable {
                                            AppUpdateChecker.openDownloadLink(context, res.info.orgUrl)
                                        }
                                    )
                                }
                                Text(
                                    text = "Last checked: ${res.checkedAt}",
                                    color = tokens.textSecondary,
                                    fontSize = 10.sp
                                )
                                Button(
                                    enabled = !isLaunchingUpdate,
                                    onClick = {
                                        isLaunchingUpdate = true
                                        AppUpdateChecker.openDownloadLink(context, res.info.apkUrl)
                                        scope.launch {
                                            delay(12000)
                                            isLaunchingUpdate = false
                                        }
                                    },
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(36.dp),
                                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 0.dp),
                                    colors = ButtonDefaults.buttonColors(containerColor = tokens.accent)
                                ) {
                                    if (isLaunchingUpdate) {
                                        CircularProgressIndicator(
                                            modifier = Modifier.size(14.dp),
                                            color = tokens.background,
                                            strokeWidth = 2.dp
                                        )
                                        Spacer(Modifier.width(8.dp))
                                        Text(
                                            "Opening installer...",
                                            color = tokens.background,
                                            fontSize = 12.sp,
                                            fontWeight = FontWeight.Bold
                                        )
                                    } else {
                                        Text(
                                            "Download v${res.info.versionName}",
                                            color = tokens.background,
                                            fontSize = 12.sp,
                                            fontWeight = FontWeight.Bold
                                        )
                                    }
                                }
                                if (isLaunchingUpdate) {
                                    LinearProgressIndicator(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .height(3.dp),
                                        color = tokens.accent,
                                        trackColor = tokens.border
                                    )
                                    Text(
                                        text = "Preparing download — your browser or installer will open in a moment.",
                                        color = tokens.textSecondary,
                                        fontSize = 10.sp
                                    )
                                }
                            }
                        }

                        is UpdateCheckResult.UpToDate -> {
                            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                Text(
                                    text = "Up to date (v${res.currentVersionName})",
                                    color = tokens.textPrimary,
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.SemiBold
                                )
                                Text(
                                    text = "Last checked: ${res.checkedAt}",
                                    color = tokens.textSecondary,
                                    fontSize = 10.sp
                                )
                            }
                        }

                        is UpdateCheckResult.NotConfigured -> {
                            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                Text(
                                    text = "Update target URL not configured yet",
                                    color = tokens.textSecondary,
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.Medium
                                )
                                Text(
                                    text = "Last checked: ${res.checkedAt}",
                                    color = tokens.textSecondary,
                                    fontSize = 10.sp
                                )
                            }
                        }

                        is UpdateCheckResult.Error -> {
                            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                Text(
                                    text = res.message,
                                    color = tokens.timerActive,
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.Medium
                                )
                                Text(
                                    text = "Last checked: ${res.checkedAt}",
                                    color = tokens.textSecondary,
                                    fontSize = 10.sp
                                )
                            }
                        }

                        null -> Unit
                    }
                }

                OutlinedButton(
                    onClick = { runCheck() },
                    enabled = !isChecking,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(34.dp),
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 0.dp)
                ) {
                    Text(
                        text = if (isChecking) "Checking..." else "Check for Updates",
                        color = tokens.accent,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.SemiBold
                    )
                }

                HorizontalDivider(color = tokens.border)

                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable(enabled = hasOverflow) { changesExpanded = !changesExpanded },
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "RECENT CHANGES",
                            color = tokens.textSecondary,
                            fontSize = 10.sp,
                            fontWeight = FontWeight.Bold
                        )
                        if (hasOverflow) {
                            Text(
                                text = if (changesExpanded) "Show less" else "Show more",
                                color = tokens.accent,
                                fontSize = 10.sp,
                                fontWeight = FontWeight.SemiBold
                            )
                        }
                    }

                    if (changesExpanded) {
                        val changesScroll = rememberScrollState()
                        Surface(
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(max = 220.dp),
                            color = tokens.surface.copy(alpha = (LocalOverlayChrome.current.itemFillAlpha * 0.55f).coerceIn(0.12f, 0.72f)),
                            shape = RoundedCornerShape(10.dp),
                            border = if (LocalOverlayChrome.current.hairlineBorderAlpha > 0f) {
                                BorderStroke(OverlayChrome.InnerBorderWidth, tokens.border.copy(alpha = 0.6f))
                            } else null
                        ) {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .verticalScroll(changesScroll)
                                    .padding(10.dp),
                                verticalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                RECENT_CHANGES.forEach { change ->
                                    Text(
                                        text = "• $change",
                                        color = tokens.textPrimary,
                                        fontSize = 12.sp,
                                        lineHeight = 17.sp
                                    )
                                }
                            }
                        }
                    } else {
                        Text(
                            text = displayedChangesText,
                            color = tokens.textPrimary,
                            fontSize = 12.sp,
                            lineHeight = 18.sp
                        )
                    }
                }
            }
        }
    }
}