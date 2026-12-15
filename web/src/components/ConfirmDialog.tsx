'use client';

import {useId, useRef} from 'react';
import {Modal, ModalBody, ModalHeader} from 'flowbite-react';
import Button from './Button';

interface Props {
  show: boolean;
  // title names the dialog for screen readers; message is what's shown
  title: string;
  message: string;
  confirmLabel?: string;
  cancelLabel?: string;
  onConfirm: () => void;
  onCancel: () => void;
}

export default function ConfirmDialog({
  show,
  title,
  message,
  confirmLabel = 'Confirm',
  cancelLabel = 'Cancel',
  onConfirm,
  onCancel,
}: Props) {
  const messageId = useId();
  const cancelRef = useRef<HTMLButtonElement>(null);

  return (
    <Modal
      show={show}
      size='md'
      onClose={onCancel}
      popup
      dismissible
      aria-describedby={messageId}
      initialFocus={cancelRef}
    >
      <ModalHeader theme={{close: {base: 'text-gray-500'}}}>
        <span className='sr-only'>{title}</span>
      </ModalHeader>
      <ModalBody>
        <div className='text-center'>
          <p id={messageId} className='mb-5 text-lg font-normal text-gray-500'>
            {message}
          </p>
          <div className='flex justify-center gap-4'>
            <Button
              variant='destructive'
              label={confirmLabel}
              onClick={onConfirm}
              size='large'
              onLight
            />
            <Button
              ref={cancelRef}
              variant='tertiary'
              label={cancelLabel}
              onClick={onCancel}
              size='large'
              onLight
            />
          </div>
        </div>
      </ModalBody>
    </Modal>
  );
}
