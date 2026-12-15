import '@testing-library/jest-dom';

// jsdom has no IntersectionObserver, so next/link falls back to a
// requestIdleCallback timer that marks each Link visible, for prefetching.
// When that timer fires while a test is awaiting outside act(), React warns
// about an update not wrapped in act(), depending on timing. An observer that
// never reports keeps Links from updating; tests don't prefetch anyway.
// next/link checks for IntersectionObserver when it loads, which is after
// this file runs.
class IdleIntersectionObserver implements IntersectionObserver {
  readonly root = null;
  readonly rootMargin = '0px';
  readonly scrollMargin = '0px';
  readonly thresholds = [0];
  observe() {}
  unobserve() {}
  disconnect() {}
  takeRecords(): IntersectionObserverEntry[] {
    return [];
  }
}

globalThis.IntersectionObserver = IdleIntersectionObserver;
