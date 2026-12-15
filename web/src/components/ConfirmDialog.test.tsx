import {
  fireEvent,
  render,
  screen,
  waitFor,
  within,
} from '@testing-library/react';
import userEvent from '@testing-library/user-event';
import ConfirmDialog from './ConfirmDialog';

function renderDialog(props: Partial<Parameters<typeof ConfirmDialog>[0]>) {
  const onConfirm = jest.fn();
  const onCancel = jest.fn();
  render(
    <ConfirmDialog
      show
      title='Leave Game'
      message='Leave The Sunken Keep?'
      onConfirm={onConfirm}
      onCancel={onCancel}
      {...props}
    />,
  );
  return {onConfirm, onCancel};
}

describe('ConfirmDialog', () => {
  it('is hidden until shown', () => {
    renderDialog({show: false});

    expect(screen.queryByRole('dialog')).not.toBeInTheDocument();
    expect(
      screen.queryByText('Leave The Sunken Keep?'),
    ).not.toBeInTheDocument();
  });

  it('is named by its title, for screen readers only', () => {
    renderDialog({});

    const dialog = screen.getByRole('dialog', {name: 'Leave Game'});
    expect(within(dialog).getByText('Leave Game')).toHaveClass('sr-only');
  });

  it('is described by its message, so screen readers read the question', () => {
    renderDialog({});

    expect(screen.getByRole('dialog')).toHaveAccessibleDescription(
      'Leave The Sunken Keep?',
    );
  });

  it('starts with focus on Cancel, so a stray Enter cancels', async () => {
    renderDialog({cancelLabel: 'Stay'});

    await waitFor(() =>
      expect(screen.getByRole('button', {name: 'Stay'})).toHaveFocus(),
    );
  });

  it('asks the message with Confirm and Cancel by default', () => {
    renderDialog({});
    const dialog = screen.getByRole('dialog');

    expect(within(dialog).getByText('Leave The Sunken Keep?')).toBeVisible();
    expect(
      within(dialog).getByRole('button', {name: 'Confirm'}),
    ).toBeInTheDocument();
    expect(
      within(dialog).getByRole('button', {name: 'Cancel'}),
    ).toBeInTheDocument();
  });

  it('uses the given button labels', () => {
    renderDialog({confirmLabel: 'Leave', cancelLabel: 'Stay'});
    const dialog = screen.getByRole('dialog');

    expect(
      within(dialog).getByRole('button', {name: 'Leave'}),
    ).toBeInTheDocument();
    expect(
      within(dialog).getByRole('button', {name: 'Stay'}),
    ).toBeInTheDocument();
  });

  it('confirms', async () => {
    const {onConfirm, onCancel} = renderDialog({});

    await userEvent.click(screen.getByRole('button', {name: 'Confirm'}));
    expect(onConfirm).toHaveBeenCalledTimes(1);
    expect(onCancel).not.toHaveBeenCalled();
  });

  it('has a close button dark enough to see on white', () => {
    renderDialog({});

    const close = screen.getByRole('button', {name: 'Close'});
    expect(close).toHaveClass('text-gray-500');
    expect(close).not.toHaveClass('text-gray-400');
  });

  describe('cancels', () => {
    it('with the Cancel button', async () => {
      const {onConfirm, onCancel} = renderDialog({});

      await userEvent.click(screen.getByRole('button', {name: 'Cancel'}));
      expect(onCancel).toHaveBeenCalledTimes(1);
      expect(onConfirm).not.toHaveBeenCalled();
    });

    it('with the close button', async () => {
      const {onConfirm, onCancel} = renderDialog({});

      await userEvent.click(screen.getByRole('button', {name: 'Close'}));
      expect(onCancel).toHaveBeenCalledTimes(1);
      expect(onConfirm).not.toHaveBeenCalled();
    });

    it('with Escape', async () => {
      const {onConfirm, onCancel} = renderDialog({});

      await userEvent.keyboard('{Escape}');
      expect(onCancel).toHaveBeenCalledTimes(1);
      expect(onConfirm).not.toHaveBeenCalled();
    });

    it('with a click outside the dialog', () => {
      const {onConfirm, onCancel} = renderDialog({});

      // the dialog closes on mousedown outside it, before the click finishes
      fireEvent.mouseDown(screen.getByTestId('modal-overlay'));
      expect(onCancel).toHaveBeenCalledTimes(1);
      expect(onConfirm).not.toHaveBeenCalled();
    });
  });

  it("doesn't cancel on a click inside the dialog", async () => {
    const {onCancel} = renderDialog({});

    await userEvent.click(screen.getByText('Leave The Sunken Keep?'));
    expect(onCancel).not.toHaveBeenCalled();
  });
});
