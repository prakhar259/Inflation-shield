// Mirrors the backend DTOs. Money and percents arrive as strings ("1250.00") and are never
// used in arithmetic here; the backend does all financial math.

export type Role =
  | 'SYSTEM_ADMIN'
  | 'ENTERPRISE_ADMIN'
  | 'INVESTOR'
  | 'ADVISOR'
  | 'BANK_OFFICER'
  | 'BROKER'
  | 'FUND_MANAGER';

export type Decimal = string;

export interface Me {
  id: number;
  username: string;
  fullName: string;
  role: Role;
  organization: string | null;
  enterprise: string | null;
  network: string | null;
  investorId: number | null;
}

export interface AllocationDto {
  fdPercent: Decimal;
  mfPercent: Decimal;
  stockPercent: Decimal;
}

export interface SplitDto {
  fixedDeposit: Decimal;
  mutualFund: Decimal;
  stock: Decimal;
  total: Decimal;
}

export interface ReturnsDto {
  nominalPercent: Decimal;
  realPercent: Decimal;
  beatsInflation: boolean;
}

export type AssetType = 'FIXED_DEPOSIT' | 'MUTUAL_FUND' | 'STOCK';

export interface Holding {
  id: number;
  type: AssetType;
  name: string;
  code: string | null;
  quantity: Decimal | null;
  price: Decimal | null;
  principal: Decimal | null;
  ratePercent: Decimal | null;
  maturityDate: string | null;
  value: Decimal;
}

export interface TransactionDto {
  id: number;
  type: string;
  assetType: AssetType | null;
  amount: Decimal;
  description: string;
  occurredAt: string;
}

export interface Portfolio {
  investorId: number;
  investorName: string;
  age: number;
  asOf: string;
  totalValue: Decimal;
  investedValue: Decimal;
  cashBalance: Decimal;
  freeCash: Decimal;
  values: SplitDto;
  actualAllocation: AllocationDto | null;
  ageMix: AllocationDto;
  goalMix: AllocationDto | null;
  targetAllocation: AllocationDto;
  primaryGoal: string | null;
  targetReturns: ReturnsDto;
  actualReturns: ReturnsDto | null;
  inflationPercent: Decimal;
  driftPercent: Decimal;
  needsRebalance: boolean;
  monthlyContribution: Decimal;
  advisorName: string | null;
  holdings: Holding[];
  recentTransactions: TransactionDto[];
}

export interface ProjectionPoint {
  year: number;
  contributed: Decimal;
  nominalValue: Decimal;
  realValue: Decimal;
}

export interface Projection {
  years: number;
  initialAmount: Decimal;
  monthlyContribution: Decimal;
  mix: AllocationDto;
  expected: ReturnsDto;
  inflationPercent: Decimal;
  points: ProjectionPoint[];
}

export interface Goal {
  id: number;
  name: string;
  targetAmount: Decimal;
  targetDate: string;
  yearsRemaining: Decimal;
  primary: boolean;
}

export interface GoalAllocation {
  goalId: number;
  goalName: string;
  age: number;
  yearsRemaining: Decimal;
  ageMix: AllocationDto;
  goalMix: AllocationDto;
  finalMix: AllocationDto;
  decidedBy: 'AGE' | 'GOAL';
  finalReturns: ReturnsDto;
}

export type WorkRequestType = 'REBALANCE' | 'FD_OPEN' | 'TRADE_ORDER' | 'SIP' | 'ADVISORY';
export type WorkRequestStatus = 'PENDING' | 'APPROVED' | 'REJECTED' | 'COMPLETED' | 'CANCELLED';

export interface WorkRequest {
  id: number;
  type: WorkRequestType;
  status: WorkRequestStatus;
  summary: string;
  senderName: string;
  senderRole: Role;
  receiver: string;
  investorName: string | null;
  parentId: number | null;
  message: string | null;
  resolutionNote: string | null;
  handledBy: string | null;
  createdAt: string;
  resolvedAt: string | null;
  details: Record<string, string>;
  canApprove: boolean;
  canReject: boolean;
  canComplete: boolean;
  canCancel: boolean;
}

export interface ContributionResult {
  split: SplitDto;
  mix: AllocationDto;
  requests: WorkRequest[];
  notes: string[];
}

export interface Installment {
  id: number;
  dueDate: string;
  amounts: SplitDto;
  executed: boolean;
}

export interface ClientSummary {
  investorId: number;
  name: string;
  age: number;
  totalValue: Decimal;
  actual: AllocationDto | null;
  target: AllocationDto;
  driftPercent: Decimal;
  needsRebalance: boolean;
  lastRebalancedOn: string | null;
  hasOpenRebalance: boolean;
}

export interface RebalancePreview {
  investorId: number;
  investorName: string;
  actual: AllocationDto | null;
  target: AllocationDto;
  currentValues: SplitDto;
  targetValues: SplitDto;
  deltas: SplitDto;
  contribution: Decimal;
  cashUsed: Decimal;
  driftPercent: Decimal;
  needsRebalance: boolean;
  mode: 'FULL_REBALANCE' | 'CONTRIBUTION_ONLY';
  notes: string[];
}

export interface Quote {
  code: string;
  name: string;
  price: Decimal;
  updatedAt: string;
}

export interface Prices {
  provider: string;
  lastRefreshed: string;
  stocks: Quote[];
  funds: Quote[];
}

export type EnterpriseType = 'INVESTMENT_PLATFORM' | 'BANK' | 'BROKERAGE' | 'FUND_HOUSE';
export type OrganizationType = 'INVESTOR' | 'ADVISORY' | 'FIXED_DEPOSIT' | 'TRADING' | 'MUTUAL_FUND';

export interface NetworkDto {
  id: number;
  name: string;
  enterpriseCount: number;
}

export interface EnterpriseDto {
  id: number;
  name: string;
  type: EnterpriseType;
  networkId: number;
  networkName: string;
  organizationCount: number;
}

export interface OrganizationDto {
  id: number;
  name: string;
  type: OrganizationType;
  role: Role;
  enterpriseId: number;
  enterpriseName: string;
  accountCount: number;
}

export interface AccountDto {
  id: number;
  username: string;
  fullName: string;
  role: Role;
  organizationId: number | null;
  organizationName: string | null;
  enterpriseId: number | null;
  enterpriseName: string | null;
  enabled: boolean;
}

export interface CreateAccountBody {
  username: string;
  password: string;
  fullName: string;
  role: Role;
  organizationId?: number;
  enterpriseId?: number;
  dateOfBirth?: string;
  monthlyContribution?: string;
  advisorId?: number;
}
