package com.trackerheart.ui.game

import android.content.ClipData
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.ClipEntry
import androidx.compose.ui.platform.LocalClipboard
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.trackerheart.R
import com.trackerheart.data.ShareCode
import com.trackerheart.model.Character
import com.trackerheart.model.Game
import com.trackerheart.ui.components.ButtonSize
import com.trackerheart.ui.components.ButtonVariant
import com.trackerheart.ui.components.ConfirmButton
import com.trackerheart.ui.components.ConfirmDialog
import com.trackerheart.ui.components.NameTextField
import com.trackerheart.ui.components.Resource
import com.trackerheart.ui.components.ResourceEditor
import com.trackerheart.ui.components.ResourceIconsRow
import com.trackerheart.ui.components.StatusMessage
import com.trackerheart.ui.components.TrackerButton
import com.trackerheart.ui.components.TrackerScaffold
import com.trackerheart.ui.components.showStatus
import com.trackerheart.ui.theme.BrandBlueDark
import com.trackerheart.ui.theme.BrandGoldLight
import com.trackerheart.ui.theme.BrandGray
import com.trackerheart.ui.theme.BrandTeal
import com.trackerheart.ui.theme.TrackerHeartTheme
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch

/** Where the user was going when asked "Discard changes?". */
private enum class PendingExit { Back, License }

/**
 * The New Game and Game screens, which share one form. Ported from
 * web/src/pages/games/new.tsx, [id].tsx and components/Game.tsx.
 *
 * With unsaved edits, leaving by Back, the Up arrow or the License & Credits
 * link asks "Discard changes?" first.
 *
 * @param onBack leaves the screen, for Back and the Up arrow.
 * @param onCreated opens a new Game's screen in place of New Game.
 * @param onGoHome returns Home, removing this screen from the back stack.
 */
@Composable
fun GameScreen(
    onBack: () -> Unit,
    onLicenseClick: () -> Unit,
    onCreated: (gameId: String) -> Unit,
    onGoHome: () -> Unit,
    viewModel: GameViewModel = viewModel(factory = GameViewModel.Factory),
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val snackbarHostState = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()
    val resources = LocalResources.current
    val clipboard = LocalClipboard.current
    var pendingExit by rememberSaveable { mutableStateOf<PendingExit?>(null) }

    val currentOnCreated by rememberUpdatedState(onCreated)
    val currentOnGoHome by rememberUpdatedState(onGoHome)

    fun showStatus(status: StatusMessage) {
        scope.launch { snackbarHostState.showStatus(status) }
    }

    LaunchedEffect(viewModel) {
        viewModel.events.collect { event ->
            when (event) {
                is GameEvent.Created -> currentOnCreated(event.gameId)
                GameEvent.Deleted -> currentOnGoHome()
                is GameEvent.Status -> showStatus(StatusMessage(resources.getString(event.text), event.tone))
            }
        }
    }

    fun leave(exit: PendingExit) {
        if (uiState.hasUnsavedChanges) {
            pendingExit = exit
        } else {
            exit.go(onBack, onLicenseClick)
        }
    }

    BackHandler(enabled = uiState.hasUnsavedChanges) { pendingExit = PendingExit.Back }

    GameContent(
        uiState = uiState,
        snackbarHostState = snackbarHostState,
        onUp = { leave(PendingExit.Back) },
        onLicenseClick = { leave(PendingExit.License) },
        onNameChange = viewModel::updateName,
        onGameMasterNameChange = viewModel::updateGameMasterName,
        onFearChange = viewModel::updateFear,
        onCopyInviteCode = { shareCode ->
            scope.launch {
                val copied = try {
                    clipboard.setClipEntry(
                        ClipEntry(ClipData.newPlainText(resources.getString(R.string.invite_code), shareCode)),
                    )
                    true
                } catch (e: CancellationException) {
                    throw e
                } catch (_: Exception) {
                    false
                }
                snackbarHostState.showStatus(
                    if (copied) {
                        StatusMessage.info(resources.getString(R.string.invite_code_copied))
                    } else {
                        StatusMessage.error(resources.getString(R.string.copy_failed))
                    },
                )
            }
        },
        onSave = viewModel::save,
        onDelete = viewModel::delete,
        onRemoveCharacter = viewModel::removeCharacter,
        onGoHome = onGoHome,
    )

    pendingExit?.let { exit ->
        ConfirmDialog(
            message = stringResource(R.string.discard_changes),
            onConfirm = {
                pendingExit = null
                exit.go(onBack, onLicenseClick)
            },
            onDismiss = { pendingExit = null },
            confirmLabel = stringResource(R.string.discard),
            cancelLabel = stringResource(R.string.keep_editing),
        )
    }
}

