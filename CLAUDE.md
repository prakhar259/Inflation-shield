# InflationShield

Full-stack app for the Application Engineering & Development (INFO 5100) final project. It helps investors split money across Fixed Deposits (FD), Mutual Funds (MF) and Stocks so the portfolio's real return beats 8% annual inflation, adjusted for the investor's age and goals.

Architecture: Java Spring Boot REST API (all business logic) + React single-page app (UI only).

## Repository layout

- `backend/` Spring Boot app (Java 17, Maven)
- `frontend/` React app (Vite + TypeScript)

## Backend tech constraints

- Java 17, Spring Boot 3, Maven. Spring Web, Spring Data JPA, Spring Security, Validation.
- Database: MySQL 8 (`localhost:3306/inflationshield`, created on first start; password from env var `MYSQL_PASSWORD`, user `MYSQL_USERNAME` default root, URL override `MYSQL_URL`). Tests use in-memory H2; the `h2` profile runs on an H2 file. Keep JPA entities portable across both.
- Auth: Spring Security with role-based access (one role per user account). Use session or JWT; every endpoint checks the caller's role.
- JUnit 5 + Spring Boot Test. Write tests for all financial math before exposing it through controllers.
- ALL money and percentages use `BigDecimal` (never double/float). RoundingMode.HALF_UP, scale 2 for currency. Serialize money to JSON as strings (e.g. "1250.00") so JavaScript never does float math on it.
- Market data behind `MarketDataService` interface: `MockMarketDataService` (default, seeded prices) and `LiveMarketDataService` (Finnhub, optional), chosen by a Spring profile/property. API key from env var `FINNHUB_API_KEY`, never hardcoded. Refresh and cache prices with `@Scheduled`.
- Global exception handler (`@RestControllerAdvice`) returns clear JSON errors. Throw IllegalArgumentException (mapped to 400) for business-rule violations, e.g. redeeming more units than owned. No empty catch blocks.
- Enable CORS for the Vite dev server (http://localhost:5173).

## Backend packages (`com.inflationshield`)

- `ecosystem` EcoSystem, Network, Enterprise (abstract) + subclasses, Organization (abstract) + subclasses
- `account` UserAccount, Role enum (SYSTEM_ADMIN, ENTERPRISE_ADMIN, INVESTOR, ADVISOR, BANK_OFFICER, BROKER, FUND_MANAGER)
- `workrequest` WorkRequest (abstract) + FDOpenRequest, TradeOrderRequest, SIPRequest, RebalanceRequest, AdvisoryRequest; status enum
- `domain` Investor, Portfolio, Asset (abstract) + FixedDeposit, MutualFund, Stock, Goal, Transaction, Allocation
- `service` RiskProfiler, ReturnCalculator, RebalanceService, WorkRequestService, MarketDataService + implementations
- `repository` Spring Data JPA repositories
- `controller` REST controllers; `dto` request/response records (never expose entities directly)

## Frontend tech constraints

- React 18 + Vite + TypeScript, React Router, Recharts for charts, fetch or Axios via one `api/` client module.
- The frontend does NO financial calculations. It only displays values the backend returns and sends user input.
- Role-based routing: after login, redirect to that role's work area; guard routes by role.
- Validate form input before sending; show backend error messages in the UI, never crash on a failed request.
- Show loading states for every request. Keep components small; one folder per role under `src/pages/`.

## Enterprises, organizations, roles

- Investment Platform: Investor org (Investor), Advisory org (Financial Advisor)
- Bank: Fixed Deposit org (Bank Officer)
- Brokerage: Trading org (Broker)
- Fund House: Mutual Fund org (Fund Manager)
- System Admin manages the ecosystem; Enterprise Admins create orgs and accounts.

## Domain rules (source of truth)

- Real return = (1 + nominal) / (1 + inflation) - 1. Default inflation 8%.
- FD value: A = P(1 + r/n)^(nt). MF value: units x NAV. Stock value: quantity x price.
- Assumed average returns for projections: FD 7%, MF 10%, Stocks 13% (illustrative, configurable).
- Age mix (FD/MF/Stocks %): under 35 = 15/30/55; 35-49 = 25/35/40; 50-64 = 40/35/25; 65+ = 55/30/15. (Growth share = 110 - youngest age in band.)
- Goal mix by years remaining: 10+ = 10/30/60; 5-10 = 20/40/40; 3-5 = 35/40/25; under 3 = 60/30/10.
- Final mix = `Allocation.saferOf()`: whichever of age mix and goal mix has the higher FD percent.
- Yearly rebalance: recompute target from current age and goal, compute exact buy/sell amounts to restore it. For small portfolios with monthly contributions, prefer directing new money to underweight assets over selling.
- Lump sum: FD portion invested on day one; MF + stock portion spread evenly over 12 months.
- Monthly contribution: split each contribution by the final mix.

## Key work request flow (yearly rebalance)

System detects drift -> Advisor creates RebalanceRequest with amounts -> Investor approves -> Broker (TradeOrderRequest), Bank Officer (FDOpenRequest), Fund Manager (SIPRequest) execute -> Portfolio updated, history logged.

## Core API (extend as needed)

- `POST /api/auth/login`, `POST /api/auth/logout`, `GET /api/auth/me`
- `GET /api/portfolio` (current investor: holdings, total value, allocation, real returns)
- `POST /api/portfolio/contributions` (monthly contribution, split by final mix)
- `GET/POST /api/goals`, `GET /api/goals/{id}/allocation` (age mix, goal mix, final mix)
- `GET /api/projections?years=10` (nominal and inflation-adjusted projections)
- `GET /api/work-requests/inbox`, `POST /api/work-requests/{type}`, `POST /api/work-requests/{id}/approve|reject|complete`
- `GET /api/market/prices`, `PUT /api/market/nav/{scheme}` (Fund Manager)
- Admin: `/api/admin/enterprises`, `/api/admin/organizations`, `/api/admin/accounts`

## Conventions

- Keep controllers thin; logic lives in services. Javadoc on public service methods.
- Seed sample data on startup (one user per role, sample assets and goals) so the app is demo-ready.
- Percentages are stored and passed as percent values (7.00 means 7%); divide by 100 only inside the math helpers in `domain.Money`.
- FD interest is credited per completed compounding period, so exponents are always whole numbers and `BigDecimal.pow` is enough (no double-based fractional powers).
- FDs are locked until maturity: a rebalance never sells an FD surplus; MF and stocks are balanced between themselves in the target ratio instead.
- "Small portfolio" (below `inflationshield.rebalance.small-portfolio-limit`) + new money => contribution-only rebalance: new money goes to underweight assets, nothing is sold.
- Orders split across existing holdings in proportion to value; with no holding, new money goes to `inflationshield.market.default-fund` / `default-stock`. Orders below `min-order` are skipped.
- Portfolio cash balance: contributions are deposited as cash, buy and FD orders withdraw from it, and sells deposit proceeds. Whole-share leftovers stay in cash. Free cash (cash minus open buy orders and unsent lump-sum installments) is invested by the next rebalance. Sell orders are created before buys; a buy fails with 400 if its sells have not run yet. Allocation and drift ignore cash; total value includes it.
- The primary goal (nearest goal not yet passed) drives the goal mix; with no goal the age mix is used.
- Auth is session-based: JSON `POST /api/auth/login`, HttpOnly SameSite=Lax cookie, CSRF disabled for the JSON API. Vite proxies `/api` to 8080 in dev so the cookie is same-origin.
- Demo accounts (seeded on first start when the DB is empty): sysadmin, entadmin, bankadmin, investor, investor2, advisor, banker, broker, fundmanager; password `demo1234`. To reseed, drop the `inflationshield` MySQL database (or delete `backend/data/` with the `h2` profile).
- Tests use the `test` profile (in-memory H2) and the seeded data.

## Commands

- Backend run: `cd backend && mvn spring-boot:run` (http://localhost:8080)
- Backend test: `cd backend && mvn test` (or `mvnw.cmd test` on Windows without Maven installed)
- Frontend install/run: `cd frontend && npm install && npm run dev` (http://localhost:5173)
- Frontend build: `cd frontend && npm run build`

## Build order

1. Backend domain classes + ReturnCalculator + RiskProfiler, with JUnit tests (no web layer yet).
2. JPA entities/repositories for the ecosystem, accounts, roles; seed data; login with Spring Security.
3. Work request endpoints and services; tests for the rebalance flow.
4. React app shell: login, role-based routing, API client.
5. Role work areas: Investor dashboard (allocation pie, real-return indicator, projections), Advisor, Bank Officer, Broker, Fund Manager, Admin.
6. Rebalance flow end to end, goal planner, monthly contributions.
7. Optional: live market data, Monte Carlo simulation.
