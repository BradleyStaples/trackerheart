import {useState, type SyntheticEvent} from 'react';
import {useRouter} from 'next/router';
import Button from './Button';
import JoinGame from './JoinGame';
import LeaveGame from './LeaveGame';
import ResourceIconsManager from './ResourceIconsManager';
import ResourceIcons from './ResourceIcons';
import useDataStore from '../hooks/useDataStore';
import useSavedQueryFlag, {SAVED_QUERY_PARAM} from '../hooks/useSavedQueryFlag';
import useDraft from '../hooks/useDraft';
import useGameForCharacter from '../hooks/useGameForCharacter';
import useUnsavedChangesGuard from '../hooks/useUnsavedChangesGuard';
import type {Character, CharacterInput} from '../utils/types';
import {MAX_NAME_LENGTH, NOT_BLANK_PATTERN, hasChanges} from '../utils/utils';
import ConfirmDialog from './ConfirmDialog';
import ConfirmModal from './ConfirmModal';
import Toast from './Toast';
import RequiredTag from './RequiredTag';

interface Props {
  character: Character | undefined;
}

// The values the form would save.
function toCharacterInput(draft: CharacterInput): CharacterInput {
  return {
    ...draft,
    name: draft.name.trim(),
    playerName: draft.playerName.trim(),
  };
}

