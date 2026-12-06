package com.example.mtgstatapp.viewmodel

//Data class to store color split stats
data class ColorStats(
    val colorCode: String,
    val colorName: String,
    val gamesPlayed: Long,
    val colorSplit : Float
)