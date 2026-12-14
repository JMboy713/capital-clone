package com.capital.product;

import com.capital.common.CommonCode;
import com.capital.common.CommonMapper;
import com.capital.common.CommonService;
import java.time.LocalDate;
import java.util.List;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;

/** 화면이 시작할 때 한 번에 받는 기준정보. */
@RestController
public class ReferenceController {
    public record Reference(LocalDate businessDate, List<CommonCode> codes, List<Product> products,
            List<ProductRate> rates, List<ApprovalAuthority> authorities) {
    }

    private final CommonMapper common;
    private final CommonService service;
    private final ProductMapper products;

    public ReferenceController(CommonMapper common, CommonService service, ProductMapper products) {
        this.common = common;
        this.service = service;
        this.products = products;
    }

    @GetMapping("/api/reference")
    Reference reference() {
        return new Reference(service.today(), common.codes(), products.findAll(), products.rates(),
                products.authorities());
    }
}
