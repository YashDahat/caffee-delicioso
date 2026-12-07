// /admin/suggestions: ideas from guests. Status New / Planned / Done; Planned and Done can be shown publicly.
import { useState } from 'react';
import { useMutation, useQuery, useQueryClient } from '@tanstack/react-query';
import { Pencil, Trash2 } from 'lucide-react';
import type { ColDef } from 'ag-grid-community';
import { Input } from '@/components/ui/input';
import { Label } from '@/components/ui/label';
import { AdminDataGrid } from '@/components/admin/AdminDataGrid';
import { BulkUploadDialog } from '@/components/admin/BulkUploadDialog';
import { StepperSheet, type WizardStep } from '@/components/admin/StepperSheet';
import { withToast } from '@/lib/apiToast';
import { adminSiteService, type AdminSuggestion } from '@/services/siteService';

interface F { id: number; text: string; status: string; category: string; publicNote: string; showPublic: boolean }

export default function AdminSuggestionsPage() {
  const qc = useQueryClient();
  const { data } = useQuery({ queryKey: ['admin-suggestions'], queryFn: adminSiteService.suggestions });
  const [form, setForm] = useState<F | null>(null);
  const refresh = () => { void qc.invalidateQueries({ queryKey: ['admin-suggestions'] }); };
  const save = useMutation({
    mutationFn: (f: F) => withToast(adminSiteService.updateSuggestion(f.id, { status: f.status, publicNote: f.publicNote, showPublic: f.showPublic, category: f.category }), 'Suggestion updated'),
    onSuccess: () => { setForm(null); refresh(); },
  });
  const del = useMutation({ mutationFn: (id: number) => withToast(adminSiteService.deleteSuggestion(id), 'Suggestion deleted'), onSuccess: refresh });
  const valid = !!form && form.publicNote.length <= 500;

  const steps: WizardStep[] = form ? [{ id: 's', title: 'Review', description: 'Status and public note', complete: valid, error: !valid, content: (
    <div className="space-y-3">
      <p className="rounded-sm border p-3 text-sm">{form.text}</p>
      <div><Label htmlFor="sg-status">Status</Label>
        <select id="sg-status" className="w-full rounded-sm border border-input bg-background p-2" value={form.status} onChange={(e) => setForm({ ...form, status: e.target.value })}><option value="NEW">New</option><option value="PLANNED">Planned</option><option value="DONE">Done</option></select></div>
      <div><Label htmlFor="sg-note">Public note (optional, shown on "Ideas we acted on")</Label><Input id="sg-note" maxLength={500} value={form.publicNote} onChange={(e) => setForm({ ...form, publicNote: e.target.value })} /></div>
      <label className="flex items-center gap-2"><input type="checkbox" checked={form.showPublic} onChange={(e) => setForm({ ...form, showPublic: e.target.checked })} /> Show publicly (when Planned or Done)</label>
    </div>) }] : [];

  const cols: ColDef<AdminSuggestion>[] = [
    { field: 'text', headerName: 'Idea', flex: 2 }, { field: 'category', headerName: 'About' }, { field: 'status', headerName: 'Status' }, { field: 'showPublic', headerName: 'Public' }, { field: 'createdAt', headerName: 'Sent' },
  ];
  return (
    <div>
      <div className="mb-3 flex flex-wrap items-center justify-between gap-3">
        <h1 className="h-display text-2xl">Suggestions</h1>
        <BulkUploadDialog title="Bulk upload suggestions" columns={['text', 'category', 'status', 'publicNote', 'showPublic']} sampleRow={['Add oat milk', 'MENU', 'PLANNED', 'Coming in January', 'true']} templateName="suggestions-template.csv" onUpload={(f) => adminSiteService.bulkSuggestions(f).then((r) => { refresh(); return r; })} />
      </div>
      <AdminDataGrid<AdminSuggestion> rowData={data ?? []} columnDefs={cols} emptyMessage="No suggestions yet." actions={[
        { label: 'Review', icon: Pencil, onClick: (r) => setForm({ id: r.id, text: r.text, status: r.status, category: r.category, publicNote: r.publicNote ?? '', showPublic: !!r.showPublic }) },
        { label: 'Delete', icon: Trash2, danger: true, onClick: (r) => { if (window.confirm('Delete this suggestion?')) del.mutate(r.id); } },
      ]} />
      <StepperSheet open={form != null} onOpenChange={(n) => !n && setForm(null)} title="Review suggestion" steps={steps} canSave={valid} saving={save.isPending} onSave={() => form && save.mutate(form)} />
    </div>
  );
}
