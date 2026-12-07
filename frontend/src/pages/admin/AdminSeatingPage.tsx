// /admin/seating: seating options (capacity per slot) and blackout dates for the table-booking workflow.
import { useState } from 'react';
import { useMutation, useQuery, useQueryClient } from '@tanstack/react-query';
import { Pencil, Trash2 } from 'lucide-react';
import type { ColDef } from 'ag-grid-community';
import { Button } from '@/components/ui/button';
import { Input } from '@/components/ui/input';
import { Label } from '@/components/ui/label';
import { AdminDataGrid } from '@/components/admin/AdminDataGrid';
import { BulkUploadDialog } from '@/components/admin/BulkUploadDialog';
import { StepperSheet, type WizardStep } from '@/components/admin/StepperSheet';
import { withToast } from '@/lib/apiToast';
import { adminSiteService, type AdminSeating, type Blackout } from '@/services/siteService';
import { isoDate } from '@/lib/siteUtils';

const EMPTY: AdminSeating = { code: '', name: '', description: '', minParty: 1, maxParty: 2, capacityPerSlot: 4, workFriendly: false, maxDurationMinutes: 180, active: true, sortOrder: 0, imageUrl: '' };

export default function AdminSeatingPage() {
  const qc = useQueryClient();
  const { data: seats } = useQuery({ queryKey: ['admin-seating'], queryFn: adminSiteService.seating });
  const { data: blackouts } = useQuery({ queryKey: ['admin-blackouts'], queryFn: adminSiteService.blackouts });
  const { data: bookings } = useQuery({ queryKey: ['admin-bookings'], queryFn: () => adminSiteService.bookings() });
  const [form, setForm] = useState<AdminSeating | null>(null);
  const [bDate, setBDate] = useState('');
  const [bReason, setBReason] = useState('');

  const refresh = () => { void qc.invalidateQueries({ queryKey: ['admin-seating'] }); };
  const save = useMutation({
    mutationFn: (f: AdminSeating) => withToast(f.id ? adminSiteService.updateSeating(f.id, f) : adminSiteService.createSeating(f), 'Seating saved'),
    onSuccess: () => { setForm(null); refresh(); },
  });
  const remove = useMutation({
    mutationFn: (id: number) => withToast(adminSiteService.deleteSeating(id), 'Seating deleted'),
    onSuccess: refresh,
  });
  const addBlackout = useMutation({
    mutationFn: () => withToast(adminSiteService.createBlackout(bDate, bReason), 'Blackout added'),
    onSuccess: () => { setBDate(''); setBReason(''); void qc.invalidateQueries({ queryKey: ['admin-blackouts'] }); },
  });
  const delBlackout = useMutation({
    mutationFn: (id: number) => withToast(adminSiteService.deleteBlackout(id), 'Blackout removed'),
    onSuccess: () => { void qc.invalidateQueries({ queryKey: ['admin-blackouts'] }); },
  });

  const valid = !!form && form.code.trim() !== '' && form.name.trim() !== '' && form.minParty >= 1 && form.maxParty >= form.minParty && form.capacityPerSlot >= 1 && form.maxDurationMinutes >= 60;
  const set = <K extends keyof AdminSeating>(k: K, v: AdminSeating[K]) => setForm((f) => (f ? { ...f, [k]: v } : f));

  const steps: WizardStep[] = form ? [
    { id: 'basics', title: 'Basics', description: 'Name and code', complete: form.name.trim() !== '' && form.code.trim() !== '', error: form.name.trim() === '' || form.code.trim() === '', content: (
      <div className="space-y-3">
        <div><Label htmlFor="sc-code">Code (cannot change later)</Label><Input id="sc-code" value={form.code} disabled={!!form.id} onChange={(e) => set('code', e.target.value.toUpperCase().replace(/\s+/g, '_'))} /></div>
        <div><Label htmlFor="sc-name">Name</Label><Input id="sc-name" value={form.name} onChange={(e) => set('name', e.target.value)} /></div>
        <div><Label htmlFor="sc-desc">Description</Label><Input id="sc-desc" value={form.description} onChange={(e) => set('description', e.target.value)} /></div>
        <label className="flex items-center gap-2"><input type="checkbox" checked={form.active} onChange={(e) => set('active', e.target.checked)} /> Active</label>
      </div>) },
    { id: 'capacity', title: 'Capacity', description: 'Party size and slots', complete: valid, error: !valid, content: (
      <div className="space-y-3">
        <div className="grid grid-cols-2 gap-3">
          <div><Label htmlFor="sc-min">Min people</Label><Input id="sc-min" type="number" min={1} value={form.minParty} onChange={(e) => set('minParty', Number(e.target.value))} /></div>
          <div><Label htmlFor="sc-max">Max people</Label><Input id="sc-max" type="number" min={1} value={form.maxParty} onChange={(e) => set('maxParty', Number(e.target.value))} /></div>
        </div>
        <div><Label htmlFor="sc-cap">Bookings per 30-minute slot</Label><Input id="sc-cap" type="number" min={1} value={form.capacityPerSlot} onChange={(e) => set('capacityPerSlot', Number(e.target.value))} /></div>
        <div><Label htmlFor="sc-dur">Longest stay (minutes, 60 to 240)</Label><Input id="sc-dur" type="number" step={60} min={60} max={240} value={form.maxDurationMinutes} onChange={(e) => set('maxDurationMinutes', Number(e.target.value))} /></div>
        <label className="flex items-center gap-2"><input type="checkbox" checked={form.workFriendly} onChange={(e) => set('workFriendly', e.target.checked)} /> Good for working (shown on Work late)</label>
        <div><Label htmlFor="sc-sort">Sort order</Label><Input id="sc-sort" type="number" value={form.sortOrder} onChange={(e) => set('sortOrder', Number(e.target.value))} /></div>
      </div>) },
  ] : [];

  const seatCols: ColDef<AdminSeating>[] = [
    { field: 'name', headerName: 'Name' }, { field: 'code', headerName: 'Code' },
    { field: 'capacityPerSlot', headerName: 'Per slot' }, { field: 'maxParty', headerName: 'Max people' },
    { field: 'workFriendly', headerName: 'Work' }, { field: 'active', headerName: 'Active' },
  ];
  const blackCols: ColDef<Blackout>[] = [{ field: 'date', headerName: 'Date' }, { field: 'reason', headerName: 'Reason' }];

  return (
    <div className="space-y-10">
      <section>
        <div className="mb-3 flex flex-wrap items-center justify-between gap-3">
          <h1 className="h-display text-2xl">Seating options</h1>
          <div className="flex gap-2">
            <BulkUploadDialog title="Bulk upload seating" columns={['code', 'name', 'description', 'minParty', 'maxParty', 'capacityPerSlot', 'workFriendly', 'maxDurationMinutes', 'active', 'sortOrder', 'imageUrl']} sampleRow={['WINDOW', 'Window table', 'By the glass', '1', '2', '3', 'false', '120', 'true', '5', '']} templateName="seating-template.csv" onUpload={(f) => adminSiteService.bulkSeating(f).then((r) => { refresh(); return r; })} />
            <Button onClick={() => setForm({ ...EMPTY })}>New seating</Button>
          </div>
        </div>
        <p className="mb-3 text-sm text-muted-foreground">Capacities are starting estimates. Edit them to match the room.</p>
        <AdminDataGrid<AdminSeating> rowData={seats ?? []} columnDefs={seatCols} height="18rem" emptyMessage="No seating yet." actions={[
          { label: 'Edit', icon: Pencil, onClick: (r) => setForm({ ...r, description: r.description ?? '', imageUrl: r.imageUrl ?? '' }) },
          { label: 'Delete', icon: Trash2, danger: true, onClick: (r) => { if (r.id && window.confirm(`Delete ${r.name}?`)) remove.mutate(r.id); } },
        ]} />
      </section>

      <section>
        <div className="mb-3 flex flex-wrap items-center justify-between gap-3">
          <h2 className="h-display text-2xl">Blackout dates</h2>
          <BulkUploadDialog title="Bulk upload blackouts" columns={['date', 'reason']} sampleRow={['2026-12-25', 'Private event']} templateName="blackouts-template.csv" onUpload={(f) => adminSiteService.bulkBlackouts(f).then((r) => { void qc.invalidateQueries({ queryKey: ['admin-blackouts'] }); return r; })} />
        </div>
        <form className="mb-3 flex flex-wrap items-end gap-3" onSubmit={(e) => { e.preventDefault(); if (bDate && bReason.trim()) addBlackout.mutate(); }}>
          <div><Label htmlFor="bl-date">Date</Label><Input id="bl-date" type="date" min={isoDate(0)} value={bDate} onChange={(e) => setBDate(e.target.value)} /></div>
          <div className="min-w-[12rem] flex-1"><Label htmlFor="bl-reason">Reason</Label><Input id="bl-reason" maxLength={200} value={bReason} onChange={(e) => setBReason(e.target.value)} /></div>
          <Button type="submit" disabled={!bDate || !bReason.trim()}>Add blackout</Button>
        </form>
        <AdminDataGrid<Blackout> rowData={blackouts ?? []} columnDefs={blackCols} height="14rem" emptyMessage="No blackout dates." actions={[
          { label: 'Remove', icon: Trash2, danger: true, onClick: (r) => delBlackout.mutate(r.id) },
        ]} />
      </section>

      <section>
        <h2 className="h-display mb-3 text-2xl">Upcoming bookings</h2>
        <ul className="space-y-1 text-sm">
          {(bookings ?? []).slice(0, 30).map((b) => <li key={b.orderId}>{b.orderNumber} · {b.stageCode} · {b.booking?.date} {b.booking?.slotStart} · {b.booking?.seatingName ?? b.booking?.seatingCode} · {b.booking?.partySize} people · {b.booking?.name}</li>)}
          {(bookings ?? []).length === 0 && <li className="text-muted-foreground">No bookings yet. Staff handle them on the Orders board (Floor).</li>}
        </ul>
      </section>

      <StepperSheet open={form != null} onOpenChange={(n) => !n && setForm(null)} title={form?.id ? `Edit ${form.name}` : 'New seating'} steps={steps} canSave={valid} saving={save.isPending} onSave={() => form && save.mutate(form)} />
    </div>
  );
}
