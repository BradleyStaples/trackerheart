import {act, renderHook} from '@testing-library/react';
import {useRouter, type NextRouter} from 'next/router';
import useUnsavedChangesGuard from './useUnsavedChangesGuard';

jest.mock('next/router', () => ({useRouter: jest.fn()}));

type BeforePopStateCallback = Parameters<NextRouter['beforePopState']>[0];

let router: {
  asPath: string;
  push: jest.Mock;
  beforePopState: jest.Mock;
  events: {on: jest.Mock; off: jest.Mock};
};
let dirty: boolean;
// Whether the last click got past the guard to the page's own listeners.
let reachedPage: boolean;

// Stands in for the rest of the page: notes that a click arrived and stops
// jsdom from trying to navigate, which it doesn't support.
function pageClickListener(event: MouseEvent) {
  reachedPage = true;
  event.preventDefault();
}

beforeEach(() => {
  router = {
    asPath: '/games/game1',
    push: jest.fn().mockResolvedValue(true),
    beforePopState: jest.fn(),
    events: {on: jest.fn(), off: jest.fn()},
  };
  jest.mocked(useRouter).mockReturnValue(router as unknown as NextRouter);
  dirty = true;
  reachedPage = false;
  window.addEventListener('click', pageClickListener);
});

afterEach(() => {
  window.removeEventListener('click', pageClickListener);
  document.body.innerHTML = '';
});

function renderGuard() {
  return renderHook(() => useUnsavedChangesGuard(() => dirty));
}

function link(href: string, attributes: Record<string, string> = {}) {
  const anchor = document.createElement('a');
  anchor.href = href;
  for (const [name, value] of Object.entries(attributes)) {
    anchor.setAttribute(name, value);
  }
  anchor.textContent = 'link';
  document.body.append(anchor);
  return anchor;
}

function click(element: Element, init: MouseEventInit = {}) {
  reachedPage = false;
  act(() => {
    element.dispatchEvent(
      new MouseEvent('click', {bubbles: true, cancelable: true, ...init}),
    );
  });
}

// The callback the hook most recently gave router.beforePopState.
function beforePopState(): BeforePopStateCallback {
  return router.beforePopState.mock.lastCall![0];
}

function popState() {
  let allowed = true;
  act(() => {
    allowed = beforePopState()({url: '/', as: '/', options: {shallow: false}});
  });
  return allowed;
}

