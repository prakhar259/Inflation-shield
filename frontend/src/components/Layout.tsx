import { NavLink, Outlet, useNavigate } from 'react-router-dom';
import { useAuth } from '../auth/AuthContext';
import { ROLE_LABEL, ROLE_NAV } from '../auth/roles';

export function Layout() {
  const { user, logout } = useAuth();
  const navigate = useNavigate();
  if (!user) return <Outlet />;

  const onLogout = async () => {
    await logout();
    navigate('/login', { replace: true });
  };

  return (
    <div className="app">
      <header className="topbar">
        <div className="brand">
          <span className="brand-mark" aria-hidden="true">◆</span> InflationShield
        </div>
        <nav className="nav">
          {ROLE_NAV[user.role].map((item) => (
            <NavLink key={item.to} to={item.to} end className={({ isActive }) => (isActive ? 'active' : '')}>
              {item.label}
            </NavLink>
          ))}
        </nav>
        <div className="userbox">
          <div className="user-text">
            <strong>{user.fullName}</strong>
            <span>{ROLE_LABEL[user.role]}{user.organization ? ` · ${user.organization}` : user.enterprise ? ` · ${user.enterprise}` : ''}</span>
          </div>
          <button type="button" className="btn btn-small btn-ghost" onClick={onLogout}>Log out</button>
        </div>
      </header>
      <main className="content">
        <Outlet />
      </main>
    </div>
  );
}
