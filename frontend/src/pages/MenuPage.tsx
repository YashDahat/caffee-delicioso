// /menu: order ahead (ORDER_AHEAD workflow). Pickup or to-table (/menu?table=N from the table QR).
import { useMemo, useState } from 'react';
import { Link, useNavigate, useSearchParams } from 'react-router-dom';
import { useMutation, useQuery, useQueryClient } from '@tanstack/react-query';
import { Heart, Minus, Plus } from 'lucide-react';
import { Button } from '@/components/ui/button';
import { Input } from '@/components/ui/input';
import { Label } from '@/components/ui/label';
import { Textarea } from '@/components/ui/textarea';
import { useAuth } from '@/context/AuthContext';
import { orderService } from '@/services/orderService';
import { siteService, type PickupBody } from '@/services/siteService';
import { inr, fmtTime, placeWithDetails, useStoredState, validPhone } from '@/lib/siteUtils';
import VegMark from '@/components/site/VegMark';
import HankoStamp from '@/components/site/HankoStamp';
import FormAlert from '@/components/site/FormAlert';
import NightOwlClock from '@/components/site/NightOwlClock';
import { useEarnRules } from '@/components/site/WaysToEarn';
import type { CartLineInput } from '@/types/order';

interface OrderForm extends Omit<PickupBody, 'tableNo'> { tableNo: string; pay: 'ONLINE' | 'PAY_AT_COUNTER'; tray: Record<string, number> }
const INITIAL: OrderForm = { mode: 'PICKUP', asap: true, pickupAt: '', tableNo: '', name: '', phone: '', note: '', pay: 'ONLINE', tray: {} };
const COIN_CONNECTOR = 'loyalty.coins';

