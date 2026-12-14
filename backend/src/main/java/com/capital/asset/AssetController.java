package com.capital.asset;

import com.capital.asset.AssetRecords.Depreciation;
import com.capital.asset.AssetRecords.Expense;
import com.capital.asset.AssetRecords.PurchaseOrder;
import com.capital.asset.AssetRecords.ReturnedVehicle;
import com.capital.asset.AssetRequests.DisposalInput;
import com.capital.asset.AssetRequests.ExpenseInput;
import com.capital.asset.AssetRequests.InspectionInput;
import com.capital.asset.AssetRequests.OrderInput;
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

@RestController
@RequestMapping("/api/assets")
public class AssetController {
    private final AssetMapper mapper;
    private final AssetService service;

    public AssetController(AssetMapper mapper, AssetService service) {
        this.mapper = mapper;
        this.service = service;
    }

    @GetMapping("/{contractId}/order")
    PurchaseOrder order(@PathVariable long contractId) {
        return mapper.order(contractId);
    }

    @PostMapping("/{contractId}/order")
    @PreAuthorize("hasRole('OPERATIONS')")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    void order(@PathVariable long contractId, @Valid @RequestBody OrderInput input) {
        service.order(contractId, input);
    }

    @PostMapping("/{contractId}/inspection")
    @PreAuthorize("hasRole('OPERATIONS')")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    void inspect(@PathVariable long contractId, @Valid @RequestBody InspectionInput input) {
        service.inspect(contractId, input.note());
    }

    @GetMapping("/expenses")
    List<Expense> expenses(@RequestParam(required = false) Long contractId) {
        return mapper.expenses(contractId);
    }

    @PostMapping("/{contractId}/expenses")
    @PreAuthorize("hasRole('OPERATIONS')")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    void expense(@PathVariable long contractId, @Valid @RequestBody ExpenseInput input) {
        service.expense(contractId, input);
    }

    @GetMapping("/depreciations")
    List<Depreciation> depreciations() {
        return mapper.depreciations();
    }

    @GetMapping("/returned")
    List<ReturnedVehicle> returned() {
        return mapper.returnedVehicles();
    }

    @PostMapping("/{contractId}/disposal")
    @PreAuthorize("hasRole('OPERATIONS')")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    void dispose(@PathVariable long contractId, @Valid @RequestBody DisposalInput input) {
        service.dispose(contractId, input);
    }
}
