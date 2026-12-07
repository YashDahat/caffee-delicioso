// Typed API client for the Caffee Delicioso site endpoints (/api/v1/site/**, admin: /api/v1/admin/site/**).
import apiClient from '@/api/client';
import type { BulkUploadResult } from '@/types/bulkUpload';

const B = '/api/v1/site';
const A = '/api/v1/admin/site';

async function get<T>(url: string, params?: Record<string, unknown>): Promise<T> {
  return (await apiClient.get<T>(url, { params })).data;
}
async function post<T>(url: string, body?: unknown): Promise<T> {
  return (await apiClient.post<T>(url, body)).data;
}
async function put<T>(url: string, body?: unknown): Promise<T> {
  return (await apiClient.put<T>(url, body)).data;
}
async function del(url: string): Promise<void> {
  await apiClient.delete(url);
}
async function bulk(url: string, file: File): Promise<BulkUploadResult> {
  const form = new FormData();
  form.append('file', file);
  return (await apiClient.post<BulkUploadResult>(url, form, { headers: { 'Content-Type': 'multipart/form-data' } })).data;
}

// ── Types ──
export interface HoursDay { day: string; open: string | null; close: string | null }
export interface HoursDto {
  open: boolean; timezone?: string; businessDate?: string;
  opensAt?: string | null; closesAt?: string | null; lastOrderAt?: string | null; lastSeatingAt?: string | null;
  nextOpensAt?: string | null; weekly: HoursDay[];
}
export interface EarnRule { eventType: string; label: string; coins: number; perDayCap?: number | null; onceOnly?: boolean }
export interface StageInfo {
  code: string; label: string; ordinal: number; initial: boolean; onPaidEntry: boolean; terminal: boolean;
  cancellable: boolean; refundPolicy?: string | null; refundPercent?: number | null; targetMinutes?: number | null;
}
export interface WorkflowInfo { code: string; label: string; staffRole?: string | null; stages: StageInfo[] }
export interface TimelineEntry { stageCode: string; stageLabel: string; enteredAt: string }
export interface BookingView {
  date?: string; slotStart?: string; durationMinutes?: number; partySize?: number; seatingCode?: string; seatingName?: string;
  name?: string; phone?: string; notes?: string | null;
}
export interface PickupView { mode?: string; pickupAt?: string | null; tableNo?: number | null; name?: string; phone?: string; note?: string | null }
export interface GroupView {
  type?: string; packageName?: string; date?: string; time?: string; headcount?: number; fulfilment?: string; address?: string | null;
  dietaryNotes?: string | null; budgetPerHead?: number | null; organisation?: string | null; phone?: string;
  quoteNote?: string | null; quoteAmount?: number | null; quotedAt?: string | null;
}
export interface OrderDetails {
  orderId: number; orderNumber: string; workflowCode: string; stageCode: string;
  kind: 'BOOKING' | 'ORDER_AHEAD' | 'GROUP_REQUEST' | 'OTHER';
  booking?: BookingView | null; pickup?: PickupView | null; group?: GroupView | null;
}
export interface Stamps { completedVisits: number; stampsOnCard: number; cardsFilled: number; stampsPerCard: number }
export interface NextSteps {
  upcomingBooking?: { orderId: number; orderNumber: string; stageCode: string; booking?: BookingView | null } | null;
  activeOrders: { orderId: number; orderNumber: string; workflowCode: string; stageCode: string; stageLabel: string }[];
  lastOrderAhead?: { orderId: number; orderNumber: string; items: { itemType: string; itemId: number; name: string; quantity: number }[] } | null;
  feedbackPendingOrderIds: number[];
  triedWorkflows: string[];
  hasSuggested: boolean;
}
export interface SeatingOption {
  id: number; itemType: string; code: string; name: string; description?: string | null; minParty: number; maxParty: number;
  capacityPerSlot: number; workFriendly: boolean; maxDurationMinutes: number; allowedDurations: number[];
  active: boolean; sortOrder: number; imageUrl?: string | null; workflowCode?: string;
}
export interface SlotInfo { slotStart: string; startAt?: string; available: boolean; remaining: number; reason?: string | null }
export interface Availability { date: string; seatingCode: string; durationMinutes: number; blackoutReason?: string | null; slots: SlotInfo[] }
export interface FreeNow { open: boolean; businessDate?: string; slotStart?: string; options: { code: string; name: string; workFriendly: boolean; capacity: number; free: number }[] }
export interface BookingBody {
  date: string; slotStart: string; durationMinutes: number; partySize: number; seatingCode: string; name: string; phone: string; notes: string;
}
export interface Prepared { token: string; summary: string; itemType?: string; itemId?: number; workflowCode?: string; pickupAt?: string }
export interface ValidateResult { ok: boolean; errors: string[] }
export interface MenuItem {
  id: number; itemType: string; slug?: string; name: string; nameMr?: string | null; description?: string | null; price: number;
  imageUrl?: string | null; category?: string; veg: boolean; signature: boolean; seasonal: boolean; available: boolean;
  priceConfirmed: boolean; sortOrder?: number;
}
export interface MenuDto {
  open: boolean; nextOpensAt?: string | null; lastOrderAt?: string | null; allPricesConfirmed: boolean; workflowCode: string;
  categories: { name: string; items: MenuItem[] }[];
}
export interface PickupSlots { open: boolean; asapAt?: string | null; nextOpensAt?: string | null; slots: string[] }
export interface PickupBody { mode: 'PICKUP' | 'TABLE'; asap: boolean; pickupAt: string; tableNo: number | null; name: string; phone: string; note: string }
export interface GroupPackage {
  id: number; itemType: string; code: string; name: string; description?: string | null; minHeadcount: number; maxHeadcount: number;
  active: boolean; sortOrder: number; imageUrl?: string | null;
}
export interface GroupBody {
  packageCode: string; date: string; time: string; headcount: number; fulfilment: 'PICKUP' | 'DELIVERY' | 'IN_CAFE'; address: string;
  dietaryNotes: string; budgetPerHead: number | null; organisation: string; name: string; phone: string;
}
export interface Suggestion {
  id: number; text: string; category: string; status: string; publicNote?: string | null; showPublic?: boolean;
  createdAt?: string; updatedAt?: string;
}
export interface Favourite { id: number; itemType: string; itemId: number; createdAt: string; item?: { name: string; price: number; slug?: string | null } | null }

