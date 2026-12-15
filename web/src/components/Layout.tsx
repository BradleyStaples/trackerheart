import {Geist, Roboto, TikTok_Sans} from 'next/font/google';

const geist = Geist({
  variable: '--font-copy',
  display: 'swap',
  subsets: ['latin'],
});
const tiktok = TikTok_Sans({
  variable: '--font-headings',
  display: 'swap',
  subsets: ['latin'],
  // Next.js has no metrics for TikTok Sans to size an automatic fallback font
  // with, and warns on every build unless fallbacks are given
  fallback: ['system-ui', 'arial'],
});
// only for the "Sign in with Google" button, whose branding guidelines call
// for Roboto Medium
const roboto = Roboto({
  variable: '--font-google-button',
  weight: '500',
  display: 'swap',
  subsets: ['latin'],
});

export default function Layout({children}: {children: React.ReactNode}) {
  return (
    <div
      className={`${geist.variable} ${tiktok.variable} ${roboto.variable} flex min-h-full flex-1 flex-col antialiased`}
    >
      {children}
    </div>
  );
}
