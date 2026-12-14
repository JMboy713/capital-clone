package com.capital.screening;

import com.capital.application.Application;
import com.capital.application.ApplicationMapper;
import com.capital.application.ApplicationService;
import com.capital.application.ApplicationStatus;
import com.capital.application.Collateral;
import com.capital.application.LeaseTerms;
import com.capital.auth.LoginUser;
import com.capital.calculation.Money;
import com.capital.common.BusinessException;
import com.capital.common.CommonService;
import com.capital.common.StatusTransition;
import com.capital.customer.Customer;
import com.capital.customer.CustomerService;
import com.capital.customer.CustomerType;
import com.capital.external.CreditBureauClient;
import com.capital.external.CreditInfoClient;
import com.capital.external.ExternalGateway;
import com.capital.external.RegistryClient;
import com.capital.external.TaxClient;
import com.capital.external.VehicleClient;
import com.capital.product.ProductMapper;
import com.capital.screening.ScreeningRequests.Decision;
import com.capital.screening.ScreeningRequests.OpinionInput;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.ArrayList;
import java.util.List;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** 외부정보 조회 - 자동 심사 권고 - 심사의견 - 전결 승인. */
@Service
public class ScreeningService {
    private static final BigDecimal HUNDRED = BigDecimal.valueOf(100);

    private final ScreeningMapper mapper;
    private final ApplicationService applications;
    private final ApplicationMapper applicationMapper;
    private final CustomerService customers;
    private final ProductMapper products;
    private final CommonService common;
    private final ExternalGateway gateway;
    private final CreditBureauClient bureau;
    private final CreditInfoClient creditInfo;
    private final TaxClient tax;
    private final RegistryClient registry;
    private final VehicleClient vehicles;

    public ScreeningService(ScreeningMapper mapper, ApplicationService applications,
            ApplicationMapper applicationMapper, CustomerService customers, ProductMapper products,
            CommonService common, ExternalGateway gateway, CreditBureauClient bureau, CreditInfoClient creditInfo,
            TaxClient tax, RegistryClient registry, VehicleClient vehicles) {
        this.mapper = mapper;
        this.applications = applications;
        this.applicationMapper = applicationMapper;
        this.customers = customers;
        this.products = products;
        this.common = common;
        this.gateway = gateway;
        this.bureau = bureau;
        this.creditInfo = creditInfo;
        this.tax = tax;
        this.registry = registry;
        this.vehicles = vehicles;
    }

    /** 부결 사유와 조건부 사유를 모아 권고를 만든다. */
    private static final class Findings {
        final List<String> rejects = new ArrayList<>();
        final List<String> warnings = new ArrayList<>();

        void reject(boolean when, String reason) {
            if (when) {
                rejects.add("[부결] " + reason);
            }
        }

        void warn(boolean when, String reason) {
            if (when) {
                warnings.add("[조건부] " + reason);
            }
        }

        Opinion recommendation() {
            return !rejects.isEmpty() ? Opinion.REJECT : !warnings.isEmpty() ? Opinion.CONDITIONAL : Opinion.APPROVE;
        }

        String text() {
            List<String> all = new ArrayList<>(rejects);
            all.addAll(warnings);
            return all.isEmpty() ? "심사기준 충족" : String.join("\n", all);
        }
    }

    @Transactional
    public void start(long applicationId, LoginUser user) {
        Application app = applications.get(applicationId);
        StatusTransition.check(app.status(), ApplicationStatus.SCREENING);
        requireDifferentPerson(app.applicantId(), user, "신청 담당자는 본인 건을 심사할 수 없습니다.");
        Customer customer = customers.get(app.customerId());
        BusinessException.require(
                customer.consentExpiry() != null && !customer.consentExpiry().isBefore(common.today()),
                "유효한 신용정보 조회 동의가 없습니다. 영업 담당자가 고객 화면에서 동의를 등록해야 합니다.");
        mapper.insert(app.productType().lease() ? screenLease(app, user) : screenCorporate(app, user));
        applications.changeStatus(app, ApplicationStatus.SCREENING, "외부정보 조회 및 심사 착수");
    }

