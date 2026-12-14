package com.capital.portal;

import com.capital.application.ApplicationRequests.LeaseQuote;
import com.capital.application.LeaseQuoteService;
import com.capital.application.LoanQuoteService;
import com.capital.calculation.TerminationCalculator.Settlement;
import com.capital.portal.PortalRequests.Join;
import com.capital.portal.PortalRequests.LeaseApply;
import com.capital.portal.PortalRequests.LoanApply;
import com.capital.portal.PortalRequests.Payment;
import com.capital.portal.PortalRequests.Sign;
import com.capital.portal.PortalViews.Me;
import com.capital.portal.PortalViews.MyApplication;
import com.capital.portal.PortalViews.MyContract;
import com.capital.portal.PortalViews.MyContractDetail;
import com.capital.portal.PortalViews.PublicInfo;
import jakarta.validation.Valid;
import java.util.List;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

/** 고객 화면 API. 권한은 SecurityConfig의 고객용 필터에서 정한다. */
@RestController
@RequestMapping("/api/my")
public class PortalController {
    private final PortalService service;
    private final PortalAccountService accounts;
    private final LeaseQuoteService leaseQuotes;
    private final LoanQuoteService loanQuotes;

    public PortalController(PortalService service, PortalAccountService accounts, LeaseQuoteService leaseQuotes,
            LoanQuoteService loanQuotes) {
        this.service = service;
        this.accounts = accounts;
        this.leaseQuotes = leaseQuotes;
        this.loanQuotes = loanQuotes;
    }

    @GetMapping("/public/info")
    PublicInfo info() {
        return service.publicInfo();
    }

    @PostMapping("/public/lease-quote")
    LeaseQuoteService.Quote quoteLease(@Valid @RequestBody LeaseQuote request) {
        return leaseQuotes.quote(request);
    }

    @PostMapping("/public/loan-quote")
    LoanQuoteService.Quote quoteLoan(@Valid @RequestBody LoanQuoteService.Input request) {
        return loanQuotes.quote(request);
    }

    @PostMapping("/auth/join")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    void join(@Valid @RequestBody Join request) {
        accounts.join(request);
    }

    @GetMapping("/auth/me")
    Me me(@AuthenticationPrincipal CustomerUser user) {
        CustomerAccount a = user.account();
        return new Me(a.customerNo(), a.customerName(), a.customerType());
    }

    @PostMapping("/applications/lease")
    MyApplication applyLease(@AuthenticationPrincipal CustomerUser user, @Valid @RequestBody LeaseApply request) {
        return service.applyLease(user.customerId(), request);
    }

    @PostMapping("/applications/loan")
    MyApplication applyLoan(@AuthenticationPrincipal CustomerUser user, @Valid @RequestBody LoanApply request) {
        return service.applyLoan(user.customerId(), request);
    }

    @GetMapping("/applications")
    List<MyApplication> applications(@AuthenticationPrincipal CustomerUser user) {
        return service.applications(user.customerId());
    }

    @GetMapping("/applications/{id}")
    MyApplication application(@AuthenticationPrincipal CustomerUser user, @PathVariable long id) {
        return service.application(user.customerId(), id);
    }

    @PostMapping("/applications/{id}/contract")
    MyContractDetail sign(@AuthenticationPrincipal CustomerUser user, @PathVariable long id,
            @Valid @RequestBody Sign request) {
        return service.sign(user.customerId(), id, request);
    }

    @GetMapping("/contracts")
    List<MyContract> contracts(@AuthenticationPrincipal CustomerUser user) {
        return service.contracts(user.customerId());
    }

    @GetMapping("/contracts/{id}")
    MyContractDetail contract(@AuthenticationPrincipal CustomerUser user, @PathVariable long id) {
        return service.contract(user.customerId(), id);
    }

    @PostMapping("/contracts/{id}/payments")
    MyContractDetail pay(@AuthenticationPrincipal CustomerUser user, @PathVariable long id,
            @Valid @RequestBody Payment request) {
        return service.pay(user.customerId(), id, request);
    }

    @GetMapping("/contracts/{id}/termination")
    Settlement termination(@AuthenticationPrincipal CustomerUser user, @PathVariable long id) {
        return service.terminationQuote(user.customerId(), id);
    }
}
