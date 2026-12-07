// One error bar at the top of a form (role=alert), per the foundation form rule.
export default function FormAlert({ errors }: { errors: string[] }) {
  if (errors.length === 0) return null;
  return (
    <div role="alert" className="mb-4 rounded-md border border-destructive bg-destructive/10 p-3 text-sm">
      <ul className="list-disc space-y-1 pl-5">
        {errors.map((e) => (
          <li key={e}>{e}</li>
        ))}
      </ul>
    </div>
  );
}
