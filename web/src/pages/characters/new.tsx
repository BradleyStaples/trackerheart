import Character from '../../components/Character';
import Wrapper from '../../components/Wrapper';

export default function NewCharacterPage() {
  return (
    <Wrapper title='New Character' subtitle='New Character'>
      <Character character={undefined} />
    </Wrapper>
  );
}
