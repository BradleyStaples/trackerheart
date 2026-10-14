package com.trackerheart.model

import com.google.firebase.firestore.FieldValue
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class GameTest {

    private val input = GameInput(name = "Test Game", gameMasterName = "GM Name", fear = 5)

    @Test
    fun gameCreateMap_containsExactFields() {
        val map = input.toCreateMap(shareCode = "ABC123", ownerUid = "uid1")
        val expectedKeys = setOf(
            "name", "gameMasterName", "fear", "shareCode", "ownerUid",
            "createdAt", "lastModifiedAt",
        )
        assertEquals(expectedKeys, map.keys)
    }

    @Test
    fun gameCreateMap_integersAreInt() {
        val map = input.toCreateMap(shareCode = "ABC123", ownerUid = "uid1")
        val fear = map["fear"]
        assertTrue("fear should be Int, was ${fear!!::class}", fear is Int)
    }

    @Test
    fun gameCreateMap_integersAreNeverDouble() {
        val map = input.toCreateMap(shareCode = "ABC123", ownerUid = "uid1")
        for ((key, value) in map) {
            if (value is Number) {
                assertTrue("$key should not be Double", value !is Double)
            }
        }
    }

    @Test
    fun gameCreateMap_timestampsAreServerTimestamp() {
        val map = input.toCreateMap(shareCode = "ABC123", ownerUid = "uid1")
        assertTrue(map["createdAt"] is FieldValue)
        assertTrue(map["lastModifiedAt"] is FieldValue)
    }

    @Test
    fun gameUpdateMap_containsExactFields() {
        val map = input.toUpdateMap()
        val expectedKeys = setOf("name", "gameMasterName", "fear", "lastModifiedAt")
        assertEquals(expectedKeys, map.keys)
    }

    @Test
    fun gameUpdateMap_integersAreInt() {
        val map = input.toUpdateMap()
        val fear = map["fear"]
        assertTrue("fear should be Int, was ${fear!!::class}", fear is Int)
    }

    @Test
    fun gameUpdateMap_integersAreNeverDouble() {
        val map = input.toUpdateMap()
        for ((key, value) in map) {
            if (value is Number) {
                assertTrue("$key should not be Double", value !is Double)
            }
        }
    }

    @Test
    fun gameUpdateMap_hasNoCreatedAt() {
        val map = input.toUpdateMap()
        assertTrue("update should not contain createdAt", "createdAt" !in map)
    }

    @Test
    fun gameInput_roundTrips() {
        val game = Game(
            id = "g1", name = "Test", gameMasterName = "GM",
            fear = 3, shareCode = "XYZ789", ownerUid = "uid1",
        )
        assertEquals(GameInput("Test", "GM", 3), game.input)
    }
}
