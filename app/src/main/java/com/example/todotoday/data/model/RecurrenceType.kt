package com.example.todotoday.data.model

import kotlinx.serialization.Serializable

/**
 * Types de récurrence pour les tâches répétitives.
 */
@Serializable
sealed class RecurrenceType {
    /** Tous les jours */
    @Serializable
    data object Daily : RecurrenceType()

    /** Tous les X jours */
    @Serializable
    data class EveryXDays(val interval: Int) : RecurrenceType()

    /** Toutes les semaines — un jour précis (1=Lundi .. 7=Dimanche) */
    @Serializable
    data class WeeklyOnDay(val dayOfWeek: Int) : RecurrenceType()

    /** Toutes les semaines — 7 jours glissants */
    @Serializable
    data object WeeklySliding : RecurrenceType()

    /** Tous les mois (même jour du mois) */
    @Serializable
    data object Monthly : RecurrenceType()

    /** Tous les ans */
    @Serializable
    data object Yearly : RecurrenceType()

    /** Personnalisé : tous les X unités */
    @Serializable
    data class Custom(
        val interval: Int,
        val unit: RecurrenceUnit,
        val dayOfWeek: Int? = null,
        val weekOfMonth: Int? = null
    ) : RecurrenceType()
}

@Serializable
enum class RecurrenceUnit {
    DAYS, WEEKS, MONTHS
}
