import {render, screen, within} from '@testing-library/react';
import userEvent from '@testing-library/user-event';
import useDataStore from '../hooks/useDataStore';
import LeaveGame from './LeaveGame';

jest.mock('../hooks/useDataStore', () => ({
  __esModule: true,
  default: jest.fn(),
}));

let leaveGame: jest.Mock;

beforeEach(() => {
  leaveGame = jest.fn();
  jest
    .mocked(useDataStore)
    .mockReturnValue({leaveGame} as unknown as ReturnType<typeof useDataStore>);
});

function renderLeaveGame() {
  return render(
    <LeaveGame
      characterId='char1'
      label='Leave Game'
      confirmMessage='Leave The Sunken Keep?'
      className='mt-6'
    />,
  );
}

async function openDialog() {
  await userEvent.click(screen.getByRole('button', {name: 'Leave Game'}));
  return screen.getByRole('dialog', {name: 'Leave Game'});
}

describe('LeaveGame', () => {
  it('shows its button, with the given classes around it', () => {
    const {container} = renderLeaveGame();

    expect(
      screen.getByRole('button', {name: 'Leave Game'}),
    ).toBeInTheDocument();
    expect(container.firstChild).toHaveClass('mt-6');
  });

  it('asks before leaving, with Leave and Stay', async () => {
    renderLeaveGame();
    const dialog = await openDialog();

    expect(
      within(dialog).getByText('Leave The Sunken Keep?'),
    ).toBeInTheDocument();
    expect(
      within(dialog).getByRole('button', {name: 'Leave'}),
    ).toBeInTheDocument();
    expect(
      within(dialog).getByRole('button', {name: 'Stay'}),
    ).toBeInTheDocument();
  });

  it('leaves the Game once confirmed', async () => {
    leaveGame.mockResolvedValue(undefined);
    renderLeaveGame();
    const dialog = await openDialog();

    await userEvent.click(within(dialog).getByRole('button', {name: 'Leave'}));
    expect(leaveGame).toHaveBeenCalledWith('char1');
    expect(
      await screen.findByRole('button', {name: 'Leave Game'}),
    ).toBeInTheDocument();
  });

  it('shows that it is leaving', async () => {
    leaveGame.mockReturnValue(new Promise(() => {}));
    renderLeaveGame();
    const dialog = await openDialog();

    await userEvent.click(within(dialog).getByRole('button', {name: 'Leave'}));
    expect(
      screen.getByRole('button', {name: 'Leaving...'}),
    ).toBeInTheDocument();
  });

  it('stays in the Game when cancelled', async () => {
    renderLeaveGame();
    const dialog = await openDialog();

    await userEvent.click(within(dialog).getByRole('button', {name: 'Stay'}));
    expect(leaveGame).not.toHaveBeenCalled();
  });

  it('reports errors and allows another try', async () => {
    const consoleError = jest
      .spyOn(console, 'error')
      .mockImplementation(() => {});
    leaveGame.mockRejectedValue(new Error('offline'));
    renderLeaveGame();
    const dialog = await openDialog();

    await userEvent.click(within(dialog).getByRole('button', {name: 'Leave'}));
    expect(await screen.findByRole('alert')).toHaveTextContent(
      'Unable to leave Game. Please try again.',
    );
    expect(
      screen.getByRole('button', {name: 'Leave Game'}),
    ).toBeInTheDocument();
    expect(consoleError).toHaveBeenCalled();
    consoleError.mockRestore();
  });
});
