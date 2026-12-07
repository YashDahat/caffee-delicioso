// /track/:id: confirmation + live tracking for any of the three workflows.
import { useState } from 'react';
import { Link, useParams } from 'react-router-dom';
import { useQuery } from '@tanstack/react-query';
import { CalendarPlus, MapPin, MessageCircle } from 'lucide-react';
import { Button } from '@/components/ui/button';
import { Textarea } from '@/components/ui/textarea';
import { Dialog, DialogContent, DialogDescription, DialogFooter, DialogHeader, DialogTitle } from '@/components/ui/dialog';
import { orderService } from '@/services/orderService';
import { useCancelOrder } from '@/hooks/orderHooks';
import { siteService, type BookingView } from '@/services/siteService';
import FeedbackForm from '@/components/FeedbackForm';
import WorkflowTimeline from '@/components/site/WorkflowTimeline';
import HankoStamp from '@/components/site/HankoStamp';
import { useEarnRules } from '@/components/site/WaysToEarn';
import { fmtDate, fmtTime, inr, MAPS_DIRECTIONS } from '@/lib/siteUtils';

const SUCCESS = new Set(['COMPLETED', 'DELIVERED']);

function icsFor(b: BookingView, orderNumber: string): string | null {
  if (!b.date || !b.slotStart) return null;
  const [h, m] = b.slotStart.split(':').map(Number);
  const start = new Date(`${b.date}T00:00:00`);
  if (h < 8) start.setDate(start.getDate() + 1);
  start.setHours(h, m, 0, 0);
  const end = new Date(start.getTime() + (b.durationMinutes ?? 60) * 60_000);
  const f = (d: Date) => {
    const p = (n: number) => String(n).padStart(2, '0');
    return `${d.getFullYear()}${p(d.getMonth() + 1)}${p(d.getDate())}T${p(d.getHours())}${p(d.getMinutes())}00`;
  };
  return ['BEGIN:VCALENDAR', 'VERSION:2.0', 'PRODID:-//Caffee Delicioso//EN', 'BEGIN:VEVENT', `UID:${orderNumber}@caffee-delicioso`,
    `DTSTAMP:${f(new Date())}`, `DTSTART;TZID=Asia/Kolkata:${f(start)}`, `DTEND;TZID=Asia/Kolkata:${f(end)}`,
    `SUMMARY:Caffee Delicioso (${b.seatingName ?? 'table'})`, 'LOCATION:Pride Valencia\\, Pancard Club Road\\, Baner\\, Pune', 'END:VEVENT', 'END:VCALENDAR'].join('\r\n');
}

