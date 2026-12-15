import {render, screen, within} from '@testing-library/react';
import userEvent from '@testing-library/user-event';
import ResourceIconsManager from './ResourceIconsManager';

type Props = Parameters<typeof ResourceIconsManager>[0];

function renderManager(props: Partial<Props> = {}) {
  const onChange = jest.fn();
  render(
    <ResourceIconsManager
      attribute='stress'
      label='Stress'
      icon='star'
      value={4}
      maxValue={6}
      maxLimit={12}
      onChange={onChange}
      {...props}
    />,
  );
  const group = within(screen.getByRole('radiogroup', {name: 'Stress'}));
  return {onChange, group};
}

describe('ResourceIconsManager', () => {
  it('sets the value to the tapped icon, keeping Max', async () => {
    const {onChange, group} = renderManager();

    await userEvent.click(group.getByRole('radio', {name: '2'}));
    expect(onChange).toHaveBeenCalledWith(2, 6);
  });

  it('sets the value to 0 with the 0 icon', async () => {
    const {onChange, group} = renderManager();

    await userEvent.click(group.getByRole('radio', {name: '0'}));
    expect(onChange).toHaveBeenCalledWith(0, 6);
  });

  it('has no Max picker unless asked', () => {
    renderManager();

    expect(screen.queryByRole('combobox')).not.toBeInTheDocument();
  });

  describe('Max picker', () => {
    it('offers 0 to the limit, showing the current Max', () => {
      renderManager({showMaxDropdown: true});
      const picker = screen.getByRole('combobox', {name: 'Max Stress'});

      expect(picker).toHaveValue('6');
      expect(
        within(picker)
          .getAllByRole('option')
          .map((option) => option.textContent),
      ).toEqual(Array.from({length: 13}, (_, index) => String(index)));
    });

    it('sits in the label row, above the icons', () => {
      renderManager({showMaxDropdown: true});

      expect(
        screen.getByRole('combobox', {name: 'Max Stress'}).closest('label')!
          .parentElement,
      ).toBe(screen.getByText('Stress', {selector: 'div'}).parentElement);
    });

    it('is outside the icons, which hold only radios', () => {
      const {group} = renderManager({showMaxDropdown: true});

      expect(group.queryByRole('combobox')).not.toBeInTheDocument();
    });

    it('keeps the value when Max is raised', async () => {
      const {onChange} = renderManager({showMaxDropdown: true});

      await userEvent.selectOptions(
        screen.getByRole('combobox', {name: 'Max Stress'}),
        '10',
      );
      expect(onChange).toHaveBeenCalledWith(4, 10);
    });

    it('keeps the value when Max is lowered to it', async () => {
      const {onChange} = renderManager({showMaxDropdown: true});

      await userEvent.selectOptions(
        screen.getByRole('combobox', {name: 'Max Stress'}),
        '4',
      );
      expect(onChange).toHaveBeenCalledWith(4, 4);
    });

    it('lowers the value when Max goes below it', async () => {
      const {onChange} = renderManager({showMaxDropdown: true});

      await userEvent.selectOptions(
        screen.getByRole('combobox', {name: 'Max Stress'}),
        '2',
      );
      expect(onChange).toHaveBeenCalledWith(2, 2);
    });

    it('can lower Max to 0', async () => {
      const {onChange} = renderManager({showMaxDropdown: true});

      await userEvent.selectOptions(
        screen.getByRole('combobox', {name: 'Max Stress'}),
        '0',
      );
      expect(onChange).toHaveBeenCalledWith(0, 0);
    });
  });
});
