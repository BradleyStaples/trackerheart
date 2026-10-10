'use client';

import {Modal, ModalBody, ModalHeader} from 'flowbite-react';
import Button from './Button';

interface Props {
  show: boolean;
  message: string;
  confirmLabel?: string;
  onConfirm: () => void;
  onCancel: () => void;
}

// Asks message with Confirm and Cancel buttons. For confirmations not started
// by a button, such as "Discard changes?" when leaving a page; ConfirmModal
// adds the button.
export default function ConfirmDialog({
  show,
  message,
  confirmLabel = 'Confirm',
  onConfirm,
  onCancel,
}: Props) {
  return (
    <Modal show={show} size='md' onClose={onCancel} popup>
      <ModalHeader />
      <ModalBody>
        <div className='text-center'>
          <h3 className='mb-5 text-lg font-normal text-gray-500'>{message}</h3>
          <div className='flex justify-center gap-4'>
            <Button
              variant='destructive'
              label={confirmLabel}
              onClick={onConfirm}
            />
            <Button variant='secondary' label='Cancel' onClick={onCancel} />
          </div>
        </div>
      </ModalBody>
    </Modal>
  );
}
