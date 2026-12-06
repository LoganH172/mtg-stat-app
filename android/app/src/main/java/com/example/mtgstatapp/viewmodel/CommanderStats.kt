package com.example.mtgstatapp.viewmodel

import edu.csci4420.commander.proto.CardFinish

//Data class to store individual commander stats
data class CommanderStats(
    val wins : Int,
    val losses : Int,
    val gamesPlayed : Int,
    val winrate : Float
)