    private Screening screenCorporate(Application app, LoginUser user) {
        String idNo = app.idNo();
        var credit = gateway.callForPerson("신용평가사", "기업 신용조회", idNo, () -> bureau.inquire(idNo));
        var debts = gateway.callForPerson("신용정보원", "타사 여신 조회", idNo, () -> creditInfo.debts(idNo));
        var status = gateway.callForPerson("국세청", "휴폐업 조회", idNo, () -> tax.businessStatus(idNo));
        var fin = gateway.callForPerson("국세청", "재무제표 조회", idNo, () -> tax.financials(idNo));
        var reg = gateway.callForPerson("등기소", "법인등기 확인", idNo, () -> registry.corporate(idNo));
        BigDecimal rate = products.rate(app.productCode(), credit.grade());
        BigDecimal newInterest = Money.percentOf(app.requestAmount(), rate);
        BigDecimal debtRatio = ratio(fin.totalLiabilities(), fin.equity());
        BigDecimal coverage = fin.operatingProfit().divide(fin.interestExpense().add(newInterest), 2, RoundingMode.DOWN);
        BigDecimal ltv = ltv(app.requestAmount(), applicationMapper.collaterals(app.applicationId()));
        BigDecimal limit = Money.percentOf(fin.sales(), common.parameter("SALES_LIMIT_RATIO"));

        Findings f = new Findings();
        checkCredit(f, credit);
        f.reject(status != TaxClient.BusinessStatus.ACTIVE, "휴업 또는 폐업 사업자");
        f.reject(!reg.valid(), "법인등기 확인 불가");
        f.warn(exceeds(debtRatio, "MAX_DEBT_RATIO"), "부채비율 기준 초과");
        f.warn(coverage.compareTo(BigDecimal.ONE) < 0, "신규 이자 포함 이자보상배율 1배 미만");
        f.warn(ltv == null, "담보 없음(신용 취급)");
        f.warn(ltv != null && exceeds(ltv, "MAX_LTV"), "LTV 기준 초과");
        f.warn(app.requestAmount().compareTo(limit) > 0, "신청금액이 산정한도 초과");
        return new Screening(app.applicationId(), user.id(), credit.score(), credit.grade(), credit.overdueCount(),
                status.name(), fin.sales(), debts.totalDebt(), debtRatio, coverage, ltv, null, null,
                f.recommendation(), f.text(), limit.min(app.requestAmount()), rate, null, null, null, null);
    }

    private Screening screenLease(Application app, LoginUser user) {
        String idNo = app.idNo();
        boolean business = app.customerType() != CustomerType.INDIVIDUAL;
        LeaseTerms terms = applicationMapper.leaseTerms(app.applicationId());
        var credit = gateway.callForPerson("신용평가사", "신용조회", idNo, () -> bureau.inquire(idNo));
        var debts = gateway.callForPerson("신용정보원", "타사 여신 조회", idNo, () -> creditInfo.debts(idNo));
        String status = "NOT_APPLICABLE";
        BigDecimal income;
        if (business) {
            status = gateway.callForPerson("국세청", "휴폐업 조회", idNo, () -> tax.businessStatus(idNo)).name();
            income = gateway.callForPerson("국세청", "재무제표 조회", idNo, () -> tax.financials(idNo)).operatingProfit();
        } else {
            income = gateway.callForPerson("국세청", "소득 조회", idNo, () -> tax.personalIncome(idNo));
        }
        BigDecimal market = gateway.call("중고차 시세사", "예상 잔존가치", terms.vehicleName(),
                () -> vehicles.marketValue(terms.vehicleName(), terms.netPrice(), app.termMonths()));
        BigDecimal annual = terms.quotePayment().multiply(BigDecimal.valueOf(12)).add(debts.annualRepayment());
        BigDecimal burden = ratio(annual, income);

        Findings f = new Findings();
        checkCredit(f, credit);
        f.reject(status.equals("SUSPENDED"), "휴업 또는 폐업 사업자");
        f.warn(exceeds(burden, "MAX_BURDEN"), "소득 대비 상환부담 기준 초과");
        f.warn(terms.residualValue().compareTo(market) > 0, "잔존가치가 만기 예상시세보다 높음");
        return new Screening(app.applicationId(), user.id(), credit.score(), credit.grade(), credit.overdueCount(),
                status, income, debts.totalDebt(), null, null, null, burden, market, f.recommendation(), f.text(),
                app.requestAmount(), products.rate(app.productCode(), credit.grade()), null, null, null, null);
    }

