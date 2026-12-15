package com.trackerheart.ui.character

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.trackerheart.R
import com.trackerheart.model.Character
import com.trackerheart.model.Game
import com.trackerheart.ui.components.ButtonSize
import com.trackerheart.ui.components.ButtonVariant
import com.trackerheart.ui.components.CenteredText
import com.trackerheart.ui.components.ConfirmButton
import com.trackerheart.ui.components.DiscardChangesGuard
import com.trackerheart.ui.components.FooterScreen
import com.trackerheart.ui.components.LoadingMessage
import com.trackerheart.ui.components.NameTextField
import com.trackerheart.ui.components.Resource
import com.trackerheart.ui.components.ResourceEditor
import com.trackerheart.ui.components.ResourceIconsRow
import com.trackerheart.ui.components.SaveDeleteButtons
import com.trackerheart.ui.components.StatusMessage
import com.trackerheart.ui.components.TrackerButton
import com.trackerheart.ui.components.TrackerScaffold
import com.trackerheart.ui.components.UnavailableMessage
import com.trackerheart.ui.components.showStatus
import com.trackerheart.ui.theme.BrandGoldLight
import com.trackerheart.ui.theme.BrandTeal
import com.trackerheart.ui.theme.BrandTealLight
import com.trackerheart.ui.theme.TrackerheartTheme
import kotlinx.coroutines.launch

/**
 * The New Character and Character screens, which share one form. Ported from
 * web/src/pages/characters/new.tsx, [id].tsx and components/Character.tsx,
 * JoinGame.tsx and LeaveGame.tsx.
 *
 * With unsaved edits, leaving by Back, the Up arrow or a footer
 * link asks "Discard changes?" first.
 *
 * @param onBack leaves the screen, for Back and the Up arrow.
 * @param onCreated opens a new Character's screen in place of New Character.
 * @param onGoHome returns Home, removing this screen from the back stack.
 */
@Composable
fun CharacterScreen(
    onBack: () -> Unit,
    onFooterClick: (FooterScreen) -> Unit,
    onCreated: (characterId: String) -> Unit,
    onGoHome: () -> Unit,
    viewModel: CharacterViewModel = viewModel(factory = CharacterViewModel.Factory),
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val snackbarHostState = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()
    val resources = LocalResources.current

    val currentOnCreated by rememberUpdatedState(onCreated)
    val currentOnGoHome by rememberUpdatedState(onGoHome)

    LaunchedEffect(viewModel) {
        viewModel.events.collect { event ->
            when (event) {
                is CharacterEvent.Created -> currentOnCreated(event.characterId)
                CharacterEvent.Deleted -> currentOnGoHome()
                is CharacterEvent.Status -> scope.launch {
                    snackbarHostState.showStatus(StatusMessage(resources.getString(event.text), event.tone))
                }
            }
        }
    }

    DiscardChangesGuard(uiState.hasUnsavedChanges, onBack, onFooterClick) { onUp, onGuardedFooterClick ->
        CharacterContent(
            uiState = uiState,
            snackbarHostState = snackbarHostState,
            onUp = onUp,
            onFooterClick = onGuardedFooterClick,
            onNameChange = viewModel::updateName,
            onPlayerNameChange = viewModel::updatePlayerName,
            onHopeChange = viewModel::updateHope,
            onHitPointsChange = viewModel::updateHitPoints,
            onStressChange = viewModel::updateStress,
            onArmorSlotsChange = viewModel::updateArmorSlots,
            onSave = viewModel::save,
            onDelete = viewModel::delete,
            onInviteCodeChange = viewModel::updateInviteCode,
            onJoin = viewModel::join,
            onLeave = viewModel::leave,
            onGoHome = onGoHome,
        )
    }
}

