import {render, screen} from '@testing-library/react';
import RequiredTag from './RequiredTag';

describe('RequiredTag', () => {
  it('marks a field as required without adding to its name', () => {
    render(
      <label>
        <span>Game name:</span>
        <RequiredTag />
        <input required />
      </label>,
    );

    expect(screen.getByText('(required)')).toBeVisible();
    // screen readers hear "required" from the attribute, not this text
    expect(screen.getByRole('textbox', {name: 'Game name:'})).toBeRequired();
  });
});
