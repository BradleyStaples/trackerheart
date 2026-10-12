import {render, screen} from '@testing-library/react';
import type {AppProps} from 'next/app';
import App from '../../src/pages/_app';

// _document.tsx isn't tested: its Html, Main and NextScript only render inside
// Next.js's own document rendering.

function Page({greeting}: {greeting: string}) {
  return <p>{greeting}</p>;
}

describe('App', () => {
  it('renders the page with its props, inside the Layout', () => {
    render(
      <App
        {...({
          Component: Page,
          pageProps: {greeting: 'Hello'},
        } as unknown as AppProps)}
      />,
    );

    const page = screen.getByText('Hello');
    // Layout's wrapper, which carries the font variables
    expect(page.parentElement).toHaveClass('variable');
  });
});
