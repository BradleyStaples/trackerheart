import Game from '../../components/Game';
import Wrapper from '../../components/Wrapper';

export default function NewGamePage() {
  return (
    <Wrapper title='New Game' subtitle='New Game'>
      <Game game={undefined} />
    </Wrapper>
  );
}
