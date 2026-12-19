import { useState, type FormEvent } from 'react';
import { portfolioApi } from '../../api/endpoints';
import type { ContributionResult } from '../../api/types';
import { useAction, useApi } from '../../api/useApi';
import { MixText } from '../../components/AllocationChart';
import { Card } from '../../components/Card';
import { Async, Empty, ErrorBanner, SuccessBanner } from '../../components/Feedback';
import { REQUEST_LABEL, formatDate, formatMoney, validateAmount } from '../../components/format';

function ContributionForm() {
  const [amount, setAmount] = useState('');
  const [error, setError] = useState<string | null>(null);
  const [result, setResult] = useState<ContributionResult | null>(null);
  const action = useAction();

  const submit = async (e: FormEvent) => {
    e.preventDefault();
    const err = validateAmount(amount);
    setError(err);
    if (err) return;
    const r = await action.run(() => portfolioApi.contribute(amount.trim()));
    if (r) {
      setResult(r);
      setAmount('');
    }
  };

  return (
    <Card title="Invest this month's contribution">
      <p className="muted">The amount is split by your final mix and sent to the bank, fund house and broker.</p>
      <form className="inline-form" onSubmit={submit} noValidate>
        <label className="field field-inline">
          <span>Amount ($)</span>
          <input inputMode="decimal" value={amount} onChange={(e) => setAmount(e.target.value)} placeholder="15000" />
        </label>
        <button type="submit" className="btn btn-primary" disabled={action.busy}>{action.busy ? 'Sending…' : 'Invest'}</button>
      </form>
      {error && <small className="field-error">{error}</small>}
      <ErrorBanner message={action.error} />
      {result && (
        <div className="result">
          <SuccessBanner message={`Sent ${result.requests.length} order(s) for ${formatMoney(result.split.total)}.`} />
          <dl className="details-grid">
            <dt>Mix</dt><dd><MixText allocation={result.mix} /></dd>
            <dt>Fixed deposit</dt><dd>{formatMoney(result.split.fixedDeposit)}</dd>
            <dt>Mutual funds</dt><dd>{formatMoney(result.split.mutualFund)}</dd>
            <dt>Stocks</dt><dd>{formatMoney(result.split.stock)}</dd>
          </dl>
          <ul className="plain">
            {result.requests.map((r) => <li key={r.id}>#{r.id} {REQUEST_LABEL[r.type]}: {r.summary}</li>)}
          </ul>
          {result.notes.map((n) => <p key={n} className="muted small">{n}</p>)}
        </div>
      )}
    </Card>
  );
}

function MonthlyPlanForm() {
  const portfolio = useApi(() => portfolioApi.get());
  const [amount, setAmount] = useState('');
  const [error, setError] = useState<string | null>(null);
  const [saved, setSaved] = useState<string | null>(null);
  const action = useAction();

  const submit = async (e: FormEvent) => {
    e.preventDefault();
    const v = amount.trim();
    const err = v === '0' ? null : validateAmount(v, 'Monthly amount');
    setError(err);
    if (err) return;
    const r = await action.run(() => portfolioApi.setMonthly(v));
    if (r) {
      setSaved(`Monthly plan saved: ${formatMoney(r.monthlyContribution)}. Projections now use this amount.`);
      setAmount('');
      portfolio.reload();
    }
  };

  return (
    <Card title="Monthly plan">
      <Async state={portfolio} label="Loading plan">
        {(p) => <p>Current plan: <strong>{formatMoney(p.monthlyContribution)}</strong> a month.</p>}
      </Async>
      <form className="inline-form" onSubmit={submit} noValidate>
        <label className="field field-inline">
          <span>New monthly amount ($)</span>
          <input inputMode="decimal" value={amount} onChange={(e) => setAmount(e.target.value)} />
        </label>
        <button type="submit" className="btn" disabled={action.busy}>{action.busy ? 'Saving…' : 'Save'}</button>
      </form>
      {error && <small className="field-error">{error}</small>}
      <ErrorBanner message={action.error} />
      <SuccessBanner message={saved} />
    </Card>
  );
}

function LumpSum() {
  const plan = useApi(() => portfolioApi.lumpSumPlan());
  const [amount, setAmount] = useState('');
  const [error, setError] = useState<string | null>(null);
  const action = useAction();

  const submit = async (e: FormEvent) => {
    e.preventDefault();
    const err = validateAmount(amount, 'Lump sum', '1000');
    setError(err);
    if (err) return;
    if (!window.confirm(`Invest ${formatMoney(amount.trim())} as a lump sum over 12 months?`)) return;
    const r = await action.run(() => portfolioApi.investLumpSum(amount.trim()));
    if (r) {
      setAmount('');
      plan.reload();
    }
  };

  return (
    <Card title="Lump sum">
      <p className="muted">The FD part is invested on day one; the mutual fund and stock parts are spread evenly over 12 months.</p>
      <form className="inline-form" onSubmit={submit} noValidate>
        <label className="field field-inline">
          <span>Amount ($)</span>
          <input inputMode="decimal" value={amount} onChange={(e) => setAmount(e.target.value)} placeholder="500000" />
        </label>
        <button type="submit" className="btn btn-primary" disabled={action.busy}>{action.busy ? 'Planning…' : 'Plan & invest'}</button>
      </form>
      {error && <small className="field-error">{error}</small>}
      <ErrorBanner message={action.error} />
      <Async state={plan} label="Loading plan">
        {(rows) => rows.length === 0 ? <Empty>No lump-sum plan yet.</Empty> : (
          <div className="table-wrap">
            <table>
              <thead><tr><th>Due</th><th className="num">FD</th><th className="num">MF</th><th className="num">Stocks</th><th className="num">Total</th><th>Status</th></tr></thead>
              <tbody>
                {rows.map((i) => (
                  <tr key={i.id}>
                    <td>{formatDate(i.dueDate)}</td>
                    <td className="num">{formatMoney(i.amounts.fixedDeposit)}</td>
                    <td className="num">{formatMoney(i.amounts.mutualFund)}</td>
                    <td className="num">{formatMoney(i.amounts.stock)}</td>
                    <td className="num">{formatMoney(i.amounts.total)}</td>
                    <td>{i.executed ? <span className="badge badge-completed">sent</span> : <span className="badge badge-pending">scheduled</span>}</td>
                  </tr>
                ))}
              </tbody>
            </table>
          </div>
        )}
      </Async>
    </Card>
  );
}

export function InvestPage() {
  return (
    <div className="page">
      <h1>Invest</h1>
      <div className="grid-2">
        <ContributionForm />
        <MonthlyPlanForm />
      </div>
      <LumpSum />
    </div>
  );
}
