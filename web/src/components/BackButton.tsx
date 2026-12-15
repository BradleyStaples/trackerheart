import type {MouseEvent} from 'react';
import Link from 'next/link';

export default function BackButton() {
  const handleClick = (event: MouseEvent<HTMLAnchorElement>) => {
    // Navigation API lists only this site's history entries, so
    // canGoBack is false when the previous page is another site or there is
    // none. Browsers without it go Home.
    if (window.navigation?.canGoBack) {
      event.preventDefault();
      window.history.back();
    }
  };

  return (
    <Link
      href='/'
      onClick={handleClick}
      aria-label='Back'
      className='ring-dh-gold text-dh-teal-light hover:text-dh-purple flex h-10 w-10 items-center justify-center rounded-full bg-white/20 transition-colors duration-300 hover:bg-white/70 focus:ring-3 focus:outline-none'
    >
      <svg
        viewBox='0 0 24 24'
        fill='none'
        stroke='currentColor'
        strokeWidth={3.5}
        strokeLinecap='round'
        strokeLinejoin='round'
        aria-hidden='true'
        className='h-5 w-5'
      >
        <path d='M15 18l-6-6 6-6' />
      </svg>
    </Link>
  );
}
