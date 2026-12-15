import { marketApi } from '../api/endpoints';
import { useApi } from '../api/useApi';
import type { Prices } from '../api/types';
import { Card } from './Card';
import { Async } from './Feedback';
import { formatDateTime, formatMoney } from './format';

export function PricesTable({ prices, show }: { prices: Prices; show: 'stocks' | 'funds' | 'both' }) {
  const rows = [
    ...(show !== 'funds' ? prices.stocks.map((q) => ({ ...q, kind: 'Stock' })) : []),
    ...(show !== 'stocks' ? prices.funds.map((q) => ({ ...q, kind: 'NAV' })) : []),
  ];
  return (
    <div className="table-wrap">
      <table>
        <thead><tr><th>Code</th><th>Name</th><th>Kind</th><th className="num">Price</th><th>Updated</th></tr></thead>
        <tbody>
          {rows.map((q) => (
            <tr key={`${q.kind}-${q.code}`}>
              <td>{q.code}</td><td>{q.name}</td><td>{q.kind}</td>
              <td className="num">{formatMoney(q.price)}</td><td>{formatDateTime(q.updatedAt)}</td>
            </tr>
          ))}
        </tbody>
      </table>
    </div>
  );
}

export function PricesCard({ show }: { show: 'stocks' | 'funds' | 'both' }) {
  const state = useApi(() => marketApi.prices());
  return (
    <Card title="Market prices" actions={<button type="button" className="btn btn-small btn-ghost" onClick={state.reload}>Refresh</button>}>
      <Async state={state} label="Loading prices">
        {(p) => (
          <>
            <p className="muted small">Source: {p.provider === 'mock' ? 'seeded demo prices' : 'Finnhub (live)'} · refreshed {formatDateTime(p.lastRefreshed)}</p>
            <PricesTable prices={p} show={show} />
          </>
        )}
      </Async>
    </Card>
  );
}
