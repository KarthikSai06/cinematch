package com.example.data.model

data class SearchFilters(
    val minYear: String = "",
    val maxYear: String = "",
    val actorOrDirector: String = "",
    val selectedMpaaRatings: Set<String> = emptySet(),
    val selectedMoods: Set<String> = emptySet()
)
