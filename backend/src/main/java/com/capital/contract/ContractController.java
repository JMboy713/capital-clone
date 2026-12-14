package com.capital.contract;

import com.capital.calculation.DueAmount;
import com.capital.calculation.ScheduleRow;
import com.capital.calculation.TerminationCalculator.Settlement;
import com.capital.common.CommonMapper;
import com.capital.common.StatusHistory;
import com.capital.servicing.ClosingOutService;
import com.capital.servicing.ExecutionService;
import com.capital.servicing.Receipt;
import com.capital.servicing.ReceiptService;
import com.capital.servicing.ServicingMapper;
import com.capital.servicing.ServicingRequests.CostInput;
import com.capital.servicing.ServicingRequests.MaturityInput;
import com.capital.servicing.ServicingRequests.ReceiptInput;
import com.capital.servicing.ServicingRequests.TerminationInput;
import jakarta.validation.Valid;
import java.util.List;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/** 계약 체결부터 실행, 수납, 종결까지 계약 단위의 모든 처리. */
@RestController
@RequestMapping("/api/contracts")
public class ContractController {
    /** due는 실행된 정상·연체 계약에만 있다. */
    public record Detail(Contract contract, LeaseVehicle vehicle, List<ScheduleRow> schedule, DueAmount due,
            List<Receipt> receipts, List<StatusHistory> histories) {
    }

    private final ContractService contracts;
    private final ContractMapper mapper;
    private final ExecutionService execution;
    private final ReceiptService receipts;
    private final ClosingOutService closingOut;
    private final ServicingMapper servicing;
    private final CommonMapper common;

    public ContractController(ContractService contracts, ContractMapper mapper, ExecutionService execution,
            ReceiptService receipts, ClosingOutService closingOut, ServicingMapper servicing, CommonMapper common) {
        this.contracts = contracts;
        this.mapper = mapper;
        this.execution = execution;
        this.receipts = receipts;
        this.closingOut = closingOut;
        this.servicing = servicing;
        this.common = common;
    }

    @GetMapping
    List<Contract> list(@RequestParam(required = false) ContractStatus status) {
        return mapper.findAll(status);
    }

    @GetMapping("/{id}")
    Detail detail(@PathVariable long id) {
        Contract c = contracts.get(id);
        return new Detail(c, mapper.vehicle(id), contracts.schedule(c), c.live() ? receipts.due(c) : null,
                servicing.receipts(id), common.histories("CONTRACT", id));
    }

    @PostMapping
    @PreAuthorize("hasRole('SALES')")
    Contract sign(@Valid @RequestBody ContractRequest request) {
        return contracts.sign(request);
    }

    @PostMapping("/{id}/execution")
    @PreAuthorize("hasRole('OPERATIONS')")
    Detail execute(@PathVariable long id) {
        execution.execute(id);
        return detail(id);
    }

    @PostMapping("/{id}/receipts")
    @PreAuthorize("hasRole('OPERATIONS')")
    Detail receive(@PathVariable long id, @Valid @RequestBody ReceiptInput input) {
        receipts.receive(id, input.amount(), "MANUAL-" + input.requestKey(), "MANUAL");
        return detail(id);
    }

    @PostMapping("/{id}/costs")
    @PreAuthorize("hasRole('OPERATIONS')")
    Detail cost(@PathVariable long id, @Valid @RequestBody CostInput input) {
        receipts.addCost(id, input.amount(), input.description());
        return detail(id);
    }

    @GetMapping("/{id}/termination")
    @PreAuthorize("hasRole('OPERATIONS')")
    Settlement quoteTermination(@PathVariable long id) {
        return closingOut.quoteTermination(id);
    }

    @PostMapping("/{id}/termination")
    @PreAuthorize("hasRole('OPERATIONS')")
    Detail terminate(@PathVariable long id, @Valid @RequestBody TerminationInput input) {
        closingOut.terminate(id, input.expectedTotal());
        return detail(id);
    }

    @PostMapping("/{id}/maturity")
    @PreAuthorize("hasRole('OPERATIONS')")
    Detail mature(@PathVariable long id, @Valid @RequestBody MaturityInput input) {
        closingOut.mature(id, input);
        return detail(id);
    }
}
