// /groups: team orders and gatherings (GROUP_REQUEST workflow, ₹0 request, quoted by the cafe).
import { useState } from 'react';
import { Link, useNavigate } from 'react-router-dom';
import { useQuery } from '@tanstack/react-query';
import { Button } from '@/components/ui/button';
import { Input } from '@/components/ui/input';
import { Label } from '@/components/ui/label';
import { Textarea } from '@/components/ui/textarea';
import { useAuth } from '@/context/AuthContext';
import { siteService, type GroupBody } from '@/services/siteService';
import { isoDate, placeWithDetails, useStoredState, validPhone } from '@/lib/siteUtils';
import FormAlert from '@/components/site/FormAlert';

const INITIAL: GroupBody = { packageCode: '', date: '', time: '', headcount: 10, fulfilment: 'PICKUP', address: '', dietaryNotes: '', budgetPerHead: null, organisation: '', name: '', phone: '' };

export default function GroupsPage() {
  const navigate = useNavigate();
  const { isAuthenticated } = useAuth();
  const [form, setForm, resetForm] = useStoredState<GroupBody>('delicioso-group', INITIAL);
  const [showErrors, setShowErrors] = useState(false);
  const [busy, setBusy] = useState(false);
  const { data: packages } = useQuery({ queryKey: ['site-group-packages'], queryFn: siteService.groupPackages });
  const pkg = packages?.find((p) => p.code === form.packageCode);
  const set = <K extends keyof GroupBody>(k: K, v: GroupBody[K]) => setForm((f) => ({ ...f, [k]: v }));

  const errors: string[] = [];
  if (!form.packageCode) errors.push('Choose what you are planning.');
  if (!form.date || form.date < isoDate(1)) errors.push('Pick a date from tomorrow onwards.');
  if (!form.time) errors.push('Pick a time.');
  const lo = pkg?.minHeadcount ?? 6;
  const hi = pkg?.maxHeadcount ?? 60;
  if (!(form.headcount >= lo && form.headcount <= hi)) errors.push(`Headcount must be ${lo} to ${hi} for this plan.`);
  if (form.fulfilment === 'DELIVERY' && form.address.trim().length < 10) errors.push('Enter the delivery address (at least 10 characters). We deliver within about 3 km.');
  if (form.name.trim().length < 2) errors.push('Enter your name.');
  if (!validPhone(form.phone)) errors.push('Enter a valid 10-digit Indian mobile number.');
  if (form.budgetPerHead != null && (form.budgetPerHead < 1 || form.budgetPerHead > 5000)) errors.push('Budget per head must be ₹1 to ₹5,000, or left blank.');

  const submit = async () => {
    setShowErrors(true);
    if (errors.length > 0 || !pkg) return;
    if (!isAuthenticated) { navigate('/login?redirect=/groups'); return; }
    setBusy(true);
    try {
      const prep = await siteService.prepareGroup({ ...form, name: form.name.trim(), phone: form.phone.trim() });
      const order = await placeWithDetails({ items: [{ itemType: 'GROUP_PACKAGE', itemId: pkg.id, quantity: 1 }], token: prep.token });
      resetForm();
      navigate(`/track/${order.id}`);
    } catch {
      /* interceptor toasted */
    } finally {
      setBusy(false);
    }
  };

  return (
    <div className="page page--narrow">
      <p className="num-label">Teams and gatherings</p>
      <h1 className="h-display h-section">Coffee for the whole team</h1>
      <p className="mt-3 max-w-2xl text-muted-foreground">Office coffee and snack runs, a birthday in the group lounge, a study evening. Tell us what you need. We reply with a plan and price within about 2 hours while we are open, and confirm payment on WhatsApp or phone.</p>

      <form className="mt-8 space-y-5" noValidate onSubmit={(e) => { e.preventDefault(); void submit(); }}>
        {showErrors && <FormAlert errors={errors} />}
        <fieldset>
          <legend className="mb-2 text-sm font-semibold">What are you planning?</legend>
          <div className="grid gap-3 sm:grid-cols-3">
            {(packages ?? []).filter((p) => p.active).map((p) => (
              <label key={p.code} className={`cursor-pointer rounded-sm border p-4 ${form.packageCode === p.code ? 'border-primary bg-secondary' : 'rule-amber'}`}>
                <input type="radio" name="pkg" className="sr-only" checked={form.packageCode === p.code} onChange={() => setForm((f) => ({ ...f, packageCode: p.code, headcount: Math.min(Math.max(f.headcount, p.minHeadcount), p.maxHeadcount), fulfilment: p.code === 'OFFICE_ORDER' ? f.fulfilment : 'IN_CAFE' }))} />
                <span className="h-display block text-lg">{p.name}</span>
                <span className="block text-sm text-muted-foreground">{p.description}</span>
                <span className="mt-1 block text-xs">{p.minHeadcount} to {p.maxHeadcount} people</span>
              </label>
            ))}
          </div>
        </fieldset>

        <div className="grid gap-4 sm:grid-cols-3">
          <div><Label htmlFor="g-date">Date</Label><Input id="g-date" type="date" min={isoDate(1)} value={form.date} onChange={(e) => set('date', e.target.value)} /></div>
          <div><Label htmlFor="g-time">Time</Label><Input id="g-time" type="time" value={form.time} onChange={(e) => set('time', e.target.value)} /></div>
          <div><Label htmlFor="g-count">People</Label><Input id="g-count" type="number" min={lo} max={hi} value={form.headcount} onChange={(e) => set('headcount', Number(e.target.value))} /></div>
        </div>

        <div>
          <Label htmlFor="g-ful">How should we serve it?</Label>
          <select id="g-ful" className="w-full rounded-sm border border-input bg-background p-2" value={form.fulfilment} onChange={(e) => set('fulfilment', e.target.value as GroupBody['fulfilment'])}>
            <option value="IN_CAFE">In the cafe</option>
            <option value="PICKUP">Pickup</option>
            <option value="DELIVERY">Delivery (within about 3 km)</option>
          </select>
        </div>
        {form.fulfilment === 'DELIVERY' && (
          <div><Label htmlFor="g-addr">Delivery address</Label><Textarea id="g-addr" maxLength={300} value={form.address} onChange={(e) => set('address', e.target.value)} /></div>
        )}
        <div><Label htmlFor="g-diet">Dietary notes (veg count, Jain, egg-free)</Label><Textarea id="g-diet" maxLength={300} value={form.dietaryNotes} onChange={(e) => set('dietaryNotes', e.target.value)} /></div>
        <div className="grid gap-4 sm:grid-cols-2">
          <div><Label htmlFor="g-org">Company or college (optional)</Label><Input id="g-org" maxLength={100} value={form.organisation} onChange={(e) => set('organisation', e.target.value)} /></div>
          <div><Label htmlFor="g-budget">Budget per head, ₹ (optional)</Label><Input id="g-budget" type="number" min={1} max={5000} value={form.budgetPerHead ?? ''} onChange={(e) => set('budgetPerHead', e.target.value === '' ? null : Number(e.target.value))} /></div>
        </div>
        <div className="grid gap-4 sm:grid-cols-2">
          <div><Label htmlFor="g-name">Your name</Label><Input id="g-name" autoComplete="name" value={form.name} onChange={(e) => set('name', e.target.value)} /></div>
          <div><Label htmlFor="g-phone">Mobile (+91)</Label><Input id="g-phone" type="tel" autoComplete="tel" value={form.phone} onChange={(e) => set('phone', e.target.value)} /></div>
        </div>
        <Button type="submit" size="lg" disabled={busy}>{busy ? 'Sending…' : isAuthenticated ? 'Send request' : 'Log in to send request'}</Button>
        <p className="text-sm text-muted-foreground">No payment now. You can cancel any time before we lock it in. <Link to="/support" className="underline">Need help?</Link></p>
      </form>
    </div>
  );
}
