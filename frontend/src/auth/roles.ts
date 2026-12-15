import type { Role } from '../api/types';

export const ROLE_HOME: Record<Role, string> = {
  INVESTOR: '/investor',
  ADVISOR: '/advisor',
  BANK_OFFICER: '/bank',
  BROKER: '/broker',
  FUND_MANAGER: '/fund-manager',
  SYSTEM_ADMIN: '/admin',
  ENTERPRISE_ADMIN: '/admin',
};

export const ROLE_LABEL: Record<Role, string> = {
  INVESTOR: 'Investor',
  ADVISOR: 'Financial Advisor',
  BANK_OFFICER: 'Bank Officer',
  BROKER: 'Broker',
  FUND_MANAGER: 'Fund Manager',
  SYSTEM_ADMIN: 'System Admin',
  ENTERPRISE_ADMIN: 'Enterprise Admin',
};

export interface NavItem {
  to: string;
  label: string;
}

export const ROLE_NAV: Record<Role, NavItem[]> = {
  INVESTOR: [
    { to: '/investor', label: 'Dashboard' },
    { to: '/investor/goals', label: 'Goals' },
    { to: '/investor/invest', label: 'Invest' },
    { to: '/investor/requests', label: 'Requests' },
  ],
  ADVISOR: [
    { to: '/advisor', label: 'Clients' },
    { to: '/advisor/requests', label: 'Requests' },
  ],
  BANK_OFFICER: [{ to: '/bank', label: 'FD queue' }],
  BROKER: [{ to: '/broker', label: 'Trade queue' }],
  FUND_MANAGER: [{ to: '/fund-manager', label: 'SIP queue & NAVs' }],
  SYSTEM_ADMIN: [{ to: '/admin', label: 'Ecosystem' }],
  ENTERPRISE_ADMIN: [{ to: '/admin', label: 'Enterprise' }],
};
