import { useState, type FormEvent } from 'react';
import { marketApi } from '../../api/endpoints';
import { useAction, useApi } from '../../api/useApi';
import { Card } from '../../components/Card';
import { Async, ErrorBanner, SuccessBanner } from '../../components/Feedback';
import { ExecutorQueue } from '../../components/ExecutorQueue';
import { PricesTable } from '../../components/PricesCard';
import { formatMoney } from '../../components/format';

function NavForm({ onUpdated, schemes }: { onUpdated: () => void; schemes: { code: string; name: string }[] }) {
  const [scheme, setScheme] = useState(schemes[0]?.code ?? '');
  const [nav, setNav] = useState('');
  const [error, setError] = useState<string | null>(null);
  const [done, setDone] = useState<string | null>(null);
  const action = useAction();

  const submit = async (e: FormEvent) => {
    e.preventDefault();
    const v = nav.trim();
    if (!/^\d{1,10}(\.\d{1,4})?$/.test(v) || !/[1-9]/.test(v)) {
      setError('NAV must be a positive number with at most 4 decimals');
      return;
    }
    setError(null);
    const q = await action.run(() => marketApi.updateNav(scheme, v));
    if (q) {
      setDone(`${q.code} NAV is now ${formatMoney(q.price)}. All holdings of this scheme were revalued.`);
      setNav('');
      onUpdated();
    }
  };

  return (
    <form className="inline-form" onSubmit={submit} noValidate>
      <label className="field field-inline">
        <span>Scheme</span>
        <select value={scheme} onChange={(e) => setScheme(e.target.value)}>
          {schemes.map((s) => <option key={s.code} value={s.code}>{s.code} — {s.name}</option>)}
        </select>
      </label>
      <label className="field field-inline">
        <span>New NAV</span>
        <input inputMode="decimal" value={nav} onChange={(e) => setNav(e.target.value)} placeholder="245.3120" />
      </label>
      <button type="submit" className="btn btn-primary" disabled={action.busy}>{action.busy ? 'Publishing…' : 'Publish NAV'}</button>
      {error && <small className="field-error">{error}</small>}
      <ErrorBanner message={action.error} />
      <SuccessBanner message={done} />
    </form>
  );
}

export function FundManagerPage() {
  const prices = useApi(() => marketApi.prices());
  return (
    <div className="page">
      <h1>Mutual fund operations</h1>
      <ExecutorQueue type="SIP"
        description="Investments are allotted at today's NAV (units rounded down to 4 decimals); redemptions pay out units x NAV." />
      <Card title="Publish NAV">
        <Async state={prices} label="Loading schemes">
          {(p) => (
            <>
              <NavForm schemes={p.funds} onUpdated={prices.reload} />
              <PricesTable prices={p} show="funds" />
            </>
          )}
        </Async>
      </Card>
    </div>
  );
}
