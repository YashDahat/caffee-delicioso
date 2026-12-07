// /admin/site-settings: contact and work facts shown on the site. Blank values stay hidden.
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
import { adminSiteService, type SettingRow } from '@/services/siteService';

export default function AdminSiteSettingsPage() {
  const qc = useQueryClient();
  const { data } = useQuery({ queryKey: ['admin-settings'], queryFn: adminSiteService.settings });
  const [form, setForm] = useState<{ key: string; value: string; publicVisible: boolean; label: string } | null>(null);
  const refresh = () => { void qc.invalidateQueries({ queryKey: ['admin-settings'] }); void qc.invalidateQueries({ queryKey: ['site-settings'] }); };
  const save = useMutation({
    mutationFn: (f: NonNullable<typeof form>) => withToast(adminSiteService.putSetting(f.key, f.value, f.publicVisible, f.label), 'Setting saved'),
    onSuccess: () => { setForm(null); refresh(); },
  });
  const del = useMutation({ mutationFn: (k: string) => withToast(adminSiteService.deleteSetting(k), 'Setting removed'), onSuccess: refresh });
  const valid = !!form && /^[A-Za-z][A-Za-z0-9_.-]{1,60}$/.test(form.key) && form.value.length <= 1000;

  const steps: WizardStep[] = form ? [{ id: 's', title: 'Setting', complete: valid, error: !valid, content: (
    <div className="space-y-3">
      <div><Label htmlFor="st-key">Key (for example workWifi, workSockets, quietHours, swiggyUrl)</Label><Input id="st-key" value={form.key} onChange={(e) => setForm({ ...form, key: e.target.value })} /></div>
      <div><Label htmlFor="st-val">Value (blank hides it)</Label><Input id="st-val" maxLength={1000} value={form.value} onChange={(e) => setForm({ ...form, value: e.target.value })} /></div>
      <div><Label htmlFor="st-label">Label</Label><Input id="st-label" value={form.label} onChange={(e) => setForm({ ...form, label: e.target.value })} /></div>
      <label className="flex items-center gap-2"><input type="checkbox" checked={form.publicVisible} onChange={(e) => setForm({ ...form, publicVisible: e.target.checked })} /> Show on the public site</label>
    </div>) }] : [];

  const cols: ColDef<SettingRow>[] = [{ field: 'key', headerName: 'Key' }, { field: 'value', headerName: 'Value', flex: 2 }, { field: 'publicVisible', headerName: 'Public' }, { field: 'label', headerName: 'Label' }];
  return (
    <div>
      <div className="mb-3 flex flex-wrap items-center justify-between gap-3">
        <h1 className="h-display text-2xl">Site settings</h1>
        <div className="flex gap-2">
          <BulkUploadDialog title="Bulk upload settings" columns={['key', 'value', 'publicVisible', 'label']} sampleRow={['workWifi', 'Fibre, 100 Mbps', 'true', 'Wi-Fi']} templateName="settings-template.csv" onUpload={(f) => adminSiteService.bulkSettings(f).then((r) => { refresh(); return r; })} />
        </div>
      </div>
      <AdminDataGrid<SettingRow> rowData={data ?? []} columnDefs={cols} emptyMessage="No settings." actions={[
        { label: 'Edit', icon: Pencil, onClick: (r) => setForm({ key: r.key, value: r.value ?? '', publicVisible: !!r.publicVisible, label: r.label ?? '' }) },
        { label: 'Remove', icon: Trash2, danger: true, onClick: (r) => { if (window.confirm(`Remove ${r.key}?`)) del.mutate(r.key); } },
      ]} />
      <StepperSheet open={form != null} onOpenChange={(n) => !n && setForm(null)} title="Edit setting" steps={steps} canSave={valid} saving={save.isPending} onSave={() => form && save.mutate(form)} />
    </div>
  );
}
