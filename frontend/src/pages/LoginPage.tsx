import { useState, type FormEvent } from 'react';
import { Navigate, useLocation, useNavigate } from 'react-router-dom';
import { useAuth } from '../auth/AuthContext';
import { ROLE_HOME, ROLE_LABEL } from '../auth/roles';
import { useAction } from '../api/useApi';
import { ErrorBanner } from '../components/Feedback';
import type { Role } from '../api/types';

const DEMO: { username: string; role: Role }[] = [
  { username: 'investor', role: 'INVESTOR' },
  { username: 'investor2', role: 'INVESTOR' },
  { username: 'advisor', role: 'ADVISOR' },
  { username: 'banker', role: 'BANK_OFFICER' },
  { username: 'broker', role: 'BROKER' },
  { username: 'fundmanager', role: 'FUND_MANAGER' },
  { username: 'entadmin', role: 'ENTERPRISE_ADMIN' },
  { username: 'sysadmin', role: 'SYSTEM_ADMIN' },
];

export function LoginPage() {
  const { user, login } = useAuth();
  const navigate = useNavigate();
  const location = useLocation();
  const [username, setUsername] = useState('');
  const [password, setPassword] = useState('');
  const [touched, setTouched] = useState(false);
  const action = useAction();

  if (user) return <Navigate to={ROLE_HOME[user.role]} replace />;

  const onSubmit = async (e: FormEvent) => {
    e.preventDefault();
    setTouched(true);
    if (!username.trim() || !password) return;
    const me = await action.run(() => login(username.trim(), password));
    if (me) {
      const from = (location.state as { from?: string } | null)?.from;
      navigate(from && from.startsWith(ROLE_HOME[me.role]) ? from : ROLE_HOME[me.role], { replace: true });
    }
  };

  return (
    <div className="login-page">
      <div className="login-card">
        <div className="brand brand-large"><span className="brand-mark" aria-hidden="true">◆</span> InflationShield</div>
        <p className="muted">Keep your portfolio's real return above 8% inflation.</p>
        <form onSubmit={onSubmit} noValidate>
          <label className="field">
            <span>Username</span>
            <input autoComplete="username" value={username} onChange={(e) => setUsername(e.target.value)} autoFocus />
            {touched && !username.trim() && <small className="field-error">Username is required</small>}
          </label>
          <label className="field">
            <span>Password</span>
            <input type="password" autoComplete="current-password" value={password}
              onChange={(e) => setPassword(e.target.value)} />
            {touched && !password && <small className="field-error">Password is required</small>}
          </label>
          <ErrorBanner message={action.error} />
          <button type="submit" className="btn btn-primary btn-block" disabled={action.busy}>
            {action.busy ? 'Signing in…' : 'Sign in'}
          </button>
        </form>
        <details className="demo-accounts">
          <summary>Demo accounts (password <code>demo1234</code>)</summary>
          <ul>
            {DEMO.map((d) => (
              <li key={d.username}>
                <button type="button" className="link" onClick={() => { setUsername(d.username); setPassword('demo1234'); }}>
                  {d.username}
                </button>
                <span className="muted"> {ROLE_LABEL[d.role]}</span>
              </li>
            ))}
          </ul>
        </details>
      </div>
    </div>
  );
}