private fun PendingExit.go(onBack: () -> Unit, onLicenseClick: () -> Unit) = when (this) {
    PendingExit.Back -> onBack()
    PendingExit.License -> onLicenseClick()
}

/** The screen's layout, separate from the ViewModel so it can be previewed. */
@Composable
private fun GameContent(
    uiState: GameUiState,
    snackbarHostState: SnackbarHostState,
    onUp: () -> Unit,
    onLicenseClick: () -> Unit,
    onNameChange: (String) -> Unit,
    onGameMasterNameChange: (String) -> Unit,
    onFearChange: (Int) -> Unit,
    onCopyInviteCode: (shareCode: String) -> Unit,
    onSave: () -> Unit,
    onDelete: () -> Unit,
    onRemoveCharacter: (characterId: String) -> Unit,
    onGoHome: () -> Unit,
) {
    val game = uiState.game
    TrackerScaffold(
        subtitle = when {
            game != null -> game.name
            uiState.isNew -> stringResource(R.string.new_game)
            else -> stringResource(R.string.game)
        },
        onUp = onUp,
        onLicenseClick = onLicenseClick,
        snackbarHostState = snackbarHostState,
    ) {
        when (uiState.loadState) {
            GameLoadState.Loading -> CenteredText(stringResource(R.string.loading))
            GameLoadState.NotFound -> Unavailable(stringResource(R.string.game_not_found), onGoHome)
            GameLoadState.Failed -> Unavailable(stringResource(R.string.game_load_failed), onGoHome)
            GameLoadState.Loaded -> {
                GameForm(
                    uiState = uiState,
                    onNameChange = onNameChange,
                    onGameMasterNameChange = onGameMasterNameChange,
                    onFearChange = onFearChange,
                    onCopyInviteCode = onCopyInviteCode,
                    onSave = onSave,
                    onDelete = onDelete,
                )
                if (game != null && !uiState.characters.isNullOrEmpty()) {
                    CharactersInGame(
                        game = game,
                        characters = uiState.characters,
                        removingCharacterIds = uiState.removingCharacterIds,
                        onRemove = onRemoveCharacter,
                    )
                }
            }
        }
    }
}

@Composable
private fun CenteredText(text: String) {
    Text(text, textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth())
}

/** Shown when there's no Game to edit, with a way Home. */
@Composable
private fun Unavailable(message: String, onGoHome: () -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(16.dp)) {
        CenteredText(message)
        TrackerButton(
            label = stringResource(R.string.home),
            onClick = onGoHome,
            variant = ButtonVariant.Secondary,
            size = ButtonSize.Full,
        )
    }
}

@Composable
private fun GameForm(
    uiState: GameUiState,
    onNameChange: (String) -> Unit,
    onGameMasterNameChange: (String) -> Unit,
    onFearChange: (Int) -> Unit,
    onCopyInviteCode: (shareCode: String) -> Unit,
    onSave: () -> Unit,
    onDelete: () -> Unit,
) {
    val game = uiState.game
    Column(verticalArrangement = Arrangement.spacedBy(16.dp)) {
        NameTextField(stringResource(R.string.game_name), uiState.draft.name, onNameChange)
        NameTextField(stringResource(R.string.gm_name), uiState.draft.gameMasterName, onGameMasterNameChange)
        if (game != null) {
            InviteCodeField(game.shareCode, onCopy = { onCopyInviteCode(game.shareCode) })
        }
        ResourceEditor(Resource.Fear, uiState.draft.fear, onFearChange)
        ActionButtons(
            game = game,
            isSaving = uiState.isSaving,
            isDeleting = uiState.isDeleting,
            canSave = uiState.canSave,
            onSave = onSave,
            onDelete = onDelete,
            modifier = Modifier.padding(top = 16.dp),
        )
    }
}

