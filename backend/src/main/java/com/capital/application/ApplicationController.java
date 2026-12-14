package com.capital.application;

import com.capital.application.ApplicationRequests.Corporate;
import com.capital.application.ApplicationRequests.Lease;
import com.capital.application.ApplicationRequests.LeaseQuote;
import com.capital.auth.LoginUser;
import com.capital.common.CommonMapper;
import com.capital.common.StatusHistory;
import com.capital.screening.Approval;
import com.capital.screening.Screening;
import com.capital.screening.ScreeningMapper;
import com.capital.screening.ScreeningRequests.Decision;
import com.capital.screening.ScreeningRequests.OpinionInput;
import com.capital.screening.ScreeningService;
import jakarta.validation.Valid;
import java.util.List;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/applications")
public class ApplicationController {
    public record Detail(Application application, CorporateTerms corporate, LeaseTerms lease,
            List<Collateral> collaterals, List<Guarantor> guarantors, Screening screening, Approval approval,
            List<StatusHistory> histories) {
    }

    private final ApplicationService service;
    private final ApplicationMapper mapper;
    private final LeaseQuoteService quotes;
    private final ScreeningService screening;
    private final ScreeningMapper screeningMapper;
    private final CommonMapper common;

    public ApplicationController(ApplicationService service, ApplicationMapper mapper, LeaseQuoteService quotes,
            ScreeningService screening, ScreeningMapper screeningMapper, CommonMapper common) {
        this.service = service;
        this.mapper = mapper;
        this.quotes = quotes;
        this.screening = screening;
        this.screeningMapper = screeningMapper;
        this.common = common;
    }

    @GetMapping
    List<Application> list(@RequestParam(required = false) ApplicationStatus status) {
        return service.findAll(status);
    }

    @GetMapping("/{id}")
    Detail detail(@PathVariable long id) {
        return new Detail(service.get(id), mapper.corporateTerms(id), mapper.leaseTerms(id), mapper.collaterals(id),
                mapper.guarantors(id), screeningMapper.find(id), screeningMapper.approval(id),
                common.histories("APPLICATION", id));
    }

    @PostMapping("/lease-quote")
    @PreAuthorize("hasRole('SALES')")
    LeaseQuoteService.Quote quote(@Valid @RequestBody LeaseQuote request) {
        return quotes.quote(request);
    }

    @PostMapping("/corporate")
    @PreAuthorize("hasRole('SALES')")
    Application corporate(@Valid @RequestBody Corporate request, @AuthenticationPrincipal LoginUser user) {
        return service.createCorporate(request, user.id());
    }

    @PostMapping("/lease")
    @PreAuthorize("hasRole('SALES')")
    Application lease(@Valid @RequestBody Lease request, @AuthenticationPrincipal LoginUser user) {
        return service.createLease(request, user.id());
    }

    @PostMapping("/{id}/submit")
    @PreAuthorize("hasRole('SALES')")
    Detail submit(@PathVariable long id) {
        service.submit(id);
        return detail(id);
    }

    @PostMapping("/{id}/screening")
    @PreAuthorize("hasRole('SCREENER')")
    Detail start(@PathVariable long id, @AuthenticationPrincipal LoginUser user) {
        screening.start(id, user);
        return detail(id);
    }

    @PostMapping("/{id}/opinion")
    @PreAuthorize("hasRole('SCREENER')")
    Detail opinion(@PathVariable long id, @Valid @RequestBody OpinionInput input,
            @AuthenticationPrincipal LoginUser user) {
        screening.opinion(id, input, user);
        return detail(id);
    }

    @PostMapping("/{id}/approval")
    @PreAuthorize("hasRole('APPROVER')")
    Detail approval(@PathVariable long id, @Valid @RequestBody Decision decision,
            @AuthenticationPrincipal LoginUser user) {
        screening.decide(id, decision, user);
        return detail(id);
    }
}