export default function MenuPage() {
  const [params] = useSearchParams();
  const tableParam = params.get('table');
  const navigate = useNavigate();
  const qc = useQueryClient();
  const { isAuthenticated } = useAuth();
  const [form, setForm, resetForm] = useStoredState<OrderForm>('delicioso-order', tableParam
    ? { ...INITIAL, mode: 'TABLE', tableNo: tableParam }
    : INITIAL);
  const [useCoins, setUseCoins] = useState(false);
  const [placing, setPlacing] = useState(false);
  const [showErrors, setShowErrors] = useState(false);
  const [cat, setCat] = useState<string | null>(null);

  const { data: menu, isLoading } = useQuery({ queryKey: ['site-menu'], queryFn: siteService.menu });
  const { data: slots } = useQuery({ queryKey: ['site-pickup-slots'], queryFn: siteService.pickupSlots, refetchInterval: 60_000 });
  const { data: favs } = useQuery({ queryKey: ['site-favs'], queryFn: siteService.favourites, enabled: isAuthenticated });
  const { data: rules } = useEarnRules();
  const reviewCoins = rules?.find((r) => r.eventType.toUpperCase().includes('REVIEW'))?.coins;

  const allItems = useMemo(() => (menu?.categories ?? []).flatMap((c) => c.items), [menu]);
  const lines: CartLineInput[] = useMemo(
    () => Object.entries(form.tray).filter(([, q]) => q > 0).map(([id, q]) => ({ itemType: 'PRODUCT', itemId: Number(id), quantity: q })),
    [form.tray],
  );
  const subtotal = lines.reduce((s, l) => s + (allItems.find((i) => i.id === l.itemId)?.price ?? 0) * l.quantity, 0);

  const { data: quote } = useQuery({
    queryKey: ['order-ahead-quote', lines],
    queryFn: () => orderService.quote({ items: lines, fulfillmentType: 'SELF_PICKUP' }),
    enabled: isAuthenticated && lines.length > 0,
  });
  const coinOpt = quote?.options.find((o) => o.connectorId === COIN_CONNECTOR) ?? null;
  const coinDiscount = useCoins && coinOpt ? Math.abs(coinOpt.amount) : 0;

  const fav = useMutation({
    mutationFn: async (id: number) => {
      const isFav = favs?.some((f) => f.itemType === 'PRODUCT' && f.itemId === id);
      if (isFav) await siteService.removeFavourite('PRODUCT', id);
      else await siteService.addFavourite('PRODUCT', id);
    },
    onSuccess: () => qc.invalidateQueries({ queryKey: ['site-favs'] }),
  });

  const setQty = (id: number, delta: number) =>
    setForm((f) => ({ ...f, tray: { ...f.tray, [id]: Math.max(0, (f.tray[id] ?? 0) + delta) } }));

  const errors: string[] = [];
  if (lines.length === 0) errors.push('Add at least one item.');
  if (menu && !menu.open) errors.push('We are closed right now. Orders open again when the cafe does.');
  if (form.mode === 'TABLE') {
    const t = Number(form.tableNo);
    if (!Number.isInteger(t) || t < 1 || t > 30) errors.push('Table number must be between 1 and 30.');
  } else if (!form.asap && !form.pickupAt) errors.push('Choose a pickup time, or pick ASAP.');
  if (form.name.trim().length < 2) errors.push('Enter your name.');
  if (!validPhone(form.phone)) errors.push('Enter a valid 10-digit Indian mobile number.');
  if (form.note.length > 140) errors.push('Note can be at most 140 characters.');

  const submit = async () => {
    setShowErrors(true);
    if (errors.length > 0) return;
    if (!isAuthenticated) { navigate('/login?redirect=/menu'); return; }
    setPlacing(true);
    try {
      const prep = await siteService.prepareOrderAhead({
        mode: form.mode, asap: form.mode === 'PICKUP' ? form.asap : false, pickupAt: form.pickupAt,
        tableNo: form.mode === 'TABLE' ? Number(form.tableNo) : null, name: form.name.trim(), phone: form.phone.trim(), note: form.note.trim(),
      });
      const order = await placeWithDetails({
        items: lines, token: prep.token, paymentMode: form.pay,
        extraSelections: useCoins && coinOpt ? { [coinOpt.connectorId]: coinOpt.code } : undefined,
      });
      resetForm();
      navigate(`/track/${order.id}`);
    } catch {
      /* the API interceptor already toasted the reason */
    } finally {
      setPlacing(false);
    }
  };

  const categories = menu?.categories ?? [];
  const visible = cat ? categories.filter((c) => c.name === cat) : categories;

  return (
    <div className="page">
      <div className="mb-6 flex flex-wrap items-end justify-between gap-4">
        <div>
          <p className="num-label">Order ahead</p>
          <h1 className="h-display h-section">Menu</h1>
        </div>
        <NightOwlClock />
      </div>
      {menu && !menu.allPricesConfirmed && (
        <p className="mb-4 rounded-sm border rule-amber p-3 text-sm text-muted-foreground">Prices are being confirmed with the cafe and may change slightly.</p>
      )}

      <div className="grid gap-10 xl:grid-cols-12">
        <div className="xl:col-span-8">
          <div className="sticky top-[4.5rem] z-10 -mx-1 mb-6 flex gap-2 overflow-x-auto bg-background/95 px-1 py-2" role="tablist" aria-label="Menu categories">
            <Button size="sm" variant={cat === null ? 'default' : 'outline'} className="rounded-full" onClick={() => setCat(null)}>All</Button>
            {categories.map((c) => (
              <Button key={c.name} size="sm" variant={cat === c.name ? 'default' : 'outline'} className="shrink-0 rounded-full" onClick={() => setCat(c.name)}>{c.name}</Button>
            ))}
          </div>
          {isLoading && <p className="text-muted-foreground">Brewing the menu…</p>}
          {visible.map((c) => (
            <section key={c.name} className="mb-10" aria-labelledby={`cat-${c.name}`}>
              <h2 id={`cat-${c.name}`} className="h-display mb-4 text-2xl">{c.name}</h2>
              <ul className="grid gap-4 sm:grid-cols-2 2xl:grid-cols-3">
                {c.items.map((i) => {
                  const q = form.tray[i.id] ?? 0;
                  const isFav = favs?.some((f) => f.itemType === 'PRODUCT' && f.itemId === i.id);
                  return (
                    <li key={i.id} className="flex flex-col justify-between rounded-sm border rule-amber p-4">
                      <div>
                        <div className="mb-2 flex items-center justify-between">
                          <VegMark veg={i.veg} />
                          <span className="flex items-center gap-2">
                            {i.signature && <HankoStamp>Signature</HankoStamp>}
                            {isAuthenticated && (
                              <button type="button" aria-pressed={!!isFav} aria-label={isFav ? `Remove ${i.name} from favourites` : `Add ${i.name} to favourites`} onClick={() => fav.mutate(i.id)} className="p-1">
                                <Heart className="h-4 w-4" fill={isFav ? 'currentColor' : 'none'} aria-hidden="true" />
                              </button>
                            )}
                          </span>
                        </div>
                        <p className="h-display text-xl">{i.name}</p>
                        {i.nameMr && <p className="text-sm text-muted-foreground">{i.nameMr}</p>}
                        {i.description && <p className="mt-1 text-sm text-muted-foreground">{i.description}</p>}
                        <p className="mt-2 text-primary">{inr(i.price)}</p>
                        {i.slug && (
                          <Link to={`/products/${i.slug}`} className="mt-1 inline-block text-sm underline">
                            Rate it{reviewCoins ? ` (+${reviewCoins} coins)` : ''}
                          </Link>
                        )}
                      </div>
                      <div className="mt-4">
                        {!i.available ? (
                          <p className="text-sm text-muted-foreground">Not available right now{i.seasonal ? ' (seasonal)' : ''}</p>
                        ) : q === 0 ? (
                          <Button variant="outline" className="w-full" onClick={() => setQty(i.id, 1)}>Add</Button>
                        ) : (
                          <div className="flex items-center justify-between">
                            <Button size="icon" variant="outline" aria-label={`Remove one ${i.name}`} onClick={() => setQty(i.id, -1)}><Minus className="h-4 w-4" /></Button>
                            <span aria-live="polite" className="text-lg">{q}</span>
                            <Button size="icon" variant="outline" aria-label={`Add one more ${i.name}`} onClick={() => setQty(i.id, 1)}><Plus className="h-4 w-4" /></Button>
                          </div>
                        )}
                      </div>
                    </li>
                  );
                })}
              </ul>
            </section>
          ))}
        </div>

        <aside className="xl:col-span-4" aria-label="Your order">
          <form className="sticky top-[5rem] space-y-4 rounded-sm border rule-amber bg-card p-5" onSubmit={(e) => { e.preventDefault(); void submit(); }} noValidate>
            <h2 className="h-display text-2xl">Your order</h2>
            {showErrors && <FormAlert errors={errors} />}
            {lines.length === 0 ? (
              <p className="text-sm text-muted-foreground">Nothing yet. Add a Korean bun to start.</p>
            ) : (
              <ul className="space-y-1 text-sm">
                {lines.map((l) => {
                  const it = allItems.find((i) => i.id === l.itemId);
                  return <li key={l.itemId} className="flex justify-between"><span>{it?.name} × {l.quantity}</span><span>{inr((it?.price ?? 0) * l.quantity)}</span></li>;
                })}
              </ul>
            )}

            <fieldset className="space-y-2">
              <legend className="mb-1 text-sm font-semibold">How will you get it?</legend>
              <div className="flex gap-2">
                <Button type="button" variant={form.mode === 'PICKUP' ? 'default' : 'outline'} className="flex-1" onClick={() => setForm((f) => ({ ...f, mode: 'PICKUP' }))}>Pickup</Button>
                <Button type="button" variant={form.mode === 'TABLE' ? 'default' : 'outline'} className="flex-1" onClick={() => setForm((f) => ({ ...f, mode: 'TABLE' }))}>To my table</Button>
              </div>
              {form.mode === 'PICKUP' ? (
                <div className="space-y-2">
                  <label className="flex items-center gap-2 text-sm"><input type="checkbox" checked={form.asap} onChange={(e) => setForm((f) => ({ ...f, asap: e.target.checked }))} /> As soon as possible (about 20 min)</label>
                  {!form.asap && (
                    <>
                      <Label htmlFor="pickup-time">Pickup time</Label>
                      <select id="pickup-time" className="w-full rounded-sm border border-input bg-background p-2" value={form.pickupAt} onChange={(e) => setForm((f) => ({ ...f, pickupAt: e.target.value }))}>
                        <option value="">Choose a time</option>
                        {(slots?.slots ?? []).map((s) => <option key={s} value={s}>{fmtTime(s)}</option>)}
                      </select>
                    </>
                  )}
                </div>
              ) : (
                <div>
                  <Label htmlFor="table-no">Table number (1 to 30)</Label>
                  <Input id="table-no" inputMode="numeric" value={form.tableNo} onChange={(e) => setForm((f) => ({ ...f, tableNo: e.target.value }))} className={showErrors && form.mode === 'TABLE' && !(Number(form.tableNo) >= 1 && Number(form.tableNo) <= 30) ? 'field-error' : ''} />
                </div>
              )}
            </fieldset>

            <div><Label htmlFor="o-name">Name</Label><Input id="o-name" autoComplete="name" value={form.name} onChange={(e) => setForm((f) => ({ ...f, name: e.target.value }))} className={showErrors && form.name.trim().length < 2 ? 'field-error' : ''} /></div>
            <div><Label htmlFor="o-phone">Mobile (+91)</Label><Input id="o-phone" type="tel" autoComplete="tel" value={form.phone} onChange={(e) => setForm((f) => ({ ...f, phone: e.target.value }))} className={showErrors && !validPhone(form.phone) ? 'field-error' : ''} /></div>
            <div><Label htmlFor="o-note">Note (optional)</Label><Textarea id="o-note" maxLength={140} value={form.note} onChange={(e) => setForm((f) => ({ ...f, note: e.target.value }))} /></div>

            <fieldset className="space-y-2">
              <legend className="mb-1 text-sm font-semibold">Payment</legend>
              <label className="flex items-center gap-2"><input type="radio" name="pay" checked={form.pay === 'ONLINE'} onChange={() => setForm((f) => ({ ...f, pay: 'ONLINE' }))} /> Pay now with UPI or card</label>
              <label className="flex items-center gap-2"><input type="radio" name="pay" checked={form.pay === 'PAY_AT_COUNTER'} onChange={() => setForm((f) => ({ ...f, pay: 'PAY_AT_COUNTER' }))} /> Pay at the counter</label>
            </fieldset>

            {coinOpt && (
              <label className="flex items-center justify-between rounded-sm border rule-amber p-3 text-sm">
                <span>{coinOpt.label}{coinOpt.detail ? ` · ${coinOpt.detail}` : ''}</span>
                <input type="checkbox" checked={useCoins} onChange={(e) => setUseCoins(e.target.checked)} data-testid="use-coins" />
              </label>
            )}

            <div className="flex justify-between border-t rule-amber pt-3 font-semibold"><span>Total</span><span>{inr(Math.max(0, subtotal - coinDiscount))}</span></div>
            <Button type="submit" className="w-full" disabled={placing || (showErrors && errors.length > 0)}>
              {placing ? 'Placing…' : isAuthenticated ? 'Place order' : 'Log in to place order'}
            </Button>
            <p className="text-xs text-muted-foreground">Full refund if you cancel before it is being made. <Link to="/support" className="underline">Need help?</Link></p>
          </form>
        </aside>
      </div>
    </div>
  );
}
