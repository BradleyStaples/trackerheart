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
        buttonLabel={status === 'leaving' ? 'Leaving...' : label}
        buttonVariant='tertiary'
        buttonSize='small'
        title={label}
        message={confirmMessage}
        onConfirm={handleClick}
        confirmLabel='Leave'
        cancelLabel='Stay'
      />
      <Toast
        message='Unable to leave Game. Please try again.'
        show={status === 'error'}
        onHide={() => setStatus('idle')}
        tone='error'
      />
    </div>
  );
}
