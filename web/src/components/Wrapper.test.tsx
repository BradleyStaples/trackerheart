import {render, screen} from '@testing-library/react';
import Wrapper from './Wrapper';

// renders the title in place, and React moves it into document.head
jest.mock('next/head', () => ({
  __esModule: true,
  default: ({children}: {children: React.ReactNode}) => <>{children}</>,
}));

describe('Wrapper', () => {
  it('shows the app title, linking Home', () => {
    render(<Wrapper>content</Wrapper>);

    const title = screen.getByRole('heading', {level: 1});
    expect(title).toHaveTextContent('Trackerheart');
    expect(screen.getByRole('link', {name: 'Trackerheart'})).toHaveAttribute(
      'href',
      '/',
    );
  });

  it('shows its content in the main landmark', () => {
    render(
      <Wrapper>
        <p>content</p>
      </Wrapper>,
    );

    expect(screen.getByRole('main')).toContainElement(
      screen.getByText('content'),
    );
  });

  it('has a Back button by default', () => {
    render(<Wrapper>content</Wrapper>);

    expect(screen.getByRole('link', {name: 'Back'})).toBeInTheDocument();
  });

  it('leaves out Back when asked, as on Home', () => {
    render(<Wrapper back={false}>content</Wrapper>);

    expect(screen.queryByRole('link', {name: 'Back'})).not.toBeInTheDocument();
  });

  it('shows a subtitle when given one', () => {
    render(<Wrapper subtitle='License & Credits'>content</Wrapper>);

    expect(screen.getByRole('heading', {level: 2})).toHaveTextContent(
      'License & Credits',
    );
  });

  it('has no subtitle otherwise', () => {
    render(<Wrapper>content</Wrapper>);

    expect(screen.queryByRole('heading', {level: 2})).not.toBeInTheDocument();
  });

  it('ends with a License & Credits link by default', () => {
    render(<Wrapper>content</Wrapper>);

    const links = screen.getAllByRole('link');
    expect(links.at(-1)).toHaveTextContent('License & Credits');
    expect(links.at(-1)).toHaveAttribute('href', '/license');
  });

  it('leaves out the License & Credits link when asked, as on that page', () => {
    render(<Wrapper license={false}>content</Wrapper>);

    expect(
      screen.queryByRole('link', {name: 'License & Credits'}),
    ).not.toBeInTheDocument();
  });

  it('titles the page after its name', () => {
    render(<Wrapper title='New Game'>content</Wrapper>);

    expect(document.title).toBe('New Game | Trackerheart');
  });
});
