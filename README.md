# InflationShield

Splits an investor's money across Fixed Deposits, Mutual Funds and Stocks so the portfolio's real
return beats 8% inflation, adjusted for age and goals. INFO 5100 final project.

- `backend/` Spring Boot 3 REST API (Java 17): all business logic, H2 database, Spring Security sessions
- `frontend/` React 18 + Vite + TypeScript SPA: display only

## Run it

Backend (http://localhost:8080):

```
cd backend
mvnw.cmd spring-boot:run      # or: mvn spring-boot:run
```

Frontend (http://localhost:5173):

```
cd frontend
npm install
npm run dev
```

Open http://localhost:5173 and sign in with any demo account below (password `demo1234`).

| Username | Role | Works in |
|---|---|---|
| `investor` | Investor (age 32, home goal) | ShieldInvest Platform / Investor Services |
| `investor2` | Investor (age 60, retirement goal) | ShieldInvest Platform / Investor Services |
| `advisor` | Financial Advisor | ShieldInvest Platform / Advisory Desk |
| `banker` | Bank Officer | Harbor Bank / Fixed Deposit Desk |
| `broker` | Broker | Summit Securities / Equity Trading Desk |
| `fundmanager` | Fund Manager | Evergreen Fund House / Mutual Fund Operations |
| `entadmin`, `bankadmin` | Enterprise Admin | their enterprise |
| `sysadmin` | System Admin | whole ecosystem |

Demo data is created on first start. Delete `backend/data/` to start over.

## Demo: yearly rebalance

1. `advisor` → Clients → Review *Asha Verma* (flagged: ~11 points of drift) → Send rebalance request.
2. `investor` → Requests → Approve. FD, SIP and trade orders go to the bank, fund house and broker.
3. `fundmanager` and `broker` → Execute each pending order, sells (redemptions) first: a buy is paid from the portfolio's cash, so it fails until the sells that fund it have run.
4. `investor` → Dashboard: drift is back under 1 point, the total value is unchanged, and leftovers from whole-share buys show as cash (invested by the next rebalance).

## Tests

```
cd backend
mvnw.cmd test
```

80 tests: financial math (real return, FD compounding, age/goal mix, projections, lump sums,
rebalance amounts), the rebalance workflow end to end, and API security/validation.

## Market data

Seeded mock prices by default. For live stock prices from Finnhub, set `FINNHUB_API_KEY` and run
with `--inflationshield.market.provider=live`. NAVs are always published by the fund manager.
