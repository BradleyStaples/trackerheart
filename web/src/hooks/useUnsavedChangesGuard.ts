import {useCallback, useEffect, useRef, useState} from 'react';
import {useRouter} from 'next/router';

// Where to go once the user discards their edits: a same-site URL from a
// clicked link, or 'history' to repeat a Back or Forward.
type Exit = string | 'history';

// Asks "Discard changes?" before leaving a page while isDirty() is true.
// Returns the props for a ConfirmDialog.
//
// The Pages Router has no way to block navigation, so each way out is caught
// separately:
// - Clicks on same-site links are caught before Next.js's Link handles them,
//   and navigate once the user discards.
// - Back and Forward have already changed the URL by the time the router hears
//   of them, so the current page is put back in history before asking.
// - Reloading, closing the tab and following links to other sites get the
//   browser's own prompt, since a page can't show its own dialog then.
export default function useUnsavedChangesGuard(isDirty: () => boolean) {
  const router = useRouter();
  const [pendingExit, setPendingExit] = useState<Exit | null>(null);
  const isDirtyRef = useRef(isDirty);
  // true once the user has chosen to discard, so leaving isn't asked again
  const isLeavingRef = useRef(false);

  useEffect(() => {
    isDirtyRef.current = isDirty;
  });

  const shouldAsk = useCallback(
    () => !isLeavingRef.current && isDirtyRef.current(),
    [],
  );

  useEffect(() => {
    const handleClick = (event: MouseEvent) => {
      if (
        event.defaultPrevented ||
        event.button !== 0 ||
        event.metaKey ||
        event.ctrlKey ||
        event.shiftKey ||
        event.altKey
      ) {
        return;
      }
      const anchor =
        event.target instanceof Element
          ? event.target.closest<HTMLAnchorElement>('a[href]')
          : null;
      if (
        !anchor ||
        (anchor.target && anchor.target !== '_self') ||
        anchor.hasAttribute('download')
      ) {
        return;
      }
      const url = new URL(anchor.href);
      if (url.origin !== window.location.origin || !shouldAsk()) return;

      // Listening on window in the capture phase runs before React's own
      // listeners, so stopping here keeps Link from navigating.
      event.preventDefault();
      event.stopPropagation();
      setPendingExit(url.pathname + url.search + url.hash);
    };

    const handleBeforeUnload = (event: BeforeUnloadEvent) => {
      if (shouldAsk()) event.preventDefault();
    };

    window.addEventListener('click', handleClick, true);
    window.addEventListener('beforeunload', handleBeforeUnload);
    return () => {
      window.removeEventListener('click', handleClick, true);
      window.removeEventListener('beforeunload', handleBeforeUnload);
    };
  }, [shouldAsk]);

  useEffect(() => {
    // The history entry for this page, kept up to date since the page can
    // replace it, for example to drop the "saved" query parameter.
    let currentState: unknown = window.history.state;
    const handleRouteChangeComplete = () => {
      currentState = window.history.state;
    };

    router.events.on('routeChangeComplete', handleRouteChangeComplete);
    router.beforePopState(() => {
      if (!shouldAsk()) return true;
      // Put this page back on top, so Cancel leaves everything as it was and
      // Discard is one step back to wherever the user was going.
      window.history.pushState(currentState, '', router.asPath);
      setPendingExit('history');
      return false;
    });
    return () => {
      router.events.off('routeChangeComplete', handleRouteChangeComplete);
      router.beforePopState(() => true);
    };
  }, [router, shouldAsk]);

  return {
    show: pendingExit !== null,
    onConfirm: () => {
      if (pendingExit === null) return;
      isLeavingRef.current = true;
      setPendingExit(null);
      if (pendingExit === 'history') {
        window.history.back();
      } else {
        void router.push(pendingExit);
      }
    },
    onCancel: () => setPendingExit(null),
  };
}
