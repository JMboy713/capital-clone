package com.capital.workflow;

import com.capital.common.BusinessException;
import com.capital.common.CommonMapper;
import com.capital.common.CommonService;
import com.capital.contract.Contract;
import com.capital.contract.ContractService;
import com.capital.contract.ContractStatus;
import com.capital.servicing.ReceiptService;
import com.capital.workflow.WorkRecords.BillTarget;
import com.capital.workflow.WorkRecords.OverdueItem;
import com.capital.workflow.WorkRequests.NoteInput;
import java.time.LocalDate;
import java.time.temporal.ChronoUnit;
import java.util.List;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** 청구서 발행과 연체 독촉. */
@Service
public class BillingService {
    private final WorkMapper mapper;
    private final CommonService common;
    private final CommonMapper commonMapper;
    private final ContractService contracts;
    private final ReceiptService receipts;

    public BillingService(WorkMapper mapper, CommonService common, CommonMapper commonMapper,
            ContractService contracts, ReceiptService receipts) {
        this.mapper = mapper;
        this.common = common;
        this.commonMapper = commonMapper;
        this.contracts = contracts;
        this.receipts = receipts;
    }

    /** 리스는 부가가치세 면세 용역으로 보아 세금계산서 대신 계산서 번호를 발급한다(가정). */
    @Transactional
    public int issue(int days) {
        LocalDate today = commonMapper.lockBaseDate();
        List<BillTarget> targets = mapper.billTargets(today.plusDays(days));
        BusinessException.require(!targets.isEmpty(), "새로 발행할 청구서가 없습니다.");
        for (BillTarget target : targets) {
            long id = common.nextId();
            mapper.insertBill(id, target, common.businessNo("BL", id), target.lease() ? common.businessNo("TX", id) : null,
                    today);
        }
        return targets.size();
    }

    public List<OverdueItem> overdues() {
        LocalDate today = common.today();
        return mapper.overdues().stream().map(o -> {
            Contract c = contracts.get(o.contractId());
            return new OverdueItem(c.contractId(), c.contractNo(), c.customerName(), c.productName(), o.startDate(),
                    ChronoUnit.DAYS.between(o.startDate(), today), receipts.due(c), receipts.lateRate(c),
                    o.lastNoteDate());
        }).toList();
    }

    @Transactional
    public void note(long contractId, NoteInput input) {
        Contract c = contracts.get(contractId);
        BusinessException.require(c.status() == ContractStatus.OVERDUE, "연체 중인 계약만 독촉을 기록할 수 있습니다.");
        BusinessException.require(input.promisedDate() == null || !input.promisedDate().isBefore(common.today()),
                "납부 약속일은 오늘 이후여야 합니다.");
        mapper.insertNote(common.nextId(), contractId, common.today(), input);
    }
}
