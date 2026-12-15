import { useState, type FormEvent } from 'react';
import { goalApi } from '../../api/endpoints';
import type { Goal } from '../../api/types';
import { useAction, useApi } from '../../api/useApi';
import { MixText } from '../../components/AllocationChart';
import { Card } from '../../components/Card';
import { Async, Empty, ErrorBanner, Loading } from '../../components/Feedback';
import { formatDate, formatMoney, formatPercent, validateAmount } from '../../components/format';

function GoalAllocationPanel({ goal }: { goal: Goal }) {
  const state = useApi(() => goalApi.allocation(goal.id), [goal.id]);
  return (
    <Card title={`Mix for "${goal.name}"`}>
      <Async state={state} label="Working out the mix">
        {(a) => (
          <dl className="details-grid">
            <dt>Your age</dt><dd>{a.age}</dd>
            <dt>Years left</dt><dd>{a.yearsRemaining}</dd>
            <dt>Age mix</dt><dd><MixText allocation={a.ageMix} /></dd>
            <dt>Goal mix</dt><dd><MixText allocation={a.goalMix} /></dd>
            <dt>Final mix</dt>
            <dd><strong><MixText allocation={a.finalMix} /></strong> <span className="muted">(set by {a.decidedBy === 'AGE' ? 'your age' : 'the goal horizon'})</span></dd>
            <dt>Expected return</dt>
            <dd>
              {formatPercent(a.finalReturns.nominalPercent)} nominal, {formatPercent(a.finalReturns.realPercent)} real —{' '}
              <span className={a.finalReturns.beatsInflation ? 'good' : 'bad'}>
                {a.finalReturns.beatsInflation ? 'beats inflation' : 'does not beat inflation'}
              </span>
            </dd>
          </dl>
        )}
      </Async>
    </Card>
  );
}

function NewGoalForm({ onCreated }: { onCreated: () => void }) {
  const [name, setName] = useState('');
  const [amount, setAmount] = useState('');
  const [date, setDate] = useState('');
  const [errors, setErrors] = useState<Record<string, string>>({});
  const action = useAction();

  const submit = async (e: FormEvent) => {
    e.preventDefault();
    const next: Record<string, string> = {};
    if (!name.trim()) next.name = 'Name is required';
    const amountError = validateAmount(amount, 'Target amount', '1000');
    if (amountError) next.targetAmount = amountError;
    if (!date) next.targetDate = 'Target date is required';
    else if (date <= new Date().toISOString().slice(0, 10)) next.targetDate = 'Target date must be in the future';
    setErrors(next);
    if (Object.keys(next).length) return;
    const created = await action.run(() => goalApi.create({ name: name.trim(), targetAmount: amount.trim(), targetDate: date }));
    if (created) {
      setName('');
      setAmount('');
      setDate('');
      onCreated();
    }
  };

  const err = (k: string) => errors[k] ?? action.fieldErrors[k];
  return (
    <Card title="Add a goal">
      <form className="form-grid" onSubmit={submit} noValidate>
        <label className="field">
          <span>Name</span>
          <input value={name} maxLength={80} onChange={(e) => setName(e.target.value)} placeholder="e.g. Child's education" />
          {err('name') && <small className="field-error">{err('name')}</small>}
        </label>
        <label className="field">
          <span>Target amount (₹)</span>
          <input inputMode="decimal" value={amount} onChange={(e) => setAmount(e.target.value)} placeholder="2500000" />
          {err('targetAmount') && <small className="field-error">{err('targetAmount')}</small>}
        </label>
        <label className="field">
          <span>Target date</span>
          <input type="date" value={date} onChange={(e) => setDate(e.target.value)} />
          {err('targetDate') && <small className="field-error">{err('targetDate')}</small>}
        </label>
        <div className="form-actions">
          <button type="submit" className="btn btn-primary" disabled={action.busy}>{action.busy ? 'Saving…' : 'Add goal'}</button>
        </div>
      </form>
      <ErrorBanner message={action.error} />
    </Card>
  );
}

export function GoalsPage() {
  const state = useApi(() => goalApi.list());
  const [selected, setSelected] = useState<Goal | null>(null);
  const remove = useAction();

  const onDelete = async (goal: Goal) => {
    if (!window.confirm(`Delete the goal "${goal.name}"?`)) return;
    const ok = await remove.run(async () => { await goalApi.remove(goal.id); return true; });
    if (ok) {
      if (selected?.id === goal.id) setSelected(null);
      state.reload();
    }
  };

  return (
    <div className="page">
      <h1>Goals</h1>
      <p className="muted">Your nearest upcoming goal sets the goal mix. Goals that are closer get a safer mix with more in fixed deposits.</p>
      <div className="grid-2">
        <Card title="My goals">
          <ErrorBanner message={remove.error} />
          <Async state={state} label="Loading goals">
            {(goals) => goals.length === 0 ? <Empty>No goals yet. Add one to tailor your mix.</Empty> : (
              <div className="table-wrap">
                <table>
                  <thead><tr><th>Goal</th><th>Target</th><th>By</th><th>Years left</th><th /></tr></thead>
                  <tbody>
                    {goals.map((g) => (
                      <tr key={g.id} className={selected?.id === g.id ? 'selected' : ''}>
                        <td>{g.name} {g.primary && <span className="badge badge-approved">drives mix</span>}</td>
                        <td>{formatMoney(g.targetAmount)}</td>
                        <td>{formatDate(g.targetDate)}</td>
                        <td>{g.yearsRemaining}</td>
                        <td className="row-actions">
                          <button type="button" className="btn btn-small" onClick={() => setSelected(g)}>Mix</button>
                          <button type="button" className="btn btn-small btn-ghost" onClick={() => onDelete(g)} disabled={remove.busy}>Delete</button>
                        </td>
                      </tr>
                    ))}
                  </tbody>
                </table>
              </div>
            )}
          </Async>
        </Card>
        {selected ? <GoalAllocationPanel goal={selected} /> : (
          <Card title="Goal mix"><Empty>Pick a goal and choose "Mix" to see how it shapes your allocation.</Empty></Card>
        )}
      </div>
      <NewGoalForm onCreated={state.reload} />
      {state.loading && state.data && <Loading label="Refreshing" />}
    </div>
  );
}
