package com.trackerheart.data

import com.google.firebase.firestore.ListenerRegistration

/**
 * The snapshot listeners feeding one Flow, so they can all be removed when it
 * ends, keyed so a listener can be replaced or removed on its own.
 *
 * Firestore calls listeners on the main thread, but a Flow can be cancelled
 * on any thread, so the registrations are locked.
 */
internal class ListenerGroup {
    private val registrations = mutableMapOf<String, ListenerRegistration>()
    private var isStopped = false

    /** Keeps the listener under [key], removing any listener it replaces. If
     *  the group has already been stopped, removes it straight away. */
    fun add(key: String, registration: ListenerRegistration) {
        val unwanted = synchronized(this) {
            if (isStopped) registration else registrations.put(key, registration)
        }
        unwanted?.remove()
    }

    fun remove(key: String) {
        synchronized(this) { registrations.remove(key) }?.remove()
    }

    /** Removes every listener, and any added later. */
    fun removeAll() {
        val all = synchronized(this) {
            isStopped = true
            registrations.values.toList().also { registrations.clear() }
        }
        all.forEach { it.remove() }
    }
}
