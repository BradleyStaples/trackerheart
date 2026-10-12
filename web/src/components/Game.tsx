import {SyntheticEvent, useId, useState} from 'react';
import {useRouter} from 'next/router';
import Button from './Button';
import ResourceIconsManager from './ResourceIconsManager';
import ResourceIcons from './ResourceIcons';
import LeaveGame from './LeaveGame';
import useDataStore from '../hooks/useDataStore';
import useSavedQueryFlag, {SAVED_QUERY_PARAM} from '../hooks/useSavedQueryFlag';
import useCharactersInGame from '../hooks/useCharactersInGame';
import useDraft from '../hooks/useDraft';
import useUnsavedChangesGuard from '../hooks/useUnsavedChangesGuard';
import type {Game, GameInput} from '../utils/types';
import {MAX_NAME_LENGTH, NOT_BLANK_PATTERN, hasChanges} from '../utils/utils';
import ConfirmDialog from './ConfirmDialog';
import ConfirmModal from './ConfirmModal';
import Toast from './Toast';
import RequiredTag from './RequiredTag';

interface Props {
  game: Game | undefined;
}

// The values the form would save.
function toGameInput(draft: GameInput): GameInput {
  return {
    ...draft,
    name: draft.name.trim(),
    gameMasterName: draft.gameMasterName.trim(),
  };
}

