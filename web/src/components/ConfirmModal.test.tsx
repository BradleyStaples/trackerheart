import {render, screen, within} from '@testing-library/react';
import userEvent from '@testing-library/user-event';
import ConfirmModal from './ConfirmModal';

function renderModal() {
  const onConfirm = jest.fn();
  render(
    <ConfirmModal
      buttonLabel='Delete'
      title='Delete Character'
      message='Are you sure you want to delete Ember? This cannot be undone.'
      confirmLabel='Delete'
      cancelLabel='Keep'
      onConfirm={onConfirm}
    />,
  );
  return {onConfirm};
}

async function openDialog() {
  await userEvent.click(screen.getByRole('button', {name: 'Delete'}));
  return screen.getByRole('dialog', {name: 'Delete Character'});
}

describe('ConfirmModal', () => {
  it('shows only its button until clicked', () => {
    renderModal();

    expect(screen.getByRole('button', {name: 'Delete'})).toBeInTheDocument();
    expect(screen.queryByRole('dialog')).not.toBeInTheDocument();
  });

  it('asks for confirmation in a dialog named by its title', async () => {
    renderModal();
    const dialog = await openDialog();

    expect(
      within(dialog).getByText(
        'Are you sure you want to delete Ember? This cannot be undone.',
      ),
    ).toBeInTheDocument();
    expect(
      within(dialog).getByRole('button', {name: 'Keep'}),
    ).toBeInTheDocument();
  });

  it('closes and calls onConfirm when confirmed', async () => {
    const {onConfirm} = renderModal();
    const dialog = await openDialog();

    await userEvent.click(within(dialog).getByRole('button', {name: 'Delete'}));
    expect(onConfirm).toHaveBeenCalledTimes(1);
    expect(screen.queryByRole('dialog')).not.toBeInTheDocument();
  });

  it('closes without calling onConfirm when cancelled', async () => {
    const {onConfirm} = renderModal();
    const dialog = await openDialog();

    await userEvent.click(within(dialog).getByRole('button', {name: 'Keep'}));
    expect(onConfirm).not.toHaveBeenCalled();
    expect(screen.queryByRole('dialog')).not.toBeInTheDocument();
  });

  it('closes without calling onConfirm on Escape', async () => {
    const {onConfirm} = renderModal();
    await openDialog();

    await userEvent.keyboard('{Escape}');
    expect(onConfirm).not.toHaveBeenCalled();
    expect(screen.queryByRole('dialog')).not.toBeInTheDocument();
  });

  it('can be opened again after being dismissed', async () => {
    renderModal();
    await openDialog();
    await userEvent.keyboard('{Escape}');

    expect(await openDialog()).toBeInTheDocument();
  });
});
