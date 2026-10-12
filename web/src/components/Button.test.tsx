import {render, screen} from '@testing-library/react';
import userEvent from '@testing-library/user-event';
import Button from './Button';

describe('Button', () => {
  it('is a plain button by default, so it never submits a form by accident', () => {
    render(<Button label='Add' />);

    expect(screen.getByRole('button', {name: 'Add'})).toHaveAttribute(
      'type',
      'button',
    );
  });

  it('can be a submit button', () => {
    render(<Button label='Save' type='submit' />);

    expect(screen.getByRole('button', {name: 'Save'})).toHaveAttribute(
      'type',
      'submit',
    );
  });

  it('passes button props through', async () => {
    const onClick = jest.fn();
    render(<Button label='Save' onClick={onClick} />);

    await userEvent.click(screen.getByRole('button', {name: 'Save'}));
    expect(onClick).toHaveBeenCalledTimes(1);
  });

  it("doesn't respond when disabled", async () => {
    const onClick = jest.fn();
    render(<Button label='Save' onClick={onClick} disabled />);

    const button = screen.getByRole('button', {name: 'Save'});
    expect(button).toBeDisabled();
    await userEvent.click(button);
    expect(onClick).not.toHaveBeenCalled();
  });

  it('adds extra classes', () => {
    render(<Button label='Save' className='text-lg' />);

    expect(screen.getByRole('button', {name: 'Save'})).toHaveClass('text-lg');
  });

  it('renders a link when given one', () => {
    render(<Button label='Add New Game' link='/games/new' />);

    expect(screen.getByRole('link', {name: 'Add New Game'})).toHaveAttribute(
      'href',
      '/games/new',
    );
  });
});
