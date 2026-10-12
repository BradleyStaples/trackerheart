import {render, screen, within} from '@testing-library/react';
import userEvent from '@testing-library/user-event';
import ResourceIcons from './ResourceIcons';

type Props = Parameters<typeof ResourceIcons>[0];

const hitPoints: Props = {
  attribute: 'hitPoints',
  label: 'Hit Points',
  icon: 'cross',
  value: 3,
  maxValue: 5,
  maxLimit: 12,
};

// An icon's state, which only its classes tell apart.
function stateOf(svg: SVGElement) {
  if (svg.classList.contains('stroke-[#999999]')) return 'disabled';
  return svg.classList.contains('fill-dh-blue') ? 'filled' : 'empty';
}

// The icon drawn in a slot, and its state.
function iconOf(slot: Element) {
  const svg = slot.querySelector('svg')!;
  return {
    href: svg.querySelector('use')!.getAttribute('href'),
    state: stateOf(svg),
  };
}

const slotOf = (radio: HTMLElement) => radio.closest('label')!;

describe('ResourceIcons', () => {
  describe('read-only', () => {
    function renderReadOnly(props: Partial<Props> = {}) {
      render(<ResourceIcons {...hitPoints} {...props} readOnly />);
      return screen.getByRole('img');
    }

    it('announces its value', () => {
      renderReadOnly();

      expect(
        screen.getByRole('img', {name: 'Hit Points: 3 of 5'}),
      ).toBeInTheDocument();
      expect(screen.getByText('Hit Points')).toBeInTheDocument();
    });

    it('shows one icon per slot, without a 0 icon or controls', () => {
      const row = renderReadOnly();

      expect(row.querySelectorAll('svg')).toHaveLength(12);
      expect(row.querySelector('use[href="/icons/zero.svg#zero"]')).toBeNull();
      expect(screen.queryByRole('radio')).not.toBeInTheDocument();
    });

    it('fills marked slots and disables slots beyond Max', () => {
      const row = renderReadOnly();

      expect(Array.from(row.querySelectorAll('svg'), stateOf)).toEqual([
        ...Array(3).fill('filled'),
        ...Array(2).fill('empty'),
        ...Array(7).fill('disabled'),
      ]);
      for (const use of row.querySelectorAll('use')) {
        expect(use).toHaveAttribute('href', '/icons/cross.svg#cross');
      }
    });

    it('wraps after the sixth icon', () => {
      const row = renderReadOnly();

      const seventh = row.querySelectorAll('svg')[6];
      expect(seventh.previousElementSibling?.tagName).toBe('DIV');
      expect(row.querySelectorAll(':scope > div')).toHaveLength(2);
    });
  });

  describe('editable', () => {
    function renderEditable(props: Partial<Props> = {}) {
      const handleRadio = jest.fn();
      render(
        <ResourceIcons {...hitPoints} handleRadio={handleRadio} {...props} />,
      );
      const group = screen.getByRole('radiogroup', {name: 'Hit Points'});
      return {handleRadio, group, radios: within(group).getAllByRole('radio')};
    }

    it('offers 0 to the limit, labeled by number', () => {
      const {radios} = renderEditable();

      expect(radios.map((radio) => radio.getAttribute('aria-label'))).toEqual(
        Array.from({length: 13}, (_, index) => String(index)),
      );
    });

    it('checks the current value', () => {
      const {radios} = renderEditable();

      expect(
        radios.filter((radio) => (radio as HTMLInputElement).checked),
      ).toEqual([radios[3]]);
    });

    it('starts with the 0 icon, then the resource icon', () => {
      const {radios} = renderEditable();

      expect(iconOf(slotOf(radios[0])).href).toBe('/icons/zero.svg#zero');
      for (const radio of radios.slice(1)) {
        expect(iconOf(slotOf(radio)).href).toBe('/icons/cross.svg#cross');
      }
    });

    it('fills marked icons and disables icons beyond Max', () => {
      const {radios} = renderEditable();

      expect(radios.map((radio) => iconOf(slotOf(radio)).state)).toEqual([
        'empty',
        ...Array(3).fill('filled'),
        ...Array(2).fill('empty'),
        ...Array(7).fill('disabled'),
      ]);
      expect(
        radios.slice(1, 6).every((radio) => !radio.hasAttribute('disabled')),
      ).toBe(true);
      expect(
        radios.slice(6).every((radio) => radio.hasAttribute('disabled')),
      ).toBe(true);
    });

    it('fills only the 0 icon at 0', () => {
      const {radios} = renderEditable({value: 0});

      expect(radios.map((radio) => iconOf(slotOf(radio)).state)).toEqual([
        'filled',
        ...Array(5).fill('empty'),
        ...Array(7).fill('disabled'),
      ]);
    });

    it('never disables the 0 icon, even when Max is 0', () => {
      const {radios} = renderEditable({value: 0, maxValue: 0});

      expect(radios[0]).toBeEnabled();
      expect(
        radios.slice(1).every((radio) => radio.hasAttribute('disabled')),
      ).toBe(true);
    });

    it('puts 7 to 12 on a second row, under 1 to 6', () => {
      const {radios} = renderEditable();

      expect(slotOf(radios[7])).toHaveClass('col-start-2');
      expect(
        radios.filter((radio) =>
          slotOf(radio).classList.contains('col-start-2'),
        ),
      ).toHaveLength(1);
    });

    describe('tooltips', () => {
      it.each([
        ['Hit Points', 0, '0 Hit Points'],
        ['Hit Points', 1, '1 Hit Point'],
        ['Hit Points', 2, '2 Hit Points'],
        ['Armor Slots', 1, '1 Armor Slot'],
        ['Stress', 1, '1 Stress'],
        ['Stress', 3, '3 Stress'],
        ['Hope', 1, '1 Hope'],
        ['Fear', 5, '5 Fear'],
      ])('%s %i says "%s"', (label, number, title) => {
        render(
          <ResourceIcons
            {...hitPoints}
            label={label}
            maxValue={12}
            handleRadio={jest.fn()}
          />,
        );
        const radio = within(
          screen.getByRole('radiogroup', {name: label}),
        ).getByRole('radio', {name: String(number)});

        expect(slotOf(radio)).toHaveAttribute('title', title);
      });

      it('are left off disabled icons', () => {
        const {radios} = renderEditable();

        expect(slotOf(radios[5])).toHaveAttribute('title', '5 Hit Points');
        expect(slotOf(radios[6])).not.toHaveAttribute('title');
      });
    });

    it('reports the tapped icon', async () => {
      const {handleRadio, radios} = renderEditable();

      await userEvent.click(radios[5]);
      expect(handleRadio).toHaveBeenCalledTimes(1);
      expect(handleRadio.mock.calls[0][0].target.value).toBe('5');
    });

    it('ignores taps on disabled icons', async () => {
      const {handleRadio, radios} = renderEditable();

      await userEvent.click(radios[8]);
      expect(handleRadio).not.toHaveBeenCalled();
    });

    it('shows children beside the label, outside the radios', () => {
      render(
        <ResourceIcons {...hitPoints} handleRadio={jest.fn()}>
          <button type='button'>Extra</button>
        </ResourceIcons>,
      );

      const extra = screen.getByRole('button', {name: 'Extra'});
      expect(extra.parentElement).toBe(
        screen.getByText('Hit Points').parentElement,
      );
      const group = screen.getByRole('radiogroup', {name: 'Hit Points'});
      expect(group).not.toContainElement(extra);
    });
  });
});
