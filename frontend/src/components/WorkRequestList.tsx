import { useState, type ReactNode } from 'react';
import type { WorkRequest } from '../api/types';
import { workRequestApi } from '../api/endpoints';
import { useAction } from '../api/useApi';
import { StatusBadge } from './Card';
import { ErrorBanner, Empty } from './Feedback';
import { REQUEST_LABEL, formatDateTime, formatMoney, formatSignedMoney } from './format';

type ActionKind = 'approve' | 'reject' | 'complete' | 'cancel';

const MONEY_KEYS = new Set(['amount', 'fdDelta', 'mfDelta', 'stockDelta', 'contribution', 'executedAmount', 'executedPrice', 'executedNav']);
const SIGNED_KEYS = new Set(['fdDelta', 'mfDelta', 'stockDelta']);
const DETAIL_LABEL: Record<string, string> = {
  amount: 'Amount', ratePercent: 'Rate %', tenureMonths: 'Tenure (months)', compoundingPerYear: 'Compounding / year',
  symbol: 'Symbol', schemeCode: 'Scheme', side: 'Side', executedQuantity: 'Shares filled', executedPrice: 'Fill price',
  executedAmount: 'Executed amount', executedUnits: 'Units allotted', executedNav: 'NAV', targetFdPercent: 'Target FD %',
  targetMfPercent: 'Target MF %', targetStockPercent: 'Target stocks %', fdDelta: 'FD change', mfDelta: 'MF change',
  stockDelta: 'Stocks change', contribution: 'New money', driftPercent: 'Drift (points)', mode: 'Mode',
  question: 'Question', answer: 'Answer',
};

function DetailValue({ k, v }: { k: string; v: string }) {
  if (SIGNED_KEYS.has(k)) return <>{formatSignedMoney(v)}</>;
  if (MONEY_KEYS.has(k)) return <>{formatMoney(v)}</>;
  return <>{v.replace('_', ' ')}</>;
}

