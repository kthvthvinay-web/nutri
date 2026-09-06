import re

with open('app/src/main/java/com/example/NutriMonitorApp.kt', 'r') as f:
    content = f.read()

seed_logic = """
                if (!hasClearedLegacy) {
                    try {
                        repository.clearAllRegisteredAccounts()
                        prefs.edit().putBoolean("cleared_legacy_v3", true).apply()
                    } catch (e: Exception) {
                        android.util.Log.e("NutriMonitorApp", "Wipe error: ${e.message}")
                    }
                }
                
                // Seed Nutrition Database
                val items = listOf(
                    com.example.data.model.NutritionItem("Roti", "piece", 1.0, 100.0, 15.0, 3.0, 3.0, 2.0),
                    com.example.data.model.NutritionItem("Rice", "grams", 100.0, 130.0, 28.0, 2.7, 0.3, 0.4),
                    com.example.data.model.NutritionItem("Dal", "bowl", 1.0, 150.0, 20.0, 9.0, 4.0, 8.0),
                    com.example.data.model.NutritionItem("Milk", "ml", 100.0, 42.0, 5.0, 3.4, 1.0, 0.0),
                    com.example.data.model.NutritionItem("Egg", "piece", 1.0, 78.0, 0.6, 6.0, 5.0, 0.0),
                    com.example.data.model.NutritionItem("Banana", "piece", 1.0, 105.0, 27.0, 1.3, 0.3, 3.1),
                    com.example.data.model.NutritionItem("Apple", "piece", 1.0, 95.0, 25.0, 0.5, 0.3, 4.4),
                    com.example.data.model.NutritionItem("Paneer", "grams", 100.0, 265.0, 1.2, 11.0, 20.0, 0.0),
                    com.example.data.model.NutritionItem("Chicken", "grams", 100.0, 165.0, 0.0, 31.0, 3.6, 0.0)
                )
                items.forEach { repository.addNutritionItem(it) }
"""

content = content.replace("""                if (!hasClearedLegacy) {
                    try {
                        repository.clearAllRegisteredAccounts()
                        prefs.edit().putBoolean("cleared_legacy_v3", true).apply()
                    } catch (e: Exception) {
                        android.util.Log.e("NutriMonitorApp", "Wipe error: ${e.message}")
                    }
                }""", seed_logic)

with open('app/src/main/java/com/example/NutriMonitorApp.kt', 'w') as f:
    f.write(content)
