import { useState, type FormEvent } from 'react';
import { adminApi } from '../../api/endpoints';
import type { CreateAccountBody, Role } from '../../api/types';
import { useAction, useApi } from '../../api/useApi';
import { ROLE_LABEL } from '../../auth/roles';
import { Card } from '../../components/Card';
import { Async, ErrorBanner, SuccessBanner } from '../../components/Feedback';
import { validateAmount } from '../../components/format';

const MEMBER_ROLES: Role[] = ['INVESTOR', 'ADVISOR', 'BANK_OFFICER', 'BROKER', 'FUND_MANAGER'];

export function AccountsTab({ isSystemAdmin }: { isSystemAdmin: boolean }) {
  const accounts = useApi(() => adminApi.accounts());
  const orgs = useApi(() => adminApi.organizations());
  const enterprises = useApi(() => adminApi.enterprises());
  const roles: Role[] = isSystemAdmin ? ['ENTERPRISE_ADMIN', ...MEMBER_ROLES] : MEMBER_ROLES;

  const [role, setRole] = useState<Role>('INVESTOR');
  const [username, setUsername] = useState('');
  const [password, setPassword] = useState('');
  const [fullName, setFullName] = useState('');
  const [orgId, setOrgId] = useState('');
  const [entId, setEntId] = useState('');
  const [dob, setDob] = useState('');
  const [monthly, setMonthly] = useState('');
  const [advisorId, setAdvisorId] = useState('');
  const [errors, setErrors] = useState<Record<string, string>>({});
  const [created, setCreated] = useState<string | null>(null);
  const action = useAction();
  const toggle = useAction();

  const orgOptions = (orgs.data ?? []).filter((o) => o.role === role);
  const advisors = (accounts.data ?? []).filter((a) => a.role === 'ADVISOR' && a.enabled);

  const submit = async (e: FormEvent) => {
    e.preventDefault();
    const next: Record<string, string> = {};
    if (!/^[a-zA-Z0-9._-]{3,40}$/.test(username.trim())) next.username = '3-40 letters, digits, dot, dash or underscore';
    if (password.length < 8) next.password = 'At least 8 characters';
    if (!fullName.trim()) next.fullName = 'Full name is required';
    const organizationId = Number(orgId || orgOptions[0]?.id);
    const enterpriseId = Number(entId || enterprises.data?.[0]?.id);
    if (role === 'ENTERPRISE_ADMIN' && !enterpriseId) next.enterpriseId = 'Choose an enterprise';
    if (role !== 'ENTERPRISE_ADMIN' && !organizationId) next.organizationId = 'No organization holds this role yet';
    if (role === 'INVESTOR') {
      if (!dob) next.dateOfBirth = 'Date of birth is required';
      else if (dob >= new Date().toISOString().slice(0, 10)) next.dateOfBirth = 'Must be in the past';
      if (monthly.trim() && monthly.trim() !== '0') {
        const err = validateAmount(monthly, 'Monthly contribution');
        if (err) next.monthlyContribution = err;
      }
    }
    setErrors(next);
    if (Object.keys(next).length) return;

    const body: CreateAccountBody = { username: username.trim(), password, fullName: fullName.trim(), role };
    if (role === 'ENTERPRISE_ADMIN') body.enterpriseId = enterpriseId;
    else body.organizationId = organizationId;
    if (role === 'INVESTOR') {
      body.dateOfBirth = dob;
      if (monthly.trim()) body.monthlyContribution = monthly.trim();
      if (advisorId) body.advisorId = Number(advisorId);
    }
    const account = await action.run(() => adminApi.createAccount(body));
    if (account) {
      setCreated(`Created ${account.username} (${ROLE_LABEL[account.role]}).`);
      setUsername(''); setPassword(''); setFullName(''); setDob(''); setMonthly('');
      accounts.reload();
      orgs.reload();
    }
  };

  const err = (k: string) => errors[k] ?? action.fieldErrors[k];

  return (
    <div className="grid-2">
      <Card title="Accounts">
        <ErrorBanner message={toggle.error} />
        <Async state={accounts} label="Loading accounts">
          {(list) => (
            <div className="table-wrap">
              <table>
                <thead><tr><th>User</th><th>Role</th><th>Where</th><th>Status</th><th /></tr></thead>
                <tbody>{list.map((a) => (
                  <tr key={a.id}>
                    <td><strong>{a.username}</strong><br /><span className="muted small">{a.fullName}</span></td>
                    <td>{ROLE_LABEL[a.role]}</td>
                    <td>{a.organizationName ?? a.enterpriseName ?? 'Ecosystem'}</td>
                    <td>{a.enabled ? <span className="badge badge-completed">active</span> : <span className="badge badge-cancelled">disabled</span>}</td>
                    <td>{a.role !== 'SYSTEM_ADMIN' && (
                      <button type="button" className="btn btn-small btn-ghost" disabled={toggle.busy}
                        onClick={async () => { if (await toggle.run(() => adminApi.setEnabled(a.id, !a.enabled))) accounts.reload(); }}>
                        {a.enabled ? 'Disable' : 'Enable'}
                      </button>
                    )}</td>
                  </tr>
                ))}</tbody>
              </table>
            </div>
          )}
        </Async>
      </Card>
      <Card title="Create account">
        <form className="form-grid" onSubmit={submit} noValidate>
          <label className="field"><span>Role</span>
            <select value={role} onChange={(e) => { setRole(e.target.value as Role); setOrgId(''); }}>
              {roles.map((r) => <option key={r} value={r}>{ROLE_LABEL[r]}</option>)}
            </select>
          </label>
          {role === 'ENTERPRISE_ADMIN' ? (
            <label className="field"><span>Enterprise</span>
              <select value={entId} onChange={(e) => setEntId(e.target.value)}>
                {(enterprises.data ?? []).map((en) => <option key={en.id} value={en.id}>{en.name}</option>)}
              </select>
              {err('enterpriseId') && <small className="field-error">{err('enterpriseId')}</small>}
            </label>
          ) : (
            <label className="field"><span>Organization</span>
              <select value={orgId} onChange={(e) => setOrgId(e.target.value)}>
                {orgOptions.map((o) => <option key={o.id} value={o.id}>{o.name} ({o.enterpriseName})</option>)}
              </select>
              {err('organizationId') && <small className="field-error">{err('organizationId')}</small>}
            </label>
          )}
          <label className="field"><span>Username</span><input value={username} onChange={(e) => setUsername(e.target.value)} autoComplete="off" />
            {err('username') && <small className="field-error">{err('username')}</small>}</label>
          <label className="field"><span>Password</span><input type="password" value={password} onChange={(e) => setPassword(e.target.value)} autoComplete="new-password" />
            {err('password') && <small className="field-error">{err('password')}</small>}</label>
          <label className="field"><span>Full name</span><input value={fullName} maxLength={80} onChange={(e) => setFullName(e.target.value)} />
            {err('fullName') && <small className="field-error">{err('fullName')}</small>}</label>
          {role === 'INVESTOR' && (
            <>
              <label className="field"><span>Date of birth</span><input type="date" value={dob} onChange={(e) => setDob(e.target.value)} />
                {err('dateOfBirth') && <small className="field-error">{err('dateOfBirth')}</small>}</label>
              <label className="field"><span>Monthly contribution ($)</span><input inputMode="decimal" value={monthly} onChange={(e) => setMonthly(e.target.value)} />
                {err('monthlyContribution') && <small className="field-error">{err('monthlyContribution')}</small>}</label>
              <label className="field"><span>Advisor</span>
                <select value={advisorId} onChange={(e) => setAdvisorId(e.target.value)}>
                  <option value="">First advisor in the network</option>
                  {advisors.map((a) => <option key={a.id} value={a.id}>{a.fullName}</option>)}
                </select>
              </label>
            </>
          )}
          <div className="form-actions"><button type="submit" className="btn btn-primary" disabled={action.busy}>{action.busy ? 'Creating…' : 'Create account'}</button></div>
        </form>
        <ErrorBanner message={action.error} />
        <SuccessBanner message={created} />
      </Card>
    </div>
  );
}
