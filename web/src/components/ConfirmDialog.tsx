'use client';

import {Modal, ModalBody, ModalHeader} from 'flowbite-react';
import Button from './Button';

interface Props {
  show: boolean;
  // names the dialog for screen readers; the message is what's shown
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
  // dismissible: Escape, the close button and clicking outside all cancel
  return (
    <Modal show={show} size='md' onClose={onCancel} popup dismissible>
      {/* the Modal labels itself with this heading */}
      <ModalHeader>
        <span className='sr-only'>{title}</span>
      </ModalHeader>
      <ModalBody>
        <div className='text-center'>
          <p className='mb-5 text-lg font-normal text-gray-500'>{message}</p>
          <div className='flex justify-center gap-4'>
            <Button
              variant='destructive'
              label={confirmLabel}
              onClick={onConfirm}
              size='large'
            />
            <Button
              variant='tertiary'
              label={cancelLabel}
              onClick={onCancel}
              size='large'
            />
          </div>
        </div>
      </ModalBody>
    </Modal>
  );
}
