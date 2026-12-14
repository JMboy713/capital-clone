package com.capital.portal;

import com.capital.application.Application;
import com.capital.application.ApplicationMapper;
import com.capital.application.ApplicationRequests.Corporate;
import com.capital.application.ApplicationRequests.Lease;
import com.capital.application.ApplicationService;
import com.capital.application.ApplicationStatus;
import com.capital.application.LeaseTerms;
import com.capital.application.LoanQuoteService;
import com.capital.calculation.DueAmount;
import com.capital.calculation.Installment;
import com.capital.calculation.RepaymentMethod;
import com.capital.calculation.ScheduleCalculator;
import com.capital.calculation.ScheduleRow;
import com.capital.calculation.TerminationCalculator.Settlement;
import com.capital.common.BusinessException;
import com.capital.common.CommonService;
import com.capital.contract.Contract;
import com.capital.contract.ContractMapper;
import com.capital.contract.ContractRequest;
import com.capital.contract.ContractService;
import com.capital.contract.LeaseVehicle;
import com.capital.customer.CustomerService;
import com.capital.external.BankingClient;
import com.capital.external.ExternalGateway;
import com.capital.portal.PortalRequests.LeaseApply;
import com.capital.portal.PortalRequests.LoanApply;
import com.capital.portal.PortalRequests.Payment;
import com.capital.portal.PortalRequests.Sign;
import com.capital.portal.PortalViews.InstallmentStatus;
import com.capital.portal.PortalViews.MyApplication;
import com.capital.portal.PortalViews.MyContract;
import com.capital.portal.PortalViews.MyContractDetail;
import com.capital.portal.PortalViews.MyInstallment;
import com.capital.portal.PortalViews.ProductInfo;
import com.capital.portal.PortalViews.Progress;
import com.capital.portal.PortalViews.PublicInfo;
import com.capital.product.ProductMapper;
import com.capital.product.ProductRate;
import com.capital.screening.Screening;
import com.capital.screening.ScreeningMapper;
import com.capital.servicing.ClosingOutService;
import com.capital.servicing.ReceiptService;
import com.capital.servicing.ServicingMapper;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.Comparator;
import java.util.List;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * 고객 화면 업무. 모든 조회와 처리는 본인 소유인지 먼저 확인하며,
 * 남의 건은 존재 여부도 알 수 없도록 "찾을 수 없음"으로 응답한다.
 */
@Service
public class PortalService {
    private final ApplicationService applications;
    private final ApplicationMapper applicationMapper;
    private final ScreeningMapper screenings;
    private final ContractService contracts;
    private final ContractMapper contractMapper;
    private final CustomerService customers;
    private final ProductMapper products;
    private final CommonService common;
    private final ReceiptService receipts;
    private final ClosingOutService closingOut;
    private final ServicingMapper servicing;
    private final ExternalGateway gateway;
    private final BankingClient bank;

    public PortalService(ApplicationService applications, ApplicationMapper applicationMapper,
            ScreeningMapper screenings, ContractService contracts, ContractMapper contractMapper,
            CustomerService customers, ProductMapper products, CommonService common, ReceiptService receipts,
            ClosingOutService closingOut, ServicingMapper servicing, ExternalGateway gateway, BankingClient bank) {
        this.applications = applications;
        this.applicationMapper = applicationMapper;
        this.screenings = screenings;
        this.contracts = contracts;
        this.contractMapper = contractMapper;
        this.customers = customers;
        this.products = products;
        this.common = common;
        this.receipts = receipts;
        this.closingOut = closingOut;
        this.servicing = servicing;
        this.gateway = gateway;
        this.bank = bank;
    }

    public PublicInfo publicInfo() {
        List<ProductRate> rates = products.rates();
        return new PublicInfo(common.today(), products.findAll().stream().map(p -> {
            List<BigDecimal> own = rates.stream().filter(r -> r.productCode().equals(p.productCode()))
                    .map(ProductRate::rate).sorted(Comparator.naturalOrder()).toList();
            return new ProductInfo(p.productCode(), p.productName(), p.productType(), p.minAmount(), p.maxAmount(),
                    p.minTerm(), p.maxTerm(), own.get(0), own.get(own.size() - 1));
        }).toList());
    }

