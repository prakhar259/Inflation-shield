import { ExecutorQueue } from '../../components/ExecutorQueue';

export function BankOfficerPage() {
  return (
    <div className="page">
      <h1>Fixed deposit requests</h1>
      <ExecutorQueue type="FD_OPEN"
        description="Executing a request opens the fixed deposit in the investor's portfolio from today at the stated rate and tenure." />
    </div>
  );
}
