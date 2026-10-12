import {act, render, screen, within} from '@testing-library/react';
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

// the visible toast; screen readers get the message from its live region
const toast = () => screen.queryByTestId('flowbite-toast');

describe('Toast', () => {
  it('shows nothing until shown', () => {
    render(<Toast message='Game saved.' show={false} />);

    expect(toast()).not.toBeInTheDocument();
    expect(screen.getByRole('status')).toBeEmptyDOMElement();
  });

  it('is announced by screen readers', () => {
    render(<Toast message='Game saved.' show />);

    expect(screen.getByRole('status')).toHaveTextContent('Game saved.');
  });

  it('announces errors as alerts', () => {
    render(<Toast message='Error saving.' show tone='error' />);

    expect(screen.getByRole('alert')).toHaveTextContent('Error saving.');
  });

  it('keeps its live region mounted, changing only its text', () => {
    const {rerender} = render(<Toast message='Game saved.' show={false} />);
    const region = screen.getByRole('status');

    rerender(<Toast message='Game saved.' show />);
    expect(screen.getByRole('status')).toBe(region);
    expect(region).toHaveTextContent('Game saved.');

    act(() => jest.advanceTimersByTime(3000));
    expect(screen.getByRole('status')).toBe(region);
    expect(region).toBeEmptyDOMElement();
  });

  it("hides the visible toast's text from screen readers, so it's read once", () => {
    render(<Toast message='Game saved.' show />);

    expect(within(toast()!).getByText('Game saved.')).toHaveAttribute(
      'aria-hidden',
      'true',
    );
    expect(toast()).not.toHaveAttribute('role');
  });

  it('stays in the same place in the viewport', () => {
    render(<Toast message='Game saved.' show />);

    expect(toast()).toHaveClass(
      'fixed',
      'top-[100px]',
      'left-1/2',
      '-translate-x-1/2',
    );
  });

  it("gives the close button an icon and focus ring that show against the toast's colors", () => {
    render(<Toast message='Game saved.' show />);

    const close = screen.getByRole('button', {name: 'Close'});
    expect(close).toHaveClass('text-gray-500', 'focus:ring-dh-purple');
    expect(close).not.toHaveClass('text-gray-400');
    expect(close).not.toHaveClass('focus:ring-gray-300');
  });

  it.each([
    ['success', 'bg-blue-200', 'text-blue-700'],
    ['error', 'bg-red-200', 'text-red-700'],
  ] as const)('is colored for %s', (tone, background, text) => {
    render(<Toast message='Game saved.' show tone={tone} />);

    expect(toast()).toHaveClass(background);
    expect(within(toast()!).getByText('Game saved.')).toHaveClass(text);
  });

  it('hides itself after 3 seconds and calls onHide', () => {
    const onHide = jest.fn();
    render(<Toast message='Game saved.' show onHide={onHide} />);

    act(() => jest.advanceTimersByTime(2999));
    expect(toast()).toBeInTheDocument();
    expect(onHide).not.toHaveBeenCalled();

    act(() => jest.advanceTimersByTime(1));
    expect(toast()).not.toBeInTheDocument();
    expect(onHide).toHaveBeenCalledTimes(1);
  });

  it('hides itself without onHide', () => {
    render(<Toast message='Game saved.' show />);

    act(() => jest.advanceTimersByTime(3000));
    expect(toast()).not.toBeInTheDocument();
  });

  it('can be dismissed early, calling onHide only once', async () => {
    const user = setupUser();
    const onHide = jest.fn();
    render(<Toast message='Game saved.' show onHide={onHide} />);

    await user.click(screen.getByRole('button', {name: 'Close'}));
    expect(toast()).not.toBeInTheDocument();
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
    expect(toast()).toBeInTheDocument();

    act(() => jest.advanceTimersByTime(3000));
    expect(toast()).not.toBeInTheDocument();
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
    expect(toast()).not.toBeInTheDocument();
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
    expect(toast()).toBeInTheDocument();

    act(() => jest.advanceTimersByTime(3000));
    expect(toast()).not.toBeInTheDocument();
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
