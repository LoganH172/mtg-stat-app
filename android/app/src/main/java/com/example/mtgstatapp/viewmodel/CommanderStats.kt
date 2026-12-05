package com.example.mtgstatapp.viewmodel

import edu.csci4420.commander.proto.CardFinish

data class CommanderStats(
    val wins : Int,
    val losses : Int,
    val gamesPlayed : Int,
    val winrate : Float
)
