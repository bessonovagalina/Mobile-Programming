package com.example.recipebook

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class IngredientListTest {
    @Test fun splitsCommasAndNewlines() {
        assertEquals(listOf("Milk", "eggs", "flour"), ingredientList(" Milk, eggs\nflour, "))
    }
    @Test fun ignoresEmptyEntries() {
        assertTrue(ingredientList(" , \n,  ").isEmpty())
    }
}
