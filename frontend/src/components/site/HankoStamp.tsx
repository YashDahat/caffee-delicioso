export default function HankoStamp({ children, press = false }: { children: React.ReactNode; press?: boolean }) {
  return (
    <span className="hanko" data-press={press ? 'true' : 'false'}>
      {children}
    </span>
  );
}
