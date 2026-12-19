import { useState, type FormEvent } from 'react';
import { adminApi } from '../../api/endpoints';
import type { EnterpriseType, OrganizationType } from '../../api/types';
import { useAction, useApi } from '../../api/useApi';
import { ROLE_LABEL } from '../../auth/roles';
import { Card } from '../../components/Card';
import { Async, Empty, ErrorBanner } from '../../components/Feedback';

const ORG_TYPES: { value: OrganizationType; label: string; enterprise: EnterpriseType }[] = [
  { value: 'INVESTOR', label: 'Investor organization', enterprise: 'INVESTMENT_PLATFORM' },
  { value: 'ADVISORY', label: 'Advisory organization', enterprise: 'INVESTMENT_PLATFORM' },
  { value: 'FIXED_DEPOSIT', label: 'Fixed deposit organization', enterprise: 'BANK' },
  { value: 'TRADING', label: 'Trading organization', enterprise: 'BROKERAGE' },
  { value: 'MUTUAL_FUND', label: 'Mutual fund organization', enterprise: 'FUND_HOUSE' },
];

export function OrganizationsTab() {
  const orgs = useApi(() => adminApi.organizations());
  const enterprises = useApi(() => adminApi.enterprises());
  const [name, setName] = useState('');
  const [enterpriseId, setEnterpriseId] = useState('');
  const [type, setType] = useState<OrganizationType | ''>('');
  const [formError, setFormError] = useState<string | null>(null);
  const action = useAction();

  const selectedEnterprise = (enterprises.data ?? []).find((e) => String(e.id) === enterpriseId) ?? enterprises.data?.[0];
  const allowedTypes = ORG_TYPES.filter((t) => t.enterprise === selectedEnterprise?.type);

  const submit = async (e: FormEvent) => {
    e.preventDefault();
    const orgType = type || allowedTypes[0]?.value;
    if (!name.trim()) return setFormError('Name is required');
    if (!selectedEnterprise || !orgType) return setFormError('Choose an enterprise and type');
    setFormError(null);
    if (await action.run(() => adminApi.createOrganization({ name: name.trim(), type: orgType, enterpriseId: selectedEnterprise.id }))) {
      setName('');
      orgs.reload();
    }
  };

  return (
    <div className="grid-2">
      <Card title="Organizations">
        <Async state={orgs} label="Loading organizations">
          {(list) => list.length === 0 ? <Empty>No organizations.</Empty> : (
            <div className="table-wrap">
              <table>
                <thead><tr><th>Name</th><th>Enterprise</th><th>Role</th><th>Accounts</th></tr></thead>
                <tbody>{list.map((o) => (
                  <tr key={o.id}><td>{o.name}</td><td>{o.enterpriseName}</td><td>{ROLE_LABEL[o.role]}</td><td>{o.accountCount}</td></tr>
                ))}</tbody>
              </table>
            </div>
          )}
        </Async>
      </Card>
      <Card title="Add organization">
        <form className="form-grid" onSubmit={submit} noValidate>
          <label className="field"><span>Enterprise</span>
            <select value={enterpriseId} onChange={(e) => { setEnterpriseId(e.target.value); setType(''); }}>
              {(enterprises.data ?? []).map((e) => <option key={e.id} value={e.id}>{e.name}</option>)}
            </select>
          </label>
          <label className="field"><span>Type</span>
            <select value={type || allowedTypes[0]?.value || ''} onChange={(e) => setType(e.target.value as OrganizationType)}>
              {allowedTypes.map((t) => <option key={t.value} value={t.value}>{t.label}</option>)}
            </select>
          </label>
          <label className="field"><span>Name</span><input value={name} maxLength={80} onChange={(e) => setName(e.target.value)} /></label>
          <div className="form-actions"><button type="submit" className="btn btn-primary" disabled={action.busy}>Add</button></div>
        </form>
        {formError && <small className="field-error">{formError}</small>}
        <ErrorBanner message={action.error} />
      </Card>
    </div>
  );
}
