import {useEffect, useRef, useState} from 'react';
import classnames from 'classnames';
import {Toast, ToastToggle} from 'flowbite-react';

type Tone = 'info' | 'success' | 'error';

const DISPLAY_DURATION = 3000;

interface Props {
  message: string;
  show: boolean;
  onHide?: () => void;
  tone?: Tone;
}

export default function ToastComponent({
  message,
  show,
  onHide,
  tone = 'info',
}: Props) {
  const [previousShow, setPreviousShow] = useState(show);
  const [expired, setExpired] = useState(false);
  const onHideRef = useRef(onHide);

  useEffect(() => {
    onHideRef.current = onHide;
  }, [onHide]);

  // Each time `show` flips, start over: a new true shows the Toast again.
  if (show !== previousShow) {
    setPreviousShow(show);
    setExpired(false);
  }

  const hide = () => {
    setExpired(true);
    onHideRef.current?.();
  };

  // Dismissing early sets expired, which clears the timer, so onHide isn't
  // called again when it would have run out.
  useEffect(() => {
    if (!show || expired) return;
    const timeout = setTimeout(() => {
      setExpired(true);
      onHideRef.current?.();
    }, DISPLAY_DURATION);
    return () => clearTimeout(timeout);
  }, [show, expired]);

  const visible = show && !expired;

  const toastClasses = classnames({
    'fixed top-[100px] left-1/2 z-50 min-w-48 -translate-x-1/2': true,
    'bg-blue-200': tone === 'success',
    'bg-red-200': tone === 'error',
  });

  const textClasses = classnames({
    'pl-3 w-full text-center text-sm font-bold': true,
    'text-blue-700': tone === 'success',
    'text-red-700': tone === 'error',
  });

  // Screen readers can miss a live region that's added with its text, so this
  // one stays mounted and only its text changes. The visible toast's text is
  // hidden from them, so it isn't read twice.
  return (
    <>
      <div role={tone === 'error' ? 'alert' : 'status'} className='sr-only'>
        {visible ? message : ''}
      </div>
      {visible && (
        <Toast role={undefined} className={toastClasses}>
          <div aria-hidden='true' className={textClasses}>
            {message}
          </div>
          <ToastToggle
            onDismiss={hide}
            className='focus:ring-dh-purple text-gray-500'
          />
        </Toast>
      )}
    </>
  );
}
