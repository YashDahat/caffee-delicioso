// /admin/group-requests: team requests with an editable quote (note + amount); moving to QUOTED sends the quote email.
import { useState } from 'react';
import { useMutation, useQuery, useQueryClient } from '@tanstack/react-query';
import { Pencil } from 'lucide-react';
import type { ColDef } from 'ag-grid-community';
import { Input } from '@/components/ui/input';
import { Label } from '@/components/ui/label';
import { Textarea } from '@/components/ui/textarea';
import { AdminDataGrid } from '@/components/admin/AdminDataGrid';
import { BulkUploadDialog } from '@/components/admin/BulkUploadDialog';
import { StepperSheet, type WizardStep } from '@/components/admin/StepperSheet';
import { withToast } from '@/lib/apiToast';
import { adminSiteService, type AdminGroupRequest } from '@/services/siteService';

interface Row extends AdminGroupRequest { when?: string; headcount?: number; phone?: string }
interface QuoteForm { orderId: number; orderNumber: string; stageCode: string; quoteNote: string; quoteAmount: string; moveToQuoted: boolean }

export default function AdminGroupRequestsPage() {
  const qc = useQueryClient();
  const { data } = useQuery({ queryKey: ['admin-group-requests'], queryFn: adminSiteService.groupRequests });
  const [form, setForm] = useState<QuoteForm | null>(null);
  const save = useMutation({
    mutationFn: (f: QuoteForm) => withToast(adminSiteService.quote(f.orderId, f.quoteNote.trim(), Number(f.quoteAmount), f.moveToQuoted), 'Quote saved'),
    onSuccess: () => { setForm(null); void qc.invalidateQueries({ queryKey: ['admin-group-requests'] }); },
  });
  const amt = form ? Number(form.quoteAmount) : NaN;
  const valid = !!form && form.quoteNote.trim().length >= 5 && form.quoteNote.length <= 1000 && form.quoteAmount !== '' && amt >= 0 && amt <= 1_000_000;

  const steps: WizardStep[] = form ? [{ id: 'quote', title: 'Quote', description: form.orderNumber, complete: valid, error: !valid, content: (
    <div className="space-y-3">
      <div><Label htmlFor="q-note">Plan and price note (the customer sees this)</Label><Textarea id="q-note" rows={6} maxLength={1000} value={form.quoteNote} onChange={(e) => setForm({ ...form, quoteNote: e.target.value })} /></div>
      <div><Label htmlFor="q-amt">Amount, ₹</Label><Input id="q-amt" type="number" min={0} max={1000000} value={form.quoteAmount} onChange={(e) => setForm({ ...form, quoteAmount: e.target.value })} /></div>
      {form.stageCode === 'RECEIVED' && <label className="flex items-center gap-2"><input type="checkbox" checked={form.moveToQuoted} onChange={(e) => setForm({ ...form, moveToQuoted: e.target.checked })} /> Move to Quoted and email the customer</label>}
    </div>) }] : [];

  const cols: ColDef<Row>[] = [
    { field: 'orderNumber', headerName: 'Order' }, { field: 'stageCode', headerName: 'Stage' },
    { headerName: 'Plan', valueGetter: (p) => p.data?.group?.packageName ?? p.data?.group?.type ?? '' },
    { headerName: 'When', valueGetter: (p) => `${p.data?.group?.date ?? ''} ${p.data?.group?.time ?? ''}` },
    { headerName: 'People', valueGetter: (p) => p.data?.group?.headcount ?? '' },
    { headerName: 'Phone', valueGetter: (p) => p.data?.group?.phone ?? '' },
    { headerName: 'Quote ₹', valueGetter: (p) => p.data?.group?.quoteAmount ?? p.data?.quoteAmount ?? '' },
  ];

  return (
    <div>
      <div className="mb-3 flex flex-wrap items-center justify-between gap-3">
        <h1 className="h-display text-2xl">Team requests</h1>
        <div className="flex gap-2">
          <BulkUploadDialog title="Bulk upload quotes" columns={['orderId', 'quoteNote', 'quoteAmount']} sampleRow={['101', 'Coffee for 20 plus assorted buns, pickup 4 PM', '4800']} templateName="quotes-template.csv" onUpload={(f) => adminSiteService.bulkGroupRequests(f).then((r) => { void qc.invalidateQueries({ queryKey: ['admin-group-requests'] }); return r; })} />
          <BulkUploadDialog title="Bulk upload request types" columns={['code', 'name', 'description', 'minHeadcount', 'maxHeadcount', 'active', 'sortOrder']} sampleRow={['TEAM_BREAKFAST', 'Team breakfast', 'Morning spread', '8', '40', 'true', '4']} templateName="group-packages-template.csv" onUpload={(f) => adminSiteService.bulkGroupPackages(f)} />
        </div>
      </div>
      <p className="mb-3 text-sm text-muted-foreground">Payment for quotes is arranged on WhatsApp or phone. Move stages on the Orders board (Manager).</p>
      <AdminDataGrid<Row> rowData={data ?? []} columnDefs={cols} emptyMessage="No team requests yet." actions={[
        { label: 'Write quote', icon: Pencil, onClick: (r) => setForm({ orderId: r.orderId, orderNumber: r.orderNumber, stageCode: r.stageCode, quoteNote: r.group?.quoteNote ?? r.quoteNote ?? '', quoteAmount: String(r.group?.quoteAmount ?? r.quoteAmount ?? ''), moveToQuoted: r.stageCode === 'RECEIVED' }) },
      ]} />
      <StepperSheet open={form != null} onOpenChange={(n) => !n && setForm(null)} title={`Quote for ${form?.orderNumber ?? ''}`} steps={steps} canSave={valid} saving={save.isPending} onSave={() => form && save.mutate(form)} />
    </div>
  );
}
