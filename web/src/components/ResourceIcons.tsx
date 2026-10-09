import {Fragment, type ChangeEvent} from 'react';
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
}: Props) {
  const array = new Array<string>(maxLimit).fill('');

  if (readOnly) {
    return (
      <div role='img' aria-label={`${label}: ${value} of ${maxValue}`}>
        <div className='font-bold'>{label}:</div>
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
                className='me-2 inline-block h-6 w-6'
              />
            </Fragment>
          );
        })}
      </div>
    );
  }

  return (
    <div>
      <div className='font-bold'>{label}:</div>
      {array.map((_, index) => {
        const radioNumber = index + 1;
        const isFilled = radioNumber <= value;
        const isDisabled = radioNumber > maxValue;

        const radioClasses = classnames({
          'absolute h-6 w-6 appearance-none focus:outline-none focus:ring-3 focus:ring-dh-gold focus rounded-md': true,
          'cursor-pointer': !isDisabled,
        });

        return (
          <Fragment key={`radio-${attribute}-${radioNumber}`}>
            {radioNumber === 7 && <div key={`${attribute}-resource-divider`} />}
            <label
              className='relative z-10 me-2 inline-block h-6 w-6'
              key={attribute + radioNumber}
            >
              <input
                className={radioClasses}
                type='radio'
                name={attribute}
                checked={radioNumber === value}
                disabled={isDisabled}
                onChange={handleRadio}
                value={radioNumber}
              />
              <ResourceIcon
                icon={icon}
                isFilled={isFilled}
                isDisabled={isDisabled}
                className={classnames({
                  'ring-dh-gold z-0 block h-6 w-6 focus:ring-3 focus:outline-none': true,
                  'cursor-pointer': !isDisabled,
                })}
              />
            </label>
          </Fragment>
        );
      })}
    </div>
  );
}
