import { Navigate, Route, Routes } from 'react-router-dom';
import { useAuth } from './auth/AuthContext';
import { RequireRole } from './auth/RequireRole';
import { ROLE_HOME } from './auth/roles';
import { Layout } from './components/Layout';
import { Loading } from './components/Feedback';
import { LoginPage } from './pages/LoginPage';
import { NotFoundPage } from './pages/NotFoundPage';
import { InvestorDashboard } from './pages/investor/InvestorDashboard';
import { GoalsPage } from './pages/investor/GoalsPage';
import { InvestPage } from './pages/investor/InvestPage';
import { InvestorRequestsPage } from './pages/investor/InvestorRequestsPage';
import { ClientsPage } from './pages/advisor/ClientsPage';
import { AdvisorRequestsPage } from './pages/advisor/AdvisorRequestsPage';
import { BankOfficerPage } from './pages/bank/BankOfficerPage';
import { BrokerPage } from './pages/broker/BrokerPage';
import { FundManagerPage } from './pages/fundmanager/FundManagerPage';
import { AdminPage } from './pages/admin/AdminPage';

function Home() {
  const { user, checking } = useAuth();
  if (checking) return <Loading label="Checking your session" />;
  return <Navigate to={user ? ROLE_HOME[user.role] : '/login'} replace />;
}

export function App() {
  return (
    <Routes>
      <Route path="/login" element={<LoginPage />} />
      <Route element={<Layout />}>
        <Route path="/" element={<Home />} />
        <Route path="/investor" element={<RequireRole roles={['INVESTOR']}><InvestorDashboard /></RequireRole>} />
        <Route path="/investor/goals" element={<RequireRole roles={['INVESTOR']}><GoalsPage /></RequireRole>} />
        <Route path="/investor/invest" element={<RequireRole roles={['INVESTOR']}><InvestPage /></RequireRole>} />
        <Route path="/investor/requests" element={<RequireRole roles={['INVESTOR']}><InvestorRequestsPage /></RequireRole>} />
        <Route path="/advisor" element={<RequireRole roles={['ADVISOR']}><ClientsPage /></RequireRole>} />
        <Route path="/advisor/requests" element={<RequireRole roles={['ADVISOR']}><AdvisorRequestsPage /></RequireRole>} />
        <Route path="/bank" element={<RequireRole roles={['BANK_OFFICER']}><BankOfficerPage /></RequireRole>} />
        <Route path="/broker" element={<RequireRole roles={['BROKER']}><BrokerPage /></RequireRole>} />
        <Route path="/fund-manager" element={<RequireRole roles={['FUND_MANAGER']}><FundManagerPage /></RequireRole>} />
        <Route path="/admin" element={<RequireRole roles={['SYSTEM_ADMIN', 'ENTERPRISE_ADMIN']}><AdminPage /></RequireRole>} />
        <Route path="*" element={<NotFoundPage />} />
      </Route>
    </Routes>
  );
}
