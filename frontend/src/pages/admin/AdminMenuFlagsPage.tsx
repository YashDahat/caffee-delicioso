// /admin/menu-flags: veg / signature / season / confirmed-price flags for menu products. Products themselves: /admin/products.
import { useState } from 'react';
import { Link } from 'react-router-dom';
import { useMutation, useQuery, useQueryClient } from '@tanstack/react-query';
import { Pencil } from 'lucide-react';
import type { ColDef } from 'ag-grid-community';
import { Input } from '@/components/ui/input';
import { Label } from '@/components/ui/label';
import { AdminDataGrid } from '@/components/admin/AdminDataGrid';
import { BulkUploadDialog } from '@/components/admin/BulkUploadDialog';
import { StepperSheet, type WizardStep } from '@/components/admin/StepperSheet';
import { withToast } from '@/lib/apiToast';
import { adminSiteService, type MenuFlag } from '@/services/siteService';

export default function AdminMenuFlagsPage() {
  const qc = useQueryClient();
  const { data } = useQuery({ queryKey: ['admin-menu-flags'], queryFn: adminSiteService.menuFlags });
  const [form, setForm] = useState<MenuFlag | null>(null);
  const refresh = () => { void qc.invalidateQueries({ queryKey: ['admin-menu-flags'] }); void qc.invalidateQueries({ queryKey: ['site-menu'] }); };
  const save = useMutation({
    mutationFn: (f: MenuFlag) => { const { productId, ...rest } = f; return withToast(adminSiteService.putMenuFlag(productId, rest), 'Menu details saved'); },
    onSuccess: () => { setForm(null); refresh(); },
  });
  const monthOk = (v?: number | null) => v == null || (v >= 1 && v <= 12);
  const bothOrNeither = !!form && ((form.seasonalFromMonth == null) === (form.seasonalToMonth == null));
  const valid = !!form && monthOk(form.seasonalFromMonth) && monthOk(form.seasonalToMonth) && bothOrNeither;
  const set = <K extends keyof MenuFlag>(k: K, v: MenuFlag[K]) => setForm((f) => (f ? { ...f, [k]: v } : f));
  const num = (s: string) => (s === '' ? null : Number(s));

  const steps: WizardStep[] = form ? [{ id: 'flags', title: 'Menu details', description: form.name, complete: valid, error: !valid, content: (
    <div className="space-y-3">
      <div><Label htmlFor="mf-mr">Marathi name (optional)</Label><Input id="mf-mr" value={form.nameMr ?? ''} onChange={(e) => set('nameMr', e.target.value)} /></div>
      <label className="flex items-center gap-2"><input type="checkbox" checked={form.veg} onChange={(e) => set('veg', e.target.checked)} /> Vegetarian</label>
      <label className="flex items-center gap-2"><input type="checkbox" checked={form.signature} onChange={(e) => set('signature', e.target.checked)} /> Signature item</label>
      <label className="flex items-center gap-2"><input type="checkbox" checked={form.priceConfirmed} onChange={(e) => set('priceConfirmed', e.target.checked)} /> Price confirmed with the owner</label>
      <div className="grid grid-cols-2 gap-3">
        <div><Label htmlFor="mf-from">Season from month (1 to 12)</Label><Input id="mf-from" type="number" min={1} max={12} value={form.seasonalFromMonth ?? ''} onChange={(e) => set('seasonalFromMonth', num(e.target.value))} /></div>
        <div><Label htmlFor="mf-to">Season to month</Label><Input id="mf-to" type="number" min={1} max={12} value={form.seasonalToMonth ?? ''} onChange={(e) => set('seasonalToMonth', num(e.target.value))} /></div>
      </div>
      {!bothOrNeither && <p role="alert" className="text-sm text-destructive">Set both season months, or neither.</p>}
      <div><Label htmlFor="mf-sort">Sort order</Label><Input id="mf-sort" type="number" value={form.sortOrder ?? 0} onChange={(e) => set('sortOrder', Number(e.target.value))} /></div>
    </div>) }] : [];

  const cols: ColDef<MenuFlag>[] = [
    { field: 'name', headerName: 'Item' }, { field: 'category', headerName: 'Category' }, { field: 'price', headerName: 'Price' },
    { field: 'veg', headerName: 'Veg' }, { field: 'signature', headerName: 'Signature' }, { field: 'priceConfirmed', headerName: 'Price confirmed' },
  ];
  const unconfirmed = (data ?? []).some((d) => !d.priceConfirmed);

  return (
    <div>
      <div className="mb-3 flex flex-wrap items-center justify-between gap-3">
        <h1 className="h-display text-2xl">Menu details</h1>
        <BulkUploadDialog title="Bulk upload menu details" columns={['slug', 'nameMr', 'veg', 'signature', 'seasonalFromMonth', 'seasonalToMonth', 'priceConfirmed', 'sortOrder']} sampleRow={['espresso', '', 'true', 'false', '', '', 'true', '1']} templateName="menu-details-template.csv" onUpload={(f) => adminSiteService.bulkMenuFlags(f).then((r) => { refresh(); return r; })} />
      </div>
      {unconfirmed && <p role="status" className="mb-3 rounded-sm border border-primary p-3 text-sm">Prices are placeholders. Confirm them with the owner at <Link to="/admin/products" className="underline">Products</Link>, then tick "Price confirmed" here.</p>}
      <AdminDataGrid<MenuFlag> rowData={data ?? []} columnDefs={cols} emptyMessage="No menu items." actions={[{ label: 'Edit', icon: Pencil, onClick: (r) => setForm({ ...r }) }]} />
      <StepperSheet open={form != null} onOpenChange={(n) => !n && setForm(null)} title={`Edit ${form?.name ?? ''}`} steps={steps} canSave={valid} saving={save.isPending} onSave={() => form && save.mutate(form)} />
    </div>
  );
}