export default function Character({character}: Props) {
  const {draft, setDraft, update, isDirty} = useDraft<CharacterInput>(
    {
      name: character?.name ?? '',
      playerName: character?.playerName ?? '',
      hope: character?.hope ?? 0,
      hitPoints: character?.hitPoints ?? 0,
      maxHitPoints: character?.maxHitPoints ?? 0,
      stress: character?.stress ?? 0,
      maxStress: character?.maxStress ?? 0,
      armorSlots: character?.armorSlots ?? 0,
      maxArmorSlots: character?.maxArmorSlots ?? 0,
    },
    toCharacterInput,
  );
  const discardDialog = useUnsavedChangesGuard(() => isDirty);
  // undefined while loading, null when the Character isn't in a Game
  const game = useGameForCharacter(character?.id);
  const router = useRouter();
  const {saveCharacter, deleteCharacter} = useDataStore();
  const savedOnCreate = useSavedQueryFlag();
  const [saveStatus, setSaveStatus] = useState<
    'idle' | 'saving' | 'saved' | 'error'
  >(savedOnCreate ? 'saved' : 'idle');
  const [deleteStatus, setDeleteStatus] = useState<
    'idle' | 'deleting' | 'error'
  >('idle');

  const handleSubmit = async (event: SyntheticEvent<HTMLFormElement>) => {
    event.preventDefault();
    // an unchanged Character has nothing to write
    if (saveStatus === 'saving' || (character?.id && !isDirty)) return;
    const submitted = draft;
    const input = toCharacterInput(submitted);

    setSaveStatus('saving');
    try {
      const id = await saveCharacter({id: character?.id, ...input});
      if (character?.id) {
        // show the trimmed names, unless the user kept editing while saving
        setDraft((current) =>
          hasChanges(current, submitted) ? current : input,
        );
        setSaveStatus('saved');
      } else {
        // Back from the new page goes where New was opened from, not to an
        // empty form
        await router.replace(`/characters/${id}?${SAVED_QUERY_PARAM}=1`);
      }
    } catch (error) {
      console.error('Unable to save Character', {error});
      setSaveStatus('error');
    }
  };

  const handleDelete = async () => {
    if (!character?.id) return;
    setDeleteStatus('deleting');
    try {
      await deleteCharacter(character.id);
      // Back from Home shouldn't return to the deleted page
      await router.replace('/');
    } catch (error) {
      console.error('Unable to delete Character', {error});
      setDeleteStatus('error');
    }
  };

  const fieldClasses =
    'mbe-4 w-full border-2 border-teal-400 rounded-sm bg-white px-2 py-1 focus:ring-3 focus:outline-none ring-dh-gold text-dh-blue-dark';

  return (
    <>
      <form className='mx-auto w-68' onSubmit={handleSubmit}>
        <label>
          <span className='font-bold'>Character name:</span>
          <RequiredTag />
          <input
            type='text'
            name='name'
            required
            maxLength={MAX_NAME_LENGTH}
            pattern={NOT_BLANK_PATTERN}
            title='Enter a Character name.'
            autoComplete='off'
            className={fieldClasses}
            value={draft.name}
            onChange={(event) => update({name: event.target.value})}
          />
        </label>
        <label>
          <span className='font-bold'>Player name:</span>
          <RequiredTag />
          <input
            type='text'
            name='playerName'
            required
            maxLength={MAX_NAME_LENGTH}
            pattern={NOT_BLANK_PATTERN}
            title='Enter a Player name.'
            autoComplete='off'
            className={fieldClasses}
            value={draft.playerName}
            onChange={(event) => update({playerName: event.target.value})}
          />
        </label>
        <ResourceIconsManager
          attribute='hope'
          label='Hope'
          value={draft.hope}
          maxValue={6}
          maxLimit={6}
          icon='heart'
          onChange={(hope) => update({hope})}
        />
        <ResourceIconsManager
          attribute='hitPoints'
          label='Hit Points'
          value={draft.hitPoints}
          maxValue={draft.maxHitPoints}
          maxLimit={12}
          showMaxDropdown
          icon='cross'
          onChange={(hitPoints, maxHitPoints) =>
            update({hitPoints, maxHitPoints})
          }
        />
        <ResourceIconsManager
          attribute='stress'
          label='Stress'
          value={draft.stress}
          maxValue={draft.maxStress}
          maxLimit={12}
          showMaxDropdown
          icon='star'
          onChange={(stress, maxStress) => update({stress, maxStress})}
        />
        <ResourceIconsManager
          attribute='armorSlots'
          label='Armor Slots'
          value={draft.armorSlots}
          maxValue={draft.maxArmorSlots}
          maxLimit={12}
          showMaxDropdown
          icon='shield'
          onChange={(armorSlots, maxArmorSlots) =>
            update({armorSlots, maxArmorSlots})
          }
        />
        {/* four columns, so each button spans two: Delete on the left and Save on
            the right, or Save alone in the middle columns on a new form */}
        <div className='mt-8 grid grid-cols-4 gap-4'>
          {character?.id && (
            <div className='col-span-2'>
              <ConfirmModal
                buttonLabel={
                  deleteStatus === 'deleting' ? 'Deleting...' : 'Delete'
                }
                buttonSize='full'
                title='Delete Character'
                message={`Are you sure you want to delete ${character.name}? This cannot be undone.`}
                onConfirm={handleDelete}
                confirmLabel='Delete'
              />
            </div>
          )}
          <div
            className={character?.id ? 'col-span-2' : 'col-span-2 col-start-2'}
          >
            <Button
              type='submit'
              label={saveStatus === 'saving' ? 'Saving...' : 'Save'}
              variant='primary'
              size='full'
              disabled={
                saveStatus === 'saving' || (!!character?.id && !isDirty)
              }
            />
          </div>
        </div>
        <div className='text-center'>
          <Toast
            message='Character saved.'
            tone='success'
            show={saveStatus === 'saved'}
          />
          <Toast
            message='Error saving, please try again.'
            tone='error'
            show={saveStatus === 'error'}
          />
          <Toast
            message='Error deleting, please try again.'
            tone='error'
            show={deleteStatus === 'error'}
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
      <div className='border-dh-teal my-4 w-full border-t-2' />
      {game && (
        <h3 className='text-dh-teal-light mbe-4 text-center text-xl font-semibold tracking-tight'>
          This character is part of{' '}
          <span className='text-dh-gold-light font-bold'>{game.name}</span> by{' '}
          {game.gameMasterName}
        </h3>
      )}
      <div className='mx-auto w-54'>
        {game && (
          <ResourceIcons
            attribute='fear'
            label='Fear'
            value={game?.fear ?? 0}
            maxValue={12}
            maxLimit={12}
            icon='skull'
            readOnly
          />
        )}
        {game && character?.id && (
          <LeaveGame
            characterId={character.id}
            label='Leave Game'
            confirmMessage={`Leave ${game.name}?`}
            className='mx-auto mt-6 block w-32 text-center'
          />
        )}
        {game === null && character?.id && (
          <JoinGame characterId={character.id} />
        )}
      </div>
    </>
  );
}
