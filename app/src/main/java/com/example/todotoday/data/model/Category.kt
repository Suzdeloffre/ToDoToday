package com.example.todotoday.data.model

import androidx.room.Entity
import androidx.room.PrimaryKey

/**
 * Catégorie de tâche (Room entity).
 * 7 catégories prédéfinies au lancement.
 */
@Entity(tableName = "categories")
data class Category(
    @PrimaryKey(autoGenerate = true)
    val id: Long = 0,
    val name: String,
    val colorHex: String,
    val sortOrder: Int
) {
    companion object {
        /** 7 catégories par défaut avec couleurs kawaii pastel */
        fun defaults(): List<Category> = listOf(
            Category(id = 1, name = "Tâches ménagères", colorHex = "#FFB5C8", sortOrder = 0),
            Category(id = 2, name = "Tâches administratives", colorHex = "#C8B5FF", sortOrder = 1),
            Category(id = 3, name = "Projet Pro", colorHex = "#B5FFD9", sortOrder = 2),
            Category(id = 4, name = "Projet Perso", colorHex = "#FFD9B5", sortOrder = 3),
            Category(id = 5, name = "Études", colorHex = "#B5DFFF", sortOrder = 4),
            Category(id = 6, name = "Personnelle", colorHex = "#E8B5FF", sortOrder = 5),
            Category(id = 7, name = "Pro", colorHex = "#FFB5B5", sortOrder = 6)
        )
    }
}
