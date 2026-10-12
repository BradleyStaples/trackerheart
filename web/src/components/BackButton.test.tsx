import {fireEvent, render, screen} from '@testing-library/react';
import BackButton from './BackButton';

function setCanGoBack(canGoBack: boolean | undefined) {
  Object.defineProperty(window, 'navigation', {
    value: canGoBack === undefined ? undefined : {canGoBack},
    configurable: true,
  });
}

describe('BackButton', () => {
  let back: jest.SpyInstance;

  beforeEach(() => {
    back = jest.spyOn(window.history, 'back').mockImplementation(() => {});
  });

  afterEach(() => {
    back.mockRestore();
    setCanGoBack(undefined);
  });

  it('is a link labeled Back that leads Home', () => {
    render(<BackButton />);

    expect(screen.getByRole('link', {name: 'Back'})).toHaveAttribute(
      'href',
      '/',
    );
  });

  it("goes back in history when the previous page is this site's", () => {
    setCanGoBack(true);
    render(<BackButton />);

    const followed = fireEvent.click(screen.getByRole('link', {name: 'Back'}));
    expect(back).toHaveBeenCalledTimes(1);
    expect(followed).toBe(false);
  });

  it.each([
    ['the previous page is another site', false],
    ["the browser doesn't support the Navigation API", undefined],
  ])('goes Home when %s', (_, canGoBack) => {
    setCanGoBack(canGoBack);
    render(<BackButton />);
    const link = screen.getByRole('link', {name: 'Back'});
    // stands in for the browser following the link, which jsdom can't do
    const followLink = jest.fn((event: Event) => event.preventDefault());
    link.addEventListener('click', followLink);

    fireEvent.click(link);
    expect(back).not.toHaveBeenCalled();
    expect(followLink).toHaveBeenCalledTimes(1);
  });
});
