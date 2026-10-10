import {useRef, useState, type SyntheticEvent} from 'react';
import {useRouter} from 'next/router';
import Button from './Button';
import JoinGame from './JoinGame';
import LeaveGame from './LeaveGame';
import ResourceIconsManager from './ResourceIconsManager';
import ResourceIcons from './ResourceIcons';
import useDataStore from '../hooks/useDataStore';
import useSavedQueryFlag, {SAVED_QUERY_PARAM} from '../hooks/useSavedQueryFlag';
import useGameForCharacter from '../hooks/useGameForCharacter';
import useUnsavedChangesGuard from '../hooks/useUnsavedChangesGuard';
import type {Character, CharacterInput} from '../utils/types';
import {MAX_NAME_LENGTH, NOT_BLANK_PATTERN, hasChanges} from '../utils/utils';
import ConfirmDialog from './ConfirmDialog';
import ConfirmModal from './ConfirmModal';
import Toast from './Toast';

interface Props {
  character: Character | undefined;
}

// The values the form would save.
function readCharacterInput(form: HTMLFormElement): CharacterInput {
  const formData = new FormData(form);
  // no radio is checked when a resource's value is 0
  const getNumber = (field: string) =>
    parseInt(String(formData.get(field) ?? '0'), 10) || 0;

  return {
    name: String(formData.get('name') ?? '').trim(),
    playerName: String(formData.get('playerName') ?? '').trim(),
    hope: getNumber('hope'),
    hitPoints: getNumber('hitPoints'),
    maxHitPoints: getNumber('hitPointsMaxValue'),
    stress: getNumber('stress'),
    maxStress: getNumber('stressMaxValue'),
    armorSlots: getNumber('armorSlots'),
    maxArmorSlots: getNumber('armorSlotsMaxValue'),
  };
}

export default function Character({character}: Props) {
  const formRef = useRef<HTMLFormElement>(null);
  const discardDialog = useUnsavedChangesGuard(() => {
    if (!formRef.current) return false;
    return hasChanges(readCharacterInput(formRef.current), {
      name: character?.name ?? '',
      playerName: character?.playerName ?? '',
      hope: character?.hope ?? 0,
      hitPoints: character?.hitPoints ?? 0,
      maxHitPoints: character?.maxHitPoints ?? 0,
      stress: character?.stress ?? 0,
      maxStress: character?.maxStress ?? 0,
      armorSlots: character?.armorSlots ?? 0,
      maxArmorSlots: character?.maxArmorSlots ?? 0,
    });
  });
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
    const input = readCharacterInput(event.currentTarget);

    setSaveStatus('saving');
    try {
      const id = await saveCharacter({id: character?.id, ...input});
      if (character?.id) {
        // the page follows the Character in real time, so it shows the saved
        // data
        setSaveStatus('saved');
      } else {
        await router.push(`/characters/${id}?${SAVED_QUERY_PARAM}=1`);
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
      await router.push('/');
    } catch (error) {
      console.error('Unable to delete Character', {error});
      setDeleteStatus('error');
    }
  };

  const fieldClasses =
    'mbe-4 w-full border-2 border-gray-700 rounded-sm bg-white px-2 py-1 focus:ring-3 focus:outline-none ring-dh-gold text-dh-blue';

  return (
    <>
      <form ref={formRef} className='mx-auto w-68' onSubmit={handleSubmit}>
        <label>
          <span className='font-bold'>Character name:</span>
          <input
            type='text'
            name='name'
            required
            maxLength={MAX_NAME_LENGTH}
            pattern={NOT_BLANK_PATTERN}
            title='Enter a Character name.'
            autoComplete='off'
            className={fieldClasses}
            defaultValue={character?.name ?? ''}
          />
        </label>
        <label>
          <span className='font-bold'>Player name:</span>
          <input
            type='text'
            name='playerName'
            required
            maxLength={MAX_NAME_LENGTH}
            pattern={NOT_BLANK_PATTERN}
            title='Enter a Player name.'
            autoComplete='off'
            className={fieldClasses}
            defaultValue={character?.playerName ?? ''}
          />
        </label>
        <ResourceIconsManager
          attribute='hope'
          label='Hope'
          value={character?.hope ?? 0}
          maxValue={6}
          maxLimit={6}
          icon='heart'
        />
        <ResourceIconsManager
          attribute='hitPoints'
          label='Hit Points'
          value={character?.hitPoints ?? 0}
          maxValue={character?.maxHitPoints ?? 0}
          maxLimit={12}
          showMaxDropdown
          icon='cross'
        />
        <ResourceIconsManager
          attribute='stress'
          label='Stress'
          value={character?.stress ?? 0}
          maxValue={character?.maxStress ?? 0}
          maxLimit={12}
          showMaxDropdown
          icon='star'
        />
        <ResourceIconsManager
          attribute='armorSlots'
          label='Armor Slots'
          value={character?.armorSlots ?? 0}
          maxValue={character?.maxArmorSlots ?? 0}
          maxLimit={12}
          showMaxDropdown
          icon='shield'
        />
        <div className='relative mt-8 h-12'>
          <div className='absolute left-[-24] grid w-80 grid-cols-3 gap-4'>
            <Button label='Home' variant='secondary' link='/' size='full' />
            <div>
              {character?.id && (
                <ConfirmModal
                  buttonLabel={
                    deleteStatus === 'deleting' ? 'Deleting...' : 'Delete'
                  }
                  buttonStyle={{anchorName: '--delete-button-anchor'}}
                  buttonSize='full'
                  message={`Are you sure you want to delete ${character.name}? This cannot be undone.`}
                  onConfirm={handleDelete}
                />
              )}
            </div>
            <Button
              style={{anchorName: '--save-button-anchor'}}
              type='submit'
              label={saveStatus === 'saving' ? 'Saving...' : 'Save'}
              variant='primary'
              size='full'
            />
          </div>
        </div>
        <div className='text-center'>
          <Toast
            message='Character saved.'
            tone='success'
            show={saveStatus === 'saved'}
            anchorName='--save-button-anchor'
          />
          <Toast
            message='Error saving, please try again.'
            tone='error'
            show={saveStatus === 'error'}
            anchorName='--save-button-anchor'
          />
          <Toast
            message='Error deleting, please try again.'
            tone='error'
            show={deleteStatus === 'error'}
            anchorName='--delete-button-anchor'
          />
        </div>
      </form>
      <ConfirmDialog
        message='Discard changes?'
        confirmLabel='Discard'
        {...discardDialog}
      />
      <div className='border-dh-teal my-4 w-full border-t-2' />
      {game && (
        <h3 className='text-dh-teal mbe-4 text-center text-xl font-semibold tracking-tight'>
          This character is part of{' '}
          <span className='text-dh-gold font-bold'>{game.name}</span> by{' '}
          {game.gameMasterName}
        </h3>
      )}
      <div className='mx-auto w-48'>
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
