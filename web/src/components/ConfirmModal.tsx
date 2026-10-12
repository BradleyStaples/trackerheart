'use client';

import {useState} from 'react';
import Button, {type ButtonSize, type ButtonVariant} from './Button';
import ConfirmDialog from './ConfirmDialog';

interface Props {
  buttonLabel: string;
  buttonClasses?: string;
  buttonVariant?: ButtonVariant;
  buttonSize?: ButtonSize;
  confirmLabel?: string;
  cancelLabel?: string;
  title: string;
  message: string;
  onConfirm: () => void;
}

export default function ConfirmModal({
  buttonLabel,
  buttonClasses,
  buttonVariant = 'destructive',
  buttonSize = 'large',
  confirmLabel,
  cancelLabel,
  title,
  message,
  onConfirm,
}: Props) {
  const [openModal, setOpenModal] = useState(false);

  return (
    <>
      <Button
        variant={buttonVariant}
        size={buttonSize}
        label={buttonLabel}
        onClick={() => setOpenModal(true)}
        className={buttonClasses}
      />
      <ConfirmDialog
        show={openModal}
        title={title}
        message={message}
        onConfirm={() => {
          setOpenModal(false);
          onConfirm();
        }}
        confirmLabel={confirmLabel}
        cancelLabel={cancelLabel}
        onCancel={() => setOpenModal(false)}
      />
    </>
  );
}
