package com.istiqamah.family.domain

import kotlinx.datetime.LocalDate

/**
 * A child's target prayers over time. [past] maps the last day an earlier target applied to that
 * target, so raising a target never puts out lanterns that were already lit.
 */
data class Targets(val current: Set<Prayer>, val past: Map<LocalDate, Set<Prayer>> = emptyMap()) {
    fun on(date: LocalDate): Set<Prayer> = past.entries.filter { it.key >= date }.minByOrNull { it.key }?.value ?: current
}
