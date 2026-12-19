import { useState, type FormEvent } from 'react';
import { CartesianGrid, Legend, Line, LineChart, ResponsiveContainer, Tooltip, XAxis, YAxis } from 'recharts';
import { portfolioApi } from '../../api/endpoints';
import { useApi } from '../../api/useApi';
import { Card } from '../../components/Card';
import { Async } from '../../components/Feedback';
import { formatMoney, formatPercent, validateAmount } from '../../components/format';

const YEAR_OPTIONS = [5, 10, 20, 30];

function compact(value: number): string {
  if (value >= 1e9) return `$${Math.round(value / 1e7) / 100}B`;
  if (value >= 1e6) return `$${Math.round(value / 1e4) / 100}M`;
  if (value >= 1e3) return `$${Math.round(value / 10) / 100}K`;
  return `$${Math.round(value)}`;
}

/** Nominal vs inflation-adjusted projection from the backend. Numbers only position the lines. */
export function ProjectionChart() {
  const [years, setYears] = useState(10);
  const [monthlyInput, setMonthlyInput] = useState('');
  const [monthly, setMonthly] = useState<string | undefined>(undefined);
  const [inputError, setInputError] = useState<string | null>(null);
  const state = useApi(() => portfolioApi.projections(years, monthly), [years, monthly]);

  const apply = (e: FormEvent) => {
    e.preventDefault();
    if (!monthlyInput.trim()) {
      setInputError(null);
      setMonthly(undefined);
      return;
    }
    const err = monthlyInput.trim() === '0' ? null : validateAmount(monthlyInput, 'Monthly amount');
    setInputError(err);
    if (!err) setMonthly(monthlyInput.trim());
  };

  return (
    <Card
      title="Projection"
      actions={
        <div className="segmented" role="group" aria-label="Years">
          {YEAR_OPTIONS.map((y) => (
            <button key={y} type="button" className={y === years ? 'active' : ''} onClick={() => setYears(y)}>
              {y}y
            </button>
          ))}
        </div>
      }
    >
      <form className="inline-form" onSubmit={apply}>
        <label className="field field-inline">
          <span>Monthly contribution</span>
          <input inputMode="decimal" placeholder="Saved amount" value={monthlyInput}
            onChange={(e) => setMonthlyInput(e.target.value)} />
        </label>
        <button type="submit" className="btn btn-small">Update</button>
        {inputError && <small className="field-error">{inputError}</small>}
      </form>
      <Async state={state} label="Projecting">
        {(p) => {
          const data = p.points.map((pt) => ({
            year: `Y${pt.year}`,
            nominal: Number(pt.nominalValue),
            real: Number(pt.realValue),
            contributed: Number(pt.contributed),
            labels: pt,
          }));
          const last = p.points[p.points.length - 1];
          return (
            <>
              <p className="muted">
                At the target mix ({formatPercent(p.expected.nominalPercent)} a year, {formatPercent(p.expected.realPercent)} after{' '}
                {formatPercent(p.inflationPercent)} inflation) and {formatMoney(p.monthlyContribution)}/month, in {p.years} years you
                would have <strong>{formatMoney(last.nominalValue)}</strong>, worth <strong>{formatMoney(last.realValue)}</strong> in
                today's money. You would have put in {formatMoney(last.contributed)}.
              </p>
              <div className="chart-box">
                <ResponsiveContainer width="100%" height={280}>
                  <LineChart data={data} margin={{ top: 8, right: 16, bottom: 0, left: 8 }}>
                    <CartesianGrid strokeDasharray="3 3" stroke="var(--border)" />
                    <XAxis dataKey="year" tick={{ fill: 'var(--muted)', fontSize: 12 }} />
                    <YAxis tickFormatter={compact} width={70} tick={{ fill: 'var(--muted)', fontSize: 12 }} />
                    <Tooltip
                      formatter={(_v, name, item) => {
                        const pt = (item.payload as { labels: typeof last }).labels;
                        const value = name === 'Nominal' ? pt.nominalValue : name === 'Inflation-adjusted' ? pt.realValue : pt.contributed;
                        return formatMoney(value);
                      }}
                    />
                    <Legend />
                    <Line type="monotone" dataKey="nominal" name="Nominal" stroke="#2f6fd6" strokeWidth={2} dot={false} isAnimationActive={false} />
                    <Line type="monotone" dataKey="real" name="Inflation-adjusted" stroke="#1f9e89" strokeWidth={2} dot={false} isAnimationActive={false} />
                    <Line type="monotone" dataKey="contributed" name="Contributed" stroke="#9aa3ad" strokeDasharray="4 4" dot={false} isAnimationActive={false} />
                  </LineChart>
                </ResponsiveContainer>
              </div>
            </>
          );
        }}
      </Async>
    </Card>
  );
}
