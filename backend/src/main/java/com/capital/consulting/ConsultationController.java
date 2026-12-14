package com.capital.consulting;

import com.capital.application.Application;
import com.capital.application.ApplicationRequests.LeaseQuote;
import com.capital.application.LeaseQuoteService;
import com.capital.application.LoanQuoteService;
import com.capital.auth.LoginUser;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.util.List;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/** 상담: 조건 시뮬레이션, 조건표, 견적서. 심사 전이라 금리는 예상값이다. */
@RestController
@RequestMapping("/api/consultations")
public class ConsultationController {
    public record Save(@NotNull Long customerId, @NotNull @Valid LeaseQuote quote, @Size(max = 1000) String memo) {
    }

    private final ConsultationMapper mapper;
    private final ConsultationService service;
    private final LeaseQuoteService leaseQuotes;
    private final LoanQuoteService loanQuotes;

    public ConsultationController(ConsultationMapper mapper, ConsultationService service,
            LeaseQuoteService leaseQuotes, LoanQuoteService loanQuotes) {
        this.mapper = mapper;
        this.service = service;
        this.leaseQuotes = leaseQuotes;
        this.loanQuotes = loanQuotes;
    }

    @GetMapping
    List<Consultation> list() {
        return mapper.findAll();
    }

    @PostMapping("/condition-table")
    @PreAuthorize("hasRole('SALES')")
    List<LeaseQuoteService.Cell> table(@Valid @RequestBody LeaseQuote request) {
        return leaseQuotes.table(request);
    }

    @PostMapping("/loan-quote")
    @PreAuthorize("hasRole('SALES')")
    LoanQuoteService.Quote loan(@Valid @RequestBody LoanQuoteService.Input request) {
        return loanQuotes.quote(request);
    }

    @PostMapping
    @PreAuthorize("hasRole('SALES')")
    Consultation save(@Valid @RequestBody Save request) {
        return service.save(request);
    }

    @PostMapping("/{id}/application")
    @PreAuthorize("hasRole('SALES')")
    Application apply(@PathVariable long id, @AuthenticationPrincipal LoginUser user) {
        return service.apply(id, user.id());
    }
}