// ── Public / signed-in ──
export const siteService = {
  hours: () => get<HoursDto>(`${B}/hours`),
  settings: () => get<Record<string, string>>(`${B}/settings`),
  earnRules: () => get<EarnRule[]>(`${B}/earn-rules`),
  workflow: (code: string) => get<WorkflowInfo>(`${B}/workflows/${code}`),
  timeline: (orderId: number) => get<TimelineEntry[]>(`${B}/orders/${orderId}/timeline`),
  details: (orderId: number) => get<OrderDetails>(`${B}/orders/${orderId}/details`),
  stamps: () => get<Stamps>(`${B}/me/stamps`),
  nextSteps: () => get<NextSteps>(`${B}/me/next-steps`),
  favourites: () => get<Favourite[]>(`${B}/favourites`),
  addFavourite: (itemType: string, itemId: number) => post<Favourite>(`${B}/favourites`, { itemType, itemId }),
  removeFavourite: (itemType: string, itemId: number) => del(`${B}/favourites/${itemType}/${itemId}`),

  seating: () => get<SeatingOption[]>(`${B}/seating`),
  availability: (p: { date: string; seatingCode: string; partySize?: number; durationMinutes?: number }) =>
    get<Availability>(`${B}/seating/availability`, p),
  freeNow: () => get<FreeNow>(`${B}/seating/free-now`),
  prepareBooking: (b: BookingBody) => post<Prepared>(`${B}/bookings/prepare`, b),

  menu: () => get<MenuDto>(`${B}/menu`),
  pickupSlots: () => get<PickupSlots>(`${B}/order-ahead/slots`),
  prepareOrderAhead: (b: PickupBody) => post<Prepared>(`${B}/order-ahead/prepare`, b),

  groupPackages: () => get<GroupPackage[]>(`${B}/group-packages`),
  prepareGroup: (b: GroupBody) => post<Prepared>(`${B}/group-requests/prepare`, b),

  submitSuggestion: (text: string, category: string) =>
    post<{ suggestion: Suggestion; coinsAwarded: number }>(`${B}/suggestions`, { text, category }),
  mySuggestions: () => get<Suggestion[]>(`${B}/suggestions/mine`),
  actedOn: () => get<Suggestion[]>(`${B}/suggestions/acted-on`),
};

