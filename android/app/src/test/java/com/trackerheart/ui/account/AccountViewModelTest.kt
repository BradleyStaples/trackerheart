package com.trackerheart.ui.account

import androidx.credentials.exceptions.GetCredentialCancellationException
import app.cash.turbine.test
import com.trackerheart.AppContainer
import com.trackerheart.data.AuthState
import com.trackerheart.data.FakeAuth
import com.trackerheart.data.FakeLauncher
import com.trackerheart.data.FakeRepository
import com.trackerheart.data.SignIn
import com.trackerheart.data.SignInProvider
import com.trackerheart.data.fakeSignIn
import com.trackerheart.ui.components.StatusMessage
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class AccountViewModelTest {

    private val dispatcher = StandardTestDispatcher()

    @Before
    fun setUp() = Dispatchers.setMain(dispatcher)

    @After
    fun tearDown() = Dispatchers.resetMain()

    private fun test(block: suspend TestScope.() -> Unit) = runTest(dispatcher) { block() }

    private val google = AuthState.SignedIn("uid-1", listOf(SignInProvider.GOOGLE), "rowan@example.com")
    private val appleAndGoogle =
        AuthState.SignedIn("uid-1", listOf(SignInProvider.APPLE, SignInProvider.GOOGLE), "rowan@example.com")

    private fun viewModel(auth: FakeAuth, repository: FakeRepository = FakeRepository()) =
        AccountViewModel(AppContainer(repository, fakeSignIn(auth)))

    // MARK: - What it shows

    @Test
    fun showsHowTheUserIsSignedInAndOffersTheOtherProvider() = test {
        val state = viewModel(FakeAuth(google)).uiState.value
        assertEquals("Signed in with Google as rowan@example.com", state.signedInText)
        assertEquals("Link Apple to Google account", state.linkLabel)
        assertEquals(SignInProvider.APPLE, state.unlinkedProvider)
    }

    @Test
    fun namesBothProvidersAppleFirstAndOffersNoLink() = test {
        val state = viewModel(FakeAuth(appleAndGoogle)).uiState.value
        assertEquals("Signed in with Apple and Google as rowan@example.com", state.signedInText)
        assertNull(state.linkLabel)
        assertNull(state.unlinkedProvider)
    }

    @Test
    fun offersGoogleToAnAppleUser() = test {
        val apple = AuthState.SignedIn("uid-1", listOf(SignInProvider.APPLE), null)
        val state = viewModel(FakeAuth(apple)).uiState.value
        assertEquals("Signed in with Apple", state.signedInText)
        assertEquals("Link Google to Apple account", state.linkLabel)
    }

    @Test
    fun showsNothingWhileSignedOut() = test {
        val state = viewModel(FakeAuth()).uiState.value
        assertNull(state.signedInText)
        assertNull(state.linkLabel)
    }

    // MARK: - Linking

    @Test
    fun linkingShowsLinkedAndHidesTheLinkButton() = test {
        val auth = FakeAuth(google)
        val viewModel = viewModel(auth)
        viewModel.messages.test {
            viewModel.link(SignInProvider.APPLE, FakeLauncher())
            assertEquals(AccountActivity.Linking, viewModel.uiState.value.activity)
            // FakeAuth doesn't publish a link, so the test does.
            auth.state.value = appleAndGoogle
            assertEquals(StatusMessage.success("Apple linked."), awaitItem())
        }
        advanceUntilIdle()
        assertEquals(listOf("linkApple"), auth.calls)
        assertNull(viewModel.uiState.value.activity)
        assertNull(viewModel.uiState.value.linkLabel)
    }

    @Test
    fun linkingAProviderWithItsOwnAccountShowsTheAccountInUseMessage() = test {
        val auth = FakeAuth(google).apply { error = IllegalStateException("in use") }
        val viewModel = AccountViewModel(
            AppContainer(
                FakeRepository(),
                SignIn(auth, errorCode = { "ERROR_CREDENTIAL_ALREADY_IN_USE" }, logError = { _, _ -> }),
            ),
        )
        viewModel.messages.test {
            viewModel.link(SignInProvider.APPLE, FakeLauncher())
            assertEquals(
                StatusMessage.error(
                    "That Apple account already has its own Trackerheart account. " +
                        "To link it here, sign in with Apple and delete that account first.",
                ),
                awaitItem(),
            )
        }
    }

    @Test
    fun cancellingALinkShowsNothing() = test {
        val auth = FakeAuth(google)
        val viewModel = viewModel(auth)
        viewModel.messages.test {
            viewModel.link(SignInProvider.GOOGLE, FakeLauncher(GetCredentialCancellationException()))
            advanceUntilIdle()
            expectNoEvents()
        }
        assertNull(viewModel.uiState.value.activity)
    }

    @Test
    fun anInterruptedAppleLinksFailureShows() = test {
        val auth = FakeAuth(google).apply { pendingError = IllegalStateException("network") }
        val signIn = fakeSignIn(auth)
        val viewModel = AccountViewModel(AppContainer(FakeRepository(), signIn))
        viewModel.messages.test {
            signIn.finishPendingAppleFlow()
            assertEquals(StatusMessage.error("Unable to sign in, please try again."), awaitItem())
        }
    }

    // MARK: - Signing out

    @Test
    fun signOutSignsOutAndClearsTheCache() = test {
        val auth = FakeAuth(google)
        val repository = FakeRepository()
        val viewModel = viewModel(auth, repository)
        viewModel.signOut()
        advanceUntilIdle()
        assertEquals(listOf("signOut"), auth.calls)
        assertEquals(1, repository.cacheClears)
        assertNull(viewModel.uiState.value.signedInText)
    }

    // MARK: - Deleting the account

    @Test
    fun deletingSignsInAgainDeletesEverythingAndSignsOut() = test {
        val auth = FakeAuth(appleAndGoogle)
        val repository = FakeRepository()
        val viewModel = viewModel(auth, repository)
        viewModel.messages.test {
            viewModel.deleteAccount(FakeLauncher())
            assertEquals(AccountActivity.Deleting, viewModel.uiState.value.activity)
            advanceUntilIdle()
            expectNoEvents()
        }
        assertEquals(
            listOf("reauthenticateWithApple", "revokeAppleToken(apple-token)", "deleteUser"),
            auth.calls,
        )
        assertEquals(1, repository.accountDataDeletes)
        assertEquals(1, repository.cacheClears)
        assertEquals(AuthState.SignedOut, auth.state.value)
        // Stays "Deleting…" until the screen goes Home.
        assertEquals(AccountActivity.Deleting, viewModel.uiState.value.activity)
    }

    @Test
    fun aFailedDeleteShowsTheErrorAndKeepsTheUser() = test {
        val auth = FakeAuth(google)
        val repository = FakeRepository(failWrites = true)
        val viewModel = viewModel(auth, repository)
        viewModel.messages.test {
            viewModel.deleteAccount(FakeLauncher())
            assertEquals(StatusMessage.error("Error deleting, please try again."), awaitItem())
        }
        assertEquals(listOf("reauthenticateWithGoogle(google-token)"), auth.calls)
        assertEquals(google, auth.state.value)
        assertEquals(0, repository.cacheClears)
        assertNull(viewModel.uiState.value.activity)
    }

    @Test
    fun cancellingTheSignInStopsTheDeleteAndShowsNothing() = test {
        val auth = FakeAuth(google)
        val repository = FakeRepository()
        val viewModel = viewModel(auth, repository)
        viewModel.messages.test {
            viewModel.deleteAccount(FakeLauncher(GetCredentialCancellationException()))
            advanceUntilIdle()
            expectNoEvents()
        }
        assertTrue(auth.calls.isEmpty())
        assertEquals(0, repository.accountDataDeletes)
        assertNull(viewModel.uiState.value.activity)
    }

    @Test
    fun signingOutIsIgnoredWhileDeleting() = test {
        val auth = FakeAuth(google)
        val viewModel = viewModel(auth)
        viewModel.deleteAccount(FakeLauncher())
        viewModel.signOut()
        advanceUntilIdle()
        assertTrue("signOut" !in auth.calls)
    }
}
