import { ExecutorQueue } from '../../components/ExecutorQueue';
import { PricesCard } from '../../components/PricesCard';

export function BrokerPage() {
  return (
    <div className="page">
      <h1>Trade orders</h1>
      <ExecutorQueue type="TRADE_ORDER"
        description="Orders are filled in whole shares at the current market price. Buys round down; sells round up to cover the amount." />
      <PricesCard show="stocks" />
    </div>
  );
}