export default function TrackPage() {
  const { id } = useParams<{ id: string }>();
  const orderId = id ? Number(id) : null;
  const [confirming, setConfirming] = useState(false);
  const [reason, setReason] = useState('');
  const cancel = useCancelOrder();
  const { data: rules } = useEarnRules();
  const feedbackCoins = rules?.find((r) => r.eventType.toUpperCase() === 'FEEDBACK')?.coins;

  const { data: order, isLoading } = useQuery({
    queryKey: ['track-order', orderId], queryFn: () => orderService.get(orderId as number), enabled: orderId != null, refetchInterval: 20_000,
  });
  const { data: flow } = useQuery({ queryKey: ['site-workflow', order?.workflowCode], queryFn: () => siteService.workflow(order!.workflowCode), enabled: !!order });
  const { data: history } = useQuery({ queryKey: ['site-timeline', orderId, order?.currentStageCode], queryFn: () => siteService.timeline(orderId as number), enabled: orderId != null && !!order });
  const { data: details } = useQuery({ queryKey: ['site-details', orderId, order?.currentStageCode], queryFn: () => siteService.details(orderId as number), enabled: orderId != null && !!order });

  if (isLoading) return <p className="page page--narrow text-muted-foreground">Loading your order…</p>;
  if (!order) {
    return <div className="page page--narrow"><p>We could not find that order.</p><Button asChild variant="link" className="px-0"><Link to="/orders">My orders</Link></Button></div>;
  }

  const stage = order.currentStageCode ?? '';
  const done = SUCCESS.has(stage);
  const kind = details?.kind;
  const title = kind === 'BOOKING' ? 'Your booking' : kind === 'GROUP_REQUEST' ? 'Your team request' : 'Your order';
  const shownItems = order.items;
  const visibleAdjustments = order.adjustments.filter((a) => a.connectorId !== 'delicioso.details');
  const ics = details?.booking ? icsFor(details.booking, order.orderNumber) : null;
  const waText = encodeURIComponent(`Hi Caffee Delicioso, about ${order.orderNumber}`);

  const downloadIcs = () => {
    if (!ics) return;
    const url = URL.createObjectURL(new Blob([ics], { type: 'text/calendar' }));
    const a = document.createElement('a');
    a.href = url; a.download = `${order.orderNumber}.ics`; a.click();
    URL.revokeObjectURL(url);
  };

  return (
    <div className="page page--narrow space-y-8">
      <div>
        <Button asChild variant="link" className="px-0 text-muted-foreground"><Link to="/orders">← All orders and bookings</Link></Button>
        <p className="num-label">{order.orderNumber}</p>
        <h1 className="h-display h-section">{title}</h1>
        {done && <div className="mt-3"><HankoStamp press>Done</HankoStamp></div>}
      </div>

      {flow && <WorkflowTimeline stages={flow.stages} currentCode={stage} history={history} />}

      <section className="rounded-sm border rule-amber p-5" aria-label="Details">
        {details?.booking && (
          <dl className="grid gap-2 sm:grid-cols-2">
            <div><dt className="text-sm text-muted-foreground">Seat</dt><dd>{details.booking.seatingName ?? details.booking.seatingCode}</dd></div>
            <div><dt className="text-sm text-muted-foreground">When</dt><dd>{fmtDate(details.booking.date)}, {fmtTime(details.booking.slotStart)} for {(details.booking.durationMinutes ?? 60) / 60} h</dd></div>
            <div><dt className="text-sm text-muted-foreground">People</dt><dd>{details.booking.partySize}</dd></div>
            {details.booking.notes && <div><dt className="text-sm text-muted-foreground">Notes</dt><dd>{details.booking.notes}</dd></div>}
          </dl>
        )}
        {details?.pickup && (
          <dl className="grid gap-2 sm:grid-cols-2">
            <div><dt className="text-sm text-muted-foreground">How</dt><dd>{details.pickup.mode === 'TABLE' ? `To table ${details.pickup.tableNo}` : `Pickup ${details.pickup.pickupAt ? `at ${fmtTime(details.pickup.pickupAt)}` : 'as soon as possible'}`}</dd></div>
            {details.pickup.note && <div><dt className="text-sm text-muted-foreground">Note</dt><dd>{details.pickup.note}</dd></div>}
          </dl>
        )}
        {details?.group && (
          <div className="space-y-3">
            <dl className="grid gap-2 sm:grid-cols-2">
              <div><dt className="text-sm text-muted-foreground">Plan</dt><dd>{details.group.packageName ?? details.group.type}</dd></div>
              <div><dt className="text-sm text-muted-foreground">When</dt><dd>{fmtDate(details.group.date)}, {fmtTime(details.group.time)}</dd></div>
              <div><dt className="text-sm text-muted-foreground">People</dt><dd>{details.group.headcount}</dd></div>
            </dl>
            {details.group.quoteNote && (
              <div className="rounded-sm border border-primary p-4">
                <p className="num-label">Our plan and price</p>
                <p className="mt-1 whitespace-pre-line">{details.group.quoteNote}</p>
                {details.group.quoteAmount != null && <p className="mt-2 text-xl text-primary">{inr(details.group.quoteAmount)}</p>}
                <p className="mt-2 text-sm text-muted-foreground">We will confirm price and payment on WhatsApp or phone.</p>
              </div>
            )}
          </div>
        )}
        {shownItems.length > 0 && order.total > 0 && (
          <ul className="mt-4 space-y-1 border-t rule-amber pt-3 text-sm">
            {shownItems.map((it, i) => <li key={i} className="flex justify-between"><span>{it.name} × {it.quantity}</span><span>{inr(it.unitPrice * it.quantity)}</span></li>)}
            {visibleAdjustments.map((a, i) => <li key={`a${i}`} className="flex justify-between text-muted-foreground"><span>{a.label}</span><span>{inr(a.amount)}</span></li>)}
            <li className="flex justify-between font-semibold"><span>Total</span><span>{inr(order.total)}</span></li>
          </ul>
        )}
        {order.paymentState === 'AWAITING_PAYMENT' && order.paymentMode === 'ONLINE' && order.total > 0 && (
          <p className="mt-3 rounded-sm border border-primary p-3 text-sm">Payment is still pending. If you were charged, it will update shortly.</p>
        )}
      </section>

      <div className="flex flex-wrap gap-3">
        {ics && <Button variant="outline" onClick={downloadIcs}><CalendarPlus className="mr-2 h-4 w-4" aria-hidden="true" />Add to calendar</Button>}
        <Button asChild variant="outline"><a href={MAPS_DIRECTIONS} target="_blank" rel="noopener noreferrer"><MapPin className="mr-2 h-4 w-4" aria-hidden="true" />Directions</a></Button>
        <Button asChild variant="outline"><a href={`https://wa.me/917507657070?text=${waText}`} target="_blank" rel="noopener noreferrer"><MessageCircle className="mr-2 h-4 w-4" aria-hidden="true" />Send on WhatsApp</a></Button>
        {order.cancellable && <Button variant="destructive" onClick={() => setConfirming(true)}>Cancel</Button>}
      </div>

      {done && !order.feedbackSubmitted && (
        <section className="rounded-sm border border-primary p-5">
          <h2 className="h-display text-2xl">How did we do?</h2>
          <p className="text-muted-foreground">Tell us{feedbackCoins ? ` and earn ${feedbackCoins} coins` : ''}. Coins are for sharing, whatever you say.</p>
          <FeedbackForm orderId={order.id} />
        </section>
      )}
      {done && kind === 'ORDER_AHEAD' && (
        <p>Loved something? <Link to="/menu" className="underline">Rate it from the menu</Link>.</p>
      )}

      <p className="text-sm text-muted-foreground">
        <Link to="/support" className="underline">Need help with this {kind === 'BOOKING' ? 'booking' : 'order'}?</Link>{' · '}
        <Link to="/account" className="underline">My account</Link>{' · '}
        <Link to="/rewards" className="underline">Rewards</Link>
      </p>

      <Dialog open={confirming} onOpenChange={setConfirming}>
        <DialogContent>
          <DialogHeader>
            <DialogTitle>Cancel this?</DialogTitle>
            <DialogDescription>{order.refundPreview != null && order.refundPreview > 0 ? `You will be refunded ${inr(order.refundPreview)}.` : 'Free to cancel at this stage.'}</DialogDescription>
          </DialogHeader>
          <Textarea placeholder="Reason (optional)" value={reason} onChange={(e) => setReason(e.target.value)} />
          <DialogFooter>
            <Button variant="outline" onClick={() => setConfirming(false)}>Keep it</Button>
            <Button variant="destructive" disabled={cancel.isPending} onClick={() => cancel.mutate({ id: order.id, reason: reason.trim() }, { onSuccess: () => setConfirming(false) })}>{cancel.isPending ? 'Cancelling…' : 'Cancel'}</Button>
          </DialogFooter>
        </DialogContent>
      </Dialog>
    </div>
  );
}
