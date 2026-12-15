// Marks a field as required for sighted users. Hidden from screen readers,
// which already announce "required" from the input's required attribute.
export default function RequiredTag() {
  return (
    <span aria-hidden='true' className='ps-1 text-sm font-normal'>
      (required)
    </span>
  );
}
