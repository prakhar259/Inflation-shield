import { useState, type FormEvent } from 'react';
import { workRequestApi } from '../../api/endpoints';
import { useAction, useApi } from '../../api/useApi';
import { Card } from '../../components/Card';
import { Async, ErrorBanner, SuccessBanner } from '../../components/Feedback';
import { WorkRequestList } from '../../components/WorkRequestList';

function AskAdvisor({ onSent }: { onSent: () => void }) {
  const [question, setQuestion] = useState('');
  const [error, setError] = useState<string | null>(null);
  const [sent, setSent] = useState(false);
  const action = useAction();

  const submit = async (e: FormEvent) => {
    e.preventDefault();
    if (!question.trim()) {
      setError('Write your question first');
      return;
    }
    setError(null);
    const r = await action.run(() => workRequestApi.createAdvisory(question.trim()));
    if (r) {
      setQuestion('');
      setSent(true);
      onSent();
    }
  };

  return (
    <Card title="Ask your advisor">
      <form onSubmit={submit} noValidate>
        <label className="field">
          <span>Question</span>
          <textarea rows={3} maxLength={1000} value={question} onChange={(e) => { setQuestion(e.target.value); setSent(false); }} />
          {error && <small className="field-error">{error}</small>}
        </label>
        <button type="submit" className="btn btn-primary" disabled={action.busy}>{action.busy ? 'Sending…' : 'Send question'}</button>
      </form>
      <ErrorBanner message={action.error} />
      {sent && <SuccessBanner message="Question sent to the advisory desk." />}
    </Card>
  );
}

export function InvestorRequestsPage() {
  const state = useApi(() => workRequestApi.inbox());
  return (
    <div className="page">
      <h1>Requests</h1>
      <Async state={state} label="Loading requests">
        {(all) => {
          const toApprove = all.filter((r) => r.canApprove);
          return (
            <>
              <Card title={`Waiting for your approval (${toApprove.length})`} className={toApprove.length ? 'card-highlight' : ''}>
                <WorkRequestList requests={toApprove} onChanged={state.reload}
                  empty="No rebalance proposals waiting for you." showInvestor={false} />
              </Card>
              <AskAdvisor onSent={state.reload} />
              <Card title="All requests about my portfolio">
                <WorkRequestList requests={all.filter((r) => !r.canApprove)} onChanged={state.reload} showInvestor={false} />
              </Card>
            </>
          );
        }}
      </Async>
    </div>
  );
}