    private void checkCredit(Findings f, CreditBureauClient.CreditReport credit) {
        f.reject(credit.overdueCount() > 0, "타 금융회사 연체 " + credit.overdueCount() + "건");
        f.reject(credit.grade() >= common.parameter("REJECT_GRADE").intValue(), "신용등급 " + credit.grade() + "등급");
    }

    private boolean exceeds(BigDecimal value, String parameter) {
        return value.compareTo(common.parameter(parameter)) > 0;
    }

    private static BigDecimal ratio(BigDecimal value, BigDecimal base) {
        return value.multiply(HUNDRED).divide(base, 2, RoundingMode.HALF_UP);
    }

    /** LTV = (신청금액 + 선순위 설정액) / 감정가. 담보가 없으면 null. */
    private static BigDecimal ltv(BigDecimal amount, List<Collateral> collaterals) {
        if (collaterals.isEmpty()) {
            return null;
        }
        BigDecimal liens = collaterals.stream().map(Collateral::priorLien).reduce(BigDecimal.ZERO, BigDecimal::add);
        BigDecimal value = collaterals.stream().map(Collateral::appraisedValue).reduce(BigDecimal.ZERO, BigDecimal::add);
        return ratio(amount.add(liens), value);
    }

    @Transactional
    public void opinion(long applicationId, OpinionInput input, LoginUser user) {
        Application app = applications.get(applicationId);
        requireDifferentPerson(app.applicantId(), user, "신청 담당자는 본인 건을 심사할 수 없습니다.");
        if (input.opinion() == Opinion.REJECT) {
            applications.changeStatus(app, ApplicationStatus.REJECTED, input.text());
            mapper.updateOpinion(applicationId, new OpinionInput(Opinion.REJECT, input.text(), null, null));
            return;
        }
        BusinessException.require(input.approvedAmount() != null && input.approvedRate() != null,
                "승인 의견에는 승인금액과 금리가 필요합니다.");
        BusinessException.require(input.approvedRate().compareTo(common.parameter("MAX_RATE")) <= 0,
                "금리는 최고금리를 넘을 수 없습니다.");
        BusinessException.require(input.approvedAmount().compareTo(app.requestAmount()) <= 0,
                "승인금액은 신청금액을 넘을 수 없습니다.");
        BusinessException.require(
                !app.productType().lease() || input.approvedAmount().compareTo(app.requestAmount()) == 0,
                "리스는 차량가격에 맞춰 신청되므로 금액을 바꾸려면 다시 견적해야 합니다.");
        products.find(app.productCode()).checkRange(input.approvedAmount(), app.termMonths());
        applications.changeStatus(app, ApplicationStatus.APPROVAL_PENDING, input.text());
        mapper.updateOpinion(applicationId, input);
        mapper.insertApproval(common.nextId(), applicationId, products.requiredLevel(input.approvedAmount()));
    }

    @Transactional
    public void decide(long applicationId, Decision decision, LoginUser user) {
        Application app = applications.get(applicationId);
        StatusTransition.check(app.status(),
                decision.approved() ? ApplicationStatus.APPROVED : ApplicationStatus.REJECTED);
        Screening screening = mapper.find(applicationId);
        requireDifferentPerson(app.applicantId(), user, "신청 담당자는 본인 건을 승인할 수 없습니다.");
        requireDifferentPerson(screening.screenerId(), user, "심사 담당자는 본인이 심사한 건을 승인할 수 없습니다.");
        Approval approval = mapper.approval(applicationId);
        BusinessException.require(user.employee().approvalLevel() >= approval.requiredLevel(),
                "전결권한이 부족합니다. " + approval.levelName() + " 이상의 승인이 필요합니다.");
        ApplicationStatus next = !decision.approved() ? ApplicationStatus.REJECTED
                : screening.opinion() == Opinion.CONDITIONAL ? ApplicationStatus.CONDITIONAL : ApplicationStatus.APPROVED;
        applications.changeStatus(app, next, decision.text());
        mapper.decide(applicationId, decision.approved() ? "APPROVED" : "REJECTED", user.id(), decision.text(),
                common.today());
    }

    private static void requireDifferentPerson(Long otherId, LoginUser user, String message) {
        BusinessException.require(otherId == null || otherId != user.id(), message);
    }
}
