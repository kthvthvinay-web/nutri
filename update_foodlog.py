import re

with open('app/src/main/java/com/example/ui/viewmodel/AppViewModel.kt', 'r') as f:
    content = f.read()

old_add_food_log = """    fun addFoodLog(foodName: String, weight: Double, mealType: String) {
        viewModelScope.launch {
            val user = _currentUser.value ?: return@launch
            val log = FoodLog(
                patientEmail = user.email,
                foodName = foodName,
                quantity = weight,
                mealType = mealType
            )
            repository.addLog(log)
            
            // Generate some mock calorie mapping based on food weight (roughly 1.5 kcal/gram)
            val addedCalories = (weight * 1.5).toInt()
            
            val updatedUser = user.copy(
                mealsLoggedCount = user.mealsLoggedCount + 1,
                caloriesConsumed = user.caloriesConsumed + addedCalories
            )
            updateUser(updatedUser)
        }
    }"""

new_add_food_log = """    fun addFoodLog(foodName: String, quantity: Double, unit: String, mealType: String) {
        viewModelScope.launch {
            val user = _currentUser.value ?: return@launch
            val nutritionItem = repository.getNutritionItem(foodName)
            
            var cal = 0.0
            var carb = 0.0
            var prot = 0.0
            var ft = 0.0
            var fib = 0.0
            
            if (nutritionItem != null) {
                val ratio = quantity / nutritionItem.baseQuantity
                cal = nutritionItem.calories * ratio
                carb = nutritionItem.carbs * ratio
                prot = nutritionItem.protein * ratio
                ft = nutritionItem.fat * ratio
                fib = nutritionItem.fiber * ratio
            } else {
                cal = quantity * 1.5 // fallback
            }
            
            val log = FoodLog(
                patientEmail = user.email,
                foodName = foodName,
                quantity = quantity,
                unit = unit,
                calories = cal,
                carbs = carb,
                protein = prot,
                fat = ft,
                fiber = fib,
                mealType = mealType
            )
            repository.addLog(log)
            
            val updatedUser = user.copy(
                mealsLoggedCount = user.mealsLoggedCount + 1,
                caloriesConsumed = user.caloriesConsumed + cal.toInt()
            )
            updateUser(updatedUser)
        }
    }"""

content = content.replace(old_add_food_log, new_add_food_log)

with open('app/src/main/java/com/example/ui/viewmodel/AppViewModel.kt', 'w') as f:
    f.write(content)