describe('useUnsavedChangesGuard', () => {
  describe('same-site links', () => {
    it('asks before following a link while there are unsaved edits', () => {
      const {result} = renderGuard();

      click(link('/characters/char1?tab=x#top'));
      expect(reachedPage).toBe(false);
      expect(result.current.show).toBe(true);
      expect(router.push).not.toHaveBeenCalled();
    });

    it('follows the link on Discard, and stops asking', () => {
      const {result} = renderGuard();
      click(link('/characters/char1?tab=x#top'));

      act(() => result.current.onConfirm());
      expect(result.current.show).toBe(false);
      expect(router.push).toHaveBeenCalledWith('/characters/char1?tab=x#top');

      click(link('/license'));
      expect(reachedPage).toBe(true);
      expect(result.current.show).toBe(false);
    });

    it('stays on the page on Cancel', () => {
      const {result} = renderGuard();
      click(link('/license'));

      act(() => result.current.onCancel());
      expect(result.current.show).toBe(false);
      expect(router.push).not.toHaveBeenCalled();
    });

    it('catches clicks on elements inside a link', () => {
      const {result} = renderGuard();
      const icon = document.createElement('span');
      link('/license').append(icon);

      click(icon);
      expect(result.current.show).toBe(true);
    });

    it("doesn't ask without unsaved edits", () => {
      dirty = false;
      const {result} = renderGuard();

      click(link('/license'));
      expect(reachedPage).toBe(true);
      expect(result.current.show).toBe(false);
    });

    it('checks for unsaved edits at the time of the click', () => {
      dirty = false;
      const {result} = renderGuard();
      dirty = true;

      click(link('/license'));
      expect(result.current.show).toBe(true);
    });
  });

  describe('clicks it leaves alone', () => {
    it.each([
      ['another site', 'https://www.daggerheart.com/', {}],
      ['a new tab', '/license', {target: '_blank'}],
      ['a download', '/icons/zero.svg', {download: ''}],
    ])('a link to %s', (_, href, attributes) => {
      const {result} = renderGuard();

      click(link(href, attributes));
      expect(reachedPage).toBe(true);
      expect(result.current.show).toBe(false);
    });

    it.each([
      ['Meta', {metaKey: true}],
      ['Ctrl', {ctrlKey: true}],
      ['Shift', {shiftKey: true}],
      ['Alt', {altKey: true}],
      ['the middle button', {button: 1}],
    ])('a click with %s', (_, init) => {
      const {result} = renderGuard();

      click(link('/license'), init);
      expect(reachedPage).toBe(true);
      expect(result.current.show).toBe(false);
    });

    it('a click something else already handled', () => {
      const {result} = renderGuard();
      const event = new MouseEvent('click', {bubbles: true, cancelable: true});
      event.preventDefault();

      act(() => {
        link('/license').dispatchEvent(event);
      });
      expect(reachedPage).toBe(true);
      expect(result.current.show).toBe(false);
    });

    it('a click outside any link', () => {
      const {result} = renderGuard();
      const button = document.createElement('button');
      document.body.append(button);

      click(button);
      expect(reachedPage).toBe(true);
      expect(result.current.show).toBe(false);
    });
  });

  describe('reloading and closing the tab', () => {
    function beforeUnload() {
      const event = new Event('beforeunload', {cancelable: true});
      window.dispatchEvent(event);
      return event.defaultPrevented;
    }

    it("asks for the browser's prompt while there are unsaved edits", () => {
      renderGuard();
      expect(beforeUnload()).toBe(true);
    });

    it("doesn't without unsaved edits", () => {
      dirty = false;
      renderGuard();
      expect(beforeUnload()).toBe(false);
    });

    it('stops listening on unmount', () => {
      const {unmount} = renderGuard();
      unmount();
      expect(beforeUnload()).toBe(false);
    });
  });

  describe('Back and Forward', () => {
    let pushState: jest.SpyInstance;
    let back: jest.SpyInstance;

    beforeEach(() => {
      pushState = jest
        .spyOn(window.history, 'pushState')
        .mockImplementation(() => {});
      back = jest.spyOn(window.history, 'back').mockImplementation(() => {});
    });

    afterEach(() => {
      pushState.mockRestore();
      back.mockRestore();
    });

    it('puts the page back in history and asks while there are unsaved edits', () => {
      const {result} = renderGuard();

      expect(popState()).toBe(false);
      expect(pushState).toHaveBeenCalledWith(
        window.history.state,
        '',
        '/games/game1',
      );
      expect(result.current.show).toBe(true);
    });

    it('goes back on Discard, and stops asking', () => {
      const {result} = renderGuard();
      popState();

      act(() => result.current.onConfirm());
      expect(back).toHaveBeenCalledTimes(1);
      expect(router.push).not.toHaveBeenCalled();
      expect(popState()).toBe(true);
    });

    it('lets the router navigate without unsaved edits', () => {
      dirty = false;
      const {result} = renderGuard();

      expect(popState()).toBe(true);
      expect(pushState).not.toHaveBeenCalled();
      expect(result.current.show).toBe(false);
    });

    it('restores the history entry as it was after the last route change', () => {
      renderGuard();
      const [event, onRouteChangeComplete] = router.events.on.mock.lastCall!;
      expect(event).toBe('routeChangeComplete');

      pushState.mockRestore();
      window.history.replaceState({key: 'after replace'}, '');
      pushState = jest
        .spyOn(window.history, 'pushState')
        .mockImplementation(() => {});
      onRouteChangeComplete();

      popState();
      expect(pushState).toHaveBeenCalledWith(
        {key: 'after replace'},
        '',
        '/games/game1',
      );
    });

    it('stops listening and allows Back again on unmount', () => {
      const {unmount} = renderGuard();
      const [, onRouteChangeComplete] = router.events.on.mock.lastCall!;

      unmount();
      expect(router.events.off).toHaveBeenCalledWith(
        'routeChangeComplete',
        onRouteChangeComplete,
      );
      expect(popState()).toBe(true);
    });
  });
});
