import classnames from 'classnames';
import type {ComponentPropsWithRef} from 'react';
import Link from 'next/link';

export type ButtonVariant =
  'primary' | 'secondary' | 'tertiary' | 'destructive';
export type ButtonSize = 'small' | 'medium' | 'large' | 'full';

interface Props extends ComponentPropsWithRef<'button'> {
  label: string;
  variant?: ButtonVariant;
  size?: ButtonSize;
  link?: string;
  // read after the label by screen readers only, to tell apart buttons that
  // share a label, such as each Character's Remove from Game
  detail?: string;
  // on a white surface, such as a dialog, where the gold focus ring is too
  // faint (1.66:1); purple is 6.94:1 against white
  onLight?: boolean;
}

export default function Button({
  label,
  variant = 'primary',
  size = 'medium',
  type = 'button',
  link,
  detail,
  onLight = false,
  className = '',
  ...rest
}: Props) {
  const classes = classnames({
    'inline-block bg-linear-to-r text-center text-sm leading-5 hover:bg-linear-to-br focus:outline-none cursor-pointer font-bold rounded-md focus:ring-3 active:ring-3 disabled:pointer-events-none disabled:opacity-50': true,
    'focus:ring-dh-gold active:ring-dh-gold': !onLight,
    'focus:ring-dh-purple active:ring-dh-purple': onLight,
    'px-2 py-1': size === 'small',
    'px-2 py-2.5': size === 'medium',
    'px-4 py-2.5': size === 'large',
    'w-full px-4 py-2.5': size === 'full',
    'text-violet-900 from-yellow-300 via-yellow-400 to-yellow-500 border border-purple-800 hover:border-purple-900 active:border-purple-900':
      variant === 'primary',
    'text-teal-900 from-teal-300 via-teal-400 to-teal-500 border border-purple-800 hover:border-purple-900 active:border-purple-900':
      variant === 'secondary',
    'text-dh-gray from-blue-600 via-blue-700 to-blue-800 border border-blue-600 hover:text-white active:text-white hover:border-blue-900 active:border-blue-900':
      variant === 'tertiary',
    'text-white from-red-500 via-red-600 to-red-700 border border-red-800 hover:border-red-900 active:border-red-900':
      variant === 'destructive',
    [className]: !!className,
  });

  if (link) {
    return (
      <Link href={link} className={classes}>
        {label}
      </Link>
    );
  }

  return (
    <button {...rest} type={type} className={classes}>
      {label}
      {detail && <span className='sr-only'> ({detail})</span>}
    </button>
  );
}
