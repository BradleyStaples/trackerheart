import Game from '../../components/Game';
import RequireSignIn from '../../components/RequireSignIn';
import Wrapper from '../../components/Wrapper';

export default function NewGamePage() {
  return (
    <Wrapper title='New Game' subtitle='New Game'>
      <RequireSignIn>
        <Game game={undefined} />
      </RequireSignIn>
    </Wrapper>
  );
}
