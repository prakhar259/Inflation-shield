import { useState, type FormEvent } from 'react';
import { adminApi } from '../../api/endpoints';
import type { EnterpriseType } from '../../api/types';
import { useAction, useApi } from '../../api/useApi';
import { Card } from '../../components/Card';
import { Async, Empty, ErrorBanner } from '../../components/Feedback';

const ENTERPRISE_TYPES: { value: EnterpriseType; label: string }[] = [
  { value: 'INVESTMENT_PLATFORM', label: 'Investment platform' },
  { value: 'BANK', label: 'Bank' },
  { value: 'BROKERAGE', label: 'Brokerage' },
  { value: 'FUND_HOUSE', label: 'Fund house' },
];

export function EcosystemTab({ isSystemAdmin }: { isSystemAdmin: boolean }) {
  const networks = useApi(() => adminApi.networks());
  const enterprises = useApi(() => adminApi.enterprises());
  const [networkName, setNetworkName] = useState('');
  const [entName, setEntName] = useState('');
  const [entType, setEntType] = useState<EnterpriseType>('BANK');
  const [entNetwork, setEntNetwork] = useState('');
  const [formError, setFormError] = useState<string | null>(null);
  const action = useAction();

  const addNetwork = async (e: FormEvent) => {
    e.preventDefault();
    if (!networkName.trim()) return setFormError('Network name is required');
    setFormError(null);
    if (await action.run(() => adminApi.createNetwork(networkName.trim()))) {
      setNetworkName('');
      networks.reload();
    }
  };

  const addEnterprise = async (e: FormEvent) => {
    e.preventDefault();
    const networkId = Number(entNetwork || networks.data?.[0]?.id);
    if (!entName.trim()) return setFormError('Enterprise name is required');
    if (!networkId) return setFormError('Create a network first');
    setFormError(null);
    if (await action.run(() => adminApi.createEnterprise({ name: entName.trim(), type: entType, networkId }))) {
      setEntName('');
      enterprises.reload();
      networks.reload();
    }
  };

  return (
    <div className="grid-2">
      <Card title="Networks">
        <Async state={networks} label="Loading networks">
          {(list) => list.length === 0 ? <Empty>No networks.</Empty> : (
            <ul className="plain">{list.map((n) => <li key={n.id}><strong>{n.name}</strong> <span className="muted">· {n.enterpriseCount} enterprises</span></li>)}</ul>
          )}
        </Async>
        {isSystemAdmin && (
          <form className="inline-form" onSubmit={addNetwork} noValidate>
            <label className="field field-inline"><span>New network</span>
              <input value={networkName} maxLength={60} onChange={(e) => setNetworkName(e.target.value)} /></label>
            <button type="submit" className="btn btn-small" disabled={action.busy}>Add</button>
          </form>
        )}
      </Card>
      <Card title="Enterprises">
        <Async state={enterprises} label="Loading enterprises">
          {(list) => list.length === 0 ? <Empty>No enterprises.</Empty> : (
            <div className="table-wrap">
              <table>
                <thead><tr><th>Name</th><th>Type</th><th>Network</th><th>Orgs</th></tr></thead>
                <tbody>{list.map((e) => (
                  <tr key={e.id}><td>{e.name}</td><td>{e.type.replace('_', ' ')}</td><td>{e.networkName}</td><td>{e.organizationCount}</td></tr>
                ))}</tbody>
              </table>
            </div>
          )}
        </Async>
        {isSystemAdmin && (
          <form className="form-grid" onSubmit={addEnterprise} noValidate>
            <label className="field"><span>Name</span><input value={entName} maxLength={80} onChange={(e) => setEntName(e.target.value)} /></label>
            <label className="field"><span>Type</span>
              <select value={entType} onChange={(e) => setEntType(e.target.value as EnterpriseType)}>
                {ENTERPRISE_TYPES.map((t) => <option key={t.value} value={t.value}>{t.label}</option>)}
              </select>
            </label>
            <label className="field"><span>Network</span>
              <select value={entNetwork} onChange={(e) => setEntNetwork(e.target.value)}>
                {(networks.data ?? []).map((n) => <option key={n.id} value={n.id}>{n.name}</option>)}
              </select>
            </label>
            <div className="form-actions"><button type="submit" className="btn btn-small" disabled={action.busy}>Add enterprise</button></div>
          </form>
        )}
        {formError && <small className="field-error">{formError}</small>}
        <ErrorBanner message={action.error} />
      </Card>
    </div>
  );
}
