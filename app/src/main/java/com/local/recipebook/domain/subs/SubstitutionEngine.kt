package com.local.recipebook.domain.subs

data class IngredientSwap(
    val replacementName: String,
    val qtyMultiplier: Double,
    val overrideUnit: String? = null,
    val culinaryNote: String
)

object SubstitutionEngine {
    private val rules: Map<String, List<IngredientSwap>> = mapOf(
        // --- FATS & OILS ---
        "butter" to listOf(
            IngredientSwap("Ghee", 1.0, null, "1:1 swap with higher smoke point (great for sautéing)"),
            IngredientSwap("Olive oil", 0.75, null, "Use 3/4 the amount for sautéing or basting"),
            IngredientSwap("Vegetable oil", 1.0, null, "1:1 neutral swap for sautéing"),
            IngredientSwap("Coconut oil", 1.0, null, "1:1 dairy-free baking swap (solid at room temp)"),
            IngredientSwap("Vegetable shortening", 1.0, null, "1:1 dairy-free swap for baking"),
            IngredientSwap("Margarine", 1.0, null, "1:1 dairy-free swap for baking or spreading")
        ),
        "olive oil" to listOf(
            IngredientSwap("Avocado oil", 1.0, null, "1:1 neutral high-heat swap"),
            IngredientSwap("Unsalted butter", 1.25, null, "Richer flavor; watch heat to avoid burning"),
            IngredientSwap("Canola or vegetable oil", 1.0, null, "1:1 neutral swap for sautéing or baking")
        ),
        "vegetable oil" to listOf(
            IngredientSwap("Canola oil", 1.0, null, "1:1 neutral swap"),
            IngredientSwap("Avocado oil", 1.0, null, "1:1 high-heat neutral swap"),
            IngredientSwap("Melted unsalted butter", 1.0, null, "1:1 for richer baked goods"),
            IngredientSwap("Unsweetened applesauce", 1.0, null, "1:1 for moist, lower-fat baking")
        ),
        "canola oil" to listOf(
            IngredientSwap("Vegetable oil", 1.0, null, "1:1 neutral swap"),
            IngredientSwap("Avocado oil", 1.0, null, "1:1 high-heat neutral swap"),
            IngredientSwap("Light olive oil", 1.0, null, "1:1 mild flavor swap")
        ),
        "sesame oil" to listOf(
            IngredientSwap("Peanut oil", 1.0, null, "1:1 nutty cooking oil swap"),
            IngredientSwap("Toasted tahini", 0.5, null, "Mix with neutral oil for toasted sesame flavor")
        ),
        "shortening" to listOf(
            IngredientSwap("Unsalted butter", 1.0, null, "1:1 for flakier, richer flavor"),
            IngredientSwap("Coconut oil", 1.0, null, "1:1 solid plant-based swap")
        ),

        // --- DAIRY & EGGS ---
        "buttermilk" to listOf(
            IngredientSwap("Milk + lemon juice or vinegar", 1.0, null, "Add 1 tbsp acid per cup of milk; rest 5 min"),
            IngredientSwap("Plain yogurt (thinned)", 1.0, null, "Mix 3/4 cup yogurt with 1/4 cup milk or water (great for pancakes/waffles)"),
            IngredientSwap("Sour cream (thinned)", 1.0, null, "1 cup sour cream + a little milk (great for pancakes/waffles)"),
            IngredientSwap("Kefir", 1.0, null, "1:1 tangy cultured milk swap")
        ),
        "heavy cream" to listOf(
            IngredientSwap("Milk + melted butter", 1.0, null, "3/4 cup whole milk + 1/4 cup melted butter (won't whip)"),
            IngredientSwap("Half-and-half", 1.0, null, "1:1 for soups and sauces (lighter)"),
            IngredientSwap("Full-fat coconut milk", 1.0, null, "1:1 dairy-free swap; chills thick enough to whip")
        ),
        "sour cream" to listOf(
            IngredientSwap("Plain Greek yogurt", 1.0, null, "1:1 tangy swap with extra protein"),
            IngredientSwap("Plain yogurt + lemon juice or vinegar", 1.0, null, "1 cup plain yogurt + 1 tbsp lemon juice or vinegar"),
            IngredientSwap("Crème fraîche", 1.0, null, "1:1 richer swap that won't curdle in heat"),
            IngredientSwap("Blended cottage cheese", 1.0, null, "Blend smooth with a splash of lemon juice")
        ),
        "cream cheese" to listOf(
            IngredientSwap("Mascarpone", 1.0, null, "1:1 sweeter, richer swap"),
            IngredientSwap("Neufchâtel cheese", 1.0, null, "1:1 slightly lighter texture"),
            IngredientSwap("Ricotta (drained & blended)", 1.0, null, "Good for savory fillings or pasta sauces")
        ),
        "ricotta" to listOf(
            IngredientSwap("Cottage cheese", 1.0, null, "1:1 swap; blend for smoother texture"),
            IngredientSwap("Mascarpone", 1.0, null, "Richer, creamier swap for desserts or lasagna")
        ),
        "whole milk" to listOf(
            IngredientSwap("2% milk + melted butter", 1.0, null, "Add 1 tbsp butter per cup of low-fat milk"),
            IngredientSwap("Evaporated milk + water", 1.0, null, "1/2 cup evaporated milk + 1/2 cup water"),
            IngredientSwap("Oat or soy milk", 1.0, null, "1:1 creamy dairy-free swap")
        ),
        "milk" to listOf(
            IngredientSwap("Oat milk", 1.0, null, "1:1 creamy dairy-free swap"),
            IngredientSwap("Soy milk", 1.0, null, "1:1 best dairy-free swap for baking"),
            IngredientSwap("Water + butter", 1.0, null, "Add 1 tbsp butter per cup for baking")
        ),
        "parmesan" to listOf(
            IngredientSwap("Pecorino Romano", 1.0, null, "1:1 sharper, saltier sheep's milk cheese"),
            IngredientSwap("Grana Padano", 1.0, null, "1:1 milder, nutty hard cheese"),
            IngredientSwap("Nutritional yeast", 0.5, null, "Dairy-free cheesy, savory sprinkle")
        ),
        "mozzarella" to listOf(
            IngredientSwap("Provolone", 1.0, null, "1:1 melty swap with slightly sharper flavor"),
            IngredientSwap("Monterey Jack", 1.0, null, "1:1 mild, creamy melt")
        ),
        "egg" to listOf(
            IngredientSwap("Flax egg", 1.0, null, "1 tbsp ground flax + 3 tbsp water per egg (binding); rest 5 min"),
            IngredientSwap("Chia egg", 1.0, null, "1 tbsp chia seeds + 3 tbsp water per egg (binding); rest 5 min"),
            IngredientSwap("Unsweetened applesauce", 0.25, "cup", "1/4 cup per egg for leavening/moisture in baking"),
            IngredientSwap("Mashed ripe banana", 0.25, "cup", "1/4 cup per egg for leavening/baking; adds mild sweetness")
        ),

        // --- BAKING & DRY GOODS ---
        "baking powder" to listOf(
            IngredientSwap("Baking soda + cream of tartar", 1.0, null, "1/4 tsp baking soda + 1/2 tsp cream of tartar per tsp"),
            IngredientSwap("Baking soda + acid", 0.25, null, "1/4 tsp soda per tsp, plus 1/2 cup buttermilk/yogurt in batter")
        ),
        "baking soda" to listOf(
            IngredientSwap("Baking powder", 3.0, null, "Use 2 to 3x as much; reduce salt slightly if needed")
        ),
        "brown sugar" to listOf(
            IngredientSwap("White sugar + molasses", 1.0, null, "1 cup granulated sugar + 1 tbsp molasses (dark: 2 tbsp)"),
            IngredientSwap("Coconut sugar", 1.0, null, "1:1 caramel-like unrefined swap"),
            IngredientSwap("Maple syrup", 0.75, null, "Use 3/4 the amount; reduce other liquids slightly")
        ),
        "powdered sugar" to listOf(
            IngredientSwap("Blended white sugar", 1.0, null, "Blend 1 cup sugar + 1 tbsp cornstarch until fine")
        ),
        "white sugar" to listOf(
            IngredientSwap("Honey", 0.75, null, "Use 3/4 the amount; reduce liquid by 2 tbsp per cup"),
            IngredientSwap("Maple syrup", 0.75, null, "Use 3/4 the amount; reduce liquid slightly"),
            IngredientSwap("Coconut sugar", 1.0, null, "1:1 swap with mild caramel note")
        ),
        "honey" to listOf(
            IngredientSwap("Maple syrup", 1.0, null, "1:1 liquid sweetener swap"),
            IngredientSwap("Agave nectar", 1.0, null, "1:1 neutral liquid sweetener"),
            IngredientSwap("Light corn syrup", 1.0, null, "1:1 swap for candy or glazes")
        ),
        "maple syrup" to listOf(
            IngredientSwap("Honey", 1.0, null, "1:1 swap with slightly floral sweetness"),
            IngredientSwap("Brown sugar + water", 1.0, null, "Simmer 1 cup brown sugar + 1/2 cup water")
        ),
        "cornstarch" to listOf(
            IngredientSwap("Arrowroot powder", 1.0, null, "1:1 clear thickener (avoid prolonged boiling)"),
            IngredientSwap("Tapioca starch", 1.5, null, "Good for glossy sauces and pie fillings"),
            IngredientSwap("All-purpose flour", 2.0, null, "Use 2x the amount; simmer slightly longer")
        ),
        "cake flour" to listOf(
            IngredientSwap("All-purpose flour + cornstarch", 1.0, null, "Remove 2 tbsp AP flour per cup, replace with 2 tbsp cornstarch")
        ),
        "self-rising flour" to listOf(
            IngredientSwap("All-purpose flour + baking powder + salt", 1.0, null, "Per cup: 1 cup AP + 1 1/2 tsp baking powder + 1/4 tsp salt")
        ),
        "all-purpose flour" to listOf(
            IngredientSwap("1:1 Gluten-free baking blend", 1.0, null, "Direct swap if blend includes xanthan gum"),
            IngredientSwap("Whole wheat pastry flour", 1.0, null, "1:1 slightly nuttier flavor"),
            IngredientSwap("Spelt flour", 1.0, null, "1:1 ancient grain swap; don't overmix")
        ),
        "breadcrumbs" to listOf(
            IngredientSwap("Panko", 1.0, null, "1:1 lighter, crispier crunch"),
            IngredientSwap("Crushed saltines or Ritz crackers", 1.0, null, "1:1 savory binder or topping"),
            IngredientSwap("Rolled oats (pulsed)", 1.0, null, "1:1 gluten-free binder for meatballs or meatloaf")
        ),
        "cocoa powder" to listOf(
            IngredientSwap("Dutch-process cocoa", 1.0, null, "1:1 darker, smoother (best with baking powder)"),
            IngredientSwap("Unsweetened baking chocolate", 1.0, null, "1 oz chocolate per 3 tbsp cocoa; cut fat by 1 tbsp")
        ),

        // --- ACIDS, VINEGARS & WINES ---
        "lemon juice" to listOf(
            IngredientSwap("Lime juice", 1.0, null, "1:1 fresh citrus swap"),
            IngredientSwap("Apple cider vinegar", 0.5, null, "Use half as much for sharp acidity"),
            IngredientSwap("White wine vinegar", 0.5, null, "Use half as much for sauces or dressings")
        ),
        "lemon" to listOf(
            IngredientSwap("Lime", 1.0, null, "1:1 citrus swap"),
            IngredientSwap("Apple cider vinegar", 1.0, "tbsp", "1 tbsp vinegar per half lemon for bright acidity")
        ),
        "lime" to listOf(
            IngredientSwap("Lemon", 1.0, null, "1:1 citrus swap"),
            IngredientSwap("Rice vinegar", 1.0, "tbsp", "1 tbsp per half lime for gentle tang")
        ),
        "apple cider vinegar" to listOf(
            IngredientSwap("White wine vinegar", 1.0, null, "1:1 crisp acidity"),
            IngredientSwap("Rice vinegar", 1.0, null, "1:1 slightly milder and sweeter"),
            IngredientSwap("Lemon juice", 1.0, null, "1:1 fresh acidic swap")
        ),
        "rice vinegar" to listOf(
            IngredientSwap("Apple cider vinegar", 1.0, null, "1:1 bright swap"),
            IngredientSwap("White wine vinegar", 1.0, null, "1:1; add a tiny pinch of sugar if unseasoned")
        ),
        "white wine vinegar" to listOf(
            IngredientSwap("Lemon juice", 1.0, null, "1:1 bright citrus acidity"),
            IngredientSwap("Apple cider vinegar", 1.0, null, "1:1 mild fruity tang")
        ),
        "balsamic vinegar" to listOf(
            IngredientSwap("Red wine vinegar + brown sugar", 1.0, null, "Add 1/2 tsp brown sugar per tbsp vinegar"),
            IngredientSwap("Apple cider vinegar + honey", 1.0, null, "Add 1/2 tsp honey per tbsp vinegar")
        ),
        "white wine" to listOf(
            IngredientSwap("Chicken or vegetable broth", 1.0, null, "Add 1 tsp lemon juice or white wine vinegar per cup"),
            IngredientSwap("Dry vermouth", 1.0, null, "1:1 keeps for months in the pantry")
        ),
        "red wine" to listOf(
            IngredientSwap("Beef broth", 1.0, null, "Add 1 tbsp balsamic or red wine vinegar per cup"),
            IngredientSwap("Cranberry or pomegranate juice (unsweetened)", 1.0, null, "1:1 deep color and tannic bite")
        ),

        // --- AROMATICS, HERBS & SPICES ---
        "garlic powder" to listOf(
            IngredientSwap("Fresh garlic", 1.0, "clove", "1 clove minced per 1/8 tsp powder"),
            IngredientSwap("Onion powder", 1.0, null, "Milder savory backup if out of garlic")
        ),
        "garlic" to listOf(
            IngredientSwap("Garlic powder", 0.125, "tsp", "1/8 tsp powder per clove"),
            IngredientSwap("Shallot", 0.5, "medium", "Milder, slightly sweeter aromatic")
        ),
        "shallot" to listOf(
            IngredientSwap("Yellow or red onion + garlic", 1.0, null, "1/4 cup diced onion + 1 small clove garlic per shallot"),
            IngredientSwap("Scallions (white parts)", 1.0, null, "Milder sweet onion flavor")
        ),
        "fresh ginger" to listOf(
            IngredientSwap("Ground ginger", 0.25, "tsp", "1/4 tsp ground per 1 tbsp grated fresh")
        ),
        "scallions" to listOf(
            IngredientSwap("Chives", 1.0, null, "1:1 mild green garnish"),
            IngredientSwap("Finely diced red or yellow onion", 0.5, null, "Sharper bite; soak briefly in cold water if raw")
        ),
        "fresh herbs" to listOf(
            IngredientSwap("Dried herbs", 0.33, null, "Use 1/3 the amount; dried is more concentrated")
        ),
        "cilantro" to listOf(
            IngredientSwap("Flat-leaf parsley", 1.0, null, "1:1 bright green herb without the soapy note"),
            IngredientSwap("Thai or sweet basil", 1.0, null, "Fresh aromatic finish for Asian dishes")
        ),

        // --- SAUCES, CONDIMENTS & PANTRY ---
        "soy sauce" to listOf(
            IngredientSwap("Tamari", 1.0, null, "1:1 gluten-free swap with richer body"),
            IngredientSwap("Coconut aminos", 1.0, null, "1:1 soy-free, lower-sodium, slightly sweeter"),
            IngredientSwap("Worcestershire sauce + water", 1.0, null, "Mix equal parts Worcestershire sauce and water")
        ),
        "worcestershire sauce" to listOf(
            IngredientSwap("Soy sauce + vinegar", 1.0, null, "Mix equal parts soy sauce and apple cider vinegar"),
            IngredientSwap("Fish sauce", 0.5, null, "Use half the amount for deep umami")
        ),
        "fish sauce" to listOf(
            IngredientSwap("Soy sauce or tamari", 1.0, null, "1:1 salty umami (less funky)"),
            IngredientSwap("Worcestershire sauce", 1.0, null, "1:1 tangy umami swap")
        ),
        "dijon mustard" to listOf(
            IngredientSwap("Yellow mustard", 1.0, null, "1:1 milder, brighter tang"),
            IngredientSwap("Whole-grain mustard", 1.0, null, "1:1 rustic texture and mild heat")
        ),
        "tomato paste" to listOf(
            IngredientSwap("Tomato sauce (simmered)", 3.0, null, "Use 3x as much; simmer down to thicken"),
            IngredientSwap("Ketchup", 1.0, null, "Sweet savory backup in a pinch")
        ),
        "mayonnaise" to listOf(
            IngredientSwap("Plain Greek yogurt", 1.0, null, "1:1 tangy, lighter swap for salads and dips"),
            IngredientSwap("Sour cream", 1.0, null, "1:1 rich swap for creamy dressings"),
            IngredientSwap("Mashed avocado", 1.0, null, "1:1 creamy dairy-free sandwich spread")
        ),
        "broth" to listOf(
            IngredientSwap("Bouillon cube/paste + hot water", 1.0, null, "1 tsp paste or 1 cube per cup water"),
            IngredientSwap("Water + soy sauce", 1.0, null, "Add 1 tsp soy sauce per cup water for quick savoriness")
        ),

        // --- BEANS & PROTEINS ---
        "black beans" to listOf(
            IngredientSwap("Kidney beans", 1.0, null, "1:1 hearty chili texture"),
            IngredientSwap("Pinto beans", 1.0, null, "1:1 creamier finish")
        ),
        "chickpeas" to listOf(
            IngredientSwap("Cannellini or white beans", 1.0, null, "1:1 mild, creamy bean swap"),
            IngredientSwap("Butter beans", 1.0, null, "1:1 larger, richer bite")
        ),
        "chuck roast" to listOf(
            IngredientSwap("Ground beef (80/20)", 1.0, null, "Brown and drain excess fat; cuts simmer time in half"),
            IngredientSwap("Boneless chicken thighs", 1.0, null, "Cut into bite-sized pieces; simmer 20 min")
        ),
        "ground beef" to listOf(
            IngredientSwap("Ground turkey or chicken", 1.0, null, "1:1 leaner swap; add 1 tsp olive oil for browning"),
            IngredientSwap("Cooked brown or green lentils", 1.0, null, "1:1 plant-based hearty texture")
        ),
        "chicken breast" to listOf(
            IngredientSwap("Boneless chicken thighs", 1.0, null, "1:1 juicier, more forgiving to cook"),
            IngredientSwap("Extra-firm tofu (pressed)", 1.0, null, "1:1 plant-based swap; sear well")
        ),

        // --- MORE BAKING, SWEETENERS & SPICES ---
        "cream of tartar" to listOf(
            IngredientSwap("Lemon juice", 2.0, null, "Use 2x as much for stabilizing egg whites or baking"),
            IngredientSwap("White vinegar", 2.0, null, "Use 2x as much for meringues or snickerdoodles")
        ),
        "molasses" to listOf(
            IngredientSwap("Dark brown sugar", 0.75, null, "Dissolve 3/4 cup per 1 cup molasses; less bitter"),
            IngredientSwap("Maple syrup", 1.0, null, "1:1 liquid swap with lighter, woodsy sweetness"),
            IngredientSwap("Honey", 1.0, null, "1:1 liquid swap; mild floral finish")
        ),
        "light corn syrup" to listOf(
            IngredientSwap("Honey", 1.0, null, "1:1 swap (slightly sweeter and darker)"),
            IngredientSwap("Maple syrup", 1.0, null, "1:1 swap with distinct maple flavor"),
            IngredientSwap("Simple syrup (thick)", 1.0, null, "Simmer 1 cup sugar + 1/4 cup water until clear")
        ),
        "vanilla extract" to listOf(
            IngredientSwap("Maple syrup", 1.0, null, "1:1 warm, sweet baking swap"),
            IngredientSwap("Almond extract", 0.5, null, "Use half as much; stronger nutty aroma"),
            IngredientSwap("Bourbon or dark rum", 1.0, null, "1:1 deep caramel warmth for baking")
        ),
        "pumpkin pie spice" to listOf(
            IngredientSwap("Cinnamon + nutmeg + ginger + cloves", 1.0, null, "Per tsp: 3/4 tsp cinnamon, 1/8 tsp ginger, pinch nutmeg & cloves")
        ),
        "italian seasoning" to listOf(
            IngredientSwap("Oregano + basil + thyme", 1.0, null, "Equal parts dried oregano, basil, and thyme")
        ),
        "five-spice powder" to listOf(
            IngredientSwap("Cinnamon + allspice + ginger", 1.0, null, "Warm savory-sweet backup in a pinch")
        ),
        "nutmeg" to listOf(
            IngredientSwap("Mace", 1.0, null, "1:1 milder, brighter cousin of nutmeg"),
            IngredientSwap("Allspice", 0.75, null, "Use slightly less; slightly sweeter spice"),
            IngredientSwap("Cinnamon", 1.0, null, "1:1 warmer backup for baking")
        ),
        "cayenne" to listOf(
            IngredientSwap("Red pepper flakes", 1.0, null, "1:1 swap; crush slightly for finer heat"),
            IngredientSwap("Hot paprika", 1.0, null, "1:1 smoky heat swap"),
            IngredientSwap("Hot sauce", 1.0, null, "Add to taste for bright vinegary heat")
        ),
        "smoked paprika" to listOf(
            IngredientSwap("Sweet paprika + liquid smoke", 1.0, null, "Add 1 drop liquid smoke per tsp paprika"),
            IngredientSwap("Chipotle chili powder", 0.5, null, "Smoky but significantly spicier; use half")
        ),

        // --- MORE DAIRY & CHEESES ---
        "feta" to listOf(
            IngredientSwap("Goat cheese (chèvre)", 1.0, null, "1:1 tangy, slightly creamier crumble"),
            IngredientSwap("Cotija cheese", 1.0, null, "1:1 salty, crumbly Mexican cheese")
        ),
        "goat cheese" to listOf(
            IngredientSwap("Cream cheese + lemon juice", 1.0, null, "Soften cream cheese with a splash of lemon for tang"),
            IngredientSwap("Feta (crumbled)", 1.0, null, "1:1 saltier, firmer tangy swap")
        ),
        "mascarpone" to listOf(
            IngredientSwap("Cream cheese + heavy cream", 1.0, null, "Beat 8 oz cream cheese + 1/4 cup cream until fluffy"),
            IngredientSwap("Ricotta (whipped)", 1.0, null, "Blend smooth for lighter desserts or pasta")
        ),
        "half-and-half" to listOf(
            IngredientSwap("Whole milk + heavy cream", 1.0, null, "1/2 cup whole milk + 1/2 cup heavy cream"),
            IngredientSwap("Whole milk + melted butter", 1.0, null, "7/8 cup milk + 1 1/2 tbsp melted butter per cup")
        ),
        "evaporated milk" to listOf(
            IngredientSwap("Heavy cream", 1.0, null, "1:1 richer swap for soups or sauces"),
            IngredientSwap("Half-and-half", 1.0, null, "1:1 swap for creamy baking or pasta")
        ),
        "sweetened condensed milk" to listOf(
            IngredientSwap("Evaporated milk + sugar", 1.0, null, "Simmer 12 oz evaporated milk + 1 1/2 cups sugar until thick")
        ),
        "cheddar" to listOf(
            IngredientSwap("Colby Jack", 1.0, null, "1:1 milder, ultra-melty swap"),
            IngredientSwap("Monterey Jack", 1.0, null, "1:1 creamy melt, milder flavor"),
            IngredientSwap("Gouda", 1.0, null, "1:1 nutty, rich melting cheese")
        ),
        "gruyere" to listOf(
            IngredientSwap("Swiss cheese", 1.0, null, "1:1 classic melt for French onion soup or quiche"),
            IngredientSwap("Fontina", 1.0, null, "1:1 rich, nutty, smooth melt")
        ),

        // --- MORE SAUCES, PASTES & CONDIMENTS ---
        "mirin" to listOf(
            IngredientSwap("Dry sherry + sugar", 1.0, null, "Add 1/2 tsp sugar per tbsp sherry"),
            IngredientSwap("Rice vinegar + sugar", 1.0, null, "Non-alcoholic: 1/2 tsp sugar per tbsp vinegar")
        ),
        "sake" to listOf(
            IngredientSwap("Dry sherry", 1.0, null, "1:1 nutty depth for marinades and sauces"),
            IngredientSwap("Rice vinegar + water", 1.0, null, "Non-alcoholic: 1 part vinegar to 3 parts water")
        ),
        "oyster sauce" to listOf(
            IngredientSwap("Hoisin sauce", 1.0, null, "1:1 vegetarian swap; slightly sweeter"),
            IngredientSwap("Soy sauce + brown sugar", 1.0, null, "Add 1/2 tsp brown sugar per tbsp soy sauce")
        ),
        "hoisin sauce" to listOf(
            IngredientSwap("BBQ sauce + soy sauce", 1.0, null, "Sweet-savory backup for glazes or stir-fry"),
            IngredientSwap("Soy sauce + honey + sesame oil", 1.0, null, "Quick DIY glaze base")
        ),
        "tahini" to listOf(
            IngredientSwap("Sunflower seed butter", 1.0, null, "1:1 nut-free earthy spread"),
            IngredientSwap("Smooth peanut butter", 1.0, null, "1:1 creamy swap (slightly sweeter)"),
            IngredientSwap("Cashew butter", 1.0, null, "1:1 mild, rich nutty swap")
        ),
        "peanut butter" to listOf(
            IngredientSwap("Almond butter", 1.0, null, "1:1 swap with slightly lighter flavor"),
            IngredientSwap("Sunflower seed butter", 1.0, null, "1:1 nut-free swap"),
            IngredientSwap("Tahini", 1.0, null, "1:1 savory, less sweet sesame swap")
        ),
        "ketchup" to listOf(
            IngredientSwap("Tomato paste + vinegar + sugar", 1.0, null, "Per cup: 1/2 cup paste, 2 tbsp vinegar, 2 tbsp sugar, pinch salt")
        ),
        "sriracha" to listOf(
            IngredientSwap("Gochujang + vinegar", 1.0, null, "Richer, slightly sweeter Korean heat"),
            IngredientSwap("Hot sauce + honey", 1.0, null, "Bright heat balanced with a touch of sweet")
        ),
        "miso paste" to listOf(
            IngredientSwap("Soy sauce + tahini", 1.0, null, "Mix equal parts for savory umami depth"),
            IngredientSwap("Vegetable bouillon paste", 0.5, null, "Salty savory backup; use half as much")
        ),

        // --- MORE VEGETABLES, TOMATOES & GREENS ---
        "canned tomatoes" to listOf(
            IngredientSwap("Fresh tomatoes (peeled & diced)", 1.0, null, "1:1 swap; simmer 10 min longer with a pinch of salt"),
            IngredientSwap("Crushed tomatoes", 1.0, null, "1:1 thicker, smoother sauce base")
        ),
        "tomato sauce" to listOf(
            IngredientSwap("Canned tomatoes (blended with water)", 1.0, null, "Blend 1 cup canned tomatoes with a splash of water"),
            IngredientSwap("Tomato paste + water", 1.0, null, "Equal parts paste and water for quick sauce"),
            IngredientSwap("Crushed tomatoes", 1.0, null, "1:1 slightly chunkier texture")
        ),
        "spinach" to listOf(
            IngredientSwap("Kale (de-stemmed)", 1.0, null, "Heartier; simmer or sauté 3–5 min longer"),
            IngredientSwap("Swiss chard", 1.0, null, "1:1 tender greens; sauté stems first"),
            IngredientSwap("Arugula", 1.0, null, "Peppery bite; best raw or wilted at the very end")
        ),
        "kale" to listOf(
            IngredientSwap("Collard greens", 1.0, null, "1:1 hearty braising green"),
            IngredientSwap("Swiss chard", 1.0, null, "1:1 slightly softer and milder")
        ),
        "celery" to listOf(
            IngredientSwap("Fennel bulb", 1.0, null, "1:1 crisp crunch with mild sweet anise note"),
            IngredientSwap("Bell pepper", 1.0, null, "1:1 crunchy aromatic base for soups/stews")
        ),
        "green bell pepper" to listOf(
            IngredientSwap("Red or yellow bell pepper", 1.0, null, "1:1 slightly sweeter, less grassy"),
            IngredientSwap("Poblano pepper", 1.0, null, "1:1 earthy flavor with very mild heat")
        ),
        "zucchini" to listOf(
            IngredientSwap("Yellow summer squash", 1.0, null, "1:1 identical texture and cook time"),
            IngredientSwap("Cucumber", 1.0, null, "1:1 crisp raw swap for salads or slaws")
        ),
        "sweet potato" to listOf(
            IngredientSwap("Butternut squash", 1.0, null, "1:1 sweet, velvety roasting or mashing swap"),
            IngredientSwap("Yukon Gold potato", 1.0, null, "1:1 less sweet, buttery texture")
        ),

        // --- GRAINS, PASTA & RICE ---
        "arborio rice" to listOf(
            IngredientSwap("Carnaroli rice", 1.0, null, "1:1 classic Italian risotto rice"),
            IngredientSwap("Short-grain sushi rice", 1.0, null, "1:1 starchy enough for creamy risotto"),
            IngredientSwap("Pearl barley", 1.0, null, "Nutty risotto-style swap; simmer ~10 min longer")
        ),
        "basmati rice" to listOf(
            IngredientSwap("Jasmine rice", 1.0, null, "1:1 fragrant, slightly stickier long-grain"),
            IngredientSwap("Long-grain white rice", 1.0, null, "1:1 neutral fluffy swap")
        ),
        "quinoa" to listOf(
            IngredientSwap("Couscous", 1.0, null, "1:1 quick fluffy grain base (contains gluten)"),
            IngredientSwap("Farro", 1.0, null, "1:1 chewier, nuttier grain swap"),
            IngredientSwap("Riced cauliflower", 1.0, null, "1:1 low-carb grain-free base")
        ),
        "panko" to listOf(
            IngredientSwap("Crushed cornflakes", 1.0, null, "1:1 ultra-crispy gluten-free coating"),
            IngredientSwap("Crushed pork rinds", 1.0, null, "1:1 crispy low-carb coating"),
            IngredientSwap("Regular breadcrumbs", 1.0, null, "1:1 denser, finer coating")
        ),
        "cornmeal" to listOf(
            IngredientSwap("Polenta", 1.0, null, "1:1 coarser grind for hearty texture"),
            IngredientSwap("Semolina flour", 1.0, null, "Good for dusting pizza peels or baking pans")
        )
    )

    private val sortedEntries by lazy {
        rules.entries.sortedByDescending { it.key.length }
    }

    fun getAllRules(): List<Pair<String, List<IngredientSwap>>> {
        return rules.entries.sortedBy { it.key }.map { it.key to it.value }
    }

    fun findSwaps(ingredientName: String): List<IngredientSwap> {
        val key = ingredientName.trim().lowercase()
        return sortedEntries.firstOrNull { key.contains(it.key) }?.value ?: emptyList()
    }
}