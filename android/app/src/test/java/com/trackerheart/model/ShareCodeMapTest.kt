package com.trackerheart.model

import com.google.firebase.firestore.FieldValue
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class ShareCodeMapTest {

    @Test
    fun shareCodeMap_containsExactFields() {
        val map = createShareCodeMap(gameId = "g1", ownerUid = "uid1")
        val expectedKeys = setOf("gameId", "ownerUid", "createdAt", "lastModifiedAt")
        assertEquals(expectedKeys, map.keys)
    }

    @Test
    fun shareCodeMap_timestampsAreServerTimestamp() {
        val map = createShareCodeMap(gameId = "g1", ownerUid = "uid1")
        assertTrue(map["createdAt"] is FieldValue)
        assertTrue(map["lastModifiedAt"] is FieldValue)
    }

    @Test
    fun shareCodeMap_noIntegersOrDoubles() {
        val map = createShareCodeMap(gameId = "g1", ownerUid = "uid1")
        for ((key, value) in map) {
            assertTrue("$key should not be a Number", value !is Number)
        }
    }
}
