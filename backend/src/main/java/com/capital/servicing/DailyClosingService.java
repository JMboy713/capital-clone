package com.capital.servicing;

import static com.capital.accounting.Account.*;

import com.capital.accounting.JournalEntry;
import com.capital.accounting.JournalService;
import com.capital.common.BusinessException;
import com.capital.common.CommonMapper;
import com.capital.common.CommonService;
import com.capital.contract.Contract;
import com.capital.contract.ContractService;
import com.capital.contract.ContractStatus;
import com.capital.external.BankingClient;
import com.capital.external.ExternalGateway;
import com.capital.workflow.AccrualService;
import com.capital.servicing.ServicingRequests.ClosingInput;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.temporal.ChronoUnit;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** 일마감. 업무 기준일을 하루씩 넘기며 미수수익 되돌림, 감가상각, 자동이체, 연체 전환을 순서대로 처리한다. */
@Service
public class DailyClosingService {
    private static final int MAX_DAYS = 400;

    public record Result(LocalDate businessDate, long days, int debited, int debitFailed, int newOverdue) {
    }

    private final CommonMapper commonMapper;
    private final CommonService common;
    private final ServicingMapper mapper;
    private final ContractService contracts;
    private final ReceiptService receipts;
    private final JournalService journals;
    private final ExternalGateway gateway;
    private final BankingClient bank;
    private final AccrualService accruals;

    public DailyClosingService(CommonMapper commonMapper, CommonService common, ServicingMapper mapper,
            ContractService contracts, ReceiptService receipts, JournalService journals, ExternalGateway gateway,
            BankingClient bank, AccrualService accruals) {
        this.commonMapper = commonMapper;
        this.common = common;
        this.mapper = mapper;
        this.contracts = contracts;
        this.receipts = receipts;
        this.journals = journals;
        this.gateway = gateway;
        this.bank = bank;
        this.accruals = accruals;
    }

    @Transactional
    public Result close(ClosingInput input) {
        LocalDate from = commonMapper.lockBaseDate();
        long days = ChronoUnit.DAYS.between(from, input.targetDate());
        BusinessException.require(days >= 1 && days <= MAX_DAYS,
                "목표일은 현재 기준일(" + from + ") 다음 날부터 " + MAX_DAYS + "일 이내여야 합니다.");
        int debited = 0;
        int failed = 0;
        int overdue = 0;
        for (LocalDate date = from.plusDays(1); !date.isAfter(input.targetDate()); date = date.plusDays(1)) {
            commonMapper.updateBaseDate(date);
            accruals.reverseBefore(date);
            recognizeOperatingLease(date);
            if (input.autoDebit()) {
                for (long id : mapper.dueOn(date)) {
                    if (debit(id, date)) {
                        debited++;
                    } else {
                        failed++;
                    }
                }
            }
            overdue += markOverdue(date);
        }
        return new Result(common.today(), days, debited, failed, overdue);
    }

    private void recognizeOperatingLease(LocalDate date) {
        for (var r : mapper.unrecognized(date)) {
            journals.post(r.contractId(), "DEPRECIATION", r.seq() + "회차 감가상각 및 선수리스료 수익 인식",
                    new JournalEntry().debit(DEPRECIATION, r.depreciation())
                            .credit(ACCUMULATED_DEPRECIATION, r.depreciation())
                            .debit(PREPAID_RENT, r.prepaidIncome()).credit(OPERATING_RENT, r.prepaidIncome()));
            mapper.markRecognized(r.contractId(), r.seq());
        }
    }

    private boolean debit(long contractId, LocalDate date) {
        Contract c = contracts.lock(contractId);
        BigDecimal amount = receipts.due(c).total();
        var result = gateway.callForPerson("금융결제원", "자동이체 출금", c.idNo(), () -> bank.withdraw(c.idNo(), amount));
        if (result.success()) {
            receipts.receive(contractId, amount, "AUTO-" + contractId + "-" + date, "AUTO_DEBIT");
        }
        return result.success();
    }

    private int markOverdue(LocalDate date) {
        var ids = mapper.newlyOverdue(date);
        for (long id : ids) {
            contracts.changeStatus(contracts.lock(id), ContractStatus.OVERDUE, "납입기일 경과");
            mapper.openOverdue(common.nextId(), id, date);
        }
        return ids.size();
    }
}
