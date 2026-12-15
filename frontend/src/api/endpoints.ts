import { http } from './client';
import type {
  AccountDto,
  ClientSummary,
  ContributionResult,
  CreateAccountBody,
  EnterpriseDto,
  EnterpriseType,
  Goal,
  GoalAllocation,
  Installment,
  Me,
  NetworkDto,
  OrganizationDto,
  OrganizationType,
  Portfolio,
  Prices,
  Projection,
  Quote,
  RebalancePreview,
  WorkRequest,
} from './types';

const q = (params: Record<string, string | number | undefined>) => {
  const s = new URLSearchParams();
  Object.entries(params).forEach(([k, v]) => {
    if (v !== undefined && v !== '') s.set(k, String(v));
  });
  const str = s.toString();
  return str ? `?${str}` : '';
};

export const authApi = {
  login: (username: string, password: string) => http.post<Me>('/auth/login', { username, password }),
  logout: () => http.post<void>('/auth/logout'),
  me: () => http.get<Me>('/auth/me'),
};

export const portfolioApi = {
  get: () => http.get<Portfolio>('/portfolio'),
  contribute: (amount: string) => http.post<ContributionResult>('/portfolio/contributions', { amount }),
  setMonthly: (amount: string) => http.put<{ monthlyContribution: string }>('/portfolio/monthly-contribution', { amount }),
  lumpSumPlan: () => http.get<Installment[]>('/portfolio/lump-sum'),
  investLumpSum: (amount: string) => http.post<Installment[]>('/portfolio/lump-sum', { amount }),
  projections: (years: number, monthly?: string) => http.get<Projection>(`/projections${q({ years, monthly })}`),
};

export const goalApi = {
  list: () => http.get<Goal[]>('/goals'),
  create: (body: { name: string; targetAmount: string; targetDate: string }) => http.post<Goal>('/goals', body),
  remove: (id: number) => http.del<void>(`/goals/${id}`),
  allocation: (id: number) => http.get<GoalAllocation>(`/goals/${id}/allocation`),
};

export const workRequestApi = {
  inbox: () => http.get<WorkRequest[]>('/work-requests/inbox'),
  children: (id: number) => http.get<WorkRequest[]>(`/work-requests/${id}/children`),
  createRebalance: (investorId: number, contribution?: string, message?: string) =>
    http.post<WorkRequest>('/work-requests/rebalance', { investorId, contribution: contribution || null, message: message || null }),
  createAdvisory: (question: string) => http.post<WorkRequest>('/work-requests/advisory', { question }),
  approve: (id: number, note?: string) => http.post<WorkRequest>(`/work-requests/${id}/approve`, { note }),
  reject: (id: number, note?: string) => http.post<WorkRequest>(`/work-requests/${id}/reject`, { note }),
  complete: (id: number, note?: string) => http.post<WorkRequest>(`/work-requests/${id}/complete`, { note }),
  cancel: (id: number, note?: string) => http.post<WorkRequest>(`/work-requests/${id}/cancel`, { note }),
};

export const advisorApi = {
  clients: () => http.get<ClientSummary[]>('/advisor/clients'),
  clientPortfolio: (investorId: number) => http.get<Portfolio>(`/advisor/clients/${investorId}/portfolio`),
  preview: (investorId: number, contribution?: string) =>
    http.get<RebalancePreview>(`/advisor/clients/${investorId}/rebalance-preview${q({ contribution })}`),
};

export const marketApi = {
  prices: () => http.get<Prices>('/market/prices'),
  updateNav: (scheme: string, nav: string) => http.put<Quote>(`/market/nav/${encodeURIComponent(scheme)}`, { nav }),
  refresh: () => http.post<Prices>('/market/refresh'),
};

export const adminApi = {
  networks: () => http.get<NetworkDto[]>('/admin/networks'),
  createNetwork: (name: string) => http.post<NetworkDto>('/admin/networks', { name }),
  enterprises: () => http.get<EnterpriseDto[]>('/admin/enterprises'),
  createEnterprise: (body: { name: string; type: EnterpriseType; networkId: number }) =>
    http.post<EnterpriseDto>('/admin/enterprises', body),
  organizations: () => http.get<OrganizationDto[]>('/admin/organizations'),
  createOrganization: (body: { name: string; type: OrganizationType; enterpriseId?: number }) =>
    http.post<OrganizationDto>('/admin/organizations', body),
  accounts: () => http.get<AccountDto[]>('/admin/accounts'),
  createAccount: (body: CreateAccountBody) => http.post<AccountDto>('/admin/accounts', body),
  setEnabled: (id: number, enabled: boolean) => http.put<AccountDto>(`/admin/accounts/${id}/enabled`, { enabled }),
};
