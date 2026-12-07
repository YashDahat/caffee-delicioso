export default function VegMark({ veg }: { veg: boolean }) {
  const c = veg ? '#2f9e44' : '#b3261e';
  return (
    <span
      role="img"
      aria-label={veg ? 'Vegetarian' : 'Non-vegetarian'}
      className="inline-flex h-4 w-4 shrink-0 items-center justify-center border-2"
      style={{ borderColor: c, minHeight: 0 }}
    >
      <span className="block h-2 w-2 rounded-full" style={{ background: c }} />
    </span>
  );
}
