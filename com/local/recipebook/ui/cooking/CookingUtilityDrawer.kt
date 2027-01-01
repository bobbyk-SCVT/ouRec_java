/*
 * ARCH CONTRACT — CookingUtilityDrawer
 * Role: Fixed branded overlay housing unit/density converter, swaps, temp guides, and cook-time-by-weight calculators.
 * Owns: Selected utility tab, converter inputs, pan scaler state, and custom substitution dialog state.
 * Does NOT own: Conversion rules or substitution database (domain.math / domain.subs).
 * Depends on: ui.shared.BrandedOverlayFrame, domain.math.UnitConverter, domain.math.IngredientDensity, domain.subs.SubstitutionEngine
 * Invariant: Must use BrandedOverlayFrame + WispyItemSurface so GlobalPulloutActionTab stays accessible on top.
 */
/*
 * FILE MAP
 * - CookingUtilityDrawer: wispy branded overlay (BrandedOverlayFrame + WispyItemSurface)
 *   so GlobalPulloutActionTab stays visible and tappable on top
 */
package com.local.recipebook.ui.cooking

import androidx.compose.animation.animateContentSize
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.ArrowDropDown
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.ExpandLess
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material.icons.rounded.SwapHoriz
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.local.recipebook.core.branding.BrandSkin
import com.local.recipebook.core.theme.LocalThemeTokens
import com.local.recipebook.data.storage.CustomSubstitution
import com.local.recipebook.domain.math.ConversionRule
import com.local.recipebook.domain.math.IngredientDensity
import com.local.recipebook.domain.math.OvenMode
import com.local.recipebook.domain.math.UnitConverter
import com.local.recipebook.domain.subs.IngredientSwap
import com.local.recipebook.domain.subs.SubstitutionEngine
import com.local.recipebook.ui.shared.BrandedOverlayFrame
import com.local.recipebook.ui.shared.LocalOverlayChrome
import com.local.recipebook.ui.shared.OverlayChrome
import com.local.recipebook.ui.shared.WispyHairlineDivider
import com.local.recipebook.ui.shared.WispyItemSurface
import java.text.DecimalFormat
import kotlin.math.PI
import kotlin.math.roundToInt

private val VOLUME_UNITS = listOf("cup", "tbsp", "tsp", "fl oz", "ml", "l")
private val WEIGHT_UNITS = listOf("g", "kg", "oz", "lb")

private data class PanOption(
    val label: String,
    val areaSqIn: Double
)

private val PAN_OPTIONS = listOf(
    PanOption("8\" Round", PI * 4.0 * 4.0),
    PanOption("9\" Round", PI * 4.5 * 4.5),
    PanOption("8×8\" Square", 64.0),
    PanOption("9×9\" Square", 81.0),
    PanOption("9×13\" Rect", 117.0),
    PanOption("9×5\" Loaf", 45.0),
    PanOption("10\" Cast Iron", PI * 5.0 * 5.0),
    PanOption("12\" Cast Iron", PI * 6.0 * 6.0)
)

private data class TempGuideEntry(
    val category: String,
    val item: String,
    val primaryLabel: String,
    val secondaryLabel: String,
    val detailNote: String
)

private val TEMP_GUIDES = listOf(
    TempGuideEntry("Candy", "Thread Stage (Syrups / Glazes)", "230–234°F", "110–112°C", "Spins a 2-inch thin thread in cold water"),
    TempGuideEntry("Candy", "Soft Ball (Fudge / Fondant / Pralines)", "235–240°F", "112–115°C", "Forms soft ball in cold water; flattens when removed"),
    TempGuideEntry("Candy", "Firm Ball (Soft Caramels)", "245–250°F", "118–121°C", "Holds shape in cold water; pliable under finger pressure"),
    TempGuideEntry("Candy", "Hard Ball (Nougat / Marshmallows / Divinity)", "250–265°F", "121–129°C", "Forms rigid ball in cold water; still slightly tacky"),
    TempGuideEntry("Candy", "Soft Crack (Saltwater Taffy / Butterscotch)", "270–290°F", "132–143°C", "Separates into firm, flexible threads in cold water"),
    TempGuideEntry("Candy", "Hard Crack (Toffee / Brittle / Lollipops)", "300–310°F", "149–154°C", "Brittle glass-like threads; snaps cleanly when bent"),
    TempGuideEntry("Candy", "Light Amber Caramel (Flan / Praline Sauce)", "320–335°F", "160–168°C", "Sugar melts & turns golden; remove promptly so it won't burn"),
    TempGuideEntry("Candy", "Dark Caramel (Deep Bittersweet Glaze)", "340–350°F", "171–177°C", "Rich mahogany color; burns rapidly above 355°F"),
    TempGuideEntry("Beef", "Steak / Roast — Rare", "Target: 125°F / 52°C", "Pull: 120°F / 49°C", "Rest 5–10 min"),
    TempGuideEntry("Beef", "Steak / Roast — Medium-Rare", "Target: 135°F / 57°C", "Pull: 130°F / 54°C", "Rest 5–10 min (15m for roasts)"),
    TempGuideEntry("Beef", "Steak / Roast — Medium", "Target: 145°F / 63°C", "Pull: 140°F / 60°C", "Rest 5–10 min"),
    TempGuideEntry("Beef", "Steak / Roast — Medium-Well", "Target: 155°F / 68°C", "Pull: 150°F / 66°C", "Rest 5 min"),
    TempGuideEntry("Beef", "Ground Beef / Burgers", "Target: 160°F / 71°C", "Pull: 160°F / 71°C", "USDA safe minimum"),
    TempGuideEntry("Beef", "Brisket / Chuck Roast (Braised/Smoked)", "Target: 203°F / 95°C", "Pull: 200–205°F", "Probe tender; rest 1–2 hrs"),
    TempGuideEntry("Poultry", "Chicken Breast (Boneless)", "Target: 165°F / 74°C", "Pull: 160°F / 71°C", "Rest 5 min for carryover"),
    TempGuideEntry("Poultry", "Chicken Thighs / Drumsticks", "Target: 180°F / 82°C", "Pull: 175–185°F", "Higher temp melts connective tissue"),
    TempGuideEntry("Poultry", "Whole Chicken / Turkey (Breast)", "Target: 165°F / 74°C", "Pull: 160°F / 71°C", "Rest 15–30 min before carving"),
    TempGuideEntry("Poultry", "Ground Chicken / Turkey", "Target: 165°F / 74°C", "Pull: 165°F / 74°C", "USDA safe minimum"),
    TempGuideEntry("Pork", "Pork Chops / Tenderloin", "Target: 145°F / 63°C", "Pull: 140°F / 60°C", "Rest 3–5 min (juicy blush)"),
    TempGuideEntry("Pork", "Pork Shoulder / Butt (Pulled Pork)", "Target: 203°F / 95°C", "Pull: 200–205°F", "Rest 45–60 min wrapped"),
    TempGuideEntry("Pork", "Pork Ribs (Baby Back / Spare)", "Target: 200°F / 93°C", "Pull: 195–203°F", "Passes bend test cleanly"),
    TempGuideEntry("Pork", "Pre-Cooked Ham (Reheating)", "Target: 140°F / 60°C", "Pull: 140°F / 60°C", "Cover with foil + splash of stock"),
    TempGuideEntry("Seafood", "Salmon / Trout (Medium)", "Target: 130°F / 54°C", "Pull: 125°F / 52°C", "145°F USDA; 125°F for moist flakes"),
    TempGuideEntry("Seafood", "White Fish (Cod, Halibut, Tilapia)", "Target: 145°F / 63°C", "Pull: 135–140°F", "Opaque and flakes easily with fork"),
    TempGuideEntry("Seafood", "Shrimp / Scallops", "Target: 125°F / 52°C", "Pull: 120°F / 49°C", "Opaque C-shape; avoid overcooking"),
    TempGuideEntry("Baking & Fry", "Deep Frying (Chicken / Fries / Donuts)", "350–375°F", "177–190°C", "Too cool = greasy; too hot = scorched outside"),
    TempGuideEntry("Baking & Fry", "Chocolate Tempering (Dark / Milk)", "88–90°F (Dark)", "86–88°F (Milk)", "Melt to 115°F, seed & cool to working temp"),
    TempGuideEntry("Baking & Fry", "Yeast Activation (Warm Water / Milk)", "105–115°F", "40–46°C", "Above 130°F kills active dry/instant yeast"),
    TempGuideEntry("Baking & Fry", "Lean Yeast Bread (Sourdough / Baguette)", "Target: 200°F / 93°C", "Pull: 195°F / 91°C", "Hollow tap on bottom crust"),
    TempGuideEntry("Baking & Fry", "Enriched Bread (Brioche / Challah)", "Target: 190°F / 88°C", "Pull: 185°F / 85°C", "Cool 30 min before slicing")
)

