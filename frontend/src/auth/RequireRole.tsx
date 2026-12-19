import { Navigate, useLocation } from 'react-router-dom';
import type { ReactNode } from 'react';
import type { Role } from '../api/types';
import { useAuth } from './AuthContext';
import { ROLE_HOME } from './roles';
import { Loading } from '../components/Feedback';

/** Sends anonymous users to login and users with another role to their own work area. */
export function RequireRole({ roles, children }: { roles: Role[]; children: ReactNode }) {
  const { user, checking } = useAuth();
  const location = useLocation();
  if (checking) return <Loading label="Checking your session" />;
  if (!user) return <Navigate to="/login" replace state={{ from: location.pathname }} />;
  if (!roles.includes(user.role)) return <Navigate to={ROLE_HOME[user.role]} replace />;
  return <>{children}</>;
}
