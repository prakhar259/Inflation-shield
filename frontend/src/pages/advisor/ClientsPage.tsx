import { useState, type FormEvent } from 'react';
import { advisorApi, workRequestApi } from '../../api/endpoints';
import type { ClientSummary, RebalancePreview } from '../../api/types';
import { useAction, useApi } from '../../api/useApi';
import { MixText } from '../../components/AllocationChart';
import { Card } from '../../components/Card';
import { Async, Empty, ErrorBanner, SuccessBanner } from '../../components/Feedback';
import { formatDate, formatMoney, formatSignedMoney, isNegative, validateAmount } from '../../components/format';
import { PortfolioDetails } from '../investor/PortfolioDetails';

function PreviewTable({ preview }: { preview: RebalancePreview }) {
  const rows = [
    { label: 'Fixed deposits', now: preview.currentValues.fixedDeposit, after: preview.targetValues.fixedDeposit, delta: preview.deltas.fixedDeposit },
    { label: 'Mutual funds', now: preview.currentValues.mutualFund, after: preview.targetValues.mutualFund, delta: preview.deltas.mutualFund },
    { label: 'Stocks', now: preview.currentValues.stock, after: preview.targetValues.stock, delta: preview.deltas.stock },
  ];
  return (
    <div className="table-wrap">
      <table>
        <thead><tr><th>Asset</th><th className="num">Now</th><th className="num">Change</th><th className="num">After</th></tr></thead>
        <tbody>
          {rows.map((r) => (
            <tr key={r.label}>
              <td>{r.label}</td>
              <td className="num">{formatMoney(r.now)}</td>
              <td className={`num ${isNegative(r.delta) ? 'bad' : 'good'}`}>{formatSignedMoney(r.delta)}</td>
              <td className="num">{formatMoney(r.after)}</td>
            </tr>
          ))}
          <tr className="total-row">
            <td>Total</td>
            <td className="num">{formatMoney(preview.currentValues.total)}</td>
            <td className="num">{formatSignedMoney(preview.deltas.total)}</td>
            <td className="num">{formatMoney(preview.targetValues.total)}</td>
          </tr>
        </tbody>
      </table>
    </div>
  );
}

function RebalancePanel({ client, onSent }: { client: ClientSummary; onSent: () => void }) {
  const [contributionInput, setContributionInput] = useState('');
  const [contribution, setContribution] = useState<string | undefined>(undefined);
  const [inputError, setInputError] = useState<string | null>(null);
  const [message, setMessage] = useState('');
  const [sent, setSent] = useState<string | null>(null);
  const preview = useApi(() => advisorApi.preview(client.investorId, contribution), [client.investorId, contribution]);
  const portfolio = useApi(() => advisorApi.clientPortfolio(client.investorId), [client.investorId]);
  const send = useAction();

  const applyContribution = (e: FormEvent) => {
    e.preventDefault();
    const v = contributionInput.trim();
    if (!v || v === '0') {
      setInputError(null);
      setContribution(undefined);
      return;
    }
    const err = validateAmount(v, 'New money');
    setInputError(err);
    if (!err) setContribution(v);
  };

  const submit = async () => {
    const r = await send.run(() => workRequestApi.createRebalance(client.investorId, contribution, message.trim() || undefined));
    if (r) {
      setSent(`Rebalance request #${r.id} sent to ${client.name} for approval.`);
      setMessage('');
      onSent();
    }
  };

  return (
    <>
      <Card title={`Rebalance ${client.name}`}>
        <form className="inline-form" onSubmit={applyContribution} noValidate>
          <label className="field field-inline">
            <span>New money with this rebalance (₹)</span>
            <input inputMode="decimal" value={contributionInput} onChange={(e) => setContributionInput(e.target.value)} placeholder="0" />
          </label>
          <button type="submit" className="btn btn-small">Recalculate</button>
          {inputError && <small className="field-error">{inputError}</small>}
        </form>
        <Async state={preview} label="Calculating amounts">
          {(p) => (
            <>
              <dl className="details-grid">
                <dt>Current mix</dt><dd><MixText allocation={p.actual} /></dd>
                <dt>Target mix</dt><dd><MixText allocation={p.target} /></dd>
                <dt>Drift</dt><dd>{p.driftPercent} points {p.needsRebalance ? <span className="badge badge-rejected">over threshold</span> : <span className="badge badge-completed">ok</span>}</dd>
                <dt>Mode</dt><dd>{p.mode === 'FULL_REBALANCE' ? 'Full rebalance (buy and sell)' : 'New money only (no selling)'}</dd>
              </dl>
              <PreviewTable preview={p} />
              {p.notes.map((n) => <p key={n} className="muted small">{n}</p>)}
            </>
          )}
        </Async>
        <label className="field">
          <span>Message to the investor (optional)</span>
          <textarea rows={2} maxLength={1000} value={message} onChange={(e) => setMessage(e.target.value)} />
        </label>
        <ErrorBanner message={send.error} />
        <SuccessBanner message={sent} />
        <button type="button" className="btn btn-primary" onClick={submit}
          disabled={send.busy || client.hasOpenRebalance || preview.loading || !!preview.error}>
          {send.busy ? 'Sending…' : client.hasOpenRebalance ? 'A rebalance is already open' : 'Send rebalance request'}
        </button>
      </Card>
      <Async state={portfolio} label="Loading portfolio">
        {(p) => <PortfolioDetails p={p} showHistory={false} />}
      </Async>
    </>
  );
}

export function ClientsPage() {
  const state = useApi(() => advisorApi.clients());
  const [selectedId, setSelectedId] = useState<number | null>(null);

  return (
    <div className="page">
      <h1>Clients</h1>
      <p className="muted">Portfolios that drift 5 or more points from their target mix are flagged for a yearly rebalance.</p>
      <Card title="My investors">
        <Async state={state} label="Loading clients">
          {(clients) => clients.length === 0 ? <Empty>No investors are assigned to you.</Empty> : (
            <div className="table-wrap">
              <table>
                <thead>
                  <tr><th>Investor</th><th>Age</th><th className="num">Value</th><th>Current mix</th><th>Target mix</th><th>Drift</th><th>Last rebalanced</th><th /></tr>
                </thead>
                <tbody>
                  {clients.map((c) => (
                    <tr key={c.investorId} className={selectedId === c.investorId ? 'selected' : ''}>
                      <td>{c.name}</td>
                      <td>{c.age}</td>
                      <td className="num">{formatMoney(c.totalValue)}</td>
                      <td><MixText allocation={c.actual} /></td>
                      <td><MixText allocation={c.target} /></td>
                      <td>
                        {c.driftPercent} pts{' '}
                        {c.hasOpenRebalance ? <span className="badge badge-approved">rebalance open</span>
                          : c.needsRebalance ? <span className="badge badge-rejected">needs rebalance</span>
                            : <span className="badge badge-completed">on track</span>}
                      </td>
                      <td>{formatDate(c.lastRebalancedOn)}</td>
                      <td><button type="button" className="btn btn-small" onClick={() => setSelectedId(c.investorId)}>Review</button></td>
                    </tr>
                  ))}
                </tbody>
              </table>
            </div>
          )}
        </Async>
      </Card>
      {selectedId !== null && state.data && (() => {
        const client = state.data.find((c) => c.investorId === selectedId);
        return client ? <RebalancePanel key={client.investorId} client={client} onSent={state.reload} /> : null;
      })()}
    </div>
  );
}