private data class WeightCookPreset(
    val name: String,
    val methodAndTemp: String,
    val minutesPerPound: Double,
    val baseOffsetMinutes: Int,
    val defaultLbs: String,
    val ruleSummary: String
)

private val WEIGHT_COOK_PRESETS = listOf(
    WeightCookPreset("Whole Chicken (Roast)", "Roast @ 425°F (218°C)", 15.0, 15, "4.5", "15 min/lb + 15 min @ 425°F until breast hits 165°F"),
    WeightCookPreset("Whole Turkey (Unstuffed)", "Roast @ 325°F (163°C)", 13.0, 15, "14", "13–15 min/lb @ 325°F (add 15–30 min if stuffed)"),
    WeightCookPreset("Prime Rib / Beef Rib Roast", "500°F (15m) → 325°F", 14.0, 15, "6", "15 min sear @ 500°F + ~14 min/lb @ 325°F for Med-Rare"),
    WeightCookPreset("Pork Loin Roast", "Roast @ 375°F (190°C)", 20.0, 0, "3", "20 min/lb @ 375°F until internal temp hits 145°F"),
    WeightCookPreset("Pork Shoulder (Pulled Pork)", "Smoke / Roast @ 250°F", 75.0, 30, "8", "1 to 1.5 hrs/lb @ 250°F until 203°F probe-tender"),
    WeightCookPreset("Beef Brisket (Whole)", "Smoke / Low Oven @ 250°F", 70.0, 30, "10", "~1 hr 10 min/lb @ 250°F; wrap at 165°F stall"),
    WeightCookPreset("Bone-In Spiral Ham", "Bake Covered @ 325°F", 12.0, 10, "8", "10–14 min/lb covered @ 325°F until warmed to 140°F"),
    WeightCookPreset("Leg of Lamb (Bone-In)", "Roast @ 350°F (177°C)", 20.0, 0, "5", "20 min/lb @ 350°F for Medium-Rare (135°F)")
)

private val QUICK_COOK_CHARTS = listOf(
    "Chicken Breasts (Boneless, 6–8 oz)" to "Bake 18–22 min @ 400°F • Pan-sear 6–7 min/side",
    "Chicken Thighs (Bone-In, Skin-On)" to "Bake 35–40 min @ 425°F until crispy & 180°F",
    "Salmon Fillets (1-inch thick)" to "Bake 12–15 min @ 400°F • Pan-sear 4 min skin-down + 2 min flip",
    "Steak (1.5-inch Ribeye / Strip)" to "Sear 2 min/side + 4–6 min @ 400°F oven (or reverse sear)",
    "Pork Tenderloin (1–1.25 lb)" to "Sear 2 min/side + Roast 15–20 min @ 400°F to 145°F",
    "Baked Russet Potatoes (Medium)" to "Bake 45–60 min @ 425°F (pierce skin; rub with oil & salt)",
    "Roasted Broccoli / Brussels Sprouts" to "Roast 18–22 min @ 425°F on preheated sheet pan",
    "Hard-Boiled Eggs" to "Simmer 9–10 min (jammy: 6.5 min) → Ice bath 10 min"
)

