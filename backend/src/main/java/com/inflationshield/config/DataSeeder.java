package com.inflationshield.config;

import com.inflationshield.account.UserAccount;
import com.inflationshield.domain.FixedDeposit;
import com.inflationshield.domain.Goal;
import com.inflationshield.domain.Investor;
import com.inflationshield.domain.MutualFund;
import com.inflationshield.domain.Portfolio;
import com.inflationshield.domain.Stock;
import com.inflationshield.domain.Transaction;
import com.inflationshield.ecosystem.EcoSystem;
import com.inflationshield.ecosystem.Enterprise;
import com.inflationshield.ecosystem.EnterpriseType;
import com.inflationshield.ecosystem.Network;
import com.inflationshield.ecosystem.Organization;
import com.inflationshield.ecosystem.OrganizationType;
import com.inflationshield.domain.AssetType;
import com.inflationshield.repository.EcoSystemRepository;
import com.inflationshield.repository.GoalRepository;
import com.inflationshield.repository.InvestorRepository;
import com.inflationshield.repository.PortfolioRepository;
import com.inflationshield.repository.TransactionRepository;
import com.inflationshield.repository.UserAccountRepository;
import com.inflationshield.repository.WorkRequestRepository;
import com.inflationshield.service.PriceBook;
import com.inflationshield.workrequest.AdvisoryRequest;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.Clock;
import java.time.LocalDate;
import java.time.LocalDateTime;

/**
 * Builds a demo-ready ecosystem on first start: one network with the four enterprises, one
 * organization per role, one account per role (two investors), sample holdings, goals and history.
 * All demo accounts use the password {@value #DEMO_PASSWORD}. Does nothing if data already exists.
 */
@Component
@ConditionalOnProperty(name = "inflationshield.seed.enabled", havingValue = "true", matchIfMissing = true)
public class DataSeeder implements ApplicationRunner {

    public static final String DEMO_PASSWORD = "demo1234";

    private static final Logger log = LoggerFactory.getLogger(DataSeeder.class);

    private final EcoSystemRepository ecosystems;
    private final UserAccountRepository accounts;
    private final InvestorRepository investors;
    private final PortfolioRepository portfolios;
    private final GoalRepository goals;
    private final TransactionRepository transactions;
    private final WorkRequestRepository workRequests;
    private final PasswordEncoder passwordEncoder;
    private final PriceBook prices;
    private final Clock clock;

    public DataSeeder(EcoSystemRepository ecosystems, UserAccountRepository accounts, InvestorRepository investors,
                      PortfolioRepository portfolios, GoalRepository goals, TransactionRepository transactions,
                      WorkRequestRepository workRequests, PasswordEncoder passwordEncoder, PriceBook prices,
                      Clock clock) {
        this.ecosystems = ecosystems;
        this.accounts = accounts;
        this.investors = investors;
        this.portfolios = portfolios;
        this.goals = goals;
        this.transactions = transactions;
        this.workRequests = workRequests;
        this.passwordEncoder = passwordEncoder;
        this.prices = prices;
        this.clock = clock;
    }

