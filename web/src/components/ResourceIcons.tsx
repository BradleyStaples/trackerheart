import {Fragment, useId, type ChangeEvent, type ReactNode} from 'react';
import classnames from 'classnames';

interface Props {
  value: number;
  maxValue: number;
  maxLimit: number;
  attribute: string;
  label: string;
  icon: string;
  handleRadio?: (event: ChangeEvent<HTMLInputElement>) => void;
  readOnly?: boolean;
  // shown at the far end of the label's row, such as a Max picker
  children?: ReactNode;
}

interface ResourceIconProps {
  icon: string;
  isFilled: boolean;
  isDisabled: boolean;
  className: string;
}

function ResourceIcon({
  icon,
  isFilled,
  isDisabled,
  className,
}: ResourceIconProps) {
  return (
    <svg
      viewBox='0 0 24 24'
      strokeWidth={2}
      strokeLinecap='round'
      strokeLinejoin='round'
      aria-hidden='true'
      className={classnames(className, {
        'fill-none stroke-[#999999]': isDisabled,
        'fill-dh-blue stroke-white': isFilled && !isDisabled,
        'fill-none stroke-white': !isFilled && !isDisabled,
      })}
    >
      <use href={`/icons/${icon}.svg#${icon}`} />
    </svg>
  );
}

export default function ResourceIconsManager({
  value,
  maxValue,
  maxLimit,
  attribute,
  label,
  icon,
  handleRadio,
  readOnly = false,
  children,
}: Props) {
  const labelId = useId();
  const array = new Array<string>(maxLimit).fill('');

  if (readOnly) {
    return (
      <div
        className='mb-4'
        role='img'
        aria-label={`${label}: ${value} of ${maxValue}`}
      >
        <div className='font-bold'>{label}</div>
        {array.map((_, index) => {
          const iconNumber = index + 1;
          const isDisabled = iconNumber > maxValue;

          return (
            <Fragment key={`icon-${attribute}-${iconNumber}`}>
              {iconNumber === 7 && <div />}
              <ResourceIcon
                icon={icon}
                isFilled={iconNumber <= value}
                isDisabled={isDisabled}
                className='me-2 inline-block h-7 w-7'
              />
            </Fragment>
          );
        })}
      </div>
    );
  }

  const radios = new Array<string>(maxLimit + 1).fill('');

  const singular = /[^s]s$/.test(label) ? label.slice(0, -1) : label;
  const radioTitle = (radioNumber: number) => {
    return `${radioNumber} ${radioNumber === 1 ? singular : label}`;
  };

  return (
    <div className='w-fit'>
      {/* the radiogroup holds only the radios; children such as a Max picker
          sit beside the label, outside it */}
      <div className='mbe-2 flex items-center justify-between gap-2'>
        <div id={labelId} className='font-bold'>
          {label}
        </div>
        {children}
      </div>
      <div
        role='radiogroup'
        aria-labelledby={labelId}
        className='grid grid-cols-[repeat(7,max-content)] gap-2'
      >
        {radios.map((_, radioNumber) => {
          // the 0 radio is filled only when 0 is picked, and never disabled
          const isZero = radioNumber === 0;
          const isFilled = isZero ? value === 0 : radioNumber <= value;
          const isDisabled = !isZero && radioNumber > maxValue;

          const radioClasses = classnames({
            'absolute inset-0 appearance-none focus:outline-none focus:ring-3 focus:ring-dh-gold focus rounded-md': true,
            'cursor-pointer': !isDisabled,
          });

          return (
            <label
              key={`radio-${attribute}-${radioNumber}`}
              title={isDisabled ? undefined : radioTitle(radioNumber)}
              className={classnames('relative z-10 block h-7 w-7', {
                'col-start-2': radioNumber === 7,
              })}
            >
              <input
                className={radioClasses}
                type='radio'
                name={attribute}
                aria-label={`${radioNumber}`}
                checked={radioNumber === value}
                disabled={isDisabled}
                onChange={handleRadio}
                value={radioNumber}
              />
              <ResourceIcon
                icon={isZero ? 'zero' : icon}
                isFilled={isFilled}
                isDisabled={isDisabled}
                className={classnames({
                  'z-0 block h-7 w-7': true,
                  'cursor-pointer': !isDisabled,
                })}
              />
            </label>
          );
        })}
      </div>
    </div>
  );
}
