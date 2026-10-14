package com.trackerheart.data

import com.google.firebase.firestore.ListenerRegistration
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ListenerGroupTest {

    private class FakeRegistration : ListenerRegistration {
        var removed = false
        override fun remove() {
            removed = true
        }
    }

    @Test
    fun addingUnderAnExistingKeyRemovesTheOldListener() {
        val group = ListenerGroup()
        val first = FakeRegistration()
        val second = FakeRegistration()

        group.add("Games", first)
        group.add("Games", second)

        assertTrue(first.removed)
        assertFalse(second.removed)
    }

    @Test
    fun removeRemovesOnlyThatListener() {
        val group = ListenerGroup()
        val game = FakeRegistration()
        val mapping = FakeRegistration()
        group.add("Games", game)
        group.add("GameCharacters", mapping)

        group.remove("Games")

        assertTrue(game.removed)
        assertFalse(mapping.removed)
    }

    @Test
    fun removeAllRemovesEveryListener() {
        val group = ListenerGroup()
        val registrations = List(3) { FakeRegistration() }
        registrations.forEachIndexed { i, r -> group.add("key$i", r) }

        group.removeAll()

        assertTrue(registrations.all { it.removed })
    }

    @Test
    fun listenersAddedAfterRemoveAllAreRemovedStraightAway() {
        val group = ListenerGroup()
        group.removeAll()

        val late = FakeRegistration()
        group.add("Games", late)

        assertTrue(late.removed)
    }
}
