import type {ChangeEvent} from 'react';
import ResourceIcons from './ResourceIcons';

interface Props {
  value: number;
  maxValue: number;
  maxLimit: number;
  showMaxDropdown?: boolean;
  attribute: string;
  label: string;
  icon: string;
  onChange: (value: number, maxValue: number) => void;
}

export default function ResourceIconsManager({
  value,
  maxValue,
  maxLimit,
  showMaxDropdown,
  attribute,
  label,
  icon,
  onChange,
}: Props) {
  // +1 to maxLimit to allow for a "0" option in the dropdown
  const array = new Array<string>(maxLimit + 1).fill('');

  const handleRadio = (event: ChangeEvent<HTMLInputElement>) => {
    onChange(parseInt(event.target.value, 10), maxValue);
  };

  // lowering Max below the marked count lowers the count to match
  const handleSelect = (event: ChangeEvent<HTMLSelectElement>) => {
    const newMaxValue = parseInt(event.target.value, 10);
    onChange(Math.min(value, newMaxValue), newMaxValue);
  };

  const resourceIcons = (
    <ResourceIcons
      value={value}
      maxValue={maxValue}
      maxLimit={maxLimit}
      attribute={attribute}
      label={label}
      icon={icon}
      handleRadio={handleRadio}
    >
      {showMaxDropdown && (
        <label className='flex items-center gap-2'>
          <span>
            Max<span className='sr-only'> {label}</span>
          </span>
          <select
            name={`${attribute}MaxValue`}
            className='rounded-base ring-dh-gold inline-block w-12 border bg-white px-1 py-0.5 text-center text-sm text-gray-700 shadow-xs focus:ring-3 focus:outline-none'
            value={maxValue}
            onChange={handleSelect}
          >
            {array.map((_, index) => {
              return (
                <option key={`max-${attribute}-${index}`} value={index}>
                  {index}
                </option>
              );
            })}
          </select>
        </label>
      )}
    </ResourceIcons>
  );

  return <div className='mbe-6'>{resourceIcons}</div>;
}
