import Image from 'next/image';
import Link from 'next/link';
import Wrapper from '../components/Wrapper';

interface ScreenshotProps {
  // the file name in public/how-to-play/, without .png
  name: string;
  alt: string;
  // the PNG's size in pixels, taken at 2x on a 390px-wide phone screen
  width?: number;
  height: number;
}

function Screenshot({name, alt, width = 780, height}: ScreenshotProps) {
  return (
    <Image
      className='border-dh-gray mb-6 h-auto w-full rounded-lg border-2 shadow-2xl'
      src={`/how-to-play/${name}.png`}
      alt={alt}
      width={width}
      height={height}
      sizes='340px'
    />
  );
}

function Heading({children}: {children: React.ReactNode}) {
  return (
    <h3 className='text-dh-gold-light pt-4 pb-2 text-2xl font-semibold'>
      {children}
    </h3>
  );
}

// a numbered step under For the GM or For players
function Step({children}: {children: React.ReactNode}) {
  return (
    <h4 className='text-dh-gold-light pt-2 pb-2 text-xl font-semibold'>
      {children}
    </h4>
  );
}

function Divider() {
  return <div className='border-dh-teal mbs-4 mbe-6 w-full border-t-2' />;
}

export default function HowToPlayPage() {
  return (
    <Wrapper title='How To Play' subtitle='How To Play' footerPage='howToPlay'>
      <div>
        <p className='mb-4'>
          Trackerheart keeps track of the resources in a game of{' '}
          <a
            className='text-dh-teal-light hover:text-dh-gold-light underline'
            target='_blank'
            href='https://www.daggerheart.com'
          >
            Daggerheart
            <span className='sr-only'> (opens in a new tab)</span>
          </a>
          , so everyone at the table can see them. The Game Master (GM) runs a
          Game and tracks its <strong>Fear</strong>. Each player brings a
          Character and tracks its <strong>Hope</strong>,{' '}
          <strong>Hit Points</strong>, <strong>Stress</strong> and{' '}
          <strong>Armor Slots</strong>.
        </p>
        <Heading>Getting started</Heading>

        <Step>1. Sign in</Step>
        <p className='mb-4'>
          On the Home page, choose <strong>Sign in with Apple</strong> or{' '}
          <strong>Sign in with Google</strong>. There&apos;s no separate
          sign-up: your first sign-in creates your Trackerheart account. Your
          Games and Characters belong to that account, so they appear wherever
          you sign in with it, on the web, iPhone or Android.
        </p>
        <Screenshot
          name='sign-in'
          alt='The Home page while signed out, saying Sign in to track your Games and Characters, with the Sign in with Apple and Sign in with Google buttons and a Privacy Policy link.'
          height={848}
        />

        <Step>2. Find your way around</Step>
        <p className='mb-4'>
          Once you&apos;re signed in, the Home page lists the Games you run as
          GM and the Characters you play. You can be a GM, a player, or both.
          The walkthrough below does both in one account: the GM Rowan runs a
          Game called Sablewood, and the player Jules joins it with a Character
          called Marlowe Fablewind.
        </p>
        <Screenshot
          name='home-empty'
          alt='The Home page, with no Games and no Characters yet, and the Add New Game and Add New Character buttons.'
          height={1140}
        />

        <Divider />
        <Heading>For the GM</Heading>

        <Step>1. Create a Game</Step>
        <p className='mb-4'>
          On the Home page, choose <strong>Add New Game</strong>. Enter a name
          for the Game and your name as GM, then choose <strong>Save</strong>.
        </p>
        <Screenshot
          name='new-game'
          alt='The New Game form, with the Game name Sablewood, the GM name Rowan, Fear at 0 and a Save button.'
          height={970}
        />

        <Step>2. Share the Invite Code</Step>
        <p className='mb-4'>
          Once it&apos;s saved, the Game shows its 6-character{' '}
          <strong>Invite Code</strong>. Choose <strong>Copy</strong> and send
          the code to your players, or read it out at the table.
        </p>
        <Screenshot
          name='game'
          alt='The Sablewood Game page, showing the Invite Code B 6 W M T G with a Copy button, Fear at 0, and the Delete and Save buttons.'
          height={1120}
        />

        <Step>3. Set Fear and watch the table</Step>
        <p className='mb-4'>
          A new Game starts at 0 Fear by default in Trackerheart. But in
          Daggerheart, the GM starts with Fear equal to the number of players,
          so set it once everyone has joined: tap a skull to set Fear to that
          number, or the slashed circle to set it to 0, then choose{' '}
          <strong>Save</strong>.
        </p>
        <p className='mb-4'>
          Every Character that joins appears under{' '}
          <strong>Characters in game</strong>, with its resources, which the
          players control. They update as soon as the player saves, so you never
          need to refresh. <strong>Remove from Game</strong> takes a Character
          out of your Game.
        </p>
        <Screenshot
          name='game-with-character'
          alt='The Sablewood Game page with Fear set to 2, and Marlowe Fablewind, played by Jules, listed under Characters in game with 2 Hope, 1 Hit Point, 2 Stress and 1 Armor Slot marked.'
          height={2130}
        />

        <Divider />
        <Heading>For players</Heading>

        <Step>1. Create a Character</Step>
        <p className='mb-4'>
          On the Home page, choose <strong>Add New Character</strong>. Enter
          your Character&apos;s name and your own name.
        </p>
        <p className='mb-4'>
          From your character sheet, pick the <strong>Max</strong> for Hit
          Points, Stress and Armor Slots; icons past the Max are grayed out.
          Then tap the icons to mark your current Hope, Hit Points, Stress and
          Armor Slots. Tapping an icon sets the value to that number, and the
          slashed circle sets it to 0. Choose <strong>Save</strong> when
          you&apos;re done.
        </p>
        <Screenshot
          name='new-character'
          alt='The New Character form for Marlowe Fablewind, played by Jules, with 2 Hope, Hit Points 1 of 6, Stress 2 of 6, Armor Slots 1 of 3, and a Save button.'
          height={1595}
        />

        <Step>2. Join the Game</Step>
        <p className='mb-4'>
          Below your saved Character, enter the Invite Code from your GM under{' '}
          <strong>Join a Game</strong> and choose <strong>Join Game</strong>.
          Capital letters and spaces don&apos;t matter.
        </p>
        <Screenshot
          name='join-game'
          alt='The Marlowe Fablewind Character page, with the Invite Code B6WMTG entered in the Join a Game form above the Join Game button.'
          height={1990}
        />

        <Step>3. Play</Step>
        <p className='mb-4'>
          Once you&apos;ve joined, your Character shows the Game it&apos;s part
          of and the GM&apos;s Fear, which updates in real time by the GM. As
          you gain Hope or take damage, tap the icons, then choose{' '}
          <strong>Save</strong> so your GM sees the changes.{' '}
          <strong>Leave Game</strong> takes your Character out of the Game.
        </p>
        <Screenshot
          name='character-in-game'
          alt='The Marlowe Fablewind Character page after saving, with 3 Hope and 3 Hit Points marked, showing that the character is part of Sablewood by Rowan, the GM’s Fear at 2, and a Leave Game button.'
          height={2110}
        />

        <Divider />
        <Heading>Good to know</Heading>
        <ul className='mb-4 list-disc ps-5'>
          <li className='mb-2'>
            Nothing changes for anyone else until you choose{' '}
            <strong>Save</strong>. On a saved Game or Character, Save stays
            grayed out until you&apos;ve changed something.
          </li>
          <li className='mb-2'>
            If you leave a page with unsaved changes, Trackerheart asks before
            discarding them.
          </li>
          <li className='mb-2'>
            A Character can be in one Game at a time. To move it to another
            Game, leave the first one, then join the next.
          </li>
          <li className='mb-2'>
            <strong>Delete</strong> removes a Game or Character for good.
            Deleting a Game also removes every Character from it.
          </li>
          <li className='mb-2'>
            The <strong>Account</strong> link at the bottom of the Home page
            shows how you&apos;re signed in. From there you can link your other
            sign-in (Apple or Google) so either one opens the same account,{' '}
            <strong>Sign Out</strong>, or <strong>Delete Account</strong>, which
            deletes your account and all your Games and Characters.
          </li>
          <li className='mb-2'>
            If Trackerheart says your email is already used with the other
            sign-in, sign in that way instead, then link this one from your
            Account.
          </li>
        </ul>
        <p className='mb-4'>
          Your Games and Characters are listed on the{' '}
          <Link
            className='text-dh-teal-light hover:text-dh-gold-light underline'
            href='/'
          >
            Home page
          </Link>
          . Choose one to open it again.
        </p>
        <Screenshot
          name='home'
          alt='The Home page listing the Game Sablewood and the Character Marlowe Fablewind.'
          height={1210}
        />
      </div>
    </Wrapper>
  );
}
