package com.capital.servicing;

import com.capital.servicing.ServicingRequests.ClosingInput;
import jakarta.validation.Valid;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RestController;

@RestController
public class ClosingController {
    private final DailyClosingService closing;
    private final DashboardMapper dashboard;

    public ClosingController(DailyClosingService closing, DashboardMapper dashboard) {
        this.closing = closing;
        this.dashboard = dashboard;
    }

    @PostMapping("/api/closing")
    @PreAuthorize("hasAnyRole('OPERATIONS', 'ADMIN')")
    DailyClosingService.Result close(@Valid @RequestBody ClosingInput input) {
        return closing.close(input);
    }

    @GetMapping("/api/dashboard")
    Dashboard dashboard() {
        return new Dashboard(dashboard.applications(), dashboard.contracts(), dashboard.portfolios());
    }
}
