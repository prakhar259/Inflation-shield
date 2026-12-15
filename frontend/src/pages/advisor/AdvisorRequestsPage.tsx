import { workRequestApi } from '../../api/endpoints';
import { useApi } from '../../api/useApi';
import { Card } from '../../components/Card';
import { Async } from '../../components/Feedback';
import { WorkRequestList } from '../../components/WorkRequestList';

export function AdvisorRequestsPage() {
  const state = useApi(() => workRequestApi.inbox());
  return (
    <div className="page">
      <h1>Requests</h1>
      <Async state={state} label="Loading requests">
        {(all) => {
          const questions = all.filter((r) => r.type === 'ADVISORY');
          const open = questions.filter((r) => r.status === 'PENDING');
          const rebalances = all.filter((r) => r.type === 'REBALANCE');
          return (
            <>
              <Card title={`Questions to answer (${open.length})`} className={open.length ? 'card-highlight' : ''}>
                <WorkRequestList requests={open} onChanged={state.reload} empty="No open questions." noteRequiredFor="complete" />
              </Card>
              <Card title="Rebalances I proposed">
                <WorkRequestList requests={rebalances} onChanged={state.reload} empty="You have not proposed any rebalances yet." />
              </Card>
              <Card title="Answered questions">
                <WorkRequestList requests={questions.filter((r) => r.status !== 'PENDING')} onChanged={state.reload} empty="None yet." />
              </Card>
            </>
          );
        }}
      </Async>
    </div>
  );
}
