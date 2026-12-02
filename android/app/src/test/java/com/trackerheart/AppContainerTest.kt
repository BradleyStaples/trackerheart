package com.trackerheart

import com.trackerheart.data.AuthState
import com.trackerheart.data.FakeAuth
import com.trackerheart.data.FakeLauncher
import com.trackerheart.data.FakeRepository
import com.trackerheart.data.SignInProvider
import com.trackerheart.data.fakeSignIn
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Test

class AppContainerTest {

    @Test
    fun signOutSignsOutThenClearsTheCache() = runTest {
        val auth = FakeAuth(AuthState.SignedIn("uid-1", listOf(SignInProvider.APPLE), "rowan@example.com"))
        val repository = FakeRepository()
        val container = AppContainer(repository, fakeSignIn(auth))

        container.signOut()

        assertEquals(listOf("signOut"), auth.calls)
        assertEquals(AuthState.SignedOut, container.authState.value)
        assertEquals(1, repository.cacheClears)
    }

    @Test
    fun deleteAccountDeletesTheDataAndUserThenClearsTheCache() = runTest {
        val auth = FakeAuth(AuthState.SignedIn("uid-1", listOf(SignInProvider.GOOGLE), "rowan@example.com"))
        val repository = FakeRepository()
        val container = AppContainer(repository, fakeSignIn(auth))

        container.deleteAccount(FakeLauncher())

        assertEquals(listOf("reauthenticateWithGoogle(google-token)", "deleteUser"), auth.calls)
        assertEquals(1, repository.accountDataDeletes)
        assertEquals(AuthState.SignedOut, container.authState.value)
        assertEquals(1, repository.cacheClears)
    }
}
