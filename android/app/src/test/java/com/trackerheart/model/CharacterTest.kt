package com.trackerheart.model

import com.google.firebase.firestore.FieldValue
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class CharacterTest {

    private val input = CharacterInput(
        name = "Hero",
        playerName = "Player",
        hope = 3,
        stress = 2,
        maxStress = 5,
        hitPoints = 4,
        maxHitPoints = 8,
        armorSlots = 1,
        maxArmorSlots = 3,
    )

    @Test
    fun characterCreateMap_containsExactFields() {
        val map = input.toCreateMap(ownerUid = "uid1")
        val expectedKeys = setOf(
            "name", "playerName", "hope",
            "stress", "maxStress", "hitPoints", "maxHitPoints",
            "armorSlots", "maxArmorSlots",
            "ownerUid", "createdAt", "lastModifiedAt",
        )
        assertEquals(expectedKeys, map.keys)
    }

    @Test
    fun characterCreateMap_integersAreInt() {
        val map = input.toCreateMap(ownerUid = "uid1")
        val intFields = listOf(
            "hope", "stress", "maxStress",
            "hitPoints", "maxHitPoints", "armorSlots", "maxArmorSlots",
        )
        for (field in intFields) {
            val value = map[field]
            assertTrue("$field should be Int, was ${value!!::class}", value is Int)
        }
    }

    @Test
    fun characterCreateMap_integersAreNeverDouble() {
        val map = input.toCreateMap(ownerUid = "uid1")
        for ((key, value) in map) {
            if (value is Number) {
                assertTrue("$key should not be Double", value !is Double)
            }
        }
    }

    @Test
    fun characterCreateMap_timestampsAreServerTimestamp() {
        val map = input.toCreateMap(ownerUid = "uid1")
        assertTrue(map["createdAt"] is FieldValue)
        assertTrue(map["lastModifiedAt"] is FieldValue)
    }

    @Test
    fun characterUpdateMap_containsExactFields() {
        val map = input.toUpdateMap()
        val expectedKeys = setOf(
            "name", "playerName", "hope",
            "stress", "maxStress", "hitPoints", "maxHitPoints",
            "armorSlots", "maxArmorSlots",
            "lastModifiedAt",
        )
        assertEquals(expectedKeys, map.keys)
    }

    @Test
    fun characterUpdateMap_integersAreInt() {
        val map = input.toUpdateMap()
        val intFields = listOf(
            "hope", "stress", "maxStress",
            "hitPoints", "maxHitPoints", "armorSlots", "maxArmorSlots",
        )
        for (field in intFields) {
            val value = map[field]
            assertTrue("$field should be Int, was ${value!!::class}", value is Int)
        }
    }

    @Test
    fun characterUpdateMap_integersAreNeverDouble() {
        val map = input.toUpdateMap()
        for ((key, value) in map) {
            if (value is Number) {
                assertTrue("$key should not be Double", value !is Double)
            }
        }
    }

    @Test
    fun characterUpdateMap_hasNoCreatedAtOrOwnerUid() {
        val map = input.toUpdateMap()
        assertTrue("update should not contain createdAt", "createdAt" !in map)
        assertTrue("update should not contain ownerUid", "ownerUid" !in map)
    }

    @Test
    fun characterInput_roundTrips() {
        val character = Character(
            id = "c1", name = "Hero", playerName = "Player",
            hope = 3, stress = 2, maxStress = 5,
            hitPoints = 4, maxHitPoints = 8,
            armorSlots = 1, maxArmorSlots = 3,
            ownerUid = "uid1",
        )
        assertEquals(input, character.input)
    }
}
