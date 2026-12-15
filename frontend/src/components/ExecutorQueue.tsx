import type { WorkRequestType } from '../api/types';
import { workRequestApi } from '../api/endpoints';
import { useApi } from '../api/useApi';
import { Card } from './Card';
import { Async } from './Feedback';
import { WorkRequestList } from './WorkRequestList';

/** Pending and finished orders of one type for the bank officer, broker or fund manager. */
export function ExecutorQueue({ type, description }: { type: WorkRequestType; description: string }) {
  const state = useApi(() => workRequestApi.inbox());
  return (
    <Async state={state} label="Loading queue">
      {(all) => {
        const mine = all.filter((r) => r.type === type);
        const pending = mine.filter((r) => r.status === 'PENDING');
        return (
          <>
            <Card title={`Pending (${pending.length})`} className={pending.length ? 'card-highlight' : ''}
              actions={<button type="button" className="btn btn-small btn-ghost" onClick={state.reload}>Refresh</button>}>
              <p className="muted">{description}</p>
              <WorkRequestList requests={pending} onChanged={state.reload} empty="The queue is empty." />
            </Card>
            <Card title="History">
              <WorkRequestList requests={mine.filter((r) => r.status !== 'PENDING')} onChanged={state.reload} empty="Nothing processed yet." />
            </Card>
          </>
        );
      }}
    </Async>
  );
}
