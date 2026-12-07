// Shared helpers: INR formatting, 12-hour times, date helpers, session-stored state, placing orders with details.
import { useEffect, useState } from 'react';
import { toast } from 'sonner';
import { orderService } from '@/services/orderService';
import { verifyPayment } from '@/services/paymentService';
import { loadRazorpay, openRazorpay } from '@/lib/razorpay';
import type { CartLineInput, OrderDto, PaymentMode } from '@/types/order';

export const DETAILS_CONNECTOR = 'delicioso.details';

export function inr(n: number): string {
  return '₹' + new Intl.NumberFormat('en-IN', { maximumFractionDigits: 0 }).format(n);
}

/** "19:30" -> "7:30 PM"; ISO strings and "HH:mm:ss" are handled; anything else is returned unchanged. */
export function fmtTime(t?: string | null): string {
  if (!t) return '';
  const m = /^(\d{1,2}):(\d{2})/.exec(t.includes('T') ? t.split('T')[1] : t);
  if (!m) return t;
  const h = Number(m[1]);
  const ap = h >= 12 && h < 24 ? 'PM' : 'AM';
  const h12 = h % 12 === 0 ? 12 : h % 12;
  return `${h12}:${m[2]} ${ap}`;
}

export function fmtDate(d?: string | null): string {
  if (!d) return '';
  const dt = new Date(d.length === 10 ? d + 'T00:00:00' : d);
  if (Number.isNaN(dt.getTime())) return d;
  return dt.toLocaleDateString('en-IN', { weekday: 'short', day: 'numeric', month: 'short' });
}

export function isoDate(offsetDays = 0): string {
  const d = new Date();
  d.setDate(d.getDate() + offsetDays);
  const p = (n: number) => String(n).padStart(2, '0');
  return `${d.getFullYear()}-${p(d.getMonth() + 1)}-${p(d.getDate())}`;
}

export function istHour(): number {
  return Number(new Intl.DateTimeFormat('en-GB', { timeZone: 'Asia/Kolkata', hour: '2-digit', hour12: false }).format(new Date())) % 24;
}

/** useState persisted in sessionStorage so a login round-trip keeps a half-filled form. Never throws. */
export function useStoredState<T>(key: string, initial: T): [T, (v: T | ((p: T) => T)) => void, () => void] {
  const [value, setValue] = useState<T>(() => {
    try {
      const raw = sessionStorage.getItem(key);
      return raw ? ({ ...(initial as object), ...JSON.parse(raw) } as T) : initial;
    } catch {
      return initial;
    }
  });
  useEffect(() => {
    try { sessionStorage.setItem(key, JSON.stringify(value)); } catch { /* storage unavailable */ }
  }, [key, value]);
  const reset = () => {
    try { sessionStorage.removeItem(key); } catch { /* ignore */ }
    setValue(initial);
  };
  return [value, setValue, reset];
}

export function validPhone(p: string): boolean {
  return /^(\+?91)?[6-9]\d{9}$/.test(p.replace(/[\s-]/g, ''));
}

/**
 * Place an order carrying the prepared details token, then settle payment (online orders) and return the order.
 * Free (₹0) orders have no payment step. Failures auto-toast via the API interceptor.
 */
export async function placeWithDetails(args: {
  items: CartLineInput[];
  token: string;
  paymentMode?: PaymentMode;
  extraSelections?: Record<string, string>;
}): Promise<OrderDto> {
  const order = await orderService.place({
    items: args.items,
    fulfillmentType: 'SELF_PICKUP',
    paymentMode: args.paymentMode ?? 'ONLINE',
    connectorSelections: { [DETAILS_CONNECTOR]: args.token, ...(args.extraSelections ?? {}) },
  });
  if (order.payment) {
    if (order.payment.gatewayKeyId === 'demo_key') {
      await verifyPayment({
        gatewayOrderId: order.payment.gatewayOrderId,
        gatewayPaymentId: `demo_pay_${order.payment.gatewayOrderId}`,
        signature: 'demo_signature',
      });
      toast.success('Payment successful (demo mode)');
    } else {
      const ok = await loadRazorpay();
      if (!ok) {
        toast.error('Could not load the payment SDK. You can pay from your order page.');
        return order;
      }
      try {
        const result = await openRazorpay({
          keyId: order.payment.gatewayKeyId,
          orderId: order.payment.gatewayOrderId,
          amount: order.payment.amount,
          currency: order.payment.currency,
          name: 'Caffee Delicioso',
          description: order.orderNumber,
        });
        await verifyPayment({
          gatewayOrderId: result.razorpay_order_id,
          gatewayPaymentId: result.razorpay_payment_id,
          signature: result.razorpay_signature,
        });
        toast.success('Payment successful');
      } catch {
        toast.message('Payment not completed. You can pay from your order page.');
      }
    }
  }
  return order;
}

export const WHATSAPP = 'https://wa.me/917507657070';
export const MAPS_DIRECTIONS =
  'https://www.google.com/maps/dir/?api=1&destination=18.559756,73.781211&destination_place_id=ChIJM0Oiw_S_wjsR6FBg-LLRnYI';
export const MAPS_PLACE = 'https://www.google.com/maps/place/?q=place_id:ChIJM0Oiw_S_wjsR6FBg-LLRnYI';
