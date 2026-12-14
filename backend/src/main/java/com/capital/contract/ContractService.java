package com.capital.contract;

import com.capital.application.Application;
import com.capital.application.ApplicationMapper;
import com.capital.application.ApplicationService;
import com.capital.application.ApplicationStatus;
import com.capital.application.Collateral;
import com.capital.application.LeaseTerms;
import com.capital.calculation.Installment;
import com.capital.calculation.RepaymentMethod;
import com.capital.calculation.ScheduleCalculator;
import com.capital.calculation.ScheduleRow;
import com.capital.common.BusinessException;
import com.capital.common.CommonService;
import com.capital.common.StatusTransition;
import com.capital.external.ExternalGateway;
import com.capital.external.RegistryClient;
import com.capital.screening.Screening;
import com.capital.screening.ScreeningMapper;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

@Service
public class ContractService {
    private final ContractMapper mapper;
    private final ApplicationService applications;
    private final ApplicationMapper applicationMapper;
    private final ScreeningMapper screenings;
    private final CommonService common;
    private final ExternalGateway gateway;
    private final RegistryClient registry;

    public ContractService(ContractMapper mapper, ApplicationService applications, ApplicationMapper applicationMapper,
            ScreeningMapper screenings, CommonService common, ExternalGateway gateway, RegistryClient registry) {
        this.mapper = mapper;
        this.applications = applications;
        this.applicationMapper = applicationMapper;
        this.screenings = screenings;
        this.common = common;
        this.gateway = gateway;
        this.registry = registry;
    }

    public Contract get(long id) {
        Contract contract = mapper.find(id);
        if (contract == null) {
            throw BusinessException.notFound("계약");
        }
        return contract;
    }

    /** 같은 계약의 실행·수납·해지가 동시에 처리되지 않도록 행을 잠근 뒤 최신 상태를 읽는다. */
    @Transactional(propagation = Propagation.MANDATORY)
    public Contract lock(long id) {
        mapper.lock(id);
        return get(id);
    }

    @Transactional
    public Contract sign(ContractRequest request) {
        Application app = applications.get(request.applicationId());
        StatusTransition.check(app.status(), ApplicationStatus.CONTRACTED);
        BusinessException.require(app.status() != ApplicationStatus.CONDITIONAL || request.conditionsConfirmed(),
                "조건부승인 건은 승인조건 이행을 확인해야 합니다.");
        Screening screening = screenings.find(app.applicationId());
        boolean lease = app.productType().lease();
        LeaseTerms terms = lease ? applicationMapper.leaseTerms(app.applicationId()) : null;
        long id = common.nextId();
        BigDecimal zero = BigDecimal.ZERO;
        mapper.insert(new Contract(id, common.businessNo("CT", id), app.applicationId(), app.customerId(), null, null,
                app.productCode(), null, app.productType(), ContractStatus.SIGNED, screening.approvedAmount(),
                screening.approvedRate(), app.termMonths(),
                lease ? RepaymentMethod.ANNUITY : applicationMapper.corporateTerms(app.applicationId()).repaymentMethod(),
                lease ? terms.residualValue() : zero, lease ? terms.deposit() : zero,
                lease ? terms.prepayment() : zero, lease ? terms.acquisitionCost() : zero, request.bankName(),
                request.accountNo(), common.today(), null, null, zero, zero));
        if (lease) {
            mapper.insertVehicle(id, new LeaseVehicle(terms.vehicleName(), terms.dealerName(), terms.netPrice(), null,
                    null, null, null));
        } else {
            registerLiens(app, screening.approvedAmount());
        }
        applications.changeStatus(app, ApplicationStatus.CONTRACTED, "계약 체결");
        common.history("CONTRACT", id, null, ContractStatus.SIGNED, "계약 체결");
        return get(id);
    }

    private void registerLiens(Application app, BigDecimal amount) {
        for (Collateral c : applicationMapper.collaterals(app.applicationId())) {
            String no = gateway.call("등기소", "담보권 설정", c.description(),
                    () -> registry.registerLien(c.description(), amount));
            applicationMapper.updateLien(c.collateralId(), no);
        }
    }

    /** 대출이 끝나면 설정했던 담보권을 말소한다. */
    @Transactional(propagation = Propagation.MANDATORY)
    public void releaseLiens(Contract contract) {
        for (Collateral c : applicationMapper.collaterals(contract.applicationId())) {
            if (c.registrationNo() != null && !c.released()) {
                gateway.call("등기소", "담보권 말소", c.description(), () -> registry.releaseLien(c.registrationNo()));
                applicationMapper.releaseLien(c.collateralId());
            }
        }
    }

    @Transactional(propagation = Propagation.MANDATORY)
    public void changeStatus(Contract contract, ContractStatus to, String reason) {
        StatusTransition.check(contract.status(), to);
        if (mapper.updateStatus(contract.contractId(), contract.status(), to) != 1) {
            throw BusinessException.conflict("다른 사용자가 먼저 처리했습니다. 새로고침 후 확인하세요.");
        }
        common.history("CONTRACT", contract.contractId(), contract.status(), to, reason);
    }

    /** 실행 전에는 오늘 실행한다고 가정한 예상 스케줄을 보여 준다. */
    public List<ScheduleRow> schedule(Contract c) {
        if (c.startDate() != null) {
            return mapper.schedule(c.contractId());
        }
        BigDecimal zero = BigDecimal.ZERO;
        return plan(c, common.today()).stream().map(i -> new ScheduleRow(i.seq(), i.periodEnd(), i.dueDate(),
                i.principal(), i.interest(), i.balance(), zero, zero, zero, i.dueDate(), zero, zero, false)).toList();
    }

    public List<Installment> plan(Contract c, LocalDate start) {
        return ScheduleCalculator.generate(c.repaymentMethod(), c.principal(), c.residualValue(), c.rate(),
                c.termMonths(), start, common::adjustToBusinessDay);
    }
}
