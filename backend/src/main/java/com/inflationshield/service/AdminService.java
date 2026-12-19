package com.inflationshield.service;

import com.inflationshield.account.Role;
import com.inflationshield.account.UserAccount;
import com.inflationshield.domain.Investor;
import com.inflationshield.domain.Portfolio;
import com.inflationshield.dto.AdminDtos.AccountDto;
import com.inflationshield.dto.AdminDtos.CreateAccountRequest;
import com.inflationshield.dto.AdminDtos.CreateEnterpriseRequest;
import com.inflationshield.dto.AdminDtos.CreateOrganizationRequest;
import com.inflationshield.dto.AdminDtos.EnterpriseDto;
import com.inflationshield.dto.AdminDtos.NetworkDto;
import com.inflationshield.dto.AdminDtos.OrganizationDto;
import com.inflationshield.ecosystem.EcoSystem;
import com.inflationshield.ecosystem.Enterprise;
import com.inflationshield.ecosystem.Network;
import com.inflationshield.ecosystem.Organization;
import com.inflationshield.repository.EcoSystemRepository;
import com.inflationshield.repository.EnterpriseRepository;
import com.inflationshield.repository.InvestorRepository;
import com.inflationshield.repository.NetworkRepository;
import com.inflationshield.repository.OrganizationRepository;
import com.inflationshield.repository.PortfolioRepository;
import com.inflationshield.repository.UserAccountRepository;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.Comparator;
import java.util.List;
import java.util.Objects;

/**
 * Ecosystem administration. The system admin manages networks and enterprises and can do
 * everything; an enterprise admin manages organizations and accounts inside their own enterprise.
 */
@Service
public class AdminService {

    private final EcoSystemRepository ecosystems;
    private final NetworkRepository networks;
    private final EnterpriseRepository enterprises;
    private final OrganizationRepository organizations;
    private final UserAccountRepository accounts;
    private final InvestorRepository investors;
    private final PortfolioRepository portfolios;
    private final PasswordEncoder passwordEncoder;
    private final CurrentUserService currentUser;

    public AdminService(EcoSystemRepository ecosystems, NetworkRepository networks, EnterpriseRepository enterprises,
                        OrganizationRepository organizations, UserAccountRepository accounts,
                        InvestorRepository investors, PortfolioRepository portfolios,
                        PasswordEncoder passwordEncoder, CurrentUserService currentUser) {
        this.ecosystems = ecosystems;
        this.networks = networks;
        this.enterprises = enterprises;
        this.organizations = organizations;
        this.accounts = accounts;
        this.investors = investors;
        this.portfolios = portfolios;
        this.passwordEncoder = passwordEncoder;
        this.currentUser = currentUser;
    }

    @Transactional(readOnly = true)
    public List<NetworkDto> networks() {
        return networks.findAll().stream()
                .sorted(Comparator.comparing(Network::getName))
                .map(n -> new NetworkDto(n.getId(), n.getName(), n.getEnterprises().size()))
                .toList();
    }

    /** System admin only. */
    @Transactional
    public NetworkDto createNetwork(String name) {
        EcoSystem ecosystem = ecosystems.findFirstByOrderByIdAsc()
                .orElseThrow(() -> new IllegalStateException("The ecosystem has not been set up"));
        Network network = ecosystem.addNetwork(name.trim());
        ecosystems.saveAndFlush(ecosystem);
        return new NetworkDto(network.getId(), network.getName(), 0);
    }

    /** All enterprises for the system admin; only their own for an enterprise admin. */
    @Transactional(readOnly = true)
    public List<EnterpriseDto> enterprises() {
        UserAccount user = currentUser.current();
        return enterprises.findAll().stream()
                .filter(e -> user.getRole() == Role.SYSTEM_ADMIN || Objects.equals(e.getId(), user.getEnterprise().getId()))
                .sorted(Comparator.comparing(Enterprise::getName))
                .map(AdminService::toDto)
                .toList();
    }