export default function Game({game}: Props) {
  const {draft, setDraft, update, isDirty} = useDraft<GameInput>(
    {
      name: game?.name ?? '',
      gameMasterName: game?.gameMasterName ?? '',
      // a new Game starts at 0 Fear; the GM sets it once the table is ready
      fear: game?.fear ?? 0,
    },
    toGameInput,
  );
  const discardDialog = useUnsavedChangesGuard(() => isDirty);
  const characters = useCharactersInGame(game?.id);
  const shareCodeId = useId();
  const router = useRouter();
  const {saveGame, deleteGame} = useDataStore();
  const savedOnCreate = useSavedQueryFlag();
  const [saveStatus, setSaveStatus] = useState<
    'idle' | 'saving' | 'saved' | 'error'
  >(savedOnCreate ? 'saved' : 'idle');
  const [deleteStatus, setDeleteStatus] = useState<
    'idle' | 'deleting' | 'error'
  >('idle');
  const [copyStatus, setCopyStatus] = useState<'idle' | 'copied' | 'error'>(
    'idle',
  );

  const handleCopy = async () => {
    if (!game?.shareCode) return;
    try {
      await navigator.clipboard.writeText(game.shareCode);
      setCopyStatus('copied');
    } catch (error) {
      console.error('Unable to copy Invite Code', {error});
      setCopyStatus('error');
    }
  };

  const handleSubmit = async (event: SyntheticEvent<HTMLFormElement>) => {
    event.preventDefault();
    // an unchanged Game has nothing to write
    if (saveStatus === 'saving' || (game?.id && !isDirty)) return;
    const submitted = draft;
    const input = toGameInput(submitted);

    setSaveStatus('saving');
    try {
      const id = await saveGame({id: game?.id, ...input});
      if (game?.id) {
        // show the trimmed names, unless the user kept editing while saving
        setDraft((current) =>
          hasChanges(current, submitted) ? current : input,
        );
        setSaveStatus('saved');
      } else {
        // Back from the new page goes where New was opened from, not to an
        // empty form
        await router.replace(`/games/${id}?${SAVED_QUERY_PARAM}=1`);
      }
    } catch (error) {
      console.error('Unable to save Game', {error});
      setSaveStatus('error');
    }
  };

  const handleDelete = async () => {
    if (!game?.id) return;
    setDeleteStatus('deleting');
    try {
      await deleteGame(game.id);
      // Back from Home shouldn't return to the deleted page
      await router.replace('/');
    } catch (error) {
      console.error('Unable to delete Game', {error});
      setDeleteStatus('error');
    }
  };

  const fieldClasses =
    'mbe-4 w-full border-2 border-teal-400 rounded-sm bg-white px-2 py-1 focus:ring-3 focus:outline-none ring-dh-gold text-dh-blue-dark';

  return (
    <>
      <form className='mx-auto w-68' onSubmit={handleSubmit}>
        <label>
          <span className='font-bold'>Game name:</span>
          <RequiredTag />
          <input
            type='text'
            name='name'
            required
            maxLength={MAX_NAME_LENGTH}
            pattern={NOT_BLANK_PATTERN}
            title='Enter a Game name.'
            className={fieldClasses}
            value={draft.name}
            onChange={(event) => update({name: event.target.value})}
          />
        </label>
        <label>
          <span className='font-bold'>GM name:</span>
          <RequiredTag />
          <input
            type='text'
            name='gameMasterName'
            required
            maxLength={MAX_NAME_LENGTH}
            pattern={NOT_BLANK_PATTERN}
            title='Enter a GM name.'
            className={fieldClasses}
            value={draft.gameMasterName}
            onChange={(event) => update({gameMasterName: event.target.value})}
          />
        </label>
        {game?.id && (
          <div>
            <label htmlFor={shareCodeId} className='font-bold'>
              Invite Code:
            </label>
            <div className='relative'>
              <input
                id={shareCodeId}
                type='text'
                readOnly
                name='shareCode'
                className={`${fieldClasses} pe-16`}
                value={game?.shareCode.split('').join(' ') ?? ''}
              />
              {/* mbe-4 matches the input's margin so the button spans only the field */}
              <button
                type='button'
                onClick={handleCopy}
                className='ring-dh-gold absolute inset-e-0.5 top-0.5 bottom-0.5 mbe-4 cursor-pointer rounded-xs bg-linear-to-r from-teal-300 via-teal-400 to-teal-500 px-2 text-sm font-bold text-teal-900 hover:bg-linear-to-br focus:ring-3 focus:outline-none'
              >
                Copy<span className='sr-only'> Invite Code</span>
              </button>
            </div>
          </div>
        )}
        <ResourceIconsManager
          attribute='fear'
          label='Fear'
          value={draft.fear}
          maxValue={12}
          maxLimit={12}
          icon='skull'
          onChange={(fear) => update({fear})}
        />
        {/* four columns, so each button spans two: Delete on the left and Save on
            the right, or Save alone in the middle columns on a new form */}
        <div className='mt-8 grid grid-cols-4 gap-4'>
          {game?.id && (
            <div className='col-span-2'>
              <ConfirmModal
                buttonLabel={
                  deleteStatus === 'deleting' ? 'Deleting...' : 'Delete'
                }
                title='Delete Game'
                message={`Are you sure you want to delete ${game.name}? This cannot be undone.`}
                onConfirm={handleDelete}
                confirmLabel='Delete'
                buttonSize='full'
              />
            </div>
          )}
          <div className={game?.id ? 'col-span-2' : 'col-span-2 col-start-2'}>
            <Button
              type='submit'
              label={saveStatus === 'saving' ? 'Saving...' : 'Save'}
              variant='primary'
              size='full'
              disabled={saveStatus === 'saving' || (!!game?.id && !isDirty)}
            />
          </div>
        </div>
        <div className='text-center'>
          <Toast
            message='Game saved.'
            show={saveStatus === 'saved'}
            tone='success'
          />
          <Toast
            message='Error saving, please try again.'
            show={saveStatus === 'error'}
            tone='error'
          />
          <Toast
            message='Error deleting, please try again.'
            show={deleteStatus === 'error'}
            tone='error'
          />
          <Toast
            message='Invite Code copied.'
            show={copyStatus === 'copied'}
            onHide={() => setCopyStatus('idle')}
            tone='info'
          />
          <Toast
            message='Unable to copy, please try again.'
            show={copyStatus === 'error'}
            onHide={() => setCopyStatus('idle')}
            tone='error'
          />
        </div>
      </form>
      <ConfirmDialog
        title='Unsaved Changes'
        message='Discard changes?'
        confirmLabel='Discard'
        cancelLabel='Keep Editing'
        {...discardDialog}
      />
      {characters.length > 0 && (
        <>
          <div className='border-dh-teal my-4 w-full border-t-2' />
          <h3 className='mbs-2 mbe-2 text-center text-xl font-semibold tracking-tight'>
            Characters in game: {characters.length}
          </h3>
        </>
      )}
      {characters.length > 0 && (
        <ul>
          {characters.map((character, index) => {
            const liClasses =
              index === 0
                ? 'mbe-4 w-full'
                : 'mbe-4 w-full border-t-2 border-dh-teal pt-4';

            return (
              <li key={character.id} className={liClasses}>
                <h4 className='text-dh-gold-light mbe-4 text-center text-lg'>
                  <span className='pe-2 font-bold'>{character.name}</span>(
                  {character.playerName})
                </h4>
                <div className='mx-auto w-54'>
                  <ResourceIcons
                    attribute='hope'
                    label='Hope'
                    value={character?.hope ?? 0}
                    maxValue={6}
                    maxLimit={6}
                    icon='heart'
                    readOnly
                  />
                  <ResourceIcons
                    attribute='hitPoints'
                    label='Hit Points'
                    value={character?.hitPoints ?? 0}
                    maxValue={character?.maxHitPoints ?? 0}
                    maxLimit={12}
                    icon='cross'
                    readOnly
                  />
                  <ResourceIcons
                    attribute='stress'
                    label='Stress'
                    value={character?.stress ?? 0}
                    maxValue={character?.maxStress ?? 0}
                    maxLimit={12}
                    icon='star'
                    readOnly
                  />
                  <ResourceIcons
                    attribute='armorSlots'
                    label='Armor Slots'
                    value={character?.armorSlots ?? 0}
                    maxValue={character?.maxArmorSlots ?? 0}
                    maxLimit={12}
                    icon='shield'
                    readOnly
                  />
                  {game?.id && (
                    <LeaveGame
                      characterId={character.id}
                      label='Remove from Game'
                      detail={character.name}
                      confirmMessage={`Remove ${character.name} from ${game.name}?`}
                      className='mbs-2 block w-full text-center'
                    />
                  )}
                </div>
              </li>
            );
          })}
        </ul>
      )}
    </>
  );
}
