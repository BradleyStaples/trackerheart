import {renderHook} from '@testing-library/react';
import {useRouter, type NextRouter} from 'next/router';
import useSavedQueryFlag, {SAVED_QUERY_PARAM} from './useSavedQueryFlag';

jest.mock('next/router', () => ({useRouter: jest.fn()}));

function mockRouter(query: NextRouter['query']) {
  const router = {
    pathname: '/games/[id]',
    query,
    replace: jest.fn(),
  } as unknown as NextRouter;
  jest.mocked(useRouter).mockReturnValue(router);
  return router;
}

describe('useSavedQueryFlag', () => {
  it('is true after a redirect flagged with ?saved=1', () => {
    mockRouter({id: 'game1', [SAVED_QUERY_PARAM]: '1'});

    expect(renderHook(useSavedQueryFlag).result.current).toBe(true);
  });

  it('removes the flag from the URL, keeping the rest of the query', () => {
    const router = mockRouter({id: 'game1', [SAVED_QUERY_PARAM]: '1'});

    renderHook(useSavedQueryFlag);
    expect(router.replace).toHaveBeenCalledWith(
      {pathname: '/games/[id]', query: {id: 'game1'}},
      undefined,
      {shallow: true},
    );
  });

  it('stays true once the flag is gone from the URL', () => {
    mockRouter({id: 'game1', [SAVED_QUERY_PARAM]: '1'});
    const {result, rerender} = renderHook(useSavedQueryFlag);

    mockRouter({id: 'game1'});
    rerender();
    expect(result.current).toBe(true);
  });

  it('is false without the flag, and leaves the URL alone', () => {
    const router = mockRouter({id: 'game1'});

    expect(renderHook(useSavedQueryFlag).result.current).toBe(false);
    expect(router.replace).not.toHaveBeenCalled();
  });

  it('ignores other values of the flag', () => {
    const router = mockRouter({id: 'game1', [SAVED_QUERY_PARAM]: 'true'});

    expect(renderHook(useSavedQueryFlag).result.current).toBe(false);
    expect(router.replace).not.toHaveBeenCalled();
  });
});
