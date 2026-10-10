'use client';

import {useState} from 'react';
import Button, {type ButtonSize, type ButtonVariant} from './Button';
import ConfirmDialog from './ConfirmDialog';

interface Props {
  buttonLabel: string;
  buttonClasses?: string;
  buttonVariant?: ButtonVariant;
  buttonSize?: ButtonSize;
  buttonStyle?: React.CSSProperties;
  message: string;
  onConfirm: () => void;
}

export default function ConfirmModal({
  buttonLabel,
  buttonClasses,
  buttonVariant = 'destructive',
  buttonSize = 'large',
  buttonStyle,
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
        style={buttonStyle}
      />
      <ConfirmDialog
        show={openModal}
        message={message}
        onConfirm={() => {
          setOpenModal(false);
          onConfirm();
        }}
        onCancel={() => setOpenModal(false)}
      />
    </>
  );
}
