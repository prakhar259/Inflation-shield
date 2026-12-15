import type { Portfolio } from '../../api/types';
import { AllocationPie, MixText } from '../../components/AllocationChart';
import { Card, Stat } from '../../components/Card';
import { Empty } from '../../components/Feedback';
import { ASSET_LABEL, compareDecimal, formatDate, formatDateTime, formatMoney, formatPercent, formatUnits } from '../../components/format';

/** Stats, allocation pies, holdings and history. Shared by the investor dashboard and the advisor's client view. */
export function PortfolioDetails({ p, showHistory = true }: { p: Portfolio; showHistory?: boolean }) {
  const target = p.targetReturns;
  const hasCash = compareDecimal(p.cashBalance, '0') > 0;
  return (
    <>
      <div className="stats">
        <Stat
          label="Total value"
          value={formatMoney(p.totalValue)}
          hint={`${hasCash ? `incl. ${formatMoney(p.cashBalance)} cash · ` : ''}as of ${formatDate(p.asOf)}`}
        />
        <Stat
          label="Real return at target mix"
          value={formatPercent(target.realPercent)}
          tone={target.beatsInflation ? 'good' : 'bad'}
          hint={`${formatPercent(target.nominalPercent)} nominal vs ${formatPercent(p.inflationPercent)} inflation · ${target.beatsInflation ? 'beats inflation' : 'loses to inflation'}`}
        />
        <Stat
          label="Real return at current mix"
          value={p.actualReturns ? formatPercent(p.actualReturns.realPercent) : '-'}
          tone={p.actualReturns ? (p.actualReturns.beatsInflation ? 'good' : 'bad') : undefined}
          hint={p.actualReturns ? `${formatPercent(p.actualReturns.nominalPercent)} nominal` : 'no holdings yet'}
        />
        <Stat
          label="Drift from target"
          value={`${p.driftPercent} pts`}
          tone={p.needsRebalance ? 'warn' : 'good'}
          hint={p.needsRebalance ? 'rebalance recommended' : 'within threshold'}
        />
      </div>

      <div className="grid-2">
        <Card title="Allocation">
          <div className="pies">
            {p.actualAllocation ? <AllocationPie allocation={p.actualAllocation} title="Current" /> : <Empty>No holdings yet.</Empty>}
            <AllocationPie allocation={p.targetAllocation} title="Target" />
          </div>
        </Card>
        <Card title="Why this target?">
          <dl className="details-grid">
            <dt>Age</dt><dd>{p.age}</dd>
            <dt>Age mix</dt><dd><MixText allocation={p.ageMix} /></dd>
            <dt>Goal</dt><dd>{p.primaryGoal ?? 'No goal set'}</dd>
            <dt>Goal mix</dt><dd>{p.goalMix ? <MixText allocation={p.goalMix} /> : '-'}</dd>
            <dt>Final mix</dt><dd><strong><MixText allocation={p.targetAllocation} /></strong></dd>
            <dt>Values</dt>
            <dd>FD {formatMoney(p.values.fixedDeposit)} · MF {formatMoney(p.values.mutualFund)} · Stocks {formatMoney(p.values.stock)}{hasCash && ` · Cash ${formatMoney(p.cashBalance)}`}</dd>
            <dt>Advisor</dt><dd>{p.advisorName ?? 'Not assigned'}</dd>
            <dt>Monthly plan</dt><dd>{formatMoney(p.monthlyContribution)}</dd>
          </dl>
          <p className="muted small">The final mix is whichever of the age mix and goal mix keeps more in fixed deposits.</p>
        </Card>
      </div>

      <Card title="Holdings">
        {p.holdings.length === 0 && !hasCash ? <Empty>No holdings yet.</Empty> : (
          <div className="table-wrap">
            <table>
              <thead>
                <tr><th>Asset</th><th>Type</th><th>Units / qty</th><th>Price / NAV</th><th>Terms</th><th className="num">Value</th></tr>
              </thead>
              <tbody>
                {p.holdings.map((h) => (
                  <tr key={h.id}>
                    <td>{h.name}{h.code && <span className="muted"> · {h.code}</span>}</td>
                    <td>{ASSET_LABEL[h.type]}</td>
                    <td>{formatUnits(h.quantity)}</td>
                    <td>{h.price ? formatMoney(h.price) : '-'}</td>
                    <td>{h.type === 'FIXED_DEPOSIT' ? `${formatMoney(h.principal)} at ${formatPercent(h.ratePercent)}, matures ${formatDate(h.maturityDate)}` : '-'}</td>
                    <td className="num">{formatMoney(h.value)}</td>
                  </tr>
                ))}
                {hasCash && (
                  <tr>
                    <td>Cash<span className="muted"> · not invested yet</span></td>
                    <td>Cash</td>
                    <td>-</td>
                    <td>-</td>
                    <td>{compareDecimal(p.freeCash, p.cashBalance) < 0
                      ? `${formatMoney(p.freeCash)} free, rest waiting for open orders`
                      : 'Invested at the next rebalance'}</td>
                    <td className="num">{formatMoney(p.cashBalance)}</td>
                  </tr>
                )}
              </tbody>
            </table>
          </div>
        )}
      </Card>

      {showHistory && (
        <Card title="Recent transactions">
          {p.recentTransactions.length === 0 ? <Empty>No transactions yet.</Empty> : (
            <div className="table-wrap">
              <table>
                <thead><tr><th>When</th><th>Type</th><th>Description</th><th className="num">Amount</th></tr></thead>
                <tbody>
                  {p.recentTransactions.map((t) => (
                    <tr key={t.id}>
                      <td>{formatDateTime(t.occurredAt)}</td>
                      <td>{t.type.replace('_', ' ')}</td>
                      <td>{t.description}</td>
                      <td className="num">{formatMoney(t.amount)}</td>
                    </tr>
                  ))}
                </tbody>
              </table>
            </div>
          )}
        </Card>
      )}
    </>
  );
}