    @Override
    @Transactional
    public void run(ApplicationArguments args) {
        if (ecosystems.count() > 0) {
            return;
        }
        String hash = passwordEncoder.encode(DEMO_PASSWORD);
        LocalDate today = LocalDate.now(clock);

        EcoSystem ecosystem = new EcoSystem("InflationShield");
        Network boston = ecosystem.addNetwork("Boston");
        Enterprise platform = boston.addEnterprise(EnterpriseType.INVESTMENT_PLATFORM, "ShieldInvest Platform");
        Enterprise bank = boston.addEnterprise(EnterpriseType.BANK, "Harbor Bank");
        Enterprise brokerage = boston.addEnterprise(EnterpriseType.BROKERAGE, "Summit Securities");
        Enterprise fundHouse = boston.addEnterprise(EnterpriseType.FUND_HOUSE, "Evergreen Fund House");
        Organization investorOrg = platform.addOrganization(OrganizationType.INVESTOR, "Investor Services");
        Organization advisoryOrg = platform.addOrganization(OrganizationType.ADVISORY, "Advisory Desk");
        Organization fdOrg = bank.addOrganization(OrganizationType.FIXED_DEPOSIT, "Fixed Deposit Desk");
        Organization tradingOrg = brokerage.addOrganization(OrganizationType.TRADING, "Equity Trading Desk");
        Organization fundOrg = fundHouse.addOrganization(OrganizationType.MUTUAL_FUND, "Mutual Fund Operations");
        ecosystems.saveAndFlush(ecosystem);

        accounts.save(UserAccount.systemAdmin("sysadmin", hash, "Sam Admin"));
        accounts.save(UserAccount.enterpriseAdmin("entadmin", hash, "Elena Platform-Admin", platform));
        accounts.save(UserAccount.enterpriseAdmin("bankadmin", hash, "Ben Bank-Admin", bank));
        UserAccount advisor = accounts.save(UserAccount.member("advisor", hash, "Priya Advisor", advisoryOrg, null));
        accounts.save(UserAccount.member("banker", hash, "Brian Banker", fdOrg, null));
        accounts.save(UserAccount.member("broker", hash, "Bella Broker", tradingOrg, null));
        accounts.save(UserAccount.member("fundmanager", hash, "Farah Fund-Manager", fundOrg, null));

        // Young investor, home goal in ~7.5 years: goal mix 20/40/40 is safer than age mix 15/30/55.
        Investor asha = newInvestor("Asha Verma", LocalDate.of(1994, 3, 12), "15000.00", advisor);
        Portfolio ashaPortfolio = portfolios.save(new Portfolio(asha));
        ashaPortfolio.addAsset(new FixedDeposit("FD - Harbor Bank", new BigDecimal("150000"), new BigDecimal("7.10"),
                4, today.minusMonths(11), 24));
        ashaPortfolio.addAsset(fund("NIFTY50IDX", "1200"));
        ashaPortfolio.addAsset(fund("FLEXICAP", "900"));
        ashaPortfolio.addAsset(stock("NIFTYBEES", 400));
        ashaPortfolio.addAsset(stock("INFY", 60));
        goals.save(new Goal(asha, "Home down payment", new BigDecimal("3000000"), today.plusMonths(90)));
        goals.save(new Goal(asha, "Retirement corpus", new BigDecimal("50000000"), today.plusYears(28)));
        UserAccount ashaAccount = accounts.save(UserAccount.member("investor", hash, "Asha Verma", investorOrg, asha));
        history(ashaPortfolio, today, "150000.00", "382500.00", "215000.00");

        // Investor near retirement: age mix 40/35/25 is safer than goal mix 35/40/25.
        Investor rajesh = newInvestor("Rajesh Iyer", LocalDate.of(1966, 8, 20), "40000.00", advisor);
        Portfolio rajeshPortfolio = portfolios.save(new Portfolio(rajesh));
        rajeshPortfolio.addAsset(new FixedDeposit("FD - Harbor Bank", new BigDecimal("800000"), new BigDecimal("7.25"),
                4, today.minusMonths(20), 36));
        rajeshPortfolio.addAsset(fund("SHORTDEBT", "6000"));
        rajeshPortfolio.addAsset(fund("NIFTY50IDX", "1000"));
        rajeshPortfolio.addAsset(stock("TCS", 50));
        rajeshPortfolio.addAsset(stock("HDFCBANK", 100));
        goals.save(new Goal(rajesh, "Retirement", new BigDecimal("15000000"), today.plusMonths(56)));
        accounts.save(UserAccount.member("investor2", hash, "Rajesh Iyer", investorOrg, rajesh));
        history(rajeshPortfolio, today, "800000.00", "500000.00", "380000.00");

        AdvisoryRequest question = new AdvisoryRequest(ashaAccount, ashaPortfolio,
                "Should I increase my monthly SIP now that my salary went up by 20%?", LocalDateTime.now(clock).minusDays(2));
        question.routeTo(advisoryOrg);
        workRequests.save(question);

        log.info("Seeded demo ecosystem. Log in as sysadmin, entadmin, investor, investor2, advisor, banker, broker "
                + "or fundmanager with password '{}'", DEMO_PASSWORD);
    }

    private Investor newInvestor(String name, LocalDate dob, String monthly, UserAccount advisor) {
        Investor investor = new Investor(name, dob);
        investor.setMonthlyContribution(new BigDecimal(monthly));
        investor.setAdvisor(advisor);
        return investors.save(investor);
    }

    private MutualFund fund(String scheme, String units) {
        return new MutualFund(prices.name(scheme), scheme, new BigDecimal(units), prices.nav(scheme));
    }

    private Stock stock(String symbol, long quantity) {
        return new Stock(prices.name(symbol), symbol, quantity, prices.stockPrice(symbol));
    }

    private void history(Portfolio p, LocalDate today, String fd, String mf, String stocks) {
        LocalDateTime start = today.minusMonths(11).atTime(10, 0);
        transactions.save(new Transaction(p, Transaction.Type.FD_OPEN, AssetType.FIXED_DEPOSIT, new BigDecimal(fd),
                "Opening fixed deposit", start));
        transactions.save(new Transaction(p, Transaction.Type.BUY, AssetType.MUTUAL_FUND, new BigDecimal(mf),
                "Initial mutual fund purchases", start.plusDays(1)));
        transactions.save(new Transaction(p, Transaction.Type.BUY, AssetType.STOCK, new BigDecimal(stocks),
                "Initial stock purchases", start.plusDays(2)));
    }
}
