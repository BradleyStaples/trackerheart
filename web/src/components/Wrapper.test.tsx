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

  it('ends with License & Credits and How To Play links by default', () => {
    render(<Wrapper>content</Wrapper>);

    const links = screen.getAllByRole('link');
    expect(links.at(-2)).toHaveTextContent('License & Credits');
    expect(links.at(-2)).toHaveAttribute('href', '/license');
    expect(links.at(-1)).toHaveTextContent('How To Play');
    expect(links.at(-1)).toHaveAttribute('href', '/how-to-play');
  });

  it('separates the footer links with a pipe that screen readers skip', () => {
    render(<Wrapper>content</Wrapper>);

    const footer = screen.getByRole('link', {name: 'How To Play'})
      .parentElement!.parentElement!;
    expect(footer).toHaveTextContent('License & Credits|How To Play');
    expect(screen.getByText('|')).toHaveAttribute('aria-hidden', 'true');
  });

  it('leaves out the link to the License & Credits page on that page', () => {
    render(<Wrapper footerPage='license'>content</Wrapper>);

    expect(
      screen.queryByRole('link', {name: 'License & Credits'}),
    ).not.toBeInTheDocument();
    expect(screen.getAllByRole('link').at(-1)).toHaveTextContent('How To Play');
    expect(screen.queryByText('|')).not.toBeInTheDocument();
  });

  it('leaves out the link to the How To Play page on that page', () => {
    render(<Wrapper footerPage='howToPlay'>content</Wrapper>);

    expect(
      screen.queryByRole('link', {name: 'How To Play'}),
    ).not.toBeInTheDocument();
    expect(screen.getAllByRole('link').at(-1)).toHaveTextContent(
      'License & Credits',
    );
    expect(screen.queryByText('|')).not.toBeInTheDocument();
  });

  it('adds an Account link after How To Play when asked, as on Home', () => {
    render(<Wrapper accountLink>content</Wrapper>);

    const links = screen.getAllByRole('link');
    expect(links.at(-3)).toHaveTextContent('Account');
    expect(links.at(-3)).toHaveAttribute('href', '/account');
    expect(links.at(-1)).toHaveTextContent('How To Play');
    expect(links.at(-1)!.parentElement!.parentElement).toHaveTextContent(
      'Account|License & Credits|How To Play',
    );
  });

  it('has no Account link by default', () => {
    render(<Wrapper>content</Wrapper>);

    expect(
      screen.queryByRole('link', {name: 'Account'}),
    ).not.toBeInTheDocument();
  });

  it('titles the page after its name', () => {
    render(<Wrapper title='New Game'>content</Wrapper>);

    expect(document.title).toBe('New Game | Trackerheart');
  });
});
