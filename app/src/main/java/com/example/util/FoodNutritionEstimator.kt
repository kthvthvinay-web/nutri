package com.example.util

import java.util.Locale

/**
 * Intelligent Nutritional Calculation and Estimation Engine.
 * Automatically calculates Calories, Protein, Carbohydrates, Fats, and Fiber
 * based on entered food names and portions.
 */
object FoodNutritionEstimator {

    data class MacroProfile(
        val caloriesPer100g: Double,
        val proteinPer100g: Double,
        val carbsPer100g: Double,
        val fatPer100g: Double,
        val fiberPer100g: Double,
        val standardUnit: String = "grams",
        val standardPortionGrams: Double = 100.0
    )

    data class CalculatedNutrition(
        val calories: Double,
        val protein: Double,
        val carbs: Double,
        val fat: Double,
        val fiber: Double,
        val matchedFoodName: String
    )

    // Comprehensive food library with accurate values per 100g
    val foodDatabase = mapOf(
        // Grains, Breads & Cereals
        "roti" to MacroProfile(297.0, 9.5, 49.0, 3.5, 9.0, "piece", 35.0),
        "chapati" to MacroProfile(297.0, 9.5, 49.0, 3.5, 9.0, "piece", 35.0),
        "paratha" to MacroProfile(320.0, 6.0, 42.0, 14.0, 4.0, "piece", 80.0),
        "naan" to MacroProfile(310.0, 9.0, 52.0, 5.5, 2.5, "piece", 90.0),
        "puri" to MacroProfile(380.0, 7.0, 48.0, 18.0, 3.0, "piece", 30.0),
        "bread" to MacroProfile(265.0, 9.0, 49.0, 3.2, 2.7, "slice", 30.0),
        "white bread" to MacroProfile(265.0, 9.0, 49.0, 3.2, 2.7, "slice", 30.0),
        "brown bread" to MacroProfile(245.0, 10.0, 45.0, 3.0, 6.0, "slice", 30.0),
        "multigrain bread" to MacroProfile(250.0, 11.0, 43.0, 3.5, 7.0, "slice", 30.0),
        "toast" to MacroProfile(270.0, 9.5, 50.0, 3.5, 3.0, "slice", 25.0),
        "rice" to MacroProfile(130.0, 2.7, 28.0, 0.3, 0.4, "bowl", 150.0),
        "white rice" to MacroProfile(130.0, 2.7, 28.0, 0.3, 0.4, "bowl", 150.0),
        "brown rice" to MacroProfile(111.0, 2.6, 23.0, 0.9, 1.8, "bowl", 150.0),
        "fried rice" to MacroProfile(163.0, 3.5, 25.0, 5.5, 1.5, "bowl", 180.0),
        "biryani" to MacroProfile(180.0, 7.0, 24.0, 6.5, 1.8, "bowl", 200.0),
        "chicken biryani" to MacroProfile(200.0, 12.0, 22.0, 7.5, 1.5, "plate", 250.0),
        "mutton biryani" to MacroProfile(230.0, 13.0, 22.0, 10.5, 1.5, "plate", 250.0),
        "pulao" to MacroProfile(145.0, 3.0, 26.0, 3.5, 1.2, "bowl", 160.0),
        "khichdi" to MacroProfile(120.0, 4.5, 20.0, 2.5, 2.5, "bowl", 180.0),
        "oats" to MacroProfile(389.0, 16.9, 66.3, 6.9, 10.6, "bowl", 40.0),
        "oatmeal" to MacroProfile(71.0, 2.5, 12.0, 1.5, 1.7, "bowl", 150.0),
        "porridge" to MacroProfile(65.0, 2.2, 11.5, 1.2, 1.5, "bowl", 150.0),
        "cornflakes" to MacroProfile(357.0, 7.5, 84.0, 0.4, 3.0, "bowl", 40.0),
        "muesli" to MacroProfile(375.0, 10.0, 65.0, 7.5, 8.0, "bowl", 50.0),
        "pasta" to MacroProfile(131.0, 5.2, 25.0, 1.1, 1.8, "bowl", 150.0),
        "macaroni" to MacroProfile(135.0, 5.0, 26.0, 1.2, 1.8, "bowl", 150.0),
        "noodles" to MacroProfile(138.0, 4.5, 25.0, 2.1, 1.2, "bowl", 150.0),
        "maggi" to MacroProfile(410.0, 9.0, 62.0, 14.0, 3.5, "pack", 70.0),
        "idli" to MacroProfile(132.0, 4.0, 28.0, 0.5, 1.5, "piece", 45.0),
        "dosa" to MacroProfile(168.0, 3.9, 29.0, 4.0, 1.2, "piece", 90.0),
        "masala dosa" to MacroProfile(205.0, 4.5, 32.0, 6.8, 2.2, "piece", 130.0),
        "upma" to MacroProfile(140.0, 3.5, 22.0, 4.2, 2.0, "bowl", 150.0),
        "poha" to MacroProfile(130.0, 2.8, 23.0, 3.2, 1.8, "bowl", 140.0),
        "uttapam" to MacroProfile(155.0, 4.2, 26.0, 3.8, 2.0, "piece", 100.0),
        "vada" to MacroProfile(270.0, 8.5, 28.0, 14.0, 5.0, "piece", 50.0),

        // Pulses, Lentils, Legumes & Dals
        "dal" to MacroProfile(110.0, 6.5, 16.0, 2.5, 4.5, "bowl", 150.0),
        "yellow dal" to MacroProfile(110.0, 6.5, 16.0, 2.5, 4.5, "bowl", 150.0),
        "moong dal" to MacroProfile(105.0, 7.0, 15.5, 2.0, 4.8, "bowl", 150.0),
        "toor dal" to MacroProfile(115.0, 6.8, 17.0, 2.2, 4.2, "bowl", 150.0),
        "chana dal" to MacroProfile(120.0, 7.5, 18.0, 2.5, 5.0, "bowl", 150.0),
        "urad dal" to MacroProfile(125.0, 8.0, 17.5, 2.8, 5.2, "bowl", 150.0),
        "dal makhani" to MacroProfile(160.0, 6.0, 18.0, 7.5, 4.0, "bowl", 160.0),
        "sambar" to MacroProfile(75.0, 3.2, 11.0, 2.1, 2.8, "bowl", 150.0),
        "rasam" to MacroProfile(45.0, 1.5, 6.0, 1.8, 1.0, "bowl", 120.0),
        "rajma" to MacroProfile(130.0, 7.5, 20.0, 2.5, 5.5, "bowl", 160.0),
        "chana" to MacroProfile(135.0, 8.0, 21.0, 2.6, 6.0, "bowl", 150.0),
        "chole" to MacroProfile(155.0, 7.0, 20.0, 5.5, 5.0, "bowl", 160.0),
        "chickpeas" to MacroProfile(164.0, 8.9, 27.4, 2.6, 7.6, "bowl", 150.0),
        "sprouts" to MacroProfile(60.0, 5.5, 9.0, 0.6, 3.5, "bowl", 100.0),
        "soybean" to MacroProfile(172.0, 16.6, 9.9, 9.0, 6.0, "bowl", 100.0),
        "soya chunks" to MacroProfile(345.0, 52.0, 33.0, 0.5, 13.0, "bowl", 40.0),

        // Dairy & Eggs
        "milk" to MacroProfile(60.0, 3.3, 4.8, 3.2, 0.0, "glass", 200.0),
        "cow milk" to MacroProfile(60.0, 3.3, 4.8, 3.2, 0.0, "glass", 200.0),
        "skim milk" to MacroProfile(35.0, 3.4, 4.9, 0.2, 0.0, "glass", 200.0),
        "curd" to MacroProfile(61.0, 3.5, 4.7, 3.3, 0.0, "cup", 150.0),
        "yogurt" to MacroProfile(61.0, 3.5, 4.7, 3.3, 0.0, "cup", 150.0),
        "greek yogurt" to MacroProfile(97.0, 9.0, 3.8, 5.0, 0.0, "cup", 150.0),
        "buttermilk" to MacroProfile(40.0, 2.0, 4.0, 1.5, 0.0, "glass", 200.0),
        "chaas" to MacroProfile(35.0, 1.8, 3.5, 1.2, 0.0, "glass", 200.0),
        "lassi" to MacroProfile(85.0, 2.8, 14.0, 2.5, 0.0, "glass", 200.0),
        "paneer" to MacroProfile(265.0, 18.3, 3.4, 20.8, 0.0, "grams", 100.0),
        "cottage cheese" to MacroProfile(98.0, 11.0, 3.4, 4.3, 0.0, "grams", 100.0),
        "cheese" to MacroProfile(402.0, 25.0, 1.3, 33.0, 0.0, "slice", 25.0),
        "butter" to MacroProfile(717.0, 0.9, 0.1, 81.0, 0.0, "tbsp", 14.0),
        "ghee" to MacroProfile(900.0, 0.0, 0.0, 100.0, 0.0, "tbsp", 14.0),
        "egg" to MacroProfile(143.0, 12.6, 0.7, 9.5, 0.0, "piece", 50.0),
        "boiled egg" to MacroProfile(155.0, 13.0, 1.1, 10.6, 0.0, "piece", 50.0),
        "egg white" to MacroProfile(52.0, 11.0, 0.7, 0.2, 0.0, "piece", 33.0),
        "omelet" to MacroProfile(154.0, 11.0, 1.5, 11.5, 0.3, "piece", 80.0),
        "egg bhurji" to MacroProfile(165.0, 11.5, 3.0, 12.0, 0.5, "bowl", 120.0),

        // Meats, Poultry & Fish
        "chicken" to MacroProfile(165.0, 31.0, 0.0, 3.6, 0.0, "grams", 100.0),
        "chicken breast" to MacroProfile(165.0, 31.0, 0.0, 3.6, 0.0, "piece", 150.0),
        "chicken curry" to MacroProfile(180.0, 18.0, 4.5, 10.5, 1.2, "bowl", 180.0),
        "grilled chicken" to MacroProfile(170.0, 28.0, 1.0, 5.0, 0.0, "piece", 150.0),
        "fish" to MacroProfile(140.0, 22.0, 0.0, 5.5, 0.0, "fillet", 150.0),
        "fish curry" to MacroProfile(160.0, 16.0, 4.0, 9.0, 1.0, "bowl", 180.0),
        "salmon" to MacroProfile(208.0, 20.0, 0.0, 13.0, 0.0, "fillet", 150.0),
        "prawns" to MacroProfile(99.0, 24.0, 0.2, 0.3, 0.0, "grams", 100.0),
        "shrimp" to MacroProfile(99.0, 24.0, 0.2, 0.3, 0.0, "grams", 100.0),
        "mutton" to MacroProfile(250.0, 25.0, 0.0, 16.0, 0.0, "bowl", 150.0),
        "mutton curry" to MacroProfile(220.0, 17.0, 4.0, 15.0, 1.0, "bowl", 180.0),
        "beef" to MacroProfile(250.0, 26.0, 0.0, 15.0, 0.0, "grams", 100.0),

        // Vegetables & Greens
        "potato" to MacroProfile(77.0, 2.0, 17.0, 0.1, 2.2, "piece", 120.0),
        "aloo" to MacroProfile(77.0, 2.0, 17.0, 0.1, 2.2, "piece", 120.0),
        "sweet potato" to MacroProfile(86.0, 1.6, 20.0, 0.1, 3.0, "piece", 130.0),
        "tomato" to MacroProfile(18.0, 0.9, 3.9, 0.2, 1.2, "piece", 80.0),
        "onion" to MacroProfile(40.0, 1.1, 9.3, 0.1, 1.7, "piece", 70.0),
        "spinach" to MacroProfile(23.0, 2.9, 3.6, 0.4, 2.2, "cup", 60.0),
        "palak" to MacroProfile(23.0, 2.9, 3.6, 0.4, 2.2, "cup", 60.0),
        "palak paneer" to MacroProfile(170.0, 9.0, 6.0, 13.0, 3.0, "bowl", 180.0),
        "broccoli" to MacroProfile(34.0, 2.8, 6.6, 0.4, 2.6, "cup", 90.0),
        "cauliflower" to MacroProfile(25.0, 1.9, 5.0, 0.3, 2.0, "cup", 100.0),
        "gobi" to MacroProfile(25.0, 1.9, 5.0, 0.3, 2.0, "cup", 100.0),
        "cabbage" to MacroProfile(25.0, 1.3, 5.8, 0.1, 2.5, "cup", 90.0),
        "carrot" to MacroProfile(41.0, 0.9, 9.6, 0.2, 2.8, "piece", 60.0),
        "cucumber" to MacroProfile(15.0, 0.7, 3.6, 0.1, 0.5, "piece", 100.0),
        "bhindi" to MacroProfile(33.0, 1.9, 7.5, 0.2, 3.2, "bowl", 120.0),
        "okra" to MacroProfile(33.0, 1.9, 7.5, 0.2, 3.2, "bowl", 120.0),
        "brinjal" to MacroProfile(25.0, 1.0, 5.9, 0.2, 3.0, "piece", 150.0),
        "eggplant" to MacroProfile(25.0, 1.0, 5.9, 0.2, 3.0, "piece", 150.0),
        "baingan" to MacroProfile(25.0, 1.0, 5.9, 0.2, 3.0, "piece", 150.0),
        "mushroom" to MacroProfile(22.0, 3.1, 3.3, 0.3, 1.0, "cup", 70.0),
        "peas" to MacroProfile(81.0, 5.4, 14.5, 0.4, 5.7, "cup", 100.0),
        "matar" to MacroProfile(81.0, 5.4, 14.5, 0.4, 5.7, "cup", 100.0),
        "corn" to MacroProfile(86.0, 3.2, 19.0, 1.2, 2.7, "cup", 100.0),
        "capsicum" to MacroProfile(20.0, 0.9, 4.6, 0.2, 1.7, "piece", 75.0),
        "bell pepper" to MacroProfile(20.0, 0.9, 4.6, 0.2, 1.7, "piece", 75.0),
        "salad" to MacroProfile(35.0, 1.5, 5.0, 1.0, 2.5, "bowl", 120.0),
        "green salad" to MacroProfile(25.0, 1.2, 4.5, 0.2, 2.0, "bowl", 120.0),
        "vegetable curry" to MacroProfile(110.0, 3.0, 12.0, 6.0, 3.5, "bowl", 160.0),
        "mixed veg" to MacroProfile(95.0, 2.8, 11.0, 5.0, 3.2, "bowl", 150.0),
        "sabzi" to MacroProfile(100.0, 2.5, 12.0, 5.5, 3.0, "bowl", 150.0),
        "soup" to MacroProfile(45.0, 2.0, 7.0, 1.2, 1.5, "bowl", 200.0),

        // Fruits
        "apple" to MacroProfile(52.0, 0.3, 13.8, 0.2, 2.4, "piece", 150.0),
        "banana" to MacroProfile(89.0, 1.1, 22.8, 0.3, 2.6, "piece", 120.0),
        "orange" to MacroProfile(47.0, 0.9, 11.8, 0.1, 2.4, "piece", 130.0),
        "mango" to MacroProfile(60.0, 0.8, 15.0, 0.4, 1.6, "piece", 200.0),
        "papaya" to MacroProfile(43.0, 0.5, 10.8, 0.3, 1.7, "bowl", 150.0),
        "watermelon" to MacroProfile(30.0, 0.6, 7.6, 0.2, 0.4, "slice", 200.0),
        "grapes" to MacroProfile(69.0, 0.7, 18.1, 0.2, 0.9, "cup", 100.0),
        "guava" to MacroProfile(68.0, 2.6, 14.3, 1.0, 5.4, "piece", 100.0),
        "pomegranate" to MacroProfile(83.0, 1.7, 18.7, 1.2, 4.0, "cup", 100.0),
        "pineapple" to MacroProfile(50.0, 0.5, 13.1, 0.1, 1.4, "cup", 120.0),
        "strawberry" to MacroProfile(33.0, 0.7, 7.7, 0.3, 2.0, "cup", 100.0),
        "avocado" to MacroProfile(160.0, 2.0, 8.5, 14.7, 6.7, "piece", 150.0),
        "kiwi" to MacroProfile(61.0, 1.1, 14.7, 0.5, 3.0, "piece", 75.0),
        "lemon" to MacroProfile(29.0, 1.1, 9.3, 0.3, 2.8, "piece", 50.0),

        // Nuts & Seeds
        "almonds" to MacroProfile(579.0, 21.2, 21.6, 49.9, 12.5, "handful", 28.0),
        "badam" to MacroProfile(579.0, 21.2, 21.6, 49.9, 12.5, "handful", 28.0),
        "walnuts" to MacroProfile(654.0, 15.2, 13.7, 65.2, 6.7, "handful", 28.0),
        "cashews" to MacroProfile(553.0, 18.2, 30.2, 43.8, 3.3, "handful", 28.0),
        "peanuts" to MacroProfile(567.0, 25.8, 16.1, 49.2, 8.5, "handful", 28.0),
        "peanut butter" to MacroProfile(588.0, 25.0, 20.0, 50.0, 6.0, "tbsp", 16.0),
        "chia seeds" to MacroProfile(486.0, 16.5, 42.1, 30.7, 34.4, "tbsp", 15.0),
        "flax seeds" to MacroProfile(534.0, 18.3, 28.9, 42.2, 27.3, "tbsp", 15.0),

        // Snacks, Fast Food & Sweets
        "samosa" to MacroProfile(260.0, 4.0, 32.0, 14.0, 2.5, "piece", 75.0),
        "pakora" to MacroProfile(280.0, 6.5, 28.0, 16.0, 3.5, "piece", 40.0),
        "sandwich" to MacroProfile(210.0, 8.0, 28.0, 8.0, 3.0, "piece", 150.0),
        "veg sandwich" to MacroProfile(185.0, 6.0, 29.0, 6.0, 3.5, "piece", 140.0),
        "pizza" to MacroProfile(266.0, 11.0, 33.0, 10.0, 2.3, "slice", 100.0),
        "burger" to MacroProfile(250.0, 12.0, 30.0, 9.5, 2.0, "piece", 150.0),
        "cookie" to MacroProfile(502.0, 5.5, 65.0, 25.0, 2.0, "piece", 20.0),
        "biscuit" to MacroProfile(450.0, 6.5, 68.0, 18.0, 2.0, "piece", 15.0),
        "cake" to MacroProfile(350.0, 4.5, 55.0, 14.0, 1.0, "slice", 80.0),
        "chocolate" to MacroProfile(545.0, 4.9, 61.0, 31.0, 3.4, "bar", 40.0),
        "dark chocolate" to MacroProfile(598.0, 7.8, 45.9, 42.6, 10.9, "bar", 40.0),
        "ice cream" to MacroProfile(207.0, 3.5, 24.0, 11.0, 0.7, "scoop", 75.0),
        "gulab jamun" to MacroProfile(380.0, 4.0, 62.0, 14.0, 1.0, "piece", 50.0),
        "halwa" to MacroProfile(320.0, 4.0, 52.0, 12.0, 2.0, "bowl", 100.0),
        "kheer" to MacroProfile(140.0, 3.8, 22.0, 4.5, 0.5, "bowl", 120.0),

        // Beverages
        "tea" to MacroProfile(30.0, 1.0, 4.5, 0.8, 0.0, "cup", 150.0),
        "chai" to MacroProfile(45.0, 1.5, 7.0, 1.4, 0.0, "cup", 150.0),
        "green tea" to MacroProfile(2.0, 0.2, 0.2, 0.0, 0.0, "cup", 150.0),
        "coffee" to MacroProfile(25.0, 0.8, 3.5, 0.7, 0.0, "cup", 150.0),
        "black coffee" to MacroProfile(2.0, 0.3, 0.0, 0.0, 0.0, "cup", 150.0),
        "fruit juice" to MacroProfile(54.0, 0.6, 13.0, 0.1, 0.2, "glass", 200.0),
        "orange juice" to MacroProfile(45.0, 0.7, 10.4, 0.2, 0.2, "glass", 200.0),
        "apple juice" to MacroProfile(46.0, 0.1, 11.3, 0.1, 0.2, "glass", 200.0),
        "protein shake" to MacroProfile(110.0, 22.0, 3.5, 1.2, 1.0, "glass", 250.0)
    )

