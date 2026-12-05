package com.example.mtgstatapp.local

import edu.csci4420.commander.proto.PlayerProfile

fun PlayerProfile.toEntity() : cPlayerEntity {
    return cPlayerEntity(
        this.playerId,
        this.username
    )
}

fun cPlayerEntity.toProto() : PlayerProfile{
    return PlayerProfile.newBuilder()
        .setPlayerId(this.id)
        .setUsername(this.username)
        .build()
}
