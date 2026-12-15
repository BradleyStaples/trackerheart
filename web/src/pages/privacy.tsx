import Link from 'next/link';
import Wrapper from '../components/Wrapper';

// Update this whenever the policy's wording changes.
const LAST_UPDATED = 'November 12, 2026';
const CONTACT_EMAIL = 'support@trackerheart.com';

const linkClass = 'text-dh-teal-light hover:text-dh-gold-light underline';
const headingClass = 'text-dh-gold-light mbs-8 mb-2 text-lg font-semibold';

interface ExternalLinkProps {
  href: string;
  children: React.ReactNode;
}

function ExternalLink({href, children}: ExternalLinkProps) {
  return (
    <a className={linkClass} target='_blank' href={href}>
      {children}
      <span className='sr-only'> (opens in a new tab)</span>
    </a>
  );
}

export default function PrivacyPage() {
  return (
    <Wrapper title='Privacy Policy' subtitle='Privacy Policy'>
      <div>
        <p className='text-dh-teal-light mb-4'>Last updated: {LAST_UPDATED}</p>
        <p className='mb-4'>
          Trackerheart is a free app for tracking Game Master and player
          resources in Daggerheart, on the web at trackerheart.com and in the
          iOS and Android apps. This policy explains what Trackerheart stores
          about you, who can see it, and how to delete it. It covers all three
          apps, which share one account and one set of data.
        </p>

        <h3 className={headingClass}>What we store</h3>
        <p className='mb-2'>
          <strong>Your account.</strong> You sign in with Apple or Google
          through Firebase Authentication, which stores:
        </p>
        <ul className='mb-4 list-disc ps-5'>
          <li>
            your Apple or Google account ID, which links your sign-in to your
            Trackerheart account;
          </li>
          <li>
            your email address (for an Apple ID using Hide My Email, its relay
            address);
          </li>
          <li>which of Apple and Google you&apos;ve linked;</li>
          <li>
            the name and profile photo address your provider shares, if any,
            which Trackerheart never shows or uses;
          </li>
          <li>when you created your account and last signed in.</li>
        </ul>
        <p className='mb-2'>
          <strong>Your Games and Characters.</strong> Cloud Firestore stores
          what you create:
        </p>
        <ul className='mb-4 list-disc ps-5'>
          <li>each Game&apos;s name, GM name, Fear and Invite Code;</li>
          <li>
            each Character&apos;s name, player name, Hope, Hit Points, Stress
            and Armor Slots;
          </li>
          <li>which Game each Character has joined;</li>
          <li>
            your account ID, to mark them as yours, and when each was created
            and last changed.
          </li>
        </ul>
        <p className='mb-4'>
          The names are whatever you type. They don&apos;t need to be real
          names, and we suggest you don&apos;t use anything you&apos;d rather
          keep private.
        </p>
        <p className='mb-4'>
          <strong>On your device.</strong> Your browser or the app keeps you
          signed in until you sign out. The iOS and Android apps may also keep a
          copy of your Games and Characters on the device so they load quickly.
        </p>

        <h3 className={headingClass}>Who can see it</h3>
        <ul className='mb-4 list-disc ps-5'>
          <li>
            Your account details are shown only to you, on the Account screen.
            No one else using Trackerheart sees your email address.
          </li>
          <li>
            When your Character joins a Game, that Game&apos;s GM sees the
            Character&apos;s name, player name, Hope, Hit Points, Stress and
            Armor Slots, until the Character leaves or is removed from the Game.
          </li>
          <li>
            Players whose Characters join your Game see its name, GM name and
            Fear. Anyone signed in who has your Game&apos;s Invite Code can see
            the same, so share it only with your table.
          </li>
          <li>Nothing you create is public or listed for others to browse.</li>
        </ul>

        <h3 className={headingClass}>What we don&apos;t do</h3>
        <p className='mb-4'>
          Trackerheart has no ads and no analytics or tracking. We don&apos;t
          sell your data, share it with advertisers, or use it for anything but
          running the app.
        </p>

        <h3 className={headingClass}>Who processes it</h3>
        <ul className='mb-4 list-disc ps-5'>
          <li>
            <strong>Google</strong> runs Firebase Authentication and Cloud
            Firestore, which store your account and data on our behalf. See{' '}
            <ExternalLink href='https://firebase.google.com/support/privacy'>
              Privacy and Security in Firebase
            </ExternalLink>
            .
          </li>
          <li>
            <strong>Apple or Google</strong>, whichever you sign in with,
            handles that sign-in under its own privacy policy.
          </li>
          <li>
            <strong>Our web host</strong> keeps the usual request logs for the
            website, such as IP addresses, browser details and the pages
            requested, to run and secure the site.
          </li>
        </ul>

        <h3 className={headingClass}>How long we keep it</h3>
        <p className='mb-4'>
          We keep your Games and Characters until you delete them, and your
          account until you delete it. A Game or Character you delete is gone
          right away; there&apos;s no undo.
        </p>

        <h3 className={headingClass}>Deleting your account</h3>
        <p className='mb-4'>
          Sign in, open <strong>Account</strong> from Home, and choose{' '}
          <strong>Delete Account</strong>, in any of the apps or on the web at{' '}
          <Link className={linkClass} href='/account'>
            trackerheart.com/account
          </Link>
          . This deletes every Game and Character you own, removes your
          Characters from other GMs&apos; Games and other players&apos;
          Characters from your Games, revokes Trackerheart&apos;s access to your
          Apple ID if you used it, and then deletes your account. It can&apos;t
          be undone.
        </p>

        <h3 className={headingClass}>Children</h3>
        <p className='mb-4'>
          Trackerheart isn&apos;t directed at children under 13, and we
          don&apos;t knowingly collect their information.
        </p>

        <h3 className={headingClass}>Changes to this policy</h3>
        <p className='mb-4'>
          If we change this policy, we&apos;ll update it here and change the
          date at the top.
        </p>

        <h3 className={headingClass}>Contact us</h3>
        <p className='mb-4'>
          Questions, or a request about your data? Email{' '}
          <a className={linkClass} href={`mailto:${CONTACT_EMAIL}`}>
            {CONTACT_EMAIL}
          </a>
          .
        </p>
      </div>
    </Wrapper>
  );
}