    /**
     * Estimates nutritional contents for any food name and quantity with support for portions/units.
     */
    fun estimateNutrition(foodName: String, quantity: Double, unit: String = "grams"): CalculatedNutrition {
        val clean = foodName.trim().lowercase(Locale.ROOT)
        val rawQty = if (quantity <= 0.0) 100.0 else quantity

        // Find matching profile for portion resolution
        val matchedProfile = foodDatabase[clean] ?: foodDatabase.entries.firstOrNull { 
            clean.contains(it.key) || it.key.contains(clean)
        }?.value

        val portionMultiplier = when (unit.lowercase(Locale.ROOT).trim()) {
            "piece", "pieces", "slice", "slices", "roti", "egg", "serving", "servings" -> {
                matchedProfile?.standardPortionGrams ?: 50.0
            }
            "bowl", "bowls", "cup", "cups" -> {
                matchedProfile?.standardPortionGrams ?: 150.0
            }
            "plate", "plates" -> {
                matchedProfile?.standardPortionGrams ?: 250.0
            }
            "glass", "glasses" -> {
                matchedProfile?.standardPortionGrams ?: 200.0
            }
            "tbsp", "tablespoon", "tablespoons" -> 15.0
            "tsp", "teaspoon", "teaspoons" -> 5.0
            "kg" -> 1000.0
            else -> 1.0 // "grams", "g", "ml"
        }

        val effectiveGrams = rawQty * portionMultiplier
        return estimateNutritionByGrams(foodName, effectiveGrams)
    }

