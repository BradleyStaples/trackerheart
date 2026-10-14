package com.trackerheart.ui

import kotlinx.serialization.Serializable

/** The app's screens, as type-safe Navigation Compose destinations. */
sealed interface Route {
    @Serializable
    data object Home : Route

    @Serializable
    data object NewGame : Route

    @Serializable
    data class Game(val id: String) : Route

    @Serializable
    data object NewCharacter : Route

    @Serializable
    data class Character(val id: String) : Route

    @Serializable
    data object License : Route
}