    /** System admin only. */
    @Transactional
    public EnterpriseDto createEnterprise(CreateEnterpriseRequest body) {
        Network network = networks.findById(body.networkId())
                .orElseThrow(() -> new NotFoundException("Network " + body.networkId() + " not found"));
        Enterprise enterprise = network.addEnterprise(body.type(), body.name().trim());
        networks.saveAndFlush(network);
        return toDto(enterprise);
    }

    @Transactional(readOnly = true)
    public List<OrganizationDto> organizations() {
        UserAccount user = currentUser.current();
        List<Organization> list = user.getRole() == Role.SYSTEM_ADMIN ? organizations.findAll()
                : organizations.findByEnterpriseId(user.getEnterprise().getId());
        return list.stream()
                .sorted(Comparator.comparing((Organization o) -> o.getEnterprise().getName()).thenComparing(Organization::getName))
                .map(this::toDto)
                .toList();
    }

    /** Creates an organization in an enterprise the caller administers. */
    @Transactional
    public OrganizationDto createOrganization(CreateOrganizationRequest body) {
        Enterprise enterprise = scopedEnterprise(body.enterpriseId());
        Organization organization = enterprise.addOrganization(body.type(), body.name().trim());
        enterprises.saveAndFlush(enterprise);
        return toDto(organization);
    }

    @Transactional(readOnly = true)
    public List<AccountDto> accounts() {
        UserAccount user = currentUser.current();
        List<UserAccount> list = user.getRole() == Role.SYSTEM_ADMIN ? accounts.findAll()
                : accounts.findByEnterpriseId(user.getEnterprise().getId());
        return list.stream().sorted(Comparator.comparing(UserAccount::getUsername)).map(AdminService::toDto).toList();
    }

    /**
     * Creates an account. Enterprise admins need an enterprise (system admin only); every other
     * role needs an organization of the matching type, inside the caller's enterprise unless the
     * caller is the system admin. Investor accounts also get an Investor record and an empty
     * portfolio, and are assigned an advisor from their network.
     */
    @Transactional
    public AccountDto createAccount(CreateAccountRequest body) {
        UserAccount caller = currentUser.current();
        String username = body.username().trim().toLowerCase();
        if (accounts.existsByUsername(username)) {
            throw new IllegalArgumentException("Username '" + username + "' is taken");
        }
        String hash = passwordEncoder.encode(body.password());
        UserAccount account = switch (body.role()) {
            case SYSTEM_ADMIN -> throw new IllegalArgumentException("Only one system admin is supported");
            case ENTERPRISE_ADMIN -> {
                if (caller.getRole() != Role.SYSTEM_ADMIN) {
                    throw new AccessDeniedException("Only the system admin creates enterprise admins");
                }
                if (body.enterpriseId() == null) {
                    throw new IllegalArgumentException("Choose the enterprise this admin manages");
                }
                Enterprise enterprise = enterprises.findById(body.enterpriseId())
                        .orElseThrow(() -> new NotFoundException("Enterprise " + body.enterpriseId() + " not found"));
                yield UserAccount.enterpriseAdmin(username, hash, body.fullName(), enterprise);
            }
            default -> memberAccount(caller, body, username, hash);
        };
        return toDto(accounts.save(account));
    }

    private UserAccount memberAccount(UserAccount caller, CreateAccountRequest body, String username, String hash) {
        if (body.organizationId() == null) {
            throw new IllegalArgumentException("Choose an organization for this account");
        }
        Organization organization = organizations.findById(body.organizationId())
                .orElseThrow(() -> new NotFoundException("Organization " + body.organizationId() + " not found"));
        requireScope(caller, organization.getEnterprise());
        if (organization.getSupportedRole() != body.role()) {
            throw new IllegalArgumentException(organization.getName() + " only holds " + organization.getSupportedRole()
                    + " accounts");
        }
        Investor investor = null;
        if (body.role() == Role.INVESTOR) {
            if (body.dateOfBirth() == null) {
                throw new IllegalArgumentException("Date of birth is required for investors");
            }
            investor = new Investor(body.fullName().trim(), body.dateOfBirth());
            if (body.monthlyContribution() != null) {
                investor.setMonthlyContribution(body.monthlyContribution());
            }
            investor.setAdvisor(pickAdvisor(body.advisorId(), organization.getEnterprise().getNetwork()));
            investors.save(investor);
            portfolios.save(new Portfolio(investor));
        }
        return UserAccount.member(username, hash, body.fullName(), organization, investor);
    }

