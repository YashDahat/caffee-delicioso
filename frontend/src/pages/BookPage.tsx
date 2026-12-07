// /book: table and work-desk booking (TABLE_BOOKING workflow, ₹0 request through the order spine).
import { useEffect, useState } from 'react';
import { Link, useNavigate, useSearchParams } from 'react-router-dom';
import { useQuery } from '@tanstack/react-query';
import { Button } from '@/components/ui/button';
import { Input } from '@/components/ui/input';
import { Label } from '@/components/ui/label';
import { Textarea } from '@/components/ui/textarea';
import { useAuth } from '@/context/AuthContext';
import { siteService, type BookingBody } from '@/services/siteService';
import { fmtDate, fmtTime, isoDate, placeWithDetails, useStoredState, validPhone } from '@/lib/siteUtils';
import FormAlert from '@/components/site/FormAlert';
import NightOwlClock from '@/components/site/NightOwlClock';

const STEPS = ['Seat', 'Date & time', 'Details', 'Review'];
const INITIAL: BookingBody = { date: '', slotStart: '', durationMinutes: 60, partySize: 2, seatingCode: '', name: '', phone: '', notes: '' };

export default function BookPage() {
  const [params] = useSearchParams();
  const navigate = useNavigate();
  const { isAuthenticated } = useAuth();
  const [form, setForm, resetForm] = useStoredState<BookingBody>('delicioso-booking', INITIAL);
  const [step, setStep] = useState(0);
  const [showErrors, setShowErrors] = useState(false);
  const [busy, setBusy] = useState(false);

  const { data: seats } = useQuery({ queryKey: ['site-seating'], queryFn: siteService.seating });
  const seat = seats?.find((s) => s.code === form.seatingCode);

  // ?seat=desk deep link (from the Work late page)
  useEffect(() => {
    const q = params.get('seat');
    if (q === 'desk' && !form.seatingCode) setForm((f) => ({ ...f, seatingCode: 'WORK_DESK', partySize: 1, durationMinutes: 240 }));
    // eslint-disable-next-line react-hooks/exhaustive-deps
  }, []);

  const { data: avail, isFetching } = useQuery({
    queryKey: ['site-availability', form.date, form.seatingCode, form.partySize, form.durationMinutes],
    queryFn: () => siteService.availability({ date: form.date, seatingCode: form.seatingCode, partySize: form.partySize, durationMinutes: form.durationMinutes }),
    enabled: !!form.date && !!form.seatingCode,
  });

  const set = <K extends keyof BookingBody>(k: K, v: BookingBody[K]) => setForm((f) => ({ ...f, [k]: v }));

  const errorsFor = (s: number): string[] => {
    const e: string[] = [];
    if (s >= 0 && !form.seatingCode) e.push('Choose where you would like to sit.');
    if (s >= 1) {
      if (!form.date) e.push('Choose a date.');
      if (!form.slotStart) e.push('Choose a time slot.');
    }
    if (s >= 2) {
      if (seat && (form.partySize < seat.minParty || form.partySize > seat.maxParty)) e.push(`${seat.name} seats ${seat.minParty} to ${seat.maxParty} people.`);
      if (form.partySize < 1 || form.partySize > 8) e.push('Party size must be 1 to 8.');
      if (form.name.trim().length < 2) e.push('Enter your name.');
      if (!validPhone(form.phone)) e.push('Enter a valid 10-digit Indian mobile number.');
      if (form.notes.length > 200) e.push('Notes can be at most 200 characters.');
    }
    return e;
  };
  const errors = errorsFor(step);

  const next = () => {
    setShowErrors(true);
    if (errors.length > 0) return;
    setShowErrors(false);
    setStep((s) => Math.min(3, s + 1));
  };

  const submit = async () => {
    if (!isAuthenticated) { navigate('/login?redirect=/book'); return; }
    if (!seat) return;
    setBusy(true);
    try {
      const prep = await siteService.prepareBooking({ ...form, name: form.name.trim(), phone: form.phone.trim() });
      const order = await placeWithDetails({ items: [{ itemType: 'SEATING', itemId: seat.id, quantity: 1 }], token: prep.token });
      resetForm();
      navigate(`/track/${order.id}`);
    } catch {
      /* interceptor toasted */
    } finally {
      setBusy(false);
    }
  };

  const durations = seat?.allowedDurations?.length ? seat.allowedDurations : [60, 120, 180];

  return (
    <div className="page page--narrow">
      <div className="mb-6 flex flex-wrap items-end justify-between gap-4">
        <div><p className="num-label">Hold a table</p><h1 className="h-display h-section">Book a seat</h1></div>
        <NightOwlClock />
      </div>

      <ol className="mb-8 flex flex-wrap gap-2 text-sm" aria-label="Booking steps">
        {STEPS.map((s, i) => (
          <li key={s} aria-current={i === step ? 'step' : undefined} className={`rounded-full border px-4 py-1 ${i === step ? 'border-primary bg-primary text-primary-foreground' : i < step ? 'rule-amber text-foreground' : 'text-muted-foreground'}`}>
            {i + 1}. {s}
          </li>
        ))}
      </ol>

      {showErrors && <FormAlert errors={errors} />}

      {step === 0 && (
        <fieldset>
          <legend className="sr-only">Seating</legend>
          <div className="grid gap-4 sm:grid-cols-2">
            {(seats ?? []).filter((s) => s.active).map((s) => (
              <label key={s.code} className={`cursor-pointer rounded-sm border p-4 ${form.seatingCode === s.code ? 'border-primary bg-secondary' : 'rule-amber'}`}>
                <input type="radio" name="seat" className="sr-only" checked={form.seatingCode === s.code} onChange={() => setForm((f) => ({ ...f, seatingCode: s.code, partySize: Math.min(Math.max(f.partySize, s.minParty), s.maxParty), durationMinutes: Math.min(f.durationMinutes, s.maxDurationMinutes), slotStart: '' }))} />
                <span className="h-display block text-xl">{s.name}</span>
                <span className="block text-sm text-muted-foreground">{s.description}</span>
                <span className="mt-2 block text-sm">For {s.minParty === s.maxParty ? s.minParty : `${s.minParty} to ${s.maxParty}`} people{s.workFriendly ? ' · good for work' : ''}</span>
              </label>
            ))}
            {!seats && <p className="text-muted-foreground">Loading seats…</p>}
          </div>
        </fieldset>
      )}

      {step === 1 && (
        <div className="space-y-6">
          <div className="grid gap-4 sm:grid-cols-2">
            <div>
              <Label htmlFor="b-date">Date</Label>
              <Input id="b-date" type="date" min={isoDate(0)} max={isoDate(14)} value={form.date} onChange={(e) => setForm((f) => ({ ...f, date: e.target.value, slotStart: '' }))} />
            </div>
            <div>
              <Label htmlFor="b-dur">How long?</Label>
              <select id="b-dur" className="w-full rounded-sm border border-input bg-background p-2" value={form.durationMinutes} onChange={(e) => setForm((f) => ({ ...f, durationMinutes: Number(e.target.value), slotStart: '' }))}>
                {durations.map((d) => <option key={d} value={d}>{d === 240 ? 'Work session, 4 hours' : `${d / 60} hour${d > 60 ? 's' : ''}`}</option>)}
              </select>
            </div>
          </div>
          {avail?.blackoutReason && <p className="rounded-sm border border-destructive p-3 text-sm">We are closed on this date: {avail.blackoutReason}</p>}
          <div>
            <p className="mb-2 text-sm font-semibold">Available times {isFetching && <span className="font-normal text-muted-foreground">(checking…)</span>}</p>
            {!form.date ? <p className="text-sm text-muted-foreground">Pick a date to see times.</p> : (
              <div className="flex flex-wrap gap-2" role="group" aria-label="Time slots">
                {(avail?.slots ?? []).map((s) => (
                  <Button key={s.slotStart} type="button" size="sm" disabled={!s.available} variant={form.slotStart === s.slotStart ? 'default' : 'outline'} onClick={() => set('slotStart', s.slotStart)} aria-label={`${fmtTime(s.slotStart)}${s.available ? '' : ', unavailable'}`}>
                    {fmtTime(s.slotStart)}
                  </Button>
                ))}
                {avail && avail.slots.every((s) => !s.available) && <p className="text-sm text-muted-foreground">Nothing free on this day for that seat. Try another day or seat.</p>}
              </div>
            )}
          </div>
        </div>
      )}

      {step === 2 && (
        <div className="space-y-4">
          <div className="grid gap-4 sm:grid-cols-2">
            <div><Label htmlFor="b-party">People</Label><Input id="b-party" type="number" min={1} max={8} value={form.partySize} onChange={(e) => set('partySize', Number(e.target.value))} /></div>
            <div><Label htmlFor="b-name">Name</Label><Input id="b-name" autoComplete="name" value={form.name} onChange={(e) => set('name', e.target.value)} className={showErrors && form.name.trim().length < 2 ? 'field-error' : ''} /></div>
          </div>
          <div><Label htmlFor="b-phone">Mobile (+91)</Label><Input id="b-phone" type="tel" autoComplete="tel" value={form.phone} onChange={(e) => set('phone', e.target.value)} className={showErrors && !validPhone(form.phone) ? 'field-error' : ''} /></div>
          <div><Label htmlFor="b-notes">Anything we should know? (optional)</Label><Textarea id="b-notes" maxLength={200} value={form.notes} onChange={(e) => set('notes', e.target.value)} placeholder="Wheelchair-accessible seating, a birthday, a call at 3 PM…" /></div>
        </div>
      )}

      {step === 3 && (
        <div className="space-y-4">
          <dl className="grid gap-2 rounded-sm border rule-amber p-5 sm:grid-cols-2">
            <div><dt className="text-sm text-muted-foreground">Seat</dt><dd>{seat?.name}</dd></div>
            <div><dt className="text-sm text-muted-foreground">When</dt><dd>{fmtDate(form.date)}, {fmtTime(form.slotStart)} for {form.durationMinutes / 60} h</dd></div>
            <div><dt className="text-sm text-muted-foreground">People</dt><dd>{form.partySize}</dd></div>
            <div><dt className="text-sm text-muted-foreground">Name and mobile</dt><dd>{form.name}, {form.phone}</dd></div>
            {form.notes && <div className="sm:col-span-2"><dt className="text-sm text-muted-foreground">Notes</dt><dd>{form.notes}</dd></div>}
          </dl>
          <p className="text-sm text-muted-foreground">Free to book and free to cancel. We hold your seat once we confirm, usually within 15 minutes while we are open.</p>
          {!isAuthenticated && <p className="text-sm">You will be asked to log in first. Your details are kept.</p>}
        </div>
      )}

      <div className="mt-8 flex items-center justify-between gap-3">
        <Button type="button" variant="ghost" disabled={step === 0} onClick={() => { setShowErrors(false); setStep((s) => Math.max(0, s - 1)); }}>Back</Button>
        {step < 3 ? (
          <Button type="button" onClick={next}>Continue</Button>
        ) : (
          <Button type="button" disabled={busy} onClick={() => void submit()}>{busy ? 'Sending…' : isAuthenticated ? 'Request booking' : 'Log in to request'}</Button>
        )}
      </div>
      <p className="mt-6 text-sm text-muted-foreground">Questions? <Link to="/support" className="underline">Write to Support</Link> or <a className="underline" href="https://wa.me/917507657070">WhatsApp us</a>.</p>
    </div>
  );
}