function RequestRow({ request, onChanged, showInvestor, noteRequiredFor }: {
  request: WorkRequest;
  onChanged: () => void;
  showInvestor: boolean;
  noteRequiredFor?: ActionKind;
}) {
  const [open, setOpen] = useState(false);
  const [pending, setPending] = useState<ActionKind | null>(null);
  const [note, setNote] = useState('');
  const [children, setChildren] = useState<WorkRequest[] | null>(null);
  const action = useAction();
  const childLoad = useAction();

  const toggle = async () => {
    const next = !open;
    setOpen(next);
    if (next && request.type === 'REBALANCE' && request.status !== 'PENDING' && children === null) {
      const list = await childLoad.run(() => workRequestApi.children(request.id));
      if (list) setChildren(list);
    }
  };

  const submit = async () => {
    if (!pending) return;
    if (pending === noteRequiredFor && !note.trim()) {
      action.setError('Please write a note first');
      return;
    }
    const fn = workRequestApi[pending];
    const result = await action.run(() => fn(request.id, note.trim() || undefined));
    if (result) {
      setPending(null);
      setNote('');
      onChanged();
    }
  };

  const actions: { kind: ActionKind; label: string; show: boolean; style: string }[] = [
    { kind: 'approve', label: 'Approve', show: request.canApprove, style: 'btn-primary' },
    { kind: 'complete', label: request.type === 'ADVISORY' ? 'Answer' : 'Execute', show: request.canComplete, style: 'btn-primary' },
    { kind: 'reject', label: 'Reject', show: request.canReject, style: 'btn-danger' },
    { kind: 'cancel', label: 'Cancel', show: request.canCancel, style: 'btn-ghost' },
  ];
  const visible = actions.filter((a) => a.show);

  return (
    <li className={`request ${request.status === 'PENDING' ? 'request-pending' : ''}`}>
      <div className="request-main">
        <button type="button" className="request-toggle" onClick={toggle} aria-expanded={open}>
          <span className="request-id">#{request.id}</span>
          <span className="request-type">{REQUEST_LABEL[request.type]}</span>
          <span className="request-summary">{request.summary}</span>
        </button>
        <div className="request-meta">
          {showInvestor && request.investorName && <span className="muted">{request.investorName}</span>}
          <span className="muted">{formatDateTime(request.createdAt)}</span>
          <StatusBadge status={request.status} />
        </div>
      </div>

      {visible.length > 0 && pending === null && (
        <div className="request-actions">
          {visible.map((a) => (
            <button key={a.kind} type="button" className={`btn btn-small ${a.style}`} onClick={() => setPending(a.kind)}>
              {a.label}
            </button>
          ))}
        </div>
      )}

      {pending && (
        <div className="request-confirm">
          <label className="field">
            <span>
              {pending === noteRequiredFor ? 'Answer (required)' : 'Note (optional)'}
            </span>
            <textarea rows={pending === noteRequiredFor ? 3 : 2} maxLength={1000} value={note}
              onChange={(e) => setNote(e.target.value)} />
          </label>
          <ErrorBanner message={action.error} />
          <div className="row-gap">
            <button type="button" className={`btn btn-small ${pending === 'reject' ? 'btn-danger' : 'btn-primary'}`}
              disabled={action.busy} onClick={submit}>
              {action.busy ? 'Working…' : `Confirm ${pending}`}
            </button>
            <button type="button" className="btn btn-small btn-ghost" disabled={action.busy}
              onClick={() => { setPending(null); action.setError(null); }}>
              Back
            </button>
          </div>
        </div>
      )}

      {open && (
        <div className="request-details">
          <dl className="details-grid">
            <dt>From</dt><dd>{request.senderName}</dd>
            <dt>To</dt><dd>{request.receiver}</dd>
            {request.parentId && (<><dt>Part of</dt><dd>Rebalance #{request.parentId}</dd></>)}
            {Object.entries(request.details).map(([k, v]) => (
              <FragmentRow key={k} label={DETAIL_LABEL[k] ?? k} value={<DetailValue k={k} v={v} />} />
            ))}
            {request.message && request.type !== 'ADVISORY' && (<><dt>Message</dt><dd>{request.message}</dd></>)}
            {request.resolutionNote && request.type !== 'ADVISORY' && (<><dt>Result</dt><dd>{request.resolutionNote}</dd></>)}
            {request.handledBy && (<><dt>Handled by</dt><dd>{request.handledBy}</dd></>)}
            {request.resolvedAt && (<><dt>Resolved</dt><dd>{formatDateTime(request.resolvedAt)}</dd></>)}
          </dl>
          {childLoad.busy && <p className="muted">Loading orders…</p>}
          <ErrorBanner message={childLoad.error} />
          {children && children.length > 0 && (
            <div className="child-orders">
              <h4>Orders</h4>
              <ul>
                {children.map((c) => (
                  <li key={c.id}>
                    <span>#{c.id} {c.summary}</span> <StatusBadge status={c.status} />
                    {c.resolutionNote && <span className="muted"> — {c.resolutionNote}</span>}
                  </li>
                ))}
              </ul>
            </div>
          )}
        </div>
      )}
    </li>
  );
}

function FragmentRow({ label, value }: { label: string; value: ReactNode }) {
  return (
    <>
      <dt>{label}</dt>
      <dd>{value}</dd>
    </>
  );
}

/** List of work requests with expandable details and the actions the backend allows. */
export function WorkRequestList({ requests, onChanged, empty = 'Nothing here yet.', showInvestor = true, noteRequiredFor }: {
  requests: WorkRequest[];
  onChanged: () => void;
  empty?: string;
  showInvestor?: boolean;
  noteRequiredFor?: ActionKind;
}) {
  if (requests.length === 0) return <Empty>{empty}</Empty>;
  return (
    <ul className="request-list">
      {requests.map((r) => (
        <RequestRow key={r.id} request={r} onChanged={onChanged} showInvestor={showInvestor}
          noteRequiredFor={r.type === 'ADVISORY' ? noteRequiredFor : undefined} />
      ))}
    </ul>
  );
}
