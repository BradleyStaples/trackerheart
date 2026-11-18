import Head from 'next/head';
import Link from 'next/link';
import BackButton from './BackButton';

interface Props {
  // names the page in the browser tab and for screen readers on navigation;
  // Home keeps the app's default title
  title?: string;
  subtitle?: string;
  // false only on Home, which has nowhere to go back to
  back?: boolean;
  // the footer page being shown, which the footer leaves out of its links
  footerPage?: 'license' | 'howToPlay';
  // adds an Account link at the start of the footer, as on Home while signed in
  accountLink?: boolean;
  children: React.ReactNode;
}

const footerLinks = [
  {page: 'license', href: '/license', label: 'License & Credits'},
  {page: 'howToPlay', href: '/how-to-play', label: 'How To Play'},
] as const;

export default function Wrapper({
  title,
  subtitle,
  back = true,
  footerPage,
  accountLink = false,
  children,
}: Props) {
  const links = [
    ...(accountLink ? [{href: '/account', label: 'Account'}] : []),
    ...footerLinks.filter(({page}) => page !== footerPage),
  ];

  return (
    <main className='flex flex-col py-8'>
      {title && (
        <Head>
          <title>{`${title} | Trackerheart`}</title>
        </Head>
      )}
      <div className='flex flex-col gap-4'>
        <div className='border-dh-blue relative mb-2 border-b-3 pb-2'>
          <div className='relative'>
            {/* lines the button up with the start of the content column below,
                while the title and the rule under it keep the full width */}
            {back && (
              <div className='pointer-events-none absolute inset-y-0 right-0 left-0 mx-auto flex w-85 max-w-full items-center'>
                <div className='pointer-events-auto'>
                  <BackButton />
                </div>
              </div>
            )}
            <h1 className='text-dh-gold px-16 text-center text-3xl font-semibold'>
              <Link
                className='transition-colors duration-300 hover:text-white'
                href='/'
              >
                Trackerheart
              </Link>
            </h1>
          </div>
          {!!subtitle && (
            <h2 className='text-dh-teal mx-auto w-[480] max-w-full px-16 text-center text-2xl font-semibold'>
              {subtitle}
            </h2>
          )}
        </div>
        <div className='mx-auto w-85 max-w-full'>{children}</div>
        <p className='text-dh-teal-light pt-8 text-center font-bold'>
          {links.map(({href, label}, index) => (
            <span key={href}>
              {/* a screen reader would read the pipe out as "vertical bar" */}
              {index > 0 && (
                <span aria-hidden='true' className='px-2'>
                  |
                </span>
              )}
              <Link href={href}>{label}</Link>
            </span>
          ))}
        </p>
      </div>
    </main>
  );
}