    /**
     * Legacy/direct gram estimation
     */
    fun estimateNutrition(foodName: String, quantityGrams: Double): CalculatedNutrition {
        return estimateNutritionByGrams(foodName, quantityGrams)
    }

    private fun estimateNutritionByGrams(foodName: String, quantityGrams: Double): CalculatedNutrition {
        val clean = foodName.trim().lowercase(Locale.ROOT)
        val validQuantity = if (quantityGrams <= 0.0) 100.0 else quantityGrams

        // 1. Direct exact match
        foodDatabase[clean]?.let { profile ->
            val ratio = validQuantity / 100.0
            return CalculatedNutrition(
                calories = profile.caloriesPer100g * ratio,
                protein = profile.proteinPer100g * ratio,
                carbs = profile.carbsPer100g * ratio,
                fat = profile.fatPer100g * ratio,
                fiber = profile.fiberPer100g * ratio,
                matchedFoodName = clean.replaceFirstChar { it.uppercase() }
            )
        }

        // 2. Keyword/token heuristic matching
        // e.g. "masala oats with milk", "paneer butter masala", "boiled egg curry"
        val words = clean.split(Regex("[\\s,_/+-]+")).filter { it.length > 2 }
        val matches = mutableListOf<Pair<String, MacroProfile>>()

        for (word in words) {
            for ((key, profile) in foodDatabase) {
                if (key == word || clean.contains(key) || key.contains(word)) {
                    matches.add(Pair(key, profile))
                }
            }
        }

        if (matches.isNotEmpty()) {
            // Distinct matching keys prioritized by longest matching phrase
            val bestMatches = matches.distinctBy { it.first }.sortedByDescending { it.first.length }.take(3)
            val avgCal = bestMatches.map { it.second.caloriesPer100g }.average()
            val avgProt = bestMatches.map { it.second.proteinPer100g }.average()
            val avgCarbs = bestMatches.map { it.second.carbsPer100g }.average()
            val avgFat = bestMatches.map { it.second.fatPer100g }.average()
            val avgFib = bestMatches.map { it.second.fiberPer100g }.average()

            val ratio = validQuantity / 100.0
            return CalculatedNutrition(
                calories = avgCal * ratio,
                protein = avgProt * ratio,
                carbs = avgCarbs * ratio,
                fat = avgFat * ratio,
                fiber = avgFib * ratio,
                matchedFoodName = bestMatches.first().first.replaceFirstChar { it.uppercase() }
            )
        }

        // 3. Fallback for completely unrecognized custom food:
        // Assume typical meal density: ~150 kcal, 5.0g protein, 22.0g carbs, 4.5g fat, 2.0g fiber per 100g
        val ratio = validQuantity / 100.0
        return CalculatedNutrition(
            calories = 150.0 * ratio,
            protein = 5.0 * ratio,
            carbs = 22.0 * ratio,
            fat = 4.5 * ratio,
            fiber = 2.0 * ratio,
            matchedFoodName = clean.ifBlank { "Custom Meal" }
        )
    }

    /**
     * Returns popular food name suggestions for autocompletion matching user input prefix.
     */
    fun getSuggestions(query: String): List<String> {
        val q = query.trim().lowercase(Locale.ROOT)
        if (q.length < 2) return emptyList()
        return foodDatabase.keys
            .filter { it.contains(q) }
            .sortedBy { if (it.startsWith(q)) 0 else 1 }
            .take(5)
            .map { it.replaceFirstChar { c -> c.uppercase() } }
    }
}
