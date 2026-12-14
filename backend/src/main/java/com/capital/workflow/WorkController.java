package com.capital.workflow;

import com.capital.common.CommonService;
import com.capital.contract.Contract;
import com.capital.workflow.WorkRecords.Accrual;
import com.capital.workflow.WorkRecords.Bill;
import com.capital.workflow.WorkRecords.JourneyStep;
import com.capital.workflow.WorkRecords.Note;
import com.capital.workflow.WorkRecords.OverdueItem;
import com.capital.workflow.WorkRecords.StageCount;
import com.capital.workflow.WorkRequests.BillInput;
import com.capital.workflow.WorkRequests.NoteInput;
import jakarta.validation.Valid;
import java.util.List;
import org.springframework.http.HttpStatus;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

/** 업무흐름도 화면과 업무별 목록. */
@RestController
@RequestMapping("/api/work")
public class WorkController {
    public record Issued(int count) {
    }

    private final WorkMapper mapper;
    private final CommonService common;
    private final BillingService billing;
    private final AccrualService accruals;

    public WorkController(WorkMapper mapper, CommonService common, BillingService billing, AccrualService accruals) {
        this.mapper = mapper;
        this.common = common;
        this.billing = billing;
        this.accruals = accruals;
    }

    @GetMapping("/counts")
    List<StageCount> counts() {
        return mapper.counts(common.today());
    }

    @GetMapping("/contracts")
    List<Contract> contracts(@RequestParam Work work) {
        return mapper.contracts(work, common.today());
    }

    @GetMapping("/contracts/{id}/journey")
    List<JourneyStep> journey(@PathVariable long id) {
        return mapper.journey(id);
    }

    @GetMapping("/bills")
    List<Bill> bills(@RequestParam(required = false) Long contractId) {
        return mapper.bills(contractId);
    }

    @PostMapping("/bills")
    @PreAuthorize("hasRole('OPERATIONS')")
    Issued issue(@Valid @RequestBody BillInput input) {
        return new Issued(billing.issue(input.days()));
    }

    @GetMapping("/overdues")
    List<OverdueItem> overdues() {
        return billing.overdues();
    }

    @GetMapping("/contracts/{id}/notes")
    List<Note> notes(@PathVariable long id) {
        return mapper.notes(id);
    }

    @PostMapping("/contracts/{id}/notes")
    @PreAuthorize("hasRole('OPERATIONS')")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    void note(@PathVariable long id, @Valid @RequestBody NoteInput input) {
        billing.note(id, input);
    }

    @GetMapping("/accruals")
    List<Accrual> accruals() {
        return mapper.accruals();
    }

    @PostMapping("/accruals")
    @PreAuthorize("hasRole('OPERATIONS')")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    void accrue() {
        accruals.run();
    }
}