/**
 * The read-only Invite Code with spaces between its characters, in the form's
 * field style, and a Copy button that copies it without them.
 */
@Composable
private fun InviteCodeField(shareCode: String, onCopy: () -> Unit) {
    val label = stringResource(R.string.invite_code)
    val formatted = ShareCode.formatted(shareCode)
    val shape = RoundedCornerShape(4.dp)

    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Text(
            text = "$label:",
            style = MaterialTheme.typography.labelLarge.copy(fontSize = 15.sp),
            color = BrandGray,
            modifier = Modifier.clearAndSetSemantics {},
        )
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier
                // Matches NameTextField's room for its focus ring.
                .padding(3.dp)
                .fillMaxWidth()
                .background(Color.White, shape)
                .border(2.dp, FieldBorder, shape)
                .padding(start = 8.dp, end = 2.dp),
        ) {
            Text(
                text = formatted,
                style = MaterialTheme.typography.bodyLarge,
                color = BrandBlueDark,
                maxLines = 1,
                modifier = Modifier
                    .weight(1f)
                    .clearAndSetSemantics { contentDescription = "$label: $formatted" },
            )
            TrackerButton(
                label = stringResource(R.string.copy),
                onClick = onCopy,
                variant = ButtonVariant.Secondary,
                size = ButtonSize.Small,
                detail = label,
            )
        }
    }
}

/**
 * Delete and Save side by side and equally wide, or, for a new Game, Save
 * alone at the same width in the middle (the web's four-column grid).
 */
@Composable
private fun ActionButtons(
    game: Game?,
    isSaving: Boolean,
    isDeleting: Boolean,
    canSave: Boolean,
    onSave: () -> Unit,
    onDelete: () -> Unit,
    modifier: Modifier = Modifier,
) {
    BoxWithConstraints(modifier.fillMaxWidth()) {
        val buttonWidth = (maxWidth - ActionSpacing) / 2
        Row(
            horizontalArrangement = Arrangement.spacedBy(ActionSpacing, Alignment.CenterHorizontally),
            modifier = Modifier.fillMaxWidth(),
        ) {
            if (game != null) {
                ConfirmButton(
                    label = stringResource(if (isDeleting) R.string.deleting else R.string.delete),
                    message = stringResource(R.string.delete_game_message, game.name),
                    onConfirm = onDelete,
                    size = ButtonSize.Full,
                    enabled = !isDeleting && !isSaving,
                    confirmLabel = stringResource(R.string.delete),
                    modifier = Modifier.width(buttonWidth),
                )
            }
            TrackerButton(
                label = stringResource(if (isSaving) R.string.saving else R.string.save),
                onClick = onSave,
                size = ButtonSize.Full,
                enabled = canSave,
                modifier = Modifier.width(buttonWidth),
            )
        }
    }
}

/** The Characters in the Game, each with its resources read-only and a Remove from Game button. */
@Composable
private fun CharactersInGame(
    game: Game,
    characters: List<Character>,
    removingCharacterIds: Set<String>,
    onRemove: (characterId: String) -> Unit,
) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        HorizontalDivider(thickness = 2.dp, color = BrandTeal, modifier = Modifier.padding(vertical = 16.dp))
        Text(
            text = stringResource(R.string.characters_in_game, characters.size),
            style = MaterialTheme.typography.titleLarge,
            color = BrandGoldLight,
            textAlign = TextAlign.Center,
            modifier = Modifier
                .fillMaxWidth()
                .padding(bottom = 16.dp)
                .semantics { heading() },
        )
        characters.forEachIndexed { index, character ->
            if (index > 0) {
                HorizontalDivider(thickness = 2.dp, color = BrandTeal, modifier = Modifier.padding(vertical = 16.dp))
            }
            CharacterCard(
                game = game,
                character = character,
                isRemoving = character.id in removingCharacterIds,
                onRemove = { onRemove(character.id) },
            )
        }
    }
}

