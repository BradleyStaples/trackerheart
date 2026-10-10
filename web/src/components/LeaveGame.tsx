import {useState} from 'react';
import ConfirmModal from './ConfirmModal';
import Toast from './Toast';
import useDataStore from '../hooks/useDataStore';

interface Props {
  characterId: string;
  label: string;
  confirmMessage: string;
  className?: string;
}

export default function LeaveGame({
  characterId,
  label,
  confirmMessage,
  className,
}: Props) {
  const {leaveGame} = useDataStore();
  const [status, setStatus] = useState<'idle' | 'leaving' | 'error'>('idle');
  // the Game screen shows one of these per Character, so each needs its own
  // anchor; Firestore IDs are letters and digits, valid in a CSS name
  const anchorName = `--leave-button-anchor-${characterId}`;

  const handleClick = async () => {
    setStatus('leaving');
    try {
      await leaveGame(characterId);
      // the page follows the Game in real time, so it updates without a refresh
      setStatus('idle');
    } catch (error) {
      console.error('Unable to leave Game', {error});
      setStatus('error');
    }
  };

  return (
    <div className={className}>
      <ConfirmModal
        buttonLabel={status === 'leaving' ? 'Removing...' : label}
        buttonVariant='tertiary'
        buttonSize='small'
        message={confirmMessage}
        buttonStyle={{anchorName}}
        onConfirm={handleClick}
      />
      <Toast
        message='Unable to remove this Character. Please try again.'
        show={status === 'error'}
        onHide={() => setStatus('idle')}
        anchorName={anchorName}
        tone='error'
      />
    </div>
  );
}