/** The screen's layout, separate from the ViewModel so it can be previewed. */
@Composable
private fun CharacterContent(
    uiState: CharacterUiState,
    snackbarHostState: SnackbarHostState,
    onUp: () -> Unit,
    onFooterClick: (FooterScreen) -> Unit,
    onNameChange: (String) -> Unit,
    onPlayerNameChange: (String) -> Unit,
    onHopeChange: (Int) -> Unit,
    onHitPointsChange: (value: Int, max: Int) -> Unit,
    onStressChange: (value: Int, max: Int) -> Unit,
    onArmorSlotsChange: (value: Int, max: Int) -> Unit,
    onSave: () -> Unit,
    onDelete: () -> Unit,
    onInviteCodeChange: (String) -> Unit,
    onJoin: () -> Unit,
    onLeave: () -> Unit,
    onGoHome: () -> Unit,
) {
    val character = uiState.character
    TrackerScaffold(
        subtitle = when {
            character != null -> character.name
            uiState.isNew -> stringResource(R.string.new_character)
            else -> stringResource(R.string.character)
        },
        onUp = onUp,
        onFooterClick = onFooterClick,
        snackbarHostState = snackbarHostState,
    ) {
        when (uiState.loadState) {
            CharacterLoadState.Loading -> LoadingMessage(uiState.isSlowToLoad)
            CharacterLoadState.NotFound ->
                UnavailableMessage(stringResource(R.string.character_not_found), onGoHome)
            CharacterLoadState.Deleted ->
                UnavailableMessage(stringResource(R.string.character_deleted), onGoHome)
            CharacterLoadState.Failed ->
                UnavailableMessage(stringResource(R.string.character_load_failed), onGoHome)
            CharacterLoadState.Loaded -> {
                CharacterForm(
                    uiState = uiState,
                    onNameChange = onNameChange,
                    onPlayerNameChange = onPlayerNameChange,
                    onHopeChange = onHopeChange,
                    onHitPointsChange = onHitPointsChange,
                    onStressChange = onStressChange,
                    onArmorSlotsChange = onArmorSlotsChange,
                    onSave = onSave,
                    onDelete = onDelete,
                )
                // Only saved Characters can join or leave Games.
                if (character != null) {
                    when (val membership = uiState.membership) {
                        Membership.Unknown -> {
                            SectionDivider()
                            CenteredText(stringResource(R.string.loading))
                        }
                        is Membership.Joined -> {
                            SectionDivider()
                            JoinedGame(membership.game, uiState.isLeaving, onLeave)
                        }
                        Membership.None -> {
                            SectionDivider()
                            JoinGameForm(
                                lostGame = uiState.lostGame,
                                inviteCode = uiState.inviteCode,
                                isJoining = uiState.isJoining,
                                canJoin = uiState.canJoin,
                                onInviteCodeChange = onInviteCodeChange,
                                onJoin = onJoin,
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun CharacterForm(
    uiState: CharacterUiState,
    onNameChange: (String) -> Unit,
    onPlayerNameChange: (String) -> Unit,
    onHopeChange: (Int) -> Unit,
    onHitPointsChange: (value: Int, max: Int) -> Unit,
    onStressChange: (value: Int, max: Int) -> Unit,
    onArmorSlotsChange: (value: Int, max: Int) -> Unit,
    onSave: () -> Unit,
    onDelete: () -> Unit,
) {
    val draft = uiState.draft
    val character = uiState.character
    Column(verticalArrangement = Arrangement.spacedBy(16.dp)) {
        NameTextField(stringResource(R.string.character_name), draft.name, onNameChange)
        NameTextField(stringResource(R.string.player_name), draft.playerName, onPlayerNameChange)
        ResourceEditor(Resource.Hope, draft.hope, onHopeChange)
        ResourceEditor(Resource.HitPoints, draft.hitPoints, draft.maxHitPoints, onHitPointsChange)
        ResourceEditor(Resource.Stress, draft.stress, draft.maxStress, onStressChange)
        ResourceEditor(Resource.ArmorSlots, draft.armorSlots, draft.maxArmorSlots, onArmorSlotsChange)
        SaveDeleteButtons(
            deleteMessage = character?.let { stringResource(R.string.delete_character_message, it.name) },
            isSaving = uiState.isSaving,
            isDeleting = uiState.isDeleting,
            canSave = uiState.canSave,
            onSave = onSave,
            onDelete = onDelete,
            modifier = Modifier.padding(top = 16.dp),
        )
    }
}

@Composable
private fun SectionDivider() {
    HorizontalDivider(thickness = 2.dp, color = BrandTeal, modifier = Modifier.padding(vertical = 16.dp))
}

/**
 * "This character is part of <game> by <GM name>", the GM's Fear read-only and
 * updating whenever the GM saves, and Leave Game.
 */
@Composable
private fun JoinedGame(game: Game, isLeaving: Boolean, onLeave: () -> Unit) {
    // The template's %1$s marks where the Game's name goes, so it can be
    // highlighted as on the web.
    val template = stringResource(R.string.character_part_of_game)
    val nameStart = template.indexOf("%1\$s")
    val text = buildAnnotatedString {
        append(template.substring(0, nameStart))
        withStyle(SpanStyle(color = BrandGoldLight, fontWeight = FontWeight.Bold)) { append(game.name) }
        append(template.substring(nameStart + 4).replace("%2\$s", game.gameMasterName))
    }

    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(16.dp),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Text(
            text = text,
            style = MaterialTheme.typography.titleLarge,
            color = BrandTealLight,
            textAlign = TextAlign.Center,
            modifier = Modifier.semantics { heading() },
        )
        ResourceIconsRow(Resource.Fear, game.fear, Resource.Fear.slots)
        ConfirmButton(
            label = stringResource(if (isLeaving) R.string.leaving else R.string.leave_game),
            message = stringResource(R.string.leave_game_message, game.name),
            onConfirm = onLeave,
            variant = ButtonVariant.Tertiary,
            size = ButtonSize.Small,
            enabled = !isLeaving,
            confirmLabel = stringResource(R.string.leave),
            cancelLabel = stringResource(R.string.stay),
            modifier = Modifier.padding(top = 8.dp),
        )
    }
}

/** "This character is no longer part of <game>.", with the Game's name
 *  highlighted as in [JoinedGame]. */
@Composable
private fun NoLongerInGame(game: Game) {
    val template = stringResource(R.string.character_no_longer_in_game)
    val nameStart = template.indexOf("%1\$s")
    Text(
        text = buildAnnotatedString {
            append(template.substring(0, nameStart))
            withStyle(SpanStyle(color = BrandGoldLight, fontWeight = FontWeight.Bold)) { append(game.name) }
            append(template.substring(nameStart + 4))
        },
        textAlign = TextAlign.Center,
        modifier = Modifier.fillMaxWidth(),
    )
}

/**
 * The Invite Code field and Join Game, which stays disabled until the code is
 * 6 letters or digits once spaces are ignored, in any case. Done on the
 * keyboard joins too.
 */
@Composable
private fun JoinGameForm(
    lostGame: Game?,
    inviteCode: String,
    isJoining: Boolean,
    canJoin: Boolean,
    onInviteCodeChange: (String) -> Unit,
    onJoin: () -> Unit,
) {
    val keyboard = LocalSoftwareKeyboardController.current
    Column(verticalArrangement = Arrangement.spacedBy(16.dp)) {
        if (lostGame != null) {
            NoLongerInGame(lostGame)
        }
        Text(
            text = stringResource(R.string.join_a_game),
            style = MaterialTheme.typography.titleLarge,
            color = BrandGoldLight,
            modifier = Modifier.semantics { heading() },
        )
        NameTextField(
            label = stringResource(R.string.invite_code),
            value = inviteCode,
            onValueChange = onInviteCodeChange,
            keyboardOptions = KeyboardOptions(
                capitalization = KeyboardCapitalization.Characters,
                autoCorrectEnabled = false,
                keyboardType = KeyboardType.Ascii,
                imeAction = ImeAction.Done,
            ),
            keyboardActions = KeyboardActions(
                onDone = {
                    if (canJoin) {
                        keyboard?.hide()
                        onJoin()
                    }
                },
            ),
        )
        TrackerButton(
            label = stringResource(if (isJoining) R.string.joining else R.string.join_game),
            onClick = {
                keyboard?.hide()
                onJoin()
            },
            size = ButtonSize.Large,
            enabled = canJoin,
        )
    }
}

@Composable
private fun CharacterContentPreview(uiState: CharacterUiState) {
    TrackerheartTheme {
        CharacterContent(
            uiState = uiState,
            snackbarHostState = remember { SnackbarHostState() },
            onUp = {},
            onFooterClick = {},
            onNameChange = {},
            onPlayerNameChange = {},
            onHopeChange = {},
            onHitPointsChange = { _, _ -> },
            onStressChange = { _, _ -> },
            onArmorSlotsChange = { _, _ -> },
            onSave = {},
            onDelete = {},
            onInviteCodeChange = {},
            onJoin = {},
            onLeave = {},
            onGoHome = {},
        )
    }
}

private val previewCharacter = Character(
    id = "c1", name = "Marlowe Fairwind", playerName = "Sam", hope = 2, stress = 1, maxStress = 6,
    hitPoints = 3, maxHitPoints = 7, armorSlots = 0, maxArmorSlots = 3, ownerUid = "uid",
)

private val previewGame = Game(
    id = "g1", name = "The Sablewood", gameMasterName = "Rowan", fear = 5, shareCode = "ABC123", ownerUid = "gm",
)

@Preview(name = "New Character", showSystemUi = true, heightDp = 1200)
@Composable
private fun NewCharacterPreview() {
    CharacterContentPreview(CharacterUiState(isNew = true, loadState = CharacterLoadState.Loaded))
}

@Preview(name = "Character in a Game", showSystemUi = true, heightDp = 1400)
@Composable
private fun JoinedCharacterPreview() {
    CharacterContentPreview(
        CharacterUiState(
            isNew = false,
            loadState = CharacterLoadState.Loaded,
            character = previewCharacter,
            draft = previewCharacter.input.copy(hope = 4),
            savedInput = previewCharacter.input,
            membership = Membership.Joined(previewGame),
        ),
    )
}

@Preview(name = "Character joining a Game", showSystemUi = true, heightDp = 1400)
@Composable
private fun JoinGameCharacterPreview() {
    CharacterContentPreview(
        CharacterUiState(
            isNew = false,
            loadState = CharacterLoadState.Loaded,
            character = previewCharacter,
            draft = previewCharacter.input,
            savedInput = previewCharacter.input,
            membership = Membership.None,
            inviteCode = "abc 12",
        ),
    )
}

@Preview(name = "Not found", showSystemUi = true)
@Composable
private fun CharacterNotFoundPreview() {
    CharacterContentPreview(CharacterUiState(isNew = false, loadState = CharacterLoadState.NotFound))
}

@Preview(name = "Slow loading", showSystemUi = true)
@Composable
private fun CharacterSlowLoadingPreview() {
    CharacterContentPreview(
        CharacterUiState(isNew = false, loadState = CharacterLoadState.Loading, isSlowToLoad = true),
    )
}

@Preview(name = "Deleted", showSystemUi = true)
@Composable
private fun CharacterDeletedPreview() {
    CharacterContentPreview(CharacterUiState(isNew = false, loadState = CharacterLoadState.Deleted))
}

@Preview(name = "Removed from a Game", showSystemUi = true, heightDp = 1400)
@Composable
private fun RemovedCharacterPreview() {
    CharacterContentPreview(
        CharacterUiState(
            isNew = false,
            loadState = CharacterLoadState.Loaded,
            character = previewCharacter,
            draft = previewCharacter.input,
            savedInput = previewCharacter.input,
            membership = Membership.None,
            lostGame = previewGame,
        ),
    )
}