@Composable
private fun CharacterCard(game: Game, character: Character, isRemoving: Boolean, onRemove: () -> Unit) {
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(12.dp),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Text(
            text = buildAnnotatedString {
                withStyle(SpanStyle(fontWeight = FontWeight.Bold)) { append(character.name) }
                append(" (${character.playerName})")
            },
            style = MaterialTheme.typography.bodyLarge.copy(fontSize = 18.sp),
            color = BrandGoldLight,
            textAlign = TextAlign.Center,
            modifier = Modifier.semantics { heading() },
        )
        Column(verticalArrangement = Arrangement.spacedBy(16.dp)) {
            ResourceIconsRow(Resource.Hope, character.hope, Resource.Hope.slots)
            ResourceIconsRow(Resource.HitPoints, character.hitPoints, character.maxHitPoints)
            ResourceIconsRow(Resource.Stress, character.stress, character.maxStress)
            ResourceIconsRow(Resource.ArmorSlots, character.armorSlots, character.maxArmorSlots)
        }
        ConfirmButton(
            label = stringResource(if (isRemoving) R.string.removing else R.string.remove_from_game),
            message = stringResource(R.string.remove_from_game_message, character.name, game.name),
            onConfirm = onRemove,
            variant = ButtonVariant.Tertiary,
            size = ButtonSize.Small,
            enabled = !isRemoving,
            // Each Character has one of these buttons, so TalkBack adds the name.
            detail = character.name,
            confirmLabel = stringResource(R.string.leave),
            cancelLabel = stringResource(R.string.stay),
        )
    }
}

private val ActionSpacing = 16.dp

// Tailwind's teal-400, the web's field border, as in NameTextField.
private val FieldBorder = Color(0xFF00D5BE)

@Composable
private fun GameContentPreview(uiState: GameUiState) {
    TrackerHeartTheme {
        GameContent(
            uiState = uiState,
            snackbarHostState = remember { SnackbarHostState() },
            onUp = {},
            onLicenseClick = {},
            onNameChange = {},
            onGameMasterNameChange = {},
            onFearChange = {},
            onCopyInviteCode = {},
            onSave = {},
            onDelete = {},
            onRemoveCharacter = {},
            onGoHome = {},
        )
    }
}

private val previewGame = Game(
    id = "g1", name = "The Sablewood", gameMasterName = "Rowan", fear = 3, shareCode = "ABC123", ownerUid = "uid",
)

private fun previewCharacter(id: String, name: String, playerName: String) = Character(
    id = id, name = name, playerName = playerName, hope = 2, stress = 1, maxStress = 6,
    hitPoints = 3, maxHitPoints = 7, armorSlots = 0, maxArmorSlots = 3, ownerUid = "other",
)

@Preview(name = "New Game", showSystemUi = true)
@Composable
private fun NewGamePreview() {
    GameContentPreview(GameUiState(isNew = true, loadState = GameLoadState.Loaded))
}

@Preview(name = "Game with Characters", showSystemUi = true, heightDp = 1600)
@Composable
private fun GamePreview() {
    GameContentPreview(
        GameUiState(
            isNew = false,
            loadState = GameLoadState.Loaded,
            game = previewGame,
            draft = previewGame.input.copy(fear = 5),
            savedInput = previewGame.input,
            characters = listOf(
                previewCharacter("c1", "Marlowe Fairwind", "Sam"),
                previewCharacter("c2", "Ash", "Jo"),
            ),
            removingCharacterIds = setOf("c2"),
        ),
    )
}

@Preview(name = "Not found", showSystemUi = true)
@Composable
private fun GameNotFoundPreview() {
    GameContentPreview(GameUiState(isNew = false, loadState = GameLoadState.NotFound))
}
