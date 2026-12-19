import { Cell, Legend, Pie, PieChart, ResponsiveContainer, Tooltip } from 'recharts';
import type { AllocationDto } from '../api/types';
import { formatPercent } from './format';

export const ASSET_COLORS = { fd: '#2f6fd6', mf: '#1f9e89', stock: '#e0892a' };

/** Pie of an allocation. Number() is used only to size the slices; labels show the backend strings. */
export function AllocationPie({ allocation, title }: { allocation: AllocationDto; title: string }) {
  const data = [
    { key: 'fd', name: 'Fixed deposits', label: allocation.fdPercent, value: Number(allocation.fdPercent) },
    { key: 'mf', name: 'Mutual funds', label: allocation.mfPercent, value: Number(allocation.mfPercent) },
    { key: 'stock', name: 'Stocks', label: allocation.stockPercent, value: Number(allocation.stockPercent) },
  ].filter((d) => d.value > 0);
  return (
    <figure className="chart-figure">
      <figcaption>{title}</figcaption>
      <div className="chart-box">
        <ResponsiveContainer width="100%" height={220}>
          <PieChart>
            <Pie data={data} dataKey="value" nameKey="name" innerRadius={50} outerRadius={80} paddingAngle={2}
              isAnimationActive={false}>
              {data.map((d) => (
                <Cell key={d.key} fill={ASSET_COLORS[d.key as keyof typeof ASSET_COLORS]} />
              ))}
            </Pie>
            <Tooltip formatter={(_v, _n, item) => formatPercent((item.payload as { label: string }).label)} />
            <Legend verticalAlign="bottom" height={28} />
          </PieChart>
        </ResponsiveContainer>
      </div>
    </figure>
  );
}

/** Compact text version of a mix, e.g. "FD 20% · MF 40% · Stocks 40%". */
export function MixText({ allocation }: { allocation: AllocationDto | null }) {
  if (!allocation) return <span className="muted">No holdings yet</span>;
  return (
    <span className="mix">
      <span className="mix-part"><span className="dot dot-fd" />FD {formatPercent(allocation.fdPercent)}</span>
      <span className="mix-part"><span className="dot dot-mf" />MF {formatPercent(allocation.mfPercent)}</span>
      <span className="mix-part"><span className="dot dot-stock" />Stocks {formatPercent(allocation.stockPercent)}</span>
    </span>
  );
}
