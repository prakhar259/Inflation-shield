import { useState } from 'react';
import { marketApi, workRequestApi } from '../../api/endpoints';
import { useAction, useApi } from '../../api/useApi';
import { useAuth } from '../../auth/AuthContext';
import { Card } from '../../components/Card';
import { Async, ErrorBanner, SuccessBanner } from '../../components/Feedback';
import { PricesCard } from '../../components/PricesCard';
import { WorkRequestList } from '../../components/WorkRequestList';
import { AccountsTab } from './AccountsTab';
import { EcosystemTab } from './EcosystemTab';
import { OrganizationsTab } from './OrganizationsTab';

type Tab = 'ecosystem' | 'organizations' | 'accounts' | 'requests' | 'market';

function RequestsTab() {
  const state = useApi(() => workRequestApi.inbox());
  return (
    <Card title="Recent work requests">
      <Async state={state} label="Loading requests">
        {(list) => <WorkRequestList requests={list} onChanged={state.reload} />}
      </Async>
    </Card>
  );
}

function MarketTab() {
  const action = useAction();
  const [done, setDone] = useState<string | null>(null);
  const [key, setKey] = useState(0);
  return (
    <>
      <Card title="Price refresh">
        <p className="muted">Prices refresh on a schedule. Refreshing now also revalues every holding.</p>
        <button type="button" className="btn" disabled={action.busy}
          onClick={async () => { if (await action.run(() => marketApi.refresh())) { setDone('Prices refreshed and holdings revalued.'); setKey((k) => k + 1); } }}>
          {action.busy ? 'Refreshing…' : 'Refresh now'}
        </button>
        <ErrorBanner message={action.error} />
        <SuccessBanner message={done} />
      </Card>
      <PricesCard key={key} show="both" />
    </>
  );
}

export function AdminPage() {
  const { user } = useAuth();
  const isSystemAdmin = user?.role === 'SYSTEM_ADMIN';
  const [tab, setTab] = useState<Tab>('ecosystem');
  const tabs: { id: Tab; label: string }[] = [
    { id: 'ecosystem', label: isSystemAdmin ? 'Networks & enterprises' : 'My enterprise' },
    { id: 'organizations', label: 'Organizations' },
    { id: 'accounts', label: 'Accounts' },
    { id: 'requests', label: 'Work requests' },
    ...(isSystemAdmin ? [{ id: 'market' as Tab, label: 'Market data' }] : []),
  ];
  return (
    <div className="page">
      <h1>{isSystemAdmin ? 'Ecosystem administration' : `${user?.enterprise ?? 'Enterprise'} administration`}</h1>
      <div className="tabs" role="tablist">
        {tabs.map((t) => (
          <button key={t.id} type="button" role="tab" aria-selected={tab === t.id} className={tab === t.id ? 'active' : ''}
            onClick={() => setTab(t.id)}>{t.label}</button>
        ))}
      </div>
      {tab === 'ecosystem' && <EcosystemTab isSystemAdmin={isSystemAdmin} />}
      {tab === 'organizations' && <OrganizationsTab />}
      {tab === 'accounts' && <AccountsTab isSystemAdmin={isSystemAdmin} />}
      {tab === 'requests' && <RequestsTab />}
      {tab === 'market' && <MarketTab />}
    </div>
  );
}
