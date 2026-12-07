import { useState } from 'react';
import { Link, useNavigate } from 'react-router-dom';
import { useMutation, useQuery, useQueryClient } from '@tanstack/react-query';
import { Button } from '@/components/ui/button';
import { Label } from '@/components/ui/label';
import { Textarea } from '@/components/ui/textarea';
import { useAuth } from '@/context/AuthContext';
import { withToast } from '@/lib/apiToast';
import { siteService } from '@/services/siteService';
import FormAlert from '@/components/site/FormAlert';
import { useEarnRules } from '@/components/site/WaysToEarn';

const CATS = [['MENU', 'Menu'], ['SPACE', 'Space'], ['HOURS', 'Hours'], ['OTHER', 'Something else']];

export default function SuggestPage() {
  const { isAuthenticated } = useAuth();
  const navigate = useNavigate();
  const qc = useQueryClient();
  const [text, setText] = useState('');
  const [category, setCategory] = useState('MENU');
  const [showErrors, setShowErrors] = useState(false);
  const { data: rules } = useEarnRules();
  const coins = rules?.find((r) => r.eventType.toUpperCase() === 'SUGGESTION')?.coins;
  const { data: acted } = useQuery({ queryKey: ['site-acted-on'], queryFn: siteService.actedOn });
  const { data: mine } = useQuery({ queryKey: ['site-my-suggestions'], queryFn: siteService.mySuggestions, enabled: isAuthenticated });

  const errors: string[] = [];
  if (text.trim().length < 5) errors.push('Tell us a little more (at least 5 characters).');
  if (text.length > 500) errors.push('Please keep it under 500 characters.');

  const send = useMutation({
    mutationFn: () => siteService.submitSuggestion(text.trim(), category),
    onSuccess: (r) => {
      setText(''); setShowErrors(false);
      void qc.invalidateQueries({ queryKey: ['site-my-suggestions'] });
      void qc.invalidateQueries({ queryKey: ['site-next-steps'] });
      void withToast(Promise.resolve(r), r.coinsAwarded > 0 ? `Thank you! +${r.coinsAwarded} coins` : 'Thank you for the idea');
    },
  });

  const submit = () => {
    setShowErrors(true);
    if (errors.length > 0) return;
    if (!isAuthenticated) { navigate('/login?redirect=/suggest'); return; }
    send.mutate();
  };

  return (
    <div className="page page--form">
      <p className="num-label">Suggest an idea</p>
      <h1 className="h-display h-section">What should we try next?</h1>
      <p className="mt-2 text-muted-foreground">A dish, a playlist, a plug point, later hours. {coins ? `Sharing an idea earns ${coins} coins, whatever the idea.` : 'We read every one.'}</p>
      <form className="mt-6 space-y-4" noValidate onSubmit={(e) => { e.preventDefault(); submit(); }}>
        {showErrors && <FormAlert errors={errors} />}
        <div>
          <Label htmlFor="s-cat">About</Label>
          <select id="s-cat" className="w-full rounded-sm border border-input bg-background p-2" value={category} onChange={(e) => setCategory(e.target.value)}>{CATS.map(([v, l]) => <option key={v} value={v}>{l}</option>)}</select>
        </div>
        <div><Label htmlFor="s-text">Your idea</Label><Textarea id="s-text" rows={5} maxLength={500} value={text} onChange={(e) => setText(e.target.value)} className={showErrors && errors.length ? 'field-error' : ''} /></div>
        <Button type="submit" disabled={send.isPending}>{isAuthenticated ? 'Send idea' : 'Log in to send'}</Button>
      </form>

      {mine && mine.length > 0 && (
        <section className="mt-10"><h2 className="h-display text-2xl">Your ideas</h2>
          <ul className="mt-3 space-y-2">{mine.map((s) => <li key={s.id} className="rounded-sm border rule-amber p-3 text-sm"><span className="text-primary">{s.status}</span> · {s.text}</li>)}</ul>
        </section>
      )}
      <section className="mt-10">
        <h2 className="h-display text-2xl">Ideas we acted on</h2>
        {acted && acted.length > 0 ? (
          <ul className="mt-3 space-y-2">{acted.map((s) => <li key={s.id} className="rounded-sm border rule-amber p-3 text-sm"><span className="text-primary">{s.status === 'DONE' ? 'Done' : 'Planned'}</span> · {s.text}{s.publicNote ? <span className="block text-muted-foreground">{s.publicNote}</span> : null}</li>)}</ul>
        ) : <p className="mt-2 text-muted-foreground">Nothing yet. Your idea could be the first.</p>}
      </section>
      <p className="mt-8 text-sm"><Link to="/account" className="underline">My account</Link> · <Link to="/support" className="underline">Support</Link></p>
    </div>
  );
}
