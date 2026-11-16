import {useRouter} from 'next/router';
import Character from '../../components/Character';
import Button from '../../components/Button';
import RequireSignIn from '../../components/RequireSignIn';
import Wrapper from '../../components/Wrapper';
import useAuth from '../../hooks/useAuth';
import useCharacter from '../../hooks/useCharacter';

// Loaded in the browser rather than with getServerSideProps, since security
// rules need the user's Firebase Auth sign-in, which only the browser has.
export default function CharacterPage() {
  const router = useRouter();
  const auth = useAuth();
  const id = typeof router.query.id === 'string' ? router.query.id : undefined;
  // follows the Character only once signed in, and starts over after a new
  // sign-in
  const character = useCharacter(auth.status === 'signedIn' ? id : undefined);

  return (
    <Wrapper
      title={
        character === undefined
          ? 'Character'
          : character === null
            ? 'Character not found'
            : character.name
      }
      subtitle={character ? character.name : 'Character'}
    >
      <RequireSignIn>
        {character === undefined && (
          <p role='status' className='text-center'>
            Loading...
          </p>
        )}
        {character === null && (
          <>
            <p className='mbe-4 text-center'>Character not found.</p>
            <Button label='Home' variant='secondary' link='/' size='full' />
          </>
        )}
        {character && <Character key={character.id} character={character} />}
      </RequireSignIn>
    </Wrapper>
  );
}
