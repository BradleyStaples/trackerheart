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
  license?: boolean;
  children: React.ReactNode;
}

export default function Wrapper({
  title,
  subtitle,
  back = true,
  license = true,
  children,
}: Props) {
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
        {license && (
          <p className='text-dh-teal-light pt-8 text-center font-bold'>
            <Link href='/license'>License & Credits</Link>
          </p>
        )}
      </div>
    </main>
  );
}
