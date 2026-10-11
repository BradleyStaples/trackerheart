import Tracker from '../components/Tracker';
import Wrapper from '../components/Wrapper';

export default function HomePage() {
  return (
    <Wrapper
      subtitle='An app to track GM & Player resources in Daggerheart'
      back={false}
    >
      <Tracker />
    </Wrapper>
  );
}
