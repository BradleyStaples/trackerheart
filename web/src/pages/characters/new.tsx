import Character from '../../components/Character';
import RequireSignIn from '../../components/RequireSignIn';
import Wrapper from '../../components/Wrapper';

export default function NewCharacterPage() {
  return (
    <Wrapper title='New Character' subtitle='New Character'>
      <RequireSignIn>
        <Character character={undefined} />
      </RequireSignIn>
    </Wrapper>
  );
}
