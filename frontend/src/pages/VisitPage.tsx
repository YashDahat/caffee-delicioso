import { useQuery } from '@tanstack/react-query';
import { Button } from '@/components/ui/button';
import { siteService } from '@/services/siteService';
import { fmtTime, MAPS_DIRECTIONS, MAPS_PLACE } from '@/lib/siteUtils';
import NightOwlClock from '@/components/site/NightOwlClock';

export default function VisitPage() {
  const { data: hours } = useQuery({ queryKey: ['site-hours'], queryFn: siteService.hours });
  const { data: settings } = useQuery({ queryKey: ['site-settings'], queryFn: siteService.settings });
  return (
    <div className="page">
      <p className="num-label">Visit</p>
      <h1 className="h-display h-section">Ground floor, Pride Valencia</h1>
      <p className="mt-2 text-muted-foreground">Pancard Club Road, Baner Gaon, Baner, Pune, Maharashtra 411069</p>
      <div className="mt-4"><NightOwlClock /></div>
      <div className="mt-8 grid gap-10 lg:grid-cols-2">
        <div className="space-y-6">
          <div className="flex flex-wrap gap-3">
            <Button asChild><a href={MAPS_DIRECTIONS} target="_blank" rel="noopener noreferrer">Get directions</a></Button>
            <Button asChild variant="outline"><a href="tel:+917507657070">Call +91 75076 57070</a></Button>
            <Button asChild variant="outline"><a href="https://wa.me/917507657070" target="_blank" rel="noopener noreferrer">WhatsApp</a></Button>
          </div>
          <section aria-labelledby="hrs">
            <h2 id="hrs" className="h-display text-2xl">Hours, till 2 AM</h2>
            <table className="mt-3 w-full text-left">
              <tbody>
                {(hours?.weekly ?? []).map((d) => (
                  <tr key={d.day} className="border-b rule-amber"><th scope="row" className="py-2 font-normal">{d.day}</th><td className="py-2 text-right">{d.open ? `${fmtTime(d.open)} to ${fmtTime(d.close)}` : 'Closed'}</td></tr>
                ))}
              </tbody>
            </table>
            <p className="mt-2 text-sm text-muted-foreground">Between midnight and 2 AM we are open under the previous day's hours. Last seating 12:30 AM, last order 1:40 AM.</p>
          </section>
          <section aria-labelledby="acc">
            <h2 id="acc" className="h-display text-2xl">Access</h2>
            <ul className="mt-2 list-disc space-y-1 pl-5 text-muted-foreground">
              <li>Wheelchair-accessible entrance and seating.</li>
              <li>The car park and the toilet are not wheelchair-accessible.</li>
              <li>Indoor and outdoor seating.</li>
            </ul>
            <p className="mt-2">Need an accessible seat? Say so in the notes when you <a href="/book" className="underline">book</a>.</p>
          </section>
          {settings?.swiggyUrl && <p><a className="underline" href={settings.swiggyUrl} target="_blank" rel="noopener noreferrer">Also on Swiggy Dineout</a></p>}
        </div>
        <div>
          <a href={MAPS_PLACE} target="_blank" rel="noopener noreferrer" className="block">
            <iframe title="Map to Caffee Delicioso" loading="lazy" referrerPolicy="no-referrer-when-downgrade" className="h-80 w-full rounded-sm border rule-amber lg:h-[28rem]" src="https://maps.google.com/maps?q=18.559756,73.781211&z=16&output=embed" />
            <span className="mt-2 inline-block text-sm underline">Open in Google Maps</span>
          </a>
        </div>
      </div>
    </div>
  );
}
