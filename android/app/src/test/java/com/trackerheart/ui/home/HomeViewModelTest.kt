package com.trackerheart.ui.home

import androidx.credentials.exceptions.GetCredentialCancellationException
import app.cash.turbine.test
import com.trackerheart.data.AuthException
import com.trackerheart.data.AuthState
import com.trackerheart.data.FakeAuth
import com.trackerheart.data.FakeLauncher
import com.trackerheart.data.FakeRepository
import com.trackerheart.data.SignInProvider
import com.trackerheart.data.fakeSignIn
import com.trackerheart.ui.components.StatusMessage
import com.trackerheart.model.Character
import com.trackerheart.model.Game
import kotlinx.coroutines.CompletableDeferred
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
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class HomeViewModelTest {

    private val dispatcher = StandardTestDispatcher()

    @Before
    fun setUp() = Dispatchers.setMain(dispatcher)

    @After
    fun tearDown() = Dispatchers.resetMain()

    private fun test(block: suspend TestScope.() -> Unit) = runTest(dispatcher) { block() }

    @Test
    fun listsAreNullUntilTheirFirstFetchFinishes() = test {
        val repository = FakeRepository()
        val viewModel = HomeViewModel(repository, fakeSignIn(FakeAuth(signedIn)))

        viewModel.load()
        advanceUntilIdle()
        assertNull(viewModel.uiState.value.games)
        assertNull(viewModel.uiState.value.characters)

        repository.charactersFetch.complete(listOf(character("c1")))
        advanceUntilIdle()
        assertNull(viewModel.uiState.value.games)
        assertEquals(listOf("c1"), viewModel.uiState.value.characters?.map { it.id })

        repository.gamesFetch.complete(listOf(game("g1")))
        advanceUntilIdle()
        assertEquals(listOf("g1"), viewModel.uiState.value.games?.map { it.id })
    }

    @Test
    fun aFailedFetchShowsAnEmptyList() = test {
        val repository = FakeRepository()
        val viewModel = HomeViewModel(repository, fakeSignIn(FakeAuth(signedIn)))

        viewModel.load()
        repository.gamesFetch.completeExceptionally(IllegalStateException("offline"))
        repository.charactersFetch.complete(emptyList())
        advanceUntilIdle()

        assertEquals(emptyList<Game>(), viewModel.uiState.value.games)
        assertEquals(emptyList<Character>(), viewModel.uiState.value.characters)
    }

    @Test
    fun reloadKeepsTheListsShownUntilItFinishes() = test {
        val repository = FakeRepository()
        val viewModel = HomeViewModel(repository, fakeSignIn(FakeAuth(signedIn)))
        viewModel.load()
        repository.gamesFetch.complete(listOf(game("g1")))
        repository.charactersFetch.complete(listOf(character("c1")))
        advanceUntilIdle()

        repository.gamesFetch = CompletableDeferred()
        repository.charactersFetch = CompletableDeferred()
        viewModel.load()
        advanceUntilIdle()
        assertEquals(listOf("g1"), viewModel.uiState.value.games?.map { it.id })

        repository.gamesFetch.complete(listOf(game("g1"), game("g2")))
        repository.charactersFetch.complete(emptyList())
        advanceUntilIdle()
        assertEquals(listOf("g1", "g2"), viewModel.uiState.value.games?.map { it.id })
        assertEquals(emptyList<Character>(), viewModel.uiState.value.characters)
        assertEquals(2, repository.gameFetches)
    }

    @Test
    fun signedOutShowsTheSignInPanelAndFetchesNothing() = test {
        val repository = FakeRepository()
        val viewModel = HomeViewModel(repository, fakeSignIn(FakeAuth()))

        viewModel.load()
        advanceUntilIdle()

        assertFalse(viewModel.uiState.value.isSignedIn)
        assertEquals(0, repository.gameFetches)
    }

    @Test
    fun signingInLoadsTheLists() = test {
        val repository = FakeRepository()
        val auth = FakeAuth(signsInAs = signedIn)
        val viewModel = HomeViewModel(repository, fakeSignIn(auth))
        viewModel.load()
        advanceUntilIdle()

        viewModel.signIn(SignInProvider.GOOGLE, FakeLauncher())
        advanceUntilIdle()
        assertEquals(listOf("signInWithGoogle(google-token)"), auth.calls)
        assertTrue(viewModel.uiState.value.isSignedIn)
        assertFalse(viewModel.uiState.value.isSigningIn)
        assertEquals(1, repository.gameFetches)

        repository.gamesFetch.complete(listOf(game("g1")))
        repository.charactersFetch.complete(emptyList())
        advanceUntilIdle()
        assertEquals(listOf("g1"), viewModel.uiState.value.games?.map { it.id })
    }

    @Test
    fun signingOutClearsTheLists() = test {
        val repository = FakeRepository()
        val auth = FakeAuth(signedIn)
        val viewModel = HomeViewModel(repository, fakeSignIn(auth))
        viewModel.load()
        repository.gamesFetch.complete(listOf(game("g1")))
        repository.charactersFetch.complete(listOf(character("c1")))
        advanceUntilIdle()

        auth.state.value = AuthState.SignedOut
        advanceUntilIdle()

        assertEquals(HomeUiState(), viewModel.uiState.value)
    }

    @Test
    fun aDifferentUserStartsTheListsOver() = test {
        val repository = FakeRepository()
        val auth = FakeAuth(signedIn)
        val viewModel = HomeViewModel(repository, fakeSignIn(auth))
        viewModel.load()
        repository.gamesFetch.complete(listOf(game("g1")))
        repository.charactersFetch.complete(listOf(character("c1")))
        advanceUntilIdle()

        repository.gamesFetch = CompletableDeferred()
        repository.charactersFetch = CompletableDeferred()
        auth.state.value = AuthState.SignedIn("uid-2", listOf(SignInProvider.APPLE), "jules@example.com")
        advanceUntilIdle()

        assertNull(viewModel.uiState.value.games)
        assertNull(viewModel.uiState.value.characters)
        assertEquals(2, repository.gameFetches)
    }

    @Test
    fun aFailedSignInShowsItsMessage() = test {
        val auth = FakeAuth().apply { error = IllegalStateException("network") }
        val viewModel = HomeViewModel(FakeRepository(), fakeSignIn(auth))

        viewModel.signIn(SignInProvider.APPLE, FakeLauncher())
        advanceUntilIdle()

        viewModel.messages.test {
            assertEquals(StatusMessage.error(AuthException.SIGN_IN_ERROR_MESSAGE), awaitItem())
        }
        assertFalse(viewModel.uiState.value.isSignedIn)
        assertFalse(viewModel.uiState.value.isSigningIn)
    }

    @Test
    fun aCancelledSignInShowsNothing() = test {
        val viewModel = HomeViewModel(FakeRepository(), fakeSignIn(FakeAuth()))

        viewModel.signIn(SignInProvider.GOOGLE, FakeLauncher(GetCredentialCancellationException()))
        advanceUntilIdle()

        viewModel.messages.test { expectNoEvents() }
        assertFalse(viewModel.uiState.value.isSigningIn)
    }

    @Test
    fun aSecondTapWhileSigningInIsIgnored() = test {
        val auth = FakeAuth()
        val viewModel = HomeViewModel(FakeRepository(), fakeSignIn(auth))

        viewModel.signIn(SignInProvider.APPLE, FakeLauncher())
        viewModel.signIn(SignInProvider.GOOGLE, FakeLauncher())
        advanceUntilIdle()

        assertEquals(listOf("signInWithApple"), auth.calls)
    }

    @Test
    fun anInterruptedAppleSignInsFailureShows() = test {
        val auth = FakeAuth().apply { pendingError = IllegalStateException("network") }
        val signIn = fakeSignIn(auth)
        val viewModel = HomeViewModel(FakeRepository(), signIn)
        viewModel.messages.test {
            signIn.finishPendingAppleFlow()
            assertEquals(StatusMessage.error("Unable to sign in, please try again."), awaitItem())
        }
    }

    private val signedIn = AuthState.SignedIn("uid-1", listOf(SignInProvider.GOOGLE), "rowan@example.com")

    private fun game(id: String) = Game(
        id = id, name = "Game $id", gameMasterName = "GM", fear = 0, shareCode = "ABC123", ownerUid = "uid",
    )

    private fun character(id: String) = Character(
        id = id, name = "Character $id", playerName = "Player", hope = 0,
        stress = 0, maxStress = 6, hitPoints = 0, maxHitPoints = 6, armorSlots = 0, maxArmorSlots = 3,
        ownerUid = "uid",
    )
}
