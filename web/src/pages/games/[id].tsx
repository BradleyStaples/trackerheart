import {useRouter} from 'next/router';
import Game from '../../components/Game';
import Button from '../../components/Button';
import RequireSignIn from '../../components/RequireSignIn';
import Wrapper from '../../components/Wrapper';
import useAuth from '../../hooks/useAuth';
import useGame from '../../hooks/useGame';

// Loaded in the browser rather than with getServerSideProps, since security
// rules need the user's Firebase Auth sign-in, which only the browser has.
export default function GamePage() {
  const router = useRouter();
  const auth = useAuth();
  const id = typeof router.query.id === 'string' ? router.query.id : undefined;
  // follows the Game only once signed in, and starts over after a new sign-in
  const game = useGame(auth.status === 'signedIn' ? id : undefined);

  return (
    <Wrapper
      title={
        game === undefined
          ? 'Game'
          : game === null
            ? 'Game not found'
            : game.name
      }
      subtitle={game ? game.name : 'Game'}
    >
      <RequireSignIn>
        {game === undefined && (
          <p role='status' className='text-center'>
            Loading...
          </p>
        )}
        {game === null && (
          <>
            <p className='mbe-4 text-center'>Game not found.</p>
            <Button label='Home' variant='secondary' link='/' size='full' />
          </>
        )}
        {game && <Game key={game.id} game={game} />}
      </RequireSignIn>
    </Wrapper>
  );
}