private data class UnifiedSwapGroup(
    val key: String,
    val displayTitle: String,
    val customItems: List<CustomSubstitution>,
    val builtInItems: List<IngredientSwap>
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CookingUtilityDrawer(
    onDismiss: () -> Unit,
    brand: BrandSkin = BrandSkin(),
    densityOverrides: Map<String, Double> = emptyMap(),
    onUpdateDensityOverride: ((ingredientKey: String, gramsPerCup: Double?) -> Unit)? = null,
    conversionOverrides: Map<String, ConversionRule> = emptyMap(),
    customSubstitutions: List<CustomSubstitution> = emptyList(),
    onSaveCustomSubstitution: ((CustomSubstitution) -> Unit)? = null,
    onDeleteCustomSubstitution: ((String) -> Unit)? = null
) {
    val tokens = LocalThemeTokens.current
    val fmt = remember { DecimalFormat("#.##") }

    var selectedTab by remember { mutableIntStateOf(0) }

    var showUnitConverter by remember { mutableStateOf(false) }
    var showTempConverter by remember { mutableStateOf(false) }
    var showPanScaler by remember { mutableStateOf(false) }

    var amountText by remember { mutableStateOf("1") }
    var fromUnit by remember { mutableStateOf("cup") }
    var toUnit by remember { mutableStateOf("g") }
    var selectedIngredient by remember { mutableStateOf("All-Purpose Flour") }
    var showIngredientMenu by remember { mutableStateOf(false) }
    var showFromUnitMenu by remember { mutableStateOf(false) }
    var showToUnitMenu by remember { mutableStateOf(false) }
    var showDensityEditor by remember { mutableStateOf(false) }
    var densityInputText by remember(selectedIngredient, densityOverrides) {
        val current = IngredientDensity.lookupGramsPerCup(selectedIngredient, densityOverrides) ?: 120.0
        mutableStateOf(fmt.format(current))
    }

    var ovenTempText by remember { mutableStateOf("375") }
    var isFahrenheit by remember { mutableStateOf(true) }
    var ovenMode by remember { mutableStateOf(OvenMode.STANDARD) }
    val convectionOffsetF = conversionOverrides["oven_to_convection"]?.tempDeltaF ?: -25
    val airFryerOffsetF = conversionOverrides["oven_to_airfryer"]?.tempDeltaF ?: -25
    val airFryerTimeMult = conversionOverrides["oven_to_airfryer"]?.timeMultiplier ?: 0.80

    var sourcePan by remember { mutableStateOf(PAN_OPTIONS[0]) }
    var targetPan by remember { mutableStateOf(PAN_OPTIONS[4]) }
    var ratioNeedsText by remember { mutableStateOf("2") }
    var ratioHaveText by remember { mutableStateOf("1.5") }

    var swapSearchQuery by remember { mutableStateOf("") }
    var editingCustomSub by remember { mutableStateOf<CustomSubstitution?>(null) }
    var showAddSubDialog by remember { mutableStateOf(false) }
    var pendingDeleteSub by remember { mutableStateOf<CustomSubstitution?>(null) }

    val allBuiltInRules = remember { SubstitutionEngine.getAllRules() }
    val knownIngredientHints = remember(allBuiltInRules, customSubstitutions) {
        (allBuiltInRules.map { it.first.replaceFirstChar { c -> c.uppercase() } } +
                customSubstitutions.map { it.ingredient.trim() })
            .filter { it.isNotBlank() }
            .distinctBy { it.lowercase() }
            .sortedBy { it.lowercase() }
    }

    var selectedTempFilter by remember { mutableStateOf("All") }

    var selectedWeightPreset by remember { mutableStateOf(WEIGHT_COOK_PRESETS[0]) }
    var weightLbsText by remember { mutableStateOf(WEIGHT_COOK_PRESETS[0].defaultLbs) }

    val numericAmount = amountText.toDoubleOrNull()?.coerceAtLeast(0.0) ?: 0.0
    val isIngredientCustom = selectedIngredient.lowercase() in densityOverrides
    val currentDensityGPerCup = IngredientDensity.lookupGramsPerCup(selectedIngredient, densityOverrides) ?: 236.6
    val convertedValue = UnitConverter.convertAny(
        qty = numericAmount,
        fromUnit = fromUnit,
        toUnit = toUnit,
        ingredientName = selectedIngredient,
        densityOverrides = densityOverrides
    ) ?: 0.0
    val cupsEquivalent = UnitConverter.convertAny(
        qty = numericAmount,
        fromUnit = fromUnit,
        toUnit = "cup",
        ingredientName = selectedIngredient,
        densityOverrides = densityOverrides
    ) ?: 0.0
    val mlEquivalent = UnitConverter.convertAny(
        qty = numericAmount,
        fromUnit = fromUnit,
        toUnit = "ml",
        ingredientName = selectedIngredient,
        densityOverrides = densityOverrides
    ) ?: 0.0
    val ozEquivalent = UnitConverter.convertAny(
        qty = numericAmount,
        fromUnit = fromUnit,
        toUnit = "oz",
        ingredientName = selectedIngredient,
        densityOverrides = densityOverrides
    ) ?: 0.0

    val numericTemp = ovenTempText.toDoubleOrNull() ?: 350.0
    val tempResult = UnitConverter.convertTemp(
        value = numericTemp,
        isFahrenheit = isFahrenheit,
        ovenMode = ovenMode,
        convectionOffsetF = convectionOffsetF,
        airFryerOffsetF = airFryerOffsetF,
        airFryerTimeMultiplier = airFryerTimeMult
    )

    val panMultiplier = if (sourcePan.areaSqIn > 0.0) targetPan.areaSqIn / sourcePan.areaSqIn else 1.0
    val ratioNeeds = ratioNeedsText.toDoubleOrNull() ?: 0.0
    val ratioHave = ratioHaveText.toDoubleOrNull() ?: 0.0
    val ratioMultiplier = if (ratioNeeds > 0.0 && ratioHave > 0.0) ratioHave / ratioNeeds else 1.0

    val numericLbs = weightLbsText.toDoubleOrNull()?.coerceAtLeast(0.0) ?: 0.0
    val estimatedTotalMins = if (numericLbs > 0.0) {
        (numericLbs * selectedWeightPreset.minutesPerPound).roundToInt() + selectedWeightPreset.baseOffsetMinutes
    } else {
        0
    }
    val estHours = estimatedTotalMins / 60
    val estRemMins = estimatedTotalMins % 60
    val formattedEstDuration = when {
        estimatedTotalMins <= 0 -> "Enter weight"
        estHours == 0 -> "$estRemMins min"
        estRemMins == 0 -> "$estHours hr"
        else -> "$estHours hr $estRemMins min"
    }

    BrandedOverlayFrame(
        brand = brand,
        onDismiss = onDismiss
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 16.dp, vertical = 14.dp)
                .animateContentSize(),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "Kitchen Utility Drawer",
                    color = tokens.textPrimary.copy(alpha = 0.92f),
                    fontSize = 18.sp,
                    fontWeight = FontWeight.Medium,
                    letterSpacing = 0.2.sp
                )
                IconButton(onClick = onDismiss, modifier = Modifier.size(32.dp)) {
                    Icon(
                        imageVector = Icons.Rounded.Close,
                        contentDescription = "Close utility drawer",
                        tint = tokens.textSecondary.copy(alpha = 0.72f)
                    )
                }
            }

            SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
                listOf("Converter", "Swaps", "Temps", "Cook Times").forEachIndexed { index, label ->
                    SegmentedButton(
                        selected = selectedTab == index,
                        onClick = { selectedTab = index },
                        shape = SegmentedButtonDefaults.itemShape(index = index, count = 4)
                    ) {
                        Text(label, fontSize = 11.sp, maxLines = 1)
                    }
                }
            }

            when (selectedTab) {
                0 -> {
                    LazyColumn(
                        modifier = Modifier
                            .fillMaxWidth()
                            .weight(1f),
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                        contentPadding = PaddingValues(bottom = 12.dp)
                    ) {
                        item {
                            WispyItemSurface(
                                elevated = showUnitConverter,
                                accentHighlight = showUnitConverter,
                                modifier = Modifier.animateContentSize()
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clickable { showUnitConverter = !showUnitConverter },
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Column {
                                        Text(
                                            text = "Units & Volume ↔ Weight",
                                            color = tokens.accent.copy(alpha = 0.88f),
                                            fontSize = 12.sp,
                                            fontWeight = FontWeight.Medium
                                        )
                                        if (!showUnitConverter) {
                                            Text(
                                                text = "Cups, tbsp, grams, oz & custom densities",
                                                color = tokens.textSecondary.copy(alpha = 0.75f),
                                                fontSize = 11.sp
                                            )
                                        }
                                    }
                                    Icon(
                                        imageVector = if (showUnitConverter) Icons.Rounded.ExpandLess else Icons.Rounded.ExpandMore,
                                        contentDescription = if (showUnitConverter) "Collapse" else "Expand",
                                        tint = tokens.textSecondary.copy(alpha = 0.72f)
                                    )
                                }

                                if (showUnitConverter) {
                                    Spacer(Modifier.height(10.dp))
                                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            Box(modifier = Modifier.weight(1f)) {
                                                Surface(
                                                    shape = RoundedCornerShape(8.dp),
                                                    color = tokens.surfaceElevated.copy(alpha = 0.65f),
                                                    border = if (LocalOverlayChrome.current.hairlineBorderAlpha > 0f) BorderStroke(OverlayChrome.InnerBorderWidth, tokens.accent.copy(alpha = (LocalOverlayChrome.current.hairlineBorderAlpha * 0.68f).coerceIn(0f, 1f))) else null,
                                                    modifier = Modifier
                                                        .fillMaxWidth()
                                                        .clickable { showIngredientMenu = true }
                                                ) {
                                                    Row(
                                                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                                                        horizontalArrangement = Arrangement.SpaceBetween,
                                                        verticalAlignment = Alignment.CenterVertically
                                                    ) {
                                                        Text(
                                                            text = selectedIngredient,
                                                            color = tokens.textPrimary,
                                                            fontSize = 13.sp,
                                                            fontWeight = FontWeight.Medium,
                                                            maxLines = 1,
                                                            overflow = TextOverflow.Ellipsis,
                                                            modifier = Modifier.weight(1f)
                                                        )
                                                        Icon(
                                                            imageVector = Icons.Rounded.ArrowDropDown,
                                                            contentDescription = "Select ingredient",
                                                            tint = tokens.textSecondary,
                                                            modifier = Modifier.size(18.dp)
                                                        )
                                                    }
                                                }
                                                DropdownMenu(
                                                    expanded = showIngredientMenu,
                                                    onDismissRequest = { showIngredientMenu = false }
                                                ) {
                                                    IngredientDensity.commonPresetIngredients.forEach { ing ->
                                                        DropdownMenuItem(
                                                            text = {
                                                                Text(
                                                                    text = ing,
                                                                    fontWeight = if (ing == selectedIngredient) FontWeight.Bold else FontWeight.Normal,
                                                                    color = if (ing == selectedIngredient) tokens.accent else tokens.textPrimary
                                                                )
                                                            },
                                                            onClick = {
                                                                selectedIngredient = ing
                                                                showIngredientMenu = false
                                                            }
                                                        )
                                                    }
                                                }
                                            }

                                            Surface(
                                                shape = RoundedCornerShape(8.dp),
                                                color = tokens.surfaceElevated.copy(alpha = 0.65f),
                                                border = if (isIngredientCustom || showDensityEditor || LocalOverlayChrome.current.hairlineBorderAlpha > 0f) BorderStroke(
                                                    OverlayChrome.InnerBorderWidth,
                                                    if (isIngredientCustom || showDensityEditor) tokens.accent.copy(alpha = 0.45f)
                                                    else tokens.accent.copy(alpha = (LocalOverlayChrome.current.hairlineBorderAlpha * 0.68f).coerceIn(0f, 1f))
                                                ) else null,
                                                modifier = Modifier.clickable(enabled = onUpdateDensityOverride != null) {
                                                    showDensityEditor = !showDensityEditor
                                                }
                                            ) {
                                                Row(
                                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 8.dp),
                                                    verticalAlignment = Alignment.CenterVertically,
                                                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                                                ) {
                                                    if (onUpdateDensityOverride != null) {
                                                        Icon(
                                                            imageVector = Icons.Rounded.Edit,
                                                            contentDescription = "Edit density",
                                                            tint = if (isIngredientCustom) tokens.accent else tokens.textSecondary,
                                                            modifier = Modifier.size(13.dp)
                                                        )
                                                    }
                                                    Text(
                                                        text = "${fmt.format(currentDensityGPerCup)} g/cup${if (isIngredientCustom) "*" else ""}",
                                                        color = if (isIngredientCustom) tokens.accent else tokens.textSecondary,
                                                        fontSize = 11.sp,
                                                        fontWeight = if (isIngredientCustom) FontWeight.Bold else FontWeight.Normal
                                                    )
                                                }
                                            }
                                        }

                                        if (showDensityEditor && onUpdateDensityOverride != null) {
                                            Row(
                                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                                verticalAlignment = Alignment.CenterVertically
                                            ) {
                                                OutlinedTextField(
                                                    value = densityInputText,
                                                    onValueChange = { raw ->
                                                        densityInputText = raw
                                                        val parsed = raw.toDoubleOrNull()
                                                        if (parsed != null && parsed >= 10.0) {
                                                            onUpdateDensityOverride(selectedIngredient.lowercase(), parsed)
                                                        }
                                                    },
                                                    label = { Text("Grams per 1 cup", fontSize = 11.sp) },
                                                    singleLine = true,
                                                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                                                    modifier = Modifier.weight(1f)
                                                )
                                                TextButton(
                                                    onClick = {
                                                        onUpdateDensityOverride(selectedIngredient.lowercase(), null)
                                                        showDensityEditor = false
                                                    }
                                                ) {
                                                    Text("Reset", fontSize = 11.sp, color = tokens.accent)
                                                }
                                            }
                                        }

                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            OutlinedTextField(
                                                value = amountText,
                                                onValueChange = { amountText = it },
                                                label = { Text("Qty", fontSize = 11.sp) },
                                                singleLine = true,
                                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                                                modifier = Modifier.weight(0.26f)
                                            )

                                            UnitDropdownButton(
                                                selectedUnit = fromUnit,
                                                expanded = showFromUnitMenu,
                                                onExpand = { showFromUnitMenu = true },
                                                onDismiss = { showFromUnitMenu = false },
                                                onSelectUnit = {
                                                    fromUnit = it
                                                    showFromUnitMenu = false
                                                },
                                                modifier = Modifier.weight(0.22f)
                                            )

                                            IconButton(
                                                onClick = {
                                                    val prev = fromUnit
                                                    fromUnit = toUnit
                                                    toUnit = prev
                                                },
                                                modifier = Modifier.size(32.dp)
                                            ) {
                                                Icon(
                                                    imageVector = Icons.Rounded.SwapHoriz,
                                                    contentDescription = "Swap units",
                                                    tint = tokens.accent
                                                )
                                            }

                                            Surface(
                                                shape = RoundedCornerShape(8.dp),
                                                color = tokens.accent.copy(alpha = OverlayChrome.PrimaryFillAlpha),
                                                border = if (LocalOverlayChrome.current.hairlineBorderAlpha > 0f) BorderStroke(OverlayChrome.InnerBorderWidth, tokens.accent.copy(alpha = (LocalOverlayChrome.current.hairlineBorderAlpha * 1.9f).coerceIn(0f, 1f))) else null,
                                                modifier = Modifier.weight(0.26f)
                                            ) {
                                                Box(
                                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 14.dp),
                                                    contentAlignment = Alignment.Center
                                                ) {
                                                    Text(
                                                        text = UnitConverter.formatKitchenQty(convertedValue, toUnit),
                                                        color = tokens.accent,
                                                        fontSize = 15.sp,
                                                        fontWeight = FontWeight.Bold,
                                                        maxLines = 1
                                                    )
                                                }
                                            }

                                            UnitDropdownButton(
                                                selectedUnit = toUnit,
                                                expanded = showToUnitMenu,
                                                onExpand = { showToUnitMenu = true },
                                                onDismiss = { showToUnitMenu = false },
                                                onSelectUnit = {
                                                    toUnit = it
                                                    showToUnitMenu = false
                                                },
                                                modifier = Modifier.weight(0.22f)
                                            )
                                        }

                                        WispyHairlineDivider()
                                        Text(
                                            text = "${UnitConverter.formatKitchenQty(numericAmount, fromUnit)} $fromUnit $selectedIngredient  =  ${UnitConverter.formatKitchenQty(convertedValue, toUnit)} $toUnit",
                                            color = tokens.textPrimary,
                                            fontSize = 12.sp,
                                            fontWeight = FontWeight.SemiBold
                                        )
                                        Text(
                                            text = "Also: ${UnitConverter.formatMixedVolume(cupsEquivalent)}  •  ${fmt.format(ozEquivalent)} oz  •  ${mlEquivalent.roundToInt()} ml",
                                            color = tokens.textSecondary,
                                            fontSize = 11.sp
                                        )
                                    }
                                }
                            }
                        }

                        item {
                            WispyItemSurface(
                                elevated = showTempConverter,
                                accentHighlight = showTempConverter,
                                modifier = Modifier.animateContentSize()
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clickable { showTempConverter = !showTempConverter },
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Column {
                                        Text(
                                            text = "Oven Temp & Modes (°F ↔ °C)",
                                            color = tokens.accent.copy(alpha = 0.88f),
                                            fontSize = 12.sp,
                                            fontWeight = FontWeight.Medium
                                        )
                                        if (!showTempConverter) {
                                            Text(
                                                text = "Convection, Air Fryer & UK Gas Mark",
                                                color = tokens.textSecondary.copy(alpha = 0.75f),
                                                fontSize = 11.sp
                                            )
                                        }
                                    }
                                    Icon(
                                        imageVector = if (showTempConverter) Icons.Rounded.ExpandLess else Icons.Rounded.ExpandMore,
                                        contentDescription = if (showTempConverter) "Collapse" else "Expand",
                                        tint = tokens.textSecondary.copy(alpha = 0.72f)
                                    )
                                }

                                if (showTempConverter) {
                                    Spacer(Modifier.height(10.dp))
                                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            OutlinedTextField(
                                                value = ovenTempText,
                                                onValueChange = { ovenTempText = it },
                                                label = { Text(if (isFahrenheit) "Degrees °F" else "Degrees °C") },
                                                singleLine = true,
                                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                                modifier = Modifier.weight(0.45f)
                                            )
                                            Column(modifier = Modifier.weight(0.55f)) {
                                                TextButton(
                                                    onClick = { isFahrenheit = !isFahrenheit },
                                                    contentPadding = PaddingValues(0.dp)
                                                ) {
                                                    Text(
                                                        text = if (isFahrenheit) "°F → °C (tap to swap)" else "°C → °F (tap to swap)",
                                                        color = tokens.textSecondary,
                                                        fontSize = 10.sp
                                                    )
                                                }
                                                Text(
                                                    text = "${tempResult.adjustedFahrenheit}°F  /  ${tempResult.adjustedCelsius}°C",
                                                    color = tokens.accent,
                                                    fontSize = 17.sp,
                                                    fontWeight = FontWeight.Bold
                                                )
                                                if (tempResult.gasMark != "—") {
                                                    Text(
                                                        text = "UK equivalent: ${tempResult.gasMark}",
                                                        color = tokens.textSecondary,
                                                        fontSize = 10.sp
                                                    )
                                                }
                                            }
                                        }

                                        LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                            items(OvenMode.entries) { mode ->
                                                FilterChip(
                                                    selected = ovenMode == mode,
                                                    onClick = { ovenMode = mode },
                                                    label = { Text(mode.label, fontSize = 11.sp) }
                                                )
                                            }
                                        }

                                        tempResult.modeNote?.let { note ->
                                            Text(text = note, color = tokens.textSecondary, fontSize = 11.sp)
                                        }

                                        LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                            val presets = if (isFahrenheit) {
                                                listOf("300", "325", "350", "375", "400", "425", "450")
                                            } else {
                                                listOf("150", "165", "175", "190", "205", "220", "230")
                                            }
                                            val unitLabel = if (isFahrenheit) "°F" else "°C"
                                            items(presets) { preset ->
                                                FilterChip(
                                                    selected = ovenTempText == preset,
                                                    onClick = { ovenTempText = preset },
                                                    label = { Text("$preset$unitLabel", fontSize = 11.sp) }
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                        }

                        item {
                            WispyItemSurface(
                                elevated = showPanScaler,
                                accentHighlight = showPanScaler,
                                modifier = Modifier.animateContentSize()
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clickable { showPanScaler = !showPanScaler },
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Column {
                                        Text(
                                            text = "Pan Size & Ratio Scaler",
                                            color = tokens.accent.copy(alpha = 0.88f),
                                            fontSize = 12.sp,
                                            fontWeight = FontWeight.Medium
                                        )
                                        if (!showPanScaler) {
                                            Text(
                                                text = "Compare pan areas or scale by what you have",
                                                color = tokens.textSecondary.copy(alpha = 0.75f),
                                                fontSize = 11.sp
                                            )
                                        }
                                    }
                                    Icon(
                                        imageVector = if (showPanScaler) Icons.Rounded.ExpandLess else Icons.Rounded.ExpandMore,
                                        contentDescription = if (showPanScaler) "Collapse" else "Expand",
                                        tint = tokens.textSecondary.copy(alpha = 0.72f)
                                    )
                                }

                                if (showPanScaler) {
                                    Spacer(Modifier.height(10.dp))
                                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                        Text("ORIGINAL PAN:", color = tokens.textSecondary, fontSize = 10.sp)
                                        LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                            items(PAN_OPTIONS) { pan ->
                                                FilterChip(
                                                    selected = sourcePan == pan,
                                                    onClick = { sourcePan = pan },
                                                    label = { Text(pan.label, fontSize = 11.sp) }
                                                )
                                            }
                                        }
                                        Text("YOUR PAN:", color = tokens.textSecondary, fontSize = 10.sp)
                                        LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                            items(PAN_OPTIONS) { pan ->
                                                FilterChip(
                                                    selected = targetPan == pan,
                                                    onClick = { targetPan = pan },
                                                    label = { Text(pan.label, fontSize = 11.sp) }
                                                )
                                            }
                                        }
                                        Text(
                                            text = "Scale recipe by ${fmt.format(panMultiplier)}× (${sourcePan.areaSqIn.roundToInt()} → ${targetPan.areaSqIn.roundToInt()} in²)",
                                            color = tokens.accent,
                                            fontSize = 13.sp,
                                            fontWeight = FontWeight.Bold
                                        )

                                        WispyHairlineDivider()

                                        Text("RATIO SCALER (\"I ONLY HAVE...\")", color = tokens.textSecondary, fontSize = 10.sp)
                                        Row(
                                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            OutlinedTextField(
                                                value = ratioNeedsText,
                                                onValueChange = { ratioNeedsText = it },
                                                label = { Text("Calls for") },
                                                singleLine = true,
                                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                                                modifier = Modifier.weight(0.35f)
                                            )
                                            OutlinedTextField(
                                                value = ratioHaveText,
                                                onValueChange = { ratioHaveText = it },
                                                label = { Text("I have") },
                                                singleLine = true,
                                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                                                modifier = Modifier.weight(0.35f)
                                            )
                                            Column(modifier = Modifier.weight(0.30f), horizontalAlignment = Alignment.End) {
                                                Text("SCALE", color = tokens.textSecondary, fontSize = 10.sp)
                                                Text(
                                                    text = "${fmt.format(ratioMultiplier)}×",
                                                    color = tokens.accent,
                                                    fontSize = 18.sp,
                                                    fontWeight = FontWeight.Bold
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }

                1 -> {
                    val q = swapSearchQuery.trim().lowercase()
                    val unifiedGroups = remember(allBuiltInRules, customSubstitutions, q) {
                        val map = linkedMapOf<String, UnifiedSwapGroup>()
                        allBuiltInRules.forEach { (ingKey, swaps) ->
                            val cleanKey = ingKey.trim().lowercase()
                            val displayTitle = ingKey.replaceFirstChar { it.uppercase() }
                            map[cleanKey] = UnifiedSwapGroup(cleanKey, displayTitle, emptyList(), swaps)
                        }
                        customSubstitutions.forEach { sub ->
                            val cleanKey = sub.ingredient.trim().lowercase()
                            val existing = map[cleanKey]
                            if (existing != null) {
                                map[cleanKey] = existing.copy(customItems = existing.customItems + sub)
                            } else {
                                map[cleanKey] = UnifiedSwapGroup(
                                    cleanKey,
                                    sub.ingredient.trim().replaceFirstChar { it.uppercase() },
                                    listOf(sub),
                                    emptyList()
                                )
                            }
                        }
                        val sorted = map.values.sortedWith(
                            compareByDescending<UnifiedSwapGroup> { it.customItems.isNotEmpty() }.thenBy { it.key }
                        )
                        if (q.isBlank()) sorted else sorted.mapNotNull { group ->
                            val matchesTitle = group.key.contains(q)
                            val matchingCustom = if (matchesTitle) group.customItems else group.customItems.filter { it.replacement.lowercase().contains(q) }
                            val matchingBuiltIn = if (matchesTitle) group.builtInItems else group.builtInItems.filter {
                                it.replacementName.lowercase().contains(q) || it.culinaryNote.lowercase().contains(q)
                            }
                            if (matchingCustom.isEmpty() && matchingBuiltIn.isEmpty()) null
                            else group.copy(customItems = matchingCustom, builtInItems = matchingBuiltIn)
                        }
                    }

                    Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            OutlinedTextField(
                                value = swapSearchQuery,
                                onValueChange = { swapSearchQuery = it },
                                placeholder = { Text("Search swaps...", fontSize = 12.sp) },
                                singleLine = true,
                                modifier = Modifier.weight(1f)
                            )
                            if (onSaveCustomSubstitution != null) {
                                FilledTonalButton(
                                    onClick = { editingCustomSub = null; showAddSubDialog = true },
                                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 10.dp)
                                ) {
                                    Icon(Icons.Rounded.Add, "Add custom swap", modifier = Modifier.size(16.dp))
                                    Spacer(Modifier.width(4.dp))
                                    Text("Add Swap", fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                                }
                            }
                        }

                        LazyColumn(
                            modifier = Modifier.fillMaxWidth().weight(1f),
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                            contentPadding = PaddingValues(bottom = 12.dp)
                        ) {
                            items(unifiedGroups, key = { it.key }) { group ->
                                val hasCustom = group.customItems.isNotEmpty()
                                WispyItemSurface(accentHighlight = hasCustom) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Text(group.displayTitle, color = tokens.accent.copy(alpha = 0.88f), fontSize = 13.sp, fontWeight = FontWeight.Medium, modifier = Modifier.weight(1f))
                                        if (onSaveCustomSubstitution != null) {
                                            IconButton(
                                                onClick = {
                                                    editingCustomSub = CustomSubstitution("sub_${System.currentTimeMillis()}", group.displayTitle, "", 1.0, null)
                                                    showAddSubDialog = true
                                                },
                                                modifier = Modifier.size(28.dp)
                                            ) {
                                                Icon(Icons.Rounded.Add, "Add variant for ${group.displayTitle}", tint = tokens.accent, modifier = Modifier.size(18.dp))
                                            }
                                        }
                                    }
                                    group.customItems.forEachIndexed { idx, sub ->
                                        if (idx > 0) WispyHairlineDivider()
                                        val ratioText = buildString {
                                            append("Custom • ${fmt.format(sub.qtyMultiplier)}×")
                                            if (!sub.overrideUnit.isNullOrBlank()) append(" ${sub.overrideUnit}")
                                        }
                                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                                            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                                Text(sub.replacement, color = tokens.textPrimary, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
                                                Text(ratioText, color = tokens.accent, fontSize = 11.sp, fontWeight = FontWeight.Medium)
                                            }
                                            if (onSaveCustomSubstitution != null) {
                                                IconButton(onClick = { editingCustomSub = sub; showAddSubDialog = true }, modifier = Modifier.size(28.dp)) {
                                                    Icon(Icons.Rounded.Edit, "Edit custom swap", tint = tokens.accent, modifier = Modifier.size(16.dp))
                                                }
                                            }
                                            if (onDeleteCustomSubstitution != null) {
                                                IconButton(onClick = { pendingDeleteSub = sub }, modifier = Modifier.size(28.dp)) {
                                                    Icon(Icons.Rounded.DeleteOutline, "Delete custom swap", tint = tokens.textSecondary, modifier = Modifier.size(16.dp))
                                                }
                                            }
                                        }
                                    }
                                    group.builtInItems.forEachIndexed { idx, option ->
                                        if (idx > 0 || group.customItems.isNotEmpty()) WispyHairlineDivider()
                                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.Top) {
                                            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                                val ratioText = buildString {
                                                    append("${fmt.format(option.qtyMultiplier)}×")
                                                    if (!option.overrideUnit.isNullOrBlank()) append(" ${option.overrideUnit}")
                                                }
                                                Text("${option.replacementName}  ($ratioText)", color = tokens.textPrimary, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
                                                Text(option.culinaryNote, color = tokens.textSecondary, fontSize = 11.sp)
                                            }
                                            if (onSaveCustomSubstitution != null) {
                                                IconButton(
                                                    onClick = {
                                                        editingCustomSub = CustomSubstitution("sub_${System.currentTimeMillis()}", group.displayTitle, option.replacementName, option.qtyMultiplier, option.overrideUnit)
                                                        showAddSubDialog = true
                                                    },
                                                    modifier = Modifier.size(28.dp)
                                                ) {
                                                    Icon(Icons.Rounded.Edit, "Customize swap option", tint = tokens.textSecondary, modifier = Modifier.size(16.dp))
                                                }
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }

                2 -> {
                    val categories = listOf("All", "Candy", "Beef", "Poultry", "Pork", "Seafood", "Baking & Fry")
                    val visibleGuides = remember(selectedTempFilter) {
                        if (selectedTempFilter == "All") TEMP_GUIDES else TEMP_GUIDES.filter { it.category == selectedTempFilter }
                    }

                    Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            items(categories) { cat ->
                                FilterChip(selected = selectedTempFilter == cat, onClick = { selectedTempFilter = cat }, label = { Text(cat, fontSize = 11.sp) })
                            }
                        }
                        LazyColumn(
                            modifier = Modifier.fillMaxWidth().weight(1f),
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                            contentPadding = PaddingValues(bottom = 12.dp)
                        ) {
                            items(visibleGuides) { guide ->
                                WispyItemSurface {
                                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                                        Text(guide.item, color = tokens.textPrimary, fontSize = 13.sp, fontWeight = FontWeight.Medium, modifier = Modifier.weight(1f))
                                        Text(guide.primaryLabel, color = tokens.accent.copy(alpha = 0.88f), fontSize = 12.sp, fontWeight = FontWeight.Medium)
                                    }
                                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                        Text(guide.secondaryLabel, color = tokens.timerActive, fontSize = 11.sp, fontWeight = FontWeight.SemiBold)
                                        Text(guide.detailNote, color = tokens.textSecondary.copy(alpha = 0.78f), fontSize = 11.sp)
                                    }
                                }
                            }
                        }
                    }
                }

                else -> {
                    LazyColumn(
                        modifier = Modifier.fillMaxWidth().weight(1f),
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                        contentPadding = PaddingValues(bottom = 12.dp)
                    ) {
                        item {
                            WispyItemSurface(elevated = true, accentHighlight = true) {
                                Text("Cook Time by Weight Calculator", color = tokens.accent.copy(alpha = 0.88f), fontSize = 12.sp, fontWeight = FontWeight.Medium)
                                Spacer(Modifier.height(6.dp))
                                LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                    items(WEIGHT_COOK_PRESETS) { preset ->
                                        FilterChip(
                                            selected = selectedWeightPreset == preset,
                                            onClick = { selectedWeightPreset = preset; weightLbsText = preset.defaultLbs },
                                            label = { Text(preset.name, fontSize = 11.sp) }
                                        )
                                    }
                                }
                                Spacer(Modifier.height(8.dp))
                                Row(horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically) {
                                    OutlinedTextField(
                                        value = weightLbsText,
                                        onValueChange = { weightLbsText = it },
                                        label = { Text("Weight (lbs)") },
                                        singleLine = true,
                                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                                        modifier = Modifier.weight(0.42f)
                                    )
                                    Column(modifier = Modifier.weight(0.58f)) {
                                        Text(selectedWeightPreset.methodAndTemp.uppercase(), color = tokens.textSecondary, fontSize = 10.sp, fontWeight = FontWeight.Bold)
                                        Text(formattedEstDuration, color = tokens.accent, fontSize = 21.sp, fontWeight = FontWeight.Bold)
                                    }
                                }
                                Spacer(Modifier.height(4.dp))
                                Text(selectedWeightPreset.ruleSummary, color = tokens.textSecondary.copy(alpha = 0.78f), fontSize = 11.sp)
                            }
                        }
                        item {
                            Text("Everyday Cuts & Staples Reference", color = tokens.accent.copy(alpha = 0.82f), fontSize = 11.5.sp, fontWeight = FontWeight.Medium, modifier = Modifier.padding(top = 4.dp, start = 4.dp))
                        }
                        items(QUICK_COOK_CHARTS) { (itemLabel, timingNote) ->
                            WispyItemSurface {
                                Text(itemLabel, color = tokens.textPrimary, fontSize = 13.sp, fontWeight = FontWeight.Medium)
                                Text(timingNote, color = tokens.textSecondary.copy(alpha = 0.78f), fontSize = 12.sp)
                            }
                        }
                    }
                }
            }
        }
    }

    if (showAddSubDialog && onSaveCustomSubstitution != null) {
        CustomSubstitutionDialog(
            initial = editingCustomSub,
            knownIngredients = knownIngredientHints,
            onSave = { saved ->
                onSaveCustomSubstitution(saved)
                showAddSubDialog = false
                editingCustomSub = null
            },
            onDismiss = {
                showAddSubDialog = false
                editingCustomSub = null
            }
        )
    }

    pendingDeleteSub?.let { toDelete ->
        AlertDialog(
            onDismissRequest = { pendingDeleteSub = null },
            title = { Text("Delete custom swap?") },
            text = { Text("Remove \"${toDelete.replacement}\" from ${toDelete.ingredient}?") },
            confirmButton = {
                TextButton(onClick = {
                    onDeleteCustomSubstitution?.invoke(toDelete.id)
                    pendingDeleteSub = null
                }) {
                    Text("Delete", color = MaterialTheme.colorScheme.error, fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                TextButton(onClick = { pendingDeleteSub = null }) { Text("Cancel") }
            }
        )
    }
}

@Composable
private fun UnitDropdownButton(
    selectedUnit: String,
    expanded: Boolean,
    onExpand: () -> Unit,
    onDismiss: () -> Unit,
    onSelectUnit: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val tokens = LocalThemeTokens.current
    Box(modifier = modifier) {
        Surface(
            shape = RoundedCornerShape(8.dp),
            color = tokens.surfaceElevated.copy(alpha = 0.65f),
            border = if (LocalOverlayChrome.current.hairlineBorderAlpha > 0f) BorderStroke(OverlayChrome.InnerBorderWidth, tokens.accent.copy(alpha = (LocalOverlayChrome.current.hairlineBorderAlpha * 0.68f).coerceIn(0f, 1f))) else null,
            modifier = Modifier.fillMaxWidth().clickable(onClick = onExpand)
        ) {
            Row(modifier = Modifier.padding(horizontal = 6.dp, vertical = 14.dp), horizontalArrangement = Arrangement.Center, verticalAlignment = Alignment.CenterVertically) {
                Text(selectedUnit, color = tokens.textPrimary, fontSize = 12.sp, fontWeight = FontWeight.SemiBold, maxLines = 1)
                Icon(Icons.Rounded.ArrowDropDown, "Select unit", tint = tokens.textSecondary, modifier = Modifier.size(16.dp))
            }
        }
        DropdownMenu(expanded = expanded, onDismissRequest = onDismiss) {
            Text("VOLUME", color = tokens.textSecondary, fontSize = 10.sp, fontWeight = FontWeight.Bold, modifier = Modifier.padding(horizontal = 12.dp, vertical = 4.dp))
            VOLUME_UNITS.forEach { u ->
                DropdownMenuItem(
                    text = { Text(u, fontWeight = if (u == selectedUnit) FontWeight.Bold else FontWeight.Normal, color = if (u == selectedUnit) tokens.accent else tokens.textPrimary) },
                    onClick = { onSelectUnit(u) }
                )
            }
            WispyHairlineDivider()
            Text("WEIGHT", color = tokens.textSecondary, fontSize = 10.sp, fontWeight = FontWeight.Bold, modifier = Modifier.padding(horizontal = 12.dp, vertical = 4.dp))
            WEIGHT_UNITS.forEach { u ->
                DropdownMenuItem(
                    text = { Text(u, fontWeight = if (u == selectedUnit) FontWeight.Bold else FontWeight.Normal, color = if (u == selectedUnit) tokens.accent else tokens.textPrimary) },
                    onClick = { onSelectUnit(u) }
                )
            }
        }
    }
}

@Composable
private fun CustomSubstitutionDialog(
    initial: CustomSubstitution?,
    knownIngredients: List<String>,
    onSave: (CustomSubstitution) -> Unit,
    onDismiss: () -> Unit
) {
    var ingredientText by remember(initial) { mutableStateOf(initial?.ingredient.orEmpty()) }
    var replacementText by remember(initial) { mutableStateOf(initial?.replacement.orEmpty()) }
    var ratioText by remember(initial) {
        val m = initial?.qtyMultiplier ?: 1.0
        mutableStateOf(if (m == 1.0) "1" else m.toString())
    }
    var overrideUnitText by remember(initial) { mutableStateOf(initial?.overrideUnit.orEmpty()) }

    val hintQuery = ingredientText.trim().lowercase()
    val matchingHints = remember(knownIngredients, hintQuery) {
        if (hintQuery.isBlank()) emptyList()
        else knownIngredients.filter { it.lowercase().contains(hintQuery) && !it.equals(hintQuery, ignoreCase = true) }.take(8)
    }

    val parsedRatio = ratioText.toDoubleOrNull()
    val canSave = ingredientText.isNotBlank() && replacementText.isNotBlank() && parsedRatio != null && parsedRatio > 0.0

    val dialogTitle = when {
        initial == null -> "Add Custom Swap"
        initial.replacement.isBlank() -> "Add Variant for ${initial.ingredient}"
        else -> "Edit Custom Swap"
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(dialogTitle) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(value = ingredientText, onValueChange = { ingredientText = it }, label = { Text("Ingredient (e.g. Buttermilk)") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                if (matchingHints.isNotEmpty()) {
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        items(matchingHints) { hint -> SuggestionChip(onClick = { ingredientText = hint }, label = { Text(hint, fontSize = 11.sp) }) }
                    }
                }
                OutlinedTextField(value = replacementText, onValueChange = { replacementText = it }, label = { Text("Replacement / Note") }, minLines = 2, modifier = Modifier.fillMaxWidth())
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(value = ratioText, onValueChange = { ratioText = it }, label = { Text("Ratio (×)") }, placeholder = { Text("1.0") }, singleLine = true, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal), modifier = Modifier.weight(1f))
                    OutlinedTextField(value = overrideUnitText, onValueChange = { overrideUnitText = it }, label = { Text("Unit (optional)") }, placeholder = { Text("Same") }, singleLine = true, modifier = Modifier.weight(1f))
                }
            }
        },
        confirmButton = {
            TextButton(
                enabled = canSave,
                onClick = {
                    onSave(
                        CustomSubstitution(
                            id = initial?.id ?: "sub_${System.currentTimeMillis()}",
                            ingredient = ingredientText.trim(),
                            replacement = replacementText.trim(),
                            qtyMultiplier = parsedRatio ?: 1.0,
                            overrideUnit = overrideUnitText.trim().takeIf { it.isNotBlank() }
                        )
                    )
                }
            ) { Text("Save", fontWeight = FontWeight.Bold) }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } }
    )
}
