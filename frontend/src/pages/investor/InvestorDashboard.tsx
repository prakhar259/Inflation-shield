import { Link } from 'react-router-dom';
import { portfolioApi } from '../../api/endpoints';
import { useApi } from '../../api/useApi';
import { Async } from '../../components/Feedback';
import { PortfolioDetails } from './PortfolioDetails';
import { ProjectionChart } from './ProjectionChart';

export function InvestorDashboard() {
  const state = useApi(() => portfolioApi.get());
  return (
    <div className="page">
      <div className="page-head">
        <h1>My portfolio</h1>
        <button type="button" className="btn btn-small btn-ghost" onClick={state.reload} disabled={state.loading}>
          {state.loading ? 'Refreshing…' : 'Refresh'}
        </button>
      </div>
      <Async state={state} label="Loading your portfolio">
        {(p) => (
          <>
            {p.needsRebalance && (
              <div className="alert alert-warn">
                Your mix has drifted {p.driftPercent} points from target. Your advisor will propose a rebalance; you
                can also <Link to="/investor/requests">ask a question</Link>.
              </div>
            )}
            <PortfolioDetails p={p} />
          </>
        )}
      </Async>
      <ProjectionChart />
    </div>
  );
}
