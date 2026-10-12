import {render, screen} from '@testing-library/react';
import Layout from './Layout';

// next/jest replaces next/font with a mock whose fonts all have the variable
// class "variable".

describe('Layout', () => {
  it('shows its children', () => {
    render(
      <Layout>
        <p>content</p>
      </Layout>,
    );

    expect(screen.getByText('content')).toBeInTheDocument();
  });

  it('provides the font variables to everything inside it', () => {
    render(
      <Layout>
        <p>content</p>
      </Layout>,
    );

    const container = screen.getByText('content').parentElement!;
    expect(container).toHaveClass('variable', 'antialiased');
  });
});