// ── Admin ──
export interface AdminSeating {
  id?: number; code: string; name: string; description: string; minParty: number; maxParty: number; capacityPerSlot: number;
  workFriendly: boolean; maxDurationMinutes: number; active: boolean; sortOrder: number; imageUrl: string;
}
export interface Blackout { id: number; date: string; reason: string }
export interface MenuFlag {
  productId: number; name?: string; slug?: string; category?: string; price?: number; nameMr?: string | null; veg: boolean; signature: boolean;
  seasonalFromMonth?: number | null; seasonalToMonth?: number | null; priceConfirmed: boolean; sortOrder?: number | null;
}
export interface AdminGroupRequest {
  orderId: number; orderNumber: string; stageCode: string; packageName?: string; customerName?: string | null; group?: GroupView | null;
  quoteNote?: string | null; quoteAmount?: number | null;
}
export interface AdminSuggestion extends Suggestion { userId?: number | null }
export interface SettingRow { key: string; value: string; publicVisible?: boolean; label?: string | null }
export interface AdminBookingRow { orderId: number; orderNumber: string; stageCode: string; booking?: BookingView | null }

export const adminSiteService = {
  settings: () => get<SettingRow[]>(`${A}/settings`),
  putSetting: (key: string, value: string, publicVisible: boolean, label: string) =>
    put<SettingRow>(`${A}/settings/${encodeURIComponent(key)}`, { value, publicVisible, label }),
  deleteSetting: (key: string) => del(`${A}/settings/${encodeURIComponent(key)}`),
  bulkSettings: (f: File) => bulk(`${A}/settings/bulk-upload`, f),

  seating: () => get<AdminSeating[]>(`${A}/seating`),
  createSeating: (b: AdminSeating) => post<AdminSeating>(`${A}/seating`, b),
  updateSeating: (id: number, b: AdminSeating) => put<AdminSeating>(`${A}/seating/${id}`, b),
  deleteSeating: (id: number) => del(`${A}/seating/${id}`),
  bulkSeating: (f: File) => bulk(`${A}/seating/bulk-upload`, f),

  blackouts: () => get<Blackout[]>(`${A}/blackouts`),
  createBlackout: (date: string, reason: string) => post<Blackout>(`${A}/blackouts`, { date, reason }),
  deleteBlackout: (id: number) => del(`${A}/blackouts/${id}`),
  bulkBlackouts: (f: File) => bulk(`${A}/blackouts/bulk-upload`, f),

  bookings: (date?: string) => get<AdminBookingRow[]>(`${A}/bookings`, date ? { date } : undefined),

  menuFlags: () => get<MenuFlag[]>(`${A}/menu-flags`),
  putMenuFlag: (productId: number, b: Omit<MenuFlag, 'productId'>) => put<MenuFlag>(`${A}/menu-flags/${productId}`, b),
  bulkMenuFlags: (f: File) => bulk(`${A}/menu-flags/bulk-upload`, f),

  groupPackages: () => get<GroupPackage[]>(`${A}/group-packages`),
  groupRequests: () => get<AdminGroupRequest[]>(`${A}/group-requests`),
  quote: (orderId: number, quoteNote: string, quoteAmount: number, moveToQuoted: boolean) =>
    put<unknown>(`${A}/group-requests/${orderId}/quote`, { quoteNote, quoteAmount, moveToQuoted }),
  bulkGroupRequests: (f: File) => bulk(`${A}/group-requests/bulk-upload`, f),
  bulkGroupPackages: (f: File) => bulk(`${A}/group-packages/bulk-upload`, f),

  suggestions: () => get<AdminSuggestion[]>(`${A}/suggestions`),
  updateSuggestion: (id: number, b: { status: string; publicNote: string; showPublic: boolean; category: string }) =>
    put<AdminSuggestion>(`${A}/suggestions/${id}`, b),
  deleteSuggestion: (id: number) => del(`${A}/suggestions/${id}`),
  bulkSuggestions: (f: File) => bulk(`${A}/suggestions/bulk-upload`, f),
};