    private List<Installment> plan(RepaymentMethod method, BigDecimal amount, BigDecimal residual, BigDecimal rate,
            int months) {
        return ScheduleCalculator.generate(method, amount, residual, rate, months, common.today(), d -> d);
    }

    // ---- 신청

    @Transactional
    public MyApplication applyLease(long customerId, LeaseApply request) {
        customers.consent(customerId);
        return submit(applications.createLease(new Lease(customerId, request.quote()), null));
    }

    /** 온라인 대출은 담보 없이 접수한다. 담보는 감정이 필요해 영업 담당자를 통해 신청한다. */
    @Transactional
    public MyApplication applyLoan(long customerId, LoanApply request) {
        customers.consent(customerId);
        LoanQuoteService.Input q = request.quote();
        return submit(applications.createCorporate(new Corporate(customerId, q.productCode(), q.amount(),
                q.termMonths(), request.fundPurpose(), q.repaymentMethod(), List.of(), List.of()), null));
    }

    private MyApplication submit(Application application) {
        return view(applications.submit(application.applicationId()), List.of());
    }

    /** 직원이 아직 작성 중인 신청서는 보여 주지 않는다. */
    public List<MyApplication> applications(long customerId) {
        List<Contract> own = contractMapper.findByCustomer(customerId);
        return applicationMapper.findByCustomer(customerId).stream()
                .filter(a -> a.status() != ApplicationStatus.DRAFT).map(a -> view(a, own)).toList();
    }

    public MyApplication application(long customerId, long applicationId) {
        return view(ownApplication(customerId, applicationId), contractMapper.findByCustomer(customerId));
    }

    private Application ownApplication(long customerId, long applicationId) {
        Application application = applicationMapper.find(applicationId);
        if (application == null || application.customerId() != customerId
                || application.status() == ApplicationStatus.DRAFT) {
            throw BusinessException.notFound("신청");
        }
        return application;
    }

    private MyApplication view(Application a, List<Contract> own) {
        Progress progress = switch (a.status()) {
            case DRAFT, SUBMITTED -> Progress.RECEIVED;
            case SCREENING, APPROVAL_PENDING -> Progress.REVIEW;
            case APPROVED -> Progress.APPROVED;
            case CONDITIONAL -> Progress.CONDITIONAL;
            case REJECTED -> Progress.REJECTED;
            case CONTRACTED -> Progress.CONTRACTED;
        };
        boolean lease = a.productType().lease();
        LeaseTerms terms = lease ? applicationMapper.leaseTerms(a.applicationId()) : null;
        RepaymentMethod method = lease ? RepaymentMethod.ANNUITY
                : applicationMapper.corporateTerms(a.applicationId()).repaymentMethod();
        BigDecimal amount = null;
        BigDecimal rate = null;
        BigDecimal payment = null;
        if (progress == Progress.APPROVED || progress == Progress.CONDITIONAL || progress == Progress.CONTRACTED) {
            Screening s = screenings.find(a.applicationId());
            amount = s.approvedAmount();
            rate = s.approvedRate();
            payment = plan(method, amount, lease ? terms.residualValue() : BigDecimal.ZERO, rate, a.termMonths())
                    .get(0).payment();
        }
        Long contractId = own.stream().filter(c -> c.applicationId() == a.applicationId()).map(Contract::contractId)
                .findFirst().orElse(null);
        return new MyApplication(a.applicationId(), a.applicationNo(), a.productName(), a.productType(), progress,
                a.requestAmount(), a.termMonths(), a.applicationDate(), method, terms, amount, rate, payment,
                contractId);
    }

