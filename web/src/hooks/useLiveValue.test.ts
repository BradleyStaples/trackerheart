import {act, renderHook} from '@testing-library/react';
import useLiveValue from './useLiveValue';

// A subscribe function that records each subscription, so tests can push
// values and errors to it and check it was unsubscribed.
function fakeSubscribe<T>() {
  const subscriptions = new Map<
    string,
    {
      onValue: (value: T) => void;
      onError: (error: Error) => void;
      unsubscribe: jest.Mock;
    }
  >();
  const subscribe = jest.fn(
    (
      id: string,
      onValue: (value: T) => void,
      onError: (error: Error) => void,
    ) => {
      const unsubscribe = jest.fn();
      subscriptions.set(id, {onValue, onError, unsubscribe});
      return unsubscribe;
    },
  );
  return {subscribe, subscriptions};
}

describe('useLiveValue', () => {
  it("doesn't subscribe without an id", () => {
    const {subscribe} = fakeSubscribe<string>();
    const {result} = renderHook(() =>
      useLiveValue(undefined, subscribe, 'Thing'),
    );

    expect(subscribe).not.toHaveBeenCalled();
    expect(result.current).toBeUndefined();
  });

  it('is undefined until the first value, then follows each value', () => {
    const {subscribe, subscriptions} = fakeSubscribe<string>();
    const {result} = renderHook(() => useLiveValue('a', subscribe, 'Thing'));

    expect(subscribe).toHaveBeenCalledTimes(1);
    expect(result.current).toBeUndefined();

    act(() => subscriptions.get('a')!.onValue('first'));
    expect(result.current).toBe('first');

    act(() => subscriptions.get('a')!.onValue('second'));
    expect(result.current).toBe('second');
  });

  it('passes null values through', () => {
    const {subscribe, subscriptions} = fakeSubscribe<string | null>();
    const {result} = renderHook(() => useLiveValue('a', subscribe, 'Thing'));

    act(() => subscriptions.get('a')!.onValue(null));
    expect(result.current).toBeNull();
  });

  it('unsubscribes on unmount', () => {
    const {subscribe, subscriptions} = fakeSubscribe<string>();
    const {unmount} = renderHook(() => useLiveValue('a', subscribe, 'Thing'));

    unmount();
    expect(subscriptions.get('a')!.unsubscribe).toHaveBeenCalledTimes(1);
  });

  it("never shows the previous id's value after the id changes", () => {
    const {subscribe, subscriptions} = fakeSubscribe<string>();
    const {result, rerender} = renderHook(
      ({id}) => useLiveValue(id, subscribe, 'Thing'),
      {initialProps: {id: 'a'}},
    );
    act(() => subscriptions.get('a')!.onValue('value of a'));

    rerender({id: 'b'});
    expect(result.current).toBeUndefined();
    expect(subscriptions.get('a')!.unsubscribe).toHaveBeenCalledTimes(1);
    expect(subscribe).toHaveBeenLastCalledWith(
      'b',
      expect.any(Function),
      expect.any(Function),
    );

    act(() => subscriptions.get('b')!.onValue('value of b'));
    expect(result.current).toBe('value of b');
  });

  it('logs errors with the description', () => {
    const consoleError = jest
      .spyOn(console, 'error')
      .mockImplementation(() => {});
    const {subscribe, subscriptions} = fakeSubscribe<string>();
    const {result} = renderHook(() => useLiveValue('a', subscribe, 'Thing'));
    const error = new Error('denied');

    act(() => subscriptions.get('a')!.onError(error));
    expect(consoleError).toHaveBeenCalledWith('Unable to follow Thing', {
      error,
    });
    expect(result.current).toBeUndefined();
    consoleError.mockRestore();
  });
});
