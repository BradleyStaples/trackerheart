import {act, render, screen} from '@testing-library/react';
import userEvent from '@testing-library/user-event';
import {useState} from 'react';
import Toast from './Toast';

beforeEach(() => {
  jest.useFakeTimers();
});

afterEach(() => {
  jest.useRealTimers();
});

const setupUser = () =>
  userEvent.setup({advanceTimers: jest.advanceTimersByTime});

describe('Toast', () => {
  it('shows nothing until shown', () => {
    render(<Toast message='Game saved.' show={false} />);

    expect(screen.queryByRole('alert')).not.toBeInTheDocument();
  });

  it('is announced by screen readers', () => {
    render(<Toast message='Game saved.' show />);

    expect(screen.getByRole('alert')).toHaveTextContent('Game saved.');
  });

  it('stays in the same place in the viewport', () => {
    render(<Toast message='Game saved.' show />);

    expect(screen.getByRole('alert')).toHaveClass(
      'fixed',
      'top-[100px]',
      'left-1/2',
      '-translate-x-1/2',
    );
  });

  it.each([
    ['success', 'bg-blue-200', 'text-blue-700'],
    ['error', 'bg-red-200', 'text-red-700'],
  ] as const)('is colored for %s', (tone, background, text) => {
    render(<Toast message='Game saved.' show tone={tone} />);

    expect(screen.getByRole('alert')).toHaveClass(background);
    expect(screen.getByText('Game saved.')).toHaveClass(text);
  });

  it('hides itself after 3 seconds and calls onHide', () => {
    const onHide = jest.fn();
    render(<Toast message='Game saved.' show onHide={onHide} />);

    act(() => jest.advanceTimersByTime(2999));
    expect(screen.getByRole('alert')).toBeInTheDocument();
    expect(onHide).not.toHaveBeenCalled();

    act(() => jest.advanceTimersByTime(1));
    expect(screen.queryByRole('alert')).not.toBeInTheDocument();
    expect(onHide).toHaveBeenCalledTimes(1);
  });

  it('hides itself without onHide', () => {
    render(<Toast message='Game saved.' show />);

    act(() => jest.advanceTimersByTime(3000));
    expect(screen.queryByRole('alert')).not.toBeInTheDocument();
  });

  it('can be dismissed early, calling onHide only once', async () => {
    const user = setupUser();
    const onHide = jest.fn();
    render(<Toast message='Game saved.' show onHide={onHide} />);

    await user.click(screen.getByRole('button', {name: 'Close'}));
    expect(screen.queryByRole('alert')).not.toBeInTheDocument();
    expect(onHide).toHaveBeenCalledTimes(1);

    // the parent still passes show, but the timer was cleared on dismiss
    act(() => jest.advanceTimersByTime(3000));
    expect(onHide).toHaveBeenCalledTimes(1);
  });

  it('shows again, for 3 seconds, after being dismissed', async () => {
    const user = setupUser();
    const onHide = jest.fn();
    const {rerender} = render(
      <Toast message='Game saved.' show onHide={onHide} />,
    );
    await user.click(screen.getByRole('button', {name: 'Close'}));

    rerender(<Toast message='Game saved.' show={false} onHide={onHide} />);
    rerender(<Toast message='Game saved.' show onHide={onHide} />);
    expect(screen.getByRole('alert')).toBeInTheDocument();

    act(() => jest.advanceTimersByTime(3000));
    expect(screen.queryByRole('alert')).not.toBeInTheDocument();
    expect(onHide).toHaveBeenCalledTimes(2);
  });

  it('is dismissed once when its parent hides it from onHide', async () => {
    const user = setupUser();
    const onHide = jest.fn();
    // like the app's pages, the parent stops showing it once hidden
    function Parent() {
      const [show, setShow] = useState(true);
      return (
        <Toast
          message='Game saved.'
          show={show}
          onHide={() => {
            onHide();
            setShow(false);
          }}
        />
      );
    }
    render(<Parent />);

    await user.click(screen.getByRole('button', {name: 'Close'}));
    expect(screen.queryByRole('alert')).not.toBeInTheDocument();
    expect(onHide).toHaveBeenCalledTimes(1);

    act(() => jest.advanceTimersByTime(3000));
    expect(onHide).toHaveBeenCalledTimes(1);
  });

  it('stops its timer when hidden by its parent', () => {
    const onHide = jest.fn();
    const {rerender} = render(
      <Toast message='Game saved.' show onHide={onHide} />,
    );

    rerender(<Toast message='Game saved.' show={false} onHide={onHide} />);
    act(() => jest.advanceTimersByTime(3000));
    expect(onHide).not.toHaveBeenCalled();
  });

  it('shows again, for another 3 seconds, each time show turns true', () => {
    const {rerender} = render(<Toast message='Game saved.' show />);
    act(() => jest.advanceTimersByTime(3000));

    rerender(<Toast message='Game saved.' show={false} />);
    rerender(<Toast message='Game saved.' show />);
    expect(screen.getByRole('alert')).toBeInTheDocument();

    act(() => jest.advanceTimersByTime(3000));
    expect(screen.queryByRole('alert')).not.toBeInTheDocument();
  });

  it('calls the latest onHide', () => {
    const first = jest.fn();
    const latest = jest.fn();
    const {rerender} = render(
      <Toast message='Game saved.' show onHide={first} />,
    );

    rerender(<Toast message='Game saved.' show onHide={latest} />);
    act(() => jest.advanceTimersByTime(3000));
    expect(first).not.toHaveBeenCalled();
    expect(latest).toHaveBeenCalledTimes(1);
  });
});