    /** 전자약정. 조건부승인은 담당자가 조건 이행을 확인해야 하므로 고객이 직접 체결할 수 없다. */
    @Transactional
    public MyContractDetail sign(long customerId, long applicationId, Sign request) {
        Application application = ownApplication(customerId, applicationId);
        BusinessException.require(application.status() != ApplicationStatus.CONDITIONAL,
                "승인 조건을 확인해야 하는 건입니다. 담당자의 안내를 받아 계약해 주세요.");
        Contract contract = contracts.sign(
                new ContractRequest(applicationId, request.bankName(), request.accountNo(), false));
        return detail(contract);
    }

    // ---- 계약

    public List<MyContract> contracts(long customerId) {
        return contractMapper.findByCustomer(customerId).stream().map(c -> view(c, contracts.schedule(c))).toList();
    }

    public MyContractDetail contract(long customerId, long contractId) {
        return detail(ownContract(customerId, contractId));
    }

    private Contract ownContract(long customerId, long contractId) {
        Contract contract = contractMapper.find(contractId);
        if (contract == null || contract.customerId() != customerId) {
            throw BusinessException.notFound("계약");
        }
        return contract;
    }

    private MyContractDetail detail(Contract c) {
        List<ScheduleRow> rows = contracts.schedule(c);
        return new MyContractDetail(view(c, rows), rows.stream().map(r -> installment(c, r)).toList(),
                servicing.receipts(c.contractId()));
    }

    private MyContract view(Contract c, List<ScheduleRow> rows) {
        LeaseVehicle vehicle = contractMapper.vehicle(c.contractId());
        DueAmount due = c.live() ? receipts.due(c) : null;
        MyInstallment next = !c.live() ? null : rows.stream().filter(r -> !r.billed(common.today())).findFirst()
                .map(r -> installment(c, r)).orElse(null);
        BigDecimal balance = c.live() ? c.principal().subtract(c.paidPrincipal()) : BigDecimal.ZERO;
        return new MyContract(c.contractId(), c.contractNo(), c.productName(), c.productType(), c.status(),
                c.principal(), c.rate(), c.termMonths(), balance, c.residualValue(), c.deposit(), c.startDate(),
                c.endDate(), c.bankName(), c.maskedAccountNo(), vehicle == null ? null : vehicle.vehicleName(),
                vehicle == null ? null : vehicle.plateNo(), due, next);
    }

    private MyInstallment installment(Contract c, ScheduleRow r) {
        LocalDate today = common.today();
        InstallmentStatus status = c.startDate() == null ? InstallmentStatus.PLANNED
                : r.settled() ? InstallmentStatus.PAID
                : !c.live() ? InstallmentStatus.CLOSED
                : r.dueDate().isBefore(today) ? InstallmentStatus.OVERDUE
                : r.billed(today) ? InstallmentStatus.BILLED : InstallmentStatus.UPCOMING;
        return new MyInstallment(r.seq(), r.dueDate(), r.principal().add(r.interest()), r.principal(), r.interest(),
                r.balance(), status);
    }

    /** 등록된 계좌에서 청구액 전액을 출금해 납부한다. */
    @Transactional
    public MyContractDetail pay(long customerId, long contractId, Payment request) {
        ownContract(customerId, contractId);
        Contract c = contracts.lock(contractId);
        BusinessException.require(c.live(), "이용 중인 계약이 아닙니다.");
        BigDecimal amount = receipts.due(c).total();
        BusinessException.require(amount.signum() > 0, "지금 납부할 금액이 없습니다.");
        if (amount.compareTo(request.expectedAmount()) != 0) {
            throw BusinessException.conflict("납부할 금액이 변경되었습니다. 새로고침 후 다시 확인해 주세요.");
        }
        var result = gateway.callForPerson("은행", "고객 납부 출금", c.idNo(), () -> bank.withdraw(c.idNo(), amount));
        BusinessException.require(result.success(), "출금하지 못했습니다. (" + result.message() + ")");
        receipts.receive(contractId, amount, "ONLINE-" + request.requestKey(), "ONLINE");
        return contract(customerId, contractId);
    }

    public Settlement terminationQuote(long customerId, long contractId) {
        ownContract(customerId, contractId);
        return closingOut.quoteTermination(contractId);
    }
}
