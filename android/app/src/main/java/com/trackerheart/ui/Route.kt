package com.trackerheart.ui

import kotlinx.serialization.Serializable

/** The app's screens, as type-safe Navigation Compose destinations. */
sealed interface Route {
    @Serializable
    data object Home : Route

    @Serializable
    data object NewGame : Route

    /** [saved] is true when a new Game opens here after its first save, to
     *  show "Game saved." */
    @Serializable
    data class Game(val id: String, val saved: Boolean = false) : Route

    @Serializable
    data object NewCharacter : Route

    /** [saved] is true when a new Character opens here after its first
     *  save, to show "Character saved." */
    @Serializable
    data class Character(val id: String, val saved: Boolean = false) : Route

    @Serializable
    data object Account : Route

    @Serializable
    data object License : Route

    @Serializable
    data object HowToPlay : Route
}