    /** Enables or disables an account in the caller's scope. Nobody can disable themselves. */
    @Transactional
    public AccountDto setEnabled(Long accountId, boolean enabled) {
        UserAccount caller = currentUser.current();
        UserAccount account = accounts.findById(accountId)
                .orElseThrow(() -> new NotFoundException("Account " + accountId + " not found"));
        if (Objects.equals(caller.getId(), account.getId())) {
            throw new IllegalArgumentException("You cannot disable your own account");
        }
        if (account.getRole() == Role.SYSTEM_ADMIN) {
            throw new AccessDeniedException("The system admin account cannot be changed here");
        }
        requireScope(caller, account.getEnterprise());
        account.setEnabled(enabled);
        return toDto(account);
    }

    private UserAccount pickAdvisor(Long advisorId, Network network) {
        if (advisorId != null) {
            UserAccount advisor = accounts.findById(advisorId)
                    .orElseThrow(() -> new NotFoundException("Advisor " + advisorId + " not found"));
            if (advisor.getRole() != Role.ADVISOR || !Objects.equals(advisor.getNetwork().getId(), network.getId())) {
                throw new IllegalArgumentException("The advisor must be an ADVISOR in the same network");
            }
            return advisor;
        }
        return accounts.findByRoleAndEnterpriseNetworkIdOrderByIdAsc(Role.ADVISOR, network.getId()).stream()
                .findFirst().orElse(null);
    }

    private Enterprise scopedEnterprise(Long enterpriseId) {
        UserAccount caller = currentUser.current();
        if (caller.getRole() == Role.ENTERPRISE_ADMIN) {
            if (enterpriseId != null && !Objects.equals(enterpriseId, caller.getEnterprise().getId())) {
                throw new AccessDeniedException("You can only manage your own enterprise");
            }
            return caller.getEnterprise();
        }
        if (enterpriseId == null) {
            throw new IllegalArgumentException("Choose an enterprise");
        }
        return enterprises.findById(enterpriseId)
                .orElseThrow(() -> new NotFoundException("Enterprise " + enterpriseId + " not found"));
    }

    private static void requireScope(UserAccount caller, Enterprise enterprise) {
        if (caller.getRole() == Role.SYSTEM_ADMIN) {
            return;
        }
        if (enterprise == null || !Objects.equals(caller.getEnterprise().getId(), enterprise.getId())) {
            throw new AccessDeniedException("You can only manage your own enterprise");
        }
    }

    private static EnterpriseDto toDto(Enterprise e) {
        return new EnterpriseDto(e.getId(), e.getName(), e.getType(), e.getNetwork().getId(), e.getNetwork().getName(),
                e.getOrganizations().size());
    }

    private OrganizationDto toDto(Organization o) {
        return new OrganizationDto(o.getId(), o.getName(), o.getType(), o.getSupportedRole(), o.getEnterprise().getId(),
                o.getEnterprise().getName(), o.getId() == null ? 0 : accounts.countByOrganizationId(o.getId()));
    }

    private static AccountDto toDto(UserAccount a) {
        return new AccountDto(a.getId(), a.getUsername(), a.getFullName(), a.getRole(),
                a.getOrganization() == null ? null : a.getOrganization().getId(),
                a.getOrganization() == null ? null : a.getOrganization().getName(),
                a.getEnterprise() == null ? null : a.getEnterprise().getId(),
                a.getEnterprise() == null ? null : a.getEnterprise().getName(), a.isEnabled());
    }
}
